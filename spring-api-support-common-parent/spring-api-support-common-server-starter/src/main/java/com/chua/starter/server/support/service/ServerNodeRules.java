package com.chua.starter.server.support.service;

import com.chua.common.support.network.server.Server;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.spi.definition.DescribeOptional;
import com.chua.common.support.spi.definition.ServiceDefinition;
import com.chua.common.support.utils.CollectionUtils;
import com.chua.starter.server.support.enums.ServerNodeProtocol;
import com.chua.starter.server.support.server.model.ServerFilterDescriptor;
import com.chua.starter.server.support.server.model.ServerNodePrecheckVO;
import com.chua.starter.server.support.server.model.ServerNodeRequest;
import com.chua.starter.server.support.server.model.ServerNodeTemplateVO;
import com.chua.starter.server.support.server.model.ServerPluginParamVO;
import com.chua.starter.server.support.server.model.ServerProtocolMetaVO;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 服务管理 —— 节点纯规则（预检校验、端口探活、批量 ID 去重、模板清单）。
 *
 * <p>这里只放不依赖数据库/注册表的静态规则：{@link ServerManageServiceImpl} 负责
 * 注入持久层与运行注册表的实例方法（查名冲突、查监听冲突、自监听发现），
 * 本类负责其余可独立单测的判定。这样 JUnit 不需要构造完整服务。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
public final class ServerNodeRules {

    private ServerNodeRules() {
    }

    /** 批量上限：与前端批量条口径一致，防止一次请求打爆节点注册表 */
    public static final int MAX_BATCH_IDS = 200;

    /**
     * 纯校验预检（不查库、不探活）：名称必填、协议可识别、监听地址/端口合法、
     * 代理后端必填、协议专属必填、过滤器名称唯一且类型非空。
     * 库内冲突与端口探活由服务层补充。
     *
     * @param request 待检请求体
     * @return 预检结果（校验类问题以 issues 回传，恒不抛校验异常）
     */
    public static ServerNodePrecheckVO validate(ServerNodeRequest request) {
        List<ServerNodePrecheckVO.Issue> issues = new ArrayList<>();
        if (request == null) {
            issues.add(new ServerNodePrecheckVO.Issue("ERROR", "name", "请求体不能为空", null, ""));
            return new ServerNodePrecheckVO(false, issues, "0.0.0.0", null);
        }

        if (request.getName() == null || request.getName().isBlank()) {
            issues.add(new ServerNodePrecheckVO.Issue("ERROR", "name", "请填写服务名称", null, ""));
        }

        ServerNodeProtocol protocol = null;
        try {
            protocol = resolveProtocol(request.getProtocol());
        } catch (IllegalArgumentException e) {
            issues.add(new ServerNodePrecheckVO.Issue("ERROR", "protocol", e.getMessage(), null, ""));
        }

        String host = request.getHost() == null || request.getHost().isBlank()
                ? "0.0.0.0" : request.getHost().trim();
        Integer port = request.getPort();
        if (port == null && protocol != null) {
            port = protocol.getDefaultPort();
        }
        if (!isValidHostText(host)) {
            issues.add(new ServerNodePrecheckVO.Issue("ERROR", "host",
                    "监听地址不合法，请填 IP 或主机名（如 0.0.0.0、127.0.0.1、localhost）", null, ""));
        }
        if (port == null) {
            issues.add(new ServerNodePrecheckVO.Issue("ERROR", "port",
                    "协议「" + request.getProtocol() + "」无默认端口，请填写监听端口", null, ""));
        } else if (port < 1 || port > 65535) {
            issues.add(new ServerNodePrecheckVO.Issue("ERROR", "port",
                    "端口必须在 1-65535 范围内", null, ""));
        }

        Map<String, Object> config = request.getConfig() == null ? Map.of() : request.getConfig();
        boolean requiresBackend = protocol != null && protocol.isRequiresBackend();
        if (!requiresBackend && protocol == null && request.getProtocol() != null
                && isProxyProtocol(request.getProtocol().trim().toLowerCase())) {
            requiresBackend = true;
        }
        if (requiresBackend) {
            Object backendHost = config.get("backendHost");
            Object backendPort = config.get("backendPort");
            if (backendHost == null || String.valueOf(backendHost).isBlank()) {
                issues.add(new ServerNodePrecheckVO.Issue("ERROR", "backendHost",
                        "代理类服务必须填写后端地址", null, ""));
            } else if (!isValidHostText(String.valueOf(backendHost).trim())) {
                issues.add(new ServerNodePrecheckVO.Issue("ERROR", "backendHost",
                        "后端地址不合法，请填 IP 或主机名", null, ""));
            }
            if (backendPort == null || String.valueOf(backendPort).isBlank()) {
                issues.add(new ServerNodePrecheckVO.Issue("ERROR", "backendPort",
                        "代理类服务必须填写后端端口", null, ""));
            } else {
                try {
                    int bp = Integer.parseInt(String.valueOf(backendPort).trim());
                    if (bp < 1 || bp > 65535) {
                        issues.add(new ServerNodePrecheckVO.Issue("ERROR", "backendPort",
                                "后端端口必须为 1-65535 的整数", null, ""));
                    }
                } catch (NumberFormatException e) {
                    issues.add(new ServerNodePrecheckVO.Issue("ERROR", "backendPort",
                            "后端端口必须为整数", null, ""));
                }
            }
        }

        String protoAlias = request.getProtocol() == null
                ? "" : request.getProtocol().trim().toLowerCase();
        if ("com".equals(protoAlias) && isBlankValue(config.get("device"))) {
            issues.add(new ServerNodePrecheckVO.Issue("ERROR", "device",
                    "本机串口服务必须填写串口设备（如 COM3）", null, ""));
        }
        if (protocol == ServerNodeProtocol.COM_PROXY && isBlankValue(config.get("token"))) {
            issues.add(new ServerNodePrecheckVO.Issue("WARNING", "token",
                    "串口代理未填令牌，保存时后端将自动生成", null, ""));
        }
        if (protoAlias.startsWith("modbus")) {
            Object unitId = config.get("unitId");
            if (!isBlankValue(unitId)) {
                try {
                    int v = Integer.parseInt(String.valueOf(unitId).trim());
                    if (v < 0 || v > 255) {
                        issues.add(new ServerNodePrecheckVO.Issue("ERROR", "unitId",
                                "Modbus 从站地址必须为 0-255 的整数", null, ""));
                    }
                } catch (NumberFormatException e) {
                    issues.add(new ServerNodePrecheckVO.Issue("ERROR", "unitId",
                            "Modbus 从站地址必须为整数", null, ""));
                }
            }
            if (!"modbus-udp".equals(protoAlias)) {
                Object poolSize = config.get("poolSize");
                if (!isBlankValue(poolSize)) {
                    try {
                        int v = Integer.parseInt(String.valueOf(poolSize).trim());
                        if (v < 1) {
                            issues.add(new ServerNodePrecheckVO.Issue("ERROR", "poolSize",
                                    "Modbus 连接线程数必须为不小于 1 的整数", null, ""));
                        }
                    } catch (NumberFormatException e) {
                        issues.add(new ServerNodePrecheckVO.Issue("ERROR", "poolSize",
                                "Modbus 连接线程数必须为整数", null, ""));
                    }
                }
            }
        }

        List<ServerFilterDescriptor> filters = request.getFilters() == null ? List.of() : request.getFilters();
        Set<String> seen = new HashSet<>();
        for (ServerFilterDescriptor f : filters) {
            if (f.name() == null || f.name().isBlank()) {
                issues.add(new ServerNodePrecheckVO.Issue("ERROR", "filters",
                        "过滤器名称不能为空", null, ""));
                break;
            }
            if (!seen.add(f.name())) {
                issues.add(new ServerNodePrecheckVO.Issue("ERROR", "filters",
                        "过滤器名称存在重复，请调整后再保存", null, ""));
                break;
            }
        }
        for (ServerFilterDescriptor f : filters) {
            if (f.resolveType() == null || f.resolveType().isBlank()) {
                issues.add(new ServerNodePrecheckVO.Issue("ERROR", "filters",
                        "插件 " + f.name() + " 缺少类型，请重新添加", null, ""));
                break;
            }
        }

        boolean ok = issues.stream().noneMatch(i -> "ERROR".equals(i.level()));
        return new ServerNodePrecheckVO(ok, issues, host, port);
    }

    /**
     * 解析协议（枚举或 SPI 已注册）。
     *
     * @param protocolText 请求的协议文本
     * @return 协议枚举（SPI 动态协议返回 null）
     */
    public static ServerNodeProtocol resolveProtocol(String protocolText) {
        ServerNodeProtocol protocol = ServerNodeProtocol.of(protocolText);
        if (protocol != null) {
            return protocol;
        }
        if (ServiceProvider.of(Server.class).isSupport(protocolText)) {
            return null;
        }
        throw new IllegalArgumentException("不支持的协议类型: " + protocolText);
    }

    /**
     * 判断协议是否属于代理类（反向代理 / TCP 代理 / socks 等）。
     *
     * @param protocol 协议编码
     * @return 是代理类返回 true
     */
    public static boolean isProxyProtocol(String protocol) {
        if (protocol == null) {
            return false;
        }
        String p = protocol.toLowerCase();
        return p.contains("proxy") || p.contains("socks") || p.contains("tunnel");
    }

    /**
     * 监听地址语法粗检（与前端 {@code isValidListenHost} 同口径：单个 IP 或主机名，
     * 不接受 URL、端口后缀或空白）。完整合法性由 bind 裁决，这里只拦误填。
     *
     * @param raw 原始地址文本
     * @return 合法返回 true
     */
    public static boolean isValidHostText(String raw) {
        if (raw == null) {
            return false;
        }
        String host = raw.trim();
        if (host.isEmpty()) {
            return false;
        }
        if (host.equals("::") || host.equals("[::]")) {
            return true;
        }
        String bare = host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
        if (bare.contains("::")) {
            return bare.matches("[0-9a-fA-F:]+") && !bare.endsWith(":") && !bare.startsWith(":::");
        }
        if (bare.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            for (String part : bare.split("\\.")) {
                int n;
                try {
                    n = Integer.parseInt(part);
                } catch (NumberFormatException e) {
                    return false;
                }
                if (n < 0 || n > 255) {
                    return false;
                }
            }
            return true;
        }
        return bare.matches("[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+)*");
    }

    /**
     * 两个监听地址是否在同一端口上互相阻挡：任一为通配即重叠，否则需地址相等（IPv6 括号归一化后比）。
     *
     * @param a 地址甲
     * @param b 地址乙
     * @return 重叠返回 true
     */
    public static boolean hostsOverlap(String a, String b) {
        String x = normalizeHost(a);
        String y = normalizeHost(b);
        if (isWildcard(x) || isWildcard(y)) {
            return true;
        }
        return x.equalsIgnoreCase(y);
    }

    /** 地址归一化：去空白、剥 IPv6 括号、空回落通配 */
    static String normalizeHost(String host) {
        if (host == null) {
            return "0.0.0.0";
        }
        String h = host.trim();
        if (h.startsWith("[") && h.endsWith("]")) {
            h = h.substring(1, h.length() - 1);
        }
        return h.isBlank() ? "0.0.0.0" : h;
    }

    private static boolean isWildcard(String host) {
        return "0.0.0.0".equals(host) || "::".equals(host);
    }

    /**
     * 临时 bind 探活：成功返回 null，失败返回可读原因（不抛给调用方）。
     * 通配地址探 IPv4，此时 IPv6 独占占用探不到，属预检的已知局限，不升级为 ERROR。
     *
     * @param host 监听地址
     * @param port 监听端口
     * @return null 表示可绑定，否则为失败原因
     */
    public static String probeBind(String host, int port) {
        InetAddress address;
        try {
            String bare = host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host.trim();
            if ("0.0.0.0".equals(bare) || "::".equals(bare)) {
                address = null;
            } else {
                address = InetAddress.getByName(bare);
            }
        } catch (UnknownHostException e) {
            return "地址无法解析: " + host;
        }
        try (ServerSocket socket = new ServerSocket()) {
            socket.setReuseAddress(false);
            socket.bind(new InetSocketAddress(address, port));
            return null;
        } catch (Exception e) {
            String msg = e.getMessage();
            return msg == null || msg.isBlank() ? e.getClass().getSimpleName() : msg;
        }
    }

    /** 批量 ID 去重（保持顺序，过滤 null）并钳制上限，空入参按空列表处理 */
    public static List<Long> dedupeIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> seen = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null) {
                seen.add(id);
            }
        }
        List<Long> list = new ArrayList<>(seen);
        return list.size() > MAX_BATCH_IDS ? new ArrayList<>(list.subList(0, MAX_BATCH_IDS)) : list;
    }

    private static boolean isBlankValue(Object value) {
        return value == null || String.valueOf(value).isBlank();
    }

    /**
     * HTTP 引擎变体（SPI 注册但不应出现在协议下拉中）。
     *
     * <p>它们是「引擎名」不是「协议名」：{@code jdk/nio/aio} 只是
     * {@code jdk-http/nio-http/aio-http} 的短名，{@code vertx-http} 是
     * Vert.x 实现的引擎名，故从协议列表剔除，改由 {@link #httpEngines()} 作为
     * HTTP 协议的可选引擎下发。</p>
     */
    private static final Set<String> HTTP_ENGINE_ALIASES =
            Set.of("jdk", "nio", "aio", "jdk-http", "nio-http", "aio-http", "vertx-http");

    /**
     * HTTP 协议的可选引擎（来源：Server SPI 实际注册名）。
     *
     * @return 引擎名清单（去重、已排序）；无匹配时返回仅默认引擎的兜底列表
     */
    public static List<String> httpEngines() {
        String fallback = ServerNodeProtocol.HTTP.getDefaultEngine();
        List<String> found = new ArrayList<>();
        ServiceProvider.of(Server.class).forDefinitionEach(definition -> {
            String name = definition.getName();
            if (name == null || name.isBlank()) {
                return;
            }
            String alias = name.toLowerCase();
            boolean isHttpFamily = HTTP_ENGINE_ALIASES.contains(alias) || "iocp".equals(alias);
            if (isHttpFamily && !found.contains(alias)) {
                found.add(alias);
            }
        });
        if (found.isEmpty()) {
            return List.of(fallback);
        }
        found.remove(fallback);
        found.sort(String::compareTo);
        found.add(0, fallback);
        return found;
    }

    /** 协议目录：内置协议 + SPI 动态发现（去重、剔除 HTTP 引擎变体） */
    public static List<ServerProtocolMetaVO> protocolCatalog() {
        List<ServerProtocolMetaVO> result = new ArrayList<>();
        Set<String> covered = new HashSet<>();
        List<String> engines = httpEngines();
        for (ServerNodeProtocol protocol : ServerNodeProtocol.values()) {
            result.add(new ServerProtocolMetaVO(protocol.getCode(), protocol.getAlias(), protocol.getDesc(),
                    protocol.getDefaultPort(), protocol.getDefaultEngine(), protocol.isRequiresBackend(), false, null,
                    protocol == ServerNodeProtocol.HTTP ? engines : List.of(protocol.getDefaultEngine())));
            covered.add(protocol.getAlias().toLowerCase());
        }
        ServiceProvider.of(Server.class).forDefinitionEach(definition -> {
            String name = definition.getName();
            if (name == null || name.isBlank()) {
                return;
            }
            String alias = name.toLowerCase();
            if (covered.contains(alias) || HTTP_ENGINE_ALIASES.contains(alias)) {
                return;
            }
            result.add(new ServerProtocolMetaVO(name, alias, describeOf(definition, alias),
                    spiDefaultPort(alias), alias,
                    alias.contains("proxy") && !alias.contains("socks"), true, paramsOf(definition),
                    List.of(alias)));
            covered.add(alias);
        });
        return result;
    }

    /**
     * SPI 动态协议的默认端口：Modbus 系 502、FTP/FTPS 控制端口 21，其余 SPI 项无固定端口语义保持 null。
     *
     * @param alias 小写注册名
     * @return 默认端口；无公认默认端口时返回 null
     */
    public static Integer spiDefaultPort(String alias) {
        return switch (alias) {
            case "modbus", "modbus-tcp", "modbus-udp" -> 502;
            case "ftp", "ftps" -> 21;
            default -> null;
        };
    }

    /** SPI 定义的描述文案：优先 @SpiDescribe，其次类简单名 */
    public static String describeOf(ServiceDefinition definition, String alias) {
        String describe = definition.getDescribe();
        if (describe != null && !describe.isBlank()) {
            return describe;
        }
        Class<?> implClass = definition.getImplClass();
        return implClass != null ? implClass.getSimpleName() : alias;
    }

    /** SPI 定义的配置模板（来自 @SpiDescribe.optional / @SpiParam） */
    public static List<ServerPluginParamVO> paramsOf(ServiceDefinition definition) {
        List<ServerPluginParamVO> params = new ArrayList<>();
        List<DescribeOptional> optional = definition.getDescribeOptional();
        if (CollectionUtils.isEmpty(optional)) {
            return params;
        }
        for (DescribeOptional o : optional) {
            params.add(new ServerPluginParamVO(o.getName(), o.getDefaultValue(), o.getDescribe(), o.getType(), null));
        }
        return params;
    }

    /** 内置模板清单：只回填表单、不落库，套用后默认停止态（enabled=0），敏感值不预置明文 */
    public static List<ServerNodeTemplateVO.Template> templateList() {
        List<ServerNodeTemplateVO.Template> list = new ArrayList<>();
        list.add(new ServerNodeTemplateVO.Template("http-file", "文件服务器",
                "HTTP（jdk 引擎）+ 文件存储插件，默认示例端口 18080",
                templateRequest("fileserver-01", "http", "jdk", 18080,
                        Map.of("contextPath", "/"),
                        List.of(new ServerFilterDescriptor("文件存储", "file-storage", 100, true,
                                Map.of("openPreview", "true", "openDownload", "true"))))));
        list.add(new ServerNodeTemplateVO.Template("http-proxy", "HTTP 反向代理",
                "HTTP 反向代理到后端 127.0.0.1:9000，默认示例端口 18081",
                templateRequest("proxy-01", "http-proxy", "jdk", 18081,
                        Map.of("backendHost", "127.0.0.1", "backendPort", 9000),
                        List.of())));
        list.add(new ServerNodeTemplateVO.Template("tcp-proxy", "TCP 透传代理",
                "TCP 端口透传到后端 127.0.0.1:9000，默认示例端口 18082",
                templateRequest("tcp-proxy-01", "tcp-proxy", "jdk", 18082,
                        Map.of("backendHost", "127.0.0.1", "backendPort", 9000),
                        List.of())));
        list.add(new ServerNodeTemplateVO.Template("modbus-tcp", "Modbus TCP 从站",
                "Modbus TCP 从站（unitId=1、连接线程 8），默认端口 502",
                templateRequest("modbus-01", "modbus-tcp", "modbus-tcp", 502,
                        Map.of("unitId", 1, "poolSize", 8),
                        List.of())));
        list.add(new ServerNodeTemplateVO.Template("frp-server", "FRP 服务端",
                "FRP 内网穿透服务端，令牌套用时后端自动生成，默认端口 19470",
                templateRequest("frp-01", "frp", "frp", 19470, Map.of(), List.of())));
        return list;
    }

    /** 模板请求体构造：enabled 恒 0（套用后默认停止态），敏感值不预置明文 */
    private static ServerNodeRequest templateRequest(String name, String protocol, String engine, int port,
                                                     Map<String, Object> config,
                                                     List<ServerFilterDescriptor> filters) {
        ServerNodeRequest req = new ServerNodeRequest();
        req.setName(name);
        req.setProtocol(protocol);
        req.setEngine(engine);
        req.setHost("0.0.0.0");
        req.setPort(port);
        req.setEnabled(0);
        req.setRemark("模板套用：" + name);
        req.setConfig(new java.util.LinkedHashMap<>(config));
        req.setFilters(new ArrayList<>(filters));
        return req;
    }
}
