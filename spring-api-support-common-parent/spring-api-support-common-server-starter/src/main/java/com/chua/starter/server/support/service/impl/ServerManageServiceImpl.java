package com.chua.starter.server.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnCode;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.network.frp.FrpServer;
import com.chua.common.support.network.com.ComProxyFrames;
import com.chua.common.support.network.server.Server;
import com.chua.common.support.network.server.ServerMetrics;
import com.chua.common.support.network.server.filter.ServerFilter;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.spi.definition.ServiceDefinition;
import com.chua.starter.server.support.entity.MsServerNode;
import com.chua.starter.server.support.enums.ServerNodeProtocol;
import com.chua.starter.server.support.mapper.MsServerNodeMapper;
import com.chua.starter.server.support.operlog.ServerOperLogNodeSnapshot;
import com.chua.starter.server.support.server.ServerNodePager;
import com.chua.starter.server.support.server.ServerNodeRegistry;
import com.chua.starter.server.support.server.ServerNodeRegistry.RuntimeServer;
import com.chua.starter.server.support.server.model.FrpRuleManageVO;
import com.chua.starter.server.support.server.model.ServerFilterDescriptor;
import com.chua.starter.server.support.server.model.ServerFilterTypeMetaVO;
import com.chua.starter.server.support.server.model.ServerHotUpdateResult;
import com.chua.starter.server.support.server.model.ServerNodeBatchResultVO;
import com.chua.starter.server.support.server.model.ServerNodePrecheckVO;
import com.chua.starter.server.support.server.model.ServerNodeRequest;
import com.chua.starter.server.support.server.model.ServerNodeSummary;
import com.chua.starter.server.support.server.model.ServerNodeTemplateVO;
import com.chua.starter.server.support.server.model.ServerNodeView;
import com.chua.starter.server.support.server.model.ServerPluginParamVO;
import com.chua.starter.server.support.server.model.ServerProtocolMetaVO;
import com.chua.starter.server.support.service.ServerManageService;
import com.chua.starter.server.support.service.ServerNodeRules;
import com.chua.starter.server.support.service.ServerOperLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.Socket;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 服务管理 —— 协议服务器节点管理服务实现。
 *
 * <p>定义持久化到 {@code ms_server_node}（MyBatis-Plus），运行期实例托管在
 * {@link ServerNodeRegistry}。更新语义：先停运行实例 → 全量替换定义 →
 * 启用=1 时按新配置重新拉起。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServerManageServiceImpl implements ServerManageService {

    /**
     * 节点 映射器
    */
    private final MsServerNodeMapper nodeMapper;
    /**
     * 运行时注册表
    */
    private final ServerNodeRegistry nodeRegistry;
    /**
     * JSON
    */
    private final ObjectMapper objectMapper;
    /**
     * 节点操作日志
     */
    private final ServerOperLogService serverOperLogService;
    /**
     * FRP 节点令牌随机源
     */
    private static final SecureRandom TOKEN_RANDOM = new SecureRandom();

    @Override
    public ReturnResult<List<ServerNodeView>> list() {
        try {
            return ReturnResult.ok(loadViews());
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Page<ServerNodeView>> page(String keyword, String protocol, String status,
                                                   String sort, Integer page, Integer size) {
        try {
            List<ServerNodeView> filtered = ServerNodePager.filter(loadViews(), keyword, protocol, status);
            ServerNodePager.sort(filtered, sort);
            int current = ServerNodePager.pageOf(page);
            int pageSize = ServerNodePager.sizeOf(size);
            Page<ServerNodeView> result = new Page<>(current, pageSize, filtered.size());
            result.setRecords(ServerNodePager.slice(filtered, current, pageSize));
            return ReturnResult.ok(result);
        } catch (Exception e) {
            log.error("[ServerManage] 节点分页查询失败 - {}", e.getMessage(), e);
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodeSummary> summary() {
        try {
            return ReturnResult.ok(ServerNodePager.summarize(loadViews()));
        } catch (Exception e) {
            log.error("[ServerManage] 节点统计失败 - {}", e.getMessage(), e);
            return ReturnResult.error(e.getMessage());
        }
    }

    /**
     * 装配全量节点视图（实体 + 运行态）。
     *
     * <p>分页 / 统计 / 列表三处都从同一个装配过程取数：状态是运行态的，
     * 不能只读库表，否则「已停止」的服务会被当成运行中。</p>
     *
     * @return 节点视图列表
     */
    private List<ServerNodeView> loadViews() {
        List<MsServerNode> nodes = nodeMapper.selectList(
                new LambdaQueryWrapper<MsServerNode>().orderByAsc(MsServerNode::getId));
        List<ServerNodeView> views = new ArrayList<>();
        for (MsServerNode node : nodes) {
            views.add(toView(node));
        }
        return views;
    }

    @Override
    public ReturnResult<List<ServerNodeView>> proxies() {
        try {
            List<MsServerNode> nodes = nodeMapper.selectList(
                    new LambdaQueryWrapper<MsServerNode>().orderByAsc(MsServerNode::getId));
            List<ServerNodeView> views = new ArrayList<>();
            for (MsServerNode node : nodes) {
                if (ServerNodeRules.isProxyProtocol(node.getProtocol())) {
                    views.add(toView(node));
                }
            }
            return ReturnResult.ok(views);
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodeView> detail(Long id) {
        try {
            MsServerNode node = nodeMapper.selectById(id);
            if (node == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
            return ReturnResult.ok(toView(node));
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Map<String, Object>> comTicket(Long id) {
        try {
            MsServerNode node = nodeMapper.selectById(id);
            if (node == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
            String protocol = node.getProtocol() == null ? "" : node.getProtocol().trim().toLowerCase();
            boolean isProxy = "com-proxy".equals(protocol);
            boolean isCom = "com".equals(protocol);
            if (!isProxy && !isCom) {
                return ReturnResult.error("仅串口节点（com/com-proxy）可签发票据");
            }
            Map<String, Object> config = nodeRegistry.parseConfig(node);
            String secret;
            if (isProxy) {
                Object token = config.get("token");
                if (token == null || String.valueOf(token).isBlank()) {
                    return ReturnResult.error("串口代理节点缺少 Agent 令牌，请先在节点配置中填写");
                }
                secret = String.valueOf(token).trim();
            } else {
                Object device = config.get("device");
                if (device == null || String.valueOf(device).isBlank()) {
                    return ReturnResult.error("本机串口节点缺少设备 config.device");
                }
                secret = "com:" + id + ":" + String.valueOf(device).trim();
            }
            long now = System.currentTimeMillis();
            String ticket = ComProxyFrames.issueTicket(secret, id, now);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("ticket", ticket);
            result.put("expiresAt", now + com.chua.common.support.network.com.ComProxyConfig.CLIENT_TICKET_TTL_MS);
            result.put("wsPath", "/client?nodeId=" + id + "&ticket=" + ticket);
            result.put("nodeId", id);
            result.put("protocol", protocol);
            return ReturnResult.ok(result);
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodeView> create(ServerNodeRequest request) {
        try {
            ServerNodeProtocol protocol = requireProtocol(request);
            /**
             * requireunique名称。
             * @param request.getName( 请求.获取名称(
             */
            requireUniqueName(request.getName(), null);
            MsServerNode node = new MsServerNode();
            /**
             * apply请求。
             * @param node 节点
             * @param request 请求
             * @param protocol 协议
             */
            applyRequest(node, request, protocol, null);
            nodeMapper.insert(node);
            return startIfEnabled(node);
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodePrecheckVO> precheck(Long excludeId, ServerNodeRequest request) {
        try {
            return ReturnResult.ok(doPrecheck(excludeId, request));
        } catch (Exception e) {
            log.error("[ServerManage] 节点预检失败 - {}", e.getMessage(), e);
            return ReturnResult.error(e.getMessage());
        }
    }

    /**
     * 预检编排：纯校验走 {@link ServerNodeRules#validate}，实例层只补查库与探活。
     *
     * <p>只读不写：不落库、不启服、不构造 Server 实例。端口探活在库内冲突
     * 已判 ERROR 时跳过实际 bind（已被自家节点占用必然 bind 失败，探活只会重复报一遍）；
     * 探活失败只回 WARNING（可能为 UDP 协议或权限受限），不阻断保存——
     * 真实 bind 结果以启动为准，预检只提前暴露大概率失败。</p>
     *
     * @param excludeId 编辑时排除的节点 ID，新建传 null
     * @param request   待检请求体
     * @return 预检结果（校验类问题以 issues 回传，恒不抛校验异常）
     */
    ServerNodePrecheckVO doPrecheck(Long excludeId, ServerNodeRequest request) {
        ServerNodePrecheckVO base = ServerNodeRules.validate(request);
        List<ServerNodePrecheckVO.Issue> issues = new ArrayList<>(base.issues());
        String host = base.resolvedHost();
        Integer port = base.resolvedPort();

        // 名称唯一（与 create/update 同口径，排除自身）：纯校验只判空，查库留给实例层
        String name = request == null ? "" : (request.getName() == null ? "" : request.getName().trim());
        if (!name.isBlank()) {
            MsServerNode dup = findByName(name, excludeId);
            if (dup != null) {
                issues.add(1, new ServerNodePrecheckVO.Issue("ERROR", "name",
                        "服务名称「" + name + "」已存在，请换一个", dup.getId(), dup.getName()));
            }
        }

        // 端口冲突：库内已登记的监听（含停止态定义，保存即可预见启服失败）
        boolean portConflict = false;
        if (port != null && port >= 1 && port <= 65535 && ServerNodeRules.isValidHostText(host)) {
            MsServerNode conflict = findListenConflict(host, port, excludeId);
            if (conflict != null) {
                portConflict = true;
                issues.add(new ServerNodePrecheckVO.Issue("ERROR", "port",
                        "监听地址已被节点「" + conflict.getName() + "」占用（" + host + ":" + port + "）",
                        conflict.getId(), conflict.getName()));
            }
        }

        // 端口探活：仅在库内无冲突且地址合法时尝试临时 bind 一次；
        // 编辑自身且自身正在运行同一地址时跳过（自占不算冲突）。探活本体在 ServerNodeRules。
        if (!portConflict && port != null && port >= 1 && port <= 65535
                && ServerNodeRules.isValidHostText(host)) {
            boolean selfListening = excludeId != null && isSelfListening(excludeId, host, port);
            if (!selfListening) {
                String probeFail = ServerNodeRules.probeBind(host, port);
                if (probeFail != null) {
                    issues.add(new ServerNodePrecheckVO.Issue("WARNING", "port",
                            "端口探活未通过（" + probeFail + "），保存后启服可能失败，请确认该端口未被其它进程占用", null, ""));
                }
            }
        }

        boolean ok = issues.stream().noneMatch(i -> "ERROR".equals(i.level()));
        return new ServerNodePrecheckVO(ok, issues, host, port);
    }

    /** 按名查节点（排除自身），无则 null */
    private MsServerNode findByName(String name, Long excludeId) {
        LambdaQueryWrapper<MsServerNode> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MsServerNode::getName, name.trim());
        if (excludeId != null) {
            wrapper.ne(MsServerNode::getId, excludeId);
        }
        wrapper.last("LIMIT 1");
        return nodeMapper.selectOne(wrapper);
    }

    /**
     * 查监听冲突：同端口且地址重叠（通配 0.0.0.0/:: 与任意地址重叠；具体地址仅同地址算冲突）。
     *
     * @param host      请求监听地址（已归一化trim）
     * @param port      请求监听端口
     * @param excludeId 排除的节点 ID
     * @return 首个冲突节点，无则 null
     */
    private MsServerNode findListenConflict(String host, int port, Long excludeId) {
        LambdaQueryWrapper<MsServerNode> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MsServerNode::getPort, port);
        if (excludeId != null) {
            wrapper.ne(MsServerNode::getId, excludeId);
        }
        for (MsServerNode node : nodeMapper.selectList(wrapper)) {
            String other = node.getHost() == null || node.getHost().isBlank()
                    ? "0.0.0.0" : node.getHost().trim();
            if (ServerNodeRules.hostsOverlap(host, other)) {
                return node;
            }
        }
        return null;
    }

    /** 自身节点是否正以该地址运行（编辑自身不改监听时探活应跳过） */
    private boolean isSelfListening(Long excludeId, String host, int port) {
        RuntimeServer runtime = nodeRegistry.get(excludeId);
        if (runtime == null || !runtime.isRunning()) {
            return false;
        }
        MsServerNode self = nodeMapper.selectById(excludeId);
        if (self == null || self.getPort() == null || self.getPort() != port) {
            return false;
        }
        String selfHost = self.getHost() == null || self.getHost().isBlank()
                ? "0.0.0.0" : self.getHost().trim();
        return ServerNodeRules.hostsOverlap(host, selfHost);
    }

    @Override
    public ReturnResult<ServerNodeView> update(Long id, ServerNodeRequest request) {
        try {
            MsServerNode exists = nodeMapper.selectById(id);
            if (exists == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
            ServerNodeProtocol protocol = requireProtocol(request);
            /**
             * requireunique名称。
             * @param request.getName( 请求.获取名称(
             */
            requireUniqueName(request.getName(), id);
            // 先停运行实例
            nodeRegistry.stop(id);
            MsServerNode node = new MsServerNode();
            node.setId(id);
            /**
             * apply请求。
             * @param node 节点
             * @param request 请求
             * @param protocol 协议
             */
            applyRequest(node, request, protocol, exists);
            node.setCreateName(exists.getCreateName());
            node.setCreateBy(exists.getCreateBy());
            node.setCreateTime(exists.getCreateTime());
            nodeMapper.updateById(node);
            return startIfEnabled(node);
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Void> delete(Long id) {
        try {
            MsServerNode node = nodeMapper.selectById(id);
            if (node == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
            // 先登记快照再删行：@SysLog 事件在方法返回后才发出，那时主表已查不到这个节点，
            // 没有快照的话 DELETE 那条日志的 nodeName / target 只能留空
            ServerOperLogNodeSnapshot.capture(node);
            nodeRegistry.remove(id);
            nodeMapper.deleteById(id);
            serverOperLogService.purge(id);
            log.info("[ServerManage] 节点已删除: {} [{}]", node.getName(), node.getProtocol());
            return ReturnResult.success();
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodeView> start(Long id) {
        try {
            MsServerNode node = nodeMapper.selectById(id);
            if (node == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
 // 幂等: 已在运行则直接返回当前视图, 避免重复 bind 导致 bind异常
            RuntimeServer existing = nodeRegistry.get(id);
            if (existing != null && existing.isRunning()) {
                log.info("[ServerManage] 节点已在运行, 幂等跳过: id={} name={}", id, node.getName());
                return ReturnResult.ok(toView(node));
            }
            nodeRegistry.start(node);
            return ReturnResult.ok(toView(node));
        } catch (Exception e) {
            log.error("[ServerManage] 节点启动失败: id={} - {}", id, e.getMessage(), e);
            return ReturnResult.error("节点启动失败: " + e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodeView> stop(Long id) {
        try {
            MsServerNode node = nodeMapper.selectById(id);
            if (node == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
            nodeRegistry.stop(id);
            return ReturnResult.ok(toView(node));
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodeBatchResultVO> batchStart(List<Long> ids) {
        return doBatch(ids, "start");
    }

    @Override
    public ReturnResult<ServerNodeBatchResultVO> batchStop(List<Long> ids) {
        return doBatch(ids, "stop");
    }

    @Override
    public ReturnResult<ServerNodeBatchResultVO> batchDelete(List<Long> ids) {
        return doBatch(ids, "delete");
    }

    /**
     * 批量启停/删除：去重后逐条复用单条语义，单条失败不中断其余并逐条回传原因。
     * 不做原子事务：已成功的条目不回滚，与单条接口「逐个点」的真实结果一致。
     *
     * @param ids  节点 ID 列表
     * @param action start/stop/delete
     * @return 汇总结果
     */
    private ReturnResult<ServerNodeBatchResultVO> doBatch(List<Long> ids, String action) {
        try {
            List<Long> unique = ServerNodeRules.dedupeIds(ids);
            List<ServerNodeBatchResultVO.Item> items = new ArrayList<>();
            int succeeded = 0;
            for (Long id : unique) {
                MsServerNode node = id == null ? null : nodeMapper.selectById(id);
                String name = node == null ? "" : (node.getName() == null ? "" : node.getName());
                if (node == null) {
                    items.add(new ServerNodeBatchResultVO.Item(id, name, false, "节点不存在: " + id));
                    continue;
                }
                try {
                    if ("start".equals(action)) {
                        RuntimeServer existing = nodeRegistry.get(id);
                        if (existing != null && existing.isRunning()) {
                            items.add(new ServerNodeBatchResultVO.Item(id, name, true, "已在运行，跳过启动"));
                            succeeded++;
                            continue;
                        }
                        nodeRegistry.start(node);
                        items.add(new ServerNodeBatchResultVO.Item(id, name, true, "已启动"));
                    } else if ("stop".equals(action)) {
                        nodeRegistry.stop(id);
                        items.add(new ServerNodeBatchResultVO.Item(id, name, true, "已停止"));
                    } else if ("delete".equals(action)) {
                        // 与单条 delete 同口径：先登记快照（操作日志在方法返回后才发出），再停、删、清日志
                        ServerOperLogNodeSnapshot.capture(node);
                        nodeRegistry.remove(id);
                        nodeMapper.deleteById(id);
                        serverOperLogService.purge(id);
                        items.add(new ServerNodeBatchResultVO.Item(id, name, true, "已删除"));
                    } else {
                        items.add(new ServerNodeBatchResultVO.Item(id, name, false, "未知批量动作: " + action));
                        continue;
                    }
                    succeeded++;
                } catch (Exception e) {
                    log.warn("[ServerManage] 批量{}失败: id={} name={} - {}", action, id, name, e.getMessage());
                    items.add(new ServerNodeBatchResultVO.Item(id, name, false,
                            ("start".equals(action) ? "节点启动失败: " : "") + e.getMessage()));
                }
            }
            int failed = items.size() - succeeded;
            ServerNodeBatchResultVO result = new ServerNodeBatchResultVO(unique.size(), succeeded, failed, items);
            if (failed > 0) {
                return ReturnResult.error(partialFailureCode(),
                        "批量" + actionLabel(action) + "完成：成功 " + succeeded + " / 失败 " + failed, result);
            }
            return ReturnResult.ok(result);
        } catch (Exception e) {
            log.error("[ServerManage] 批量{}失败 - {}", action, e.getMessage(), e);
            return ReturnResult.error(e.getMessage());
        }
    }

    private static String actionLabel(String action) {
        return switch (action) {
            case "start" -> "启动";
            case "stop" -> "停止";
            case "delete" -> "删除";
            default -> action;
        };
    }

    @Override
    public ReturnResult<List<ServerNodeTemplateVO.Template>> templates() {
        try {
            return ReturnResult.ok(ServerNodeRules.templateList());
        } catch (Exception e) {
            log.error("[ServerManage] 模板查询失败 - {}", e.getMessage(), e);
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodeTemplateVO.ExportBundle> exportNodes(List<Long> ids) {
        try {
            List<Long> unique = ServerNodeRules.dedupeIds(ids);
            List<ServerNodeRequest> nodes = new ArrayList<>();
            for (Long id : unique) {
                MsServerNode node = nodeMapper.selectById(id);
                if (node == null) {
                    continue;
                }
                ServerNodeView view = toView(node);
                ServerNodeRequest req = new ServerNodeRequest();
                req.setName(view.name());
                req.setProtocol(view.protocol());
                req.setEngine(view.engine());
                req.setHost(view.host());
                req.setPort(view.port());
                req.setEnabled(view.enabled());
                req.setRemark(view.remark());
                req.setConfig(view.config() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(view.config()));
                req.setFilters(view.filters() == null ? new ArrayList<>() : new ArrayList<>(view.filters()));
                nodes.add(ServerNodeTemplateVO.maskedCopy(req));
            }
            ServerNodeTemplateVO.ExportBundle bundle = new ServerNodeTemplateVO.ExportBundle();
            bundle.setVersion(1);
            bundle.setExportedAt(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            bundle.setNodes(nodes);
            return ReturnResult.ok(bundle);
        } catch (Exception e) {
            log.error("[ServerManage] 节点导出失败 - {}", e.getMessage(), e);
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<ServerNodeTemplateVO.ImportResult> importNodes(ServerNodeTemplateVO.ImportRequest request) {
        try {
            if (request == null || request.getNodes() == null || request.getNodes().isEmpty()) {
                ServerNodeTemplateVO.ImportResult empty = new ServerNodeTemplateVO.ImportResult(
                        0, 0, 0, 0, List.of(), List.of());
                return ReturnResult.ok(empty);
            }
            String onConflict = request.getOnConflict() == null ? "skip" : request.getOnConflict().trim().toLowerCase();
            if (!"skip".equals(onConflict) && !"rename".equals(onConflict)) {
                return ReturnResult.error("同名策略只支持 skip/rename");
            }
            List<ServerNodeTemplateVO.ImportResult.ImportItem> items = new ArrayList<>();
            List<ServerNodeView> created = new ArrayList<>();
            int createdCount = 0;
            int skipped = 0;
            int failed = 0;
            // 本批已建名称集合：批内同名也要判冲突，避免逐条查库漏判批内重名
            Set<String> batchNames = new HashSet<>();
            for (ServerNodeRequest src : request.getNodes()) {
                String rawName = src == null || src.getName() == null ? "" : src.getName().trim();
                if (src == null || rawName.isBlank()) {
                    failed++;
                    items.add(new ServerNodeTemplateVO.ImportResult.ImportItem(rawName, "", "failed", "节点名称不能为空"));
                    continue;
                }
                // 导入恒停止态：强制 enabled=0 并清运行态字段，不自动启服
                ServerNodeRequest req = copyRequest(src);
                req.setEnabled(0);
                boolean nameTaken = batchNames.contains(rawName) || findByName(rawName, null) != null;
                if (nameTaken) {
                    if ("rename".equals(onConflict)) {
                        String renamed = uniqueImportName(rawName, batchNames);
                        if (renamed == null) {
                            failed++;
                            items.add(new ServerNodeTemplateVO.ImportResult.ImportItem(rawName, "", "failed", "同名节点过多，无法自动改名"));
                            continue;
                        }
                        req.setName(renamed);
                    } else {
                        skipped++;
                        items.add(new ServerNodeTemplateVO.ImportResult.ImportItem(rawName, "", "skipped", "节点名称已存在，跳过导入"));
                        continue;
                    }
                }
                // 预检拦截：名称/协议/端口/后端不合法的条目整条失败，不部分落库
                ServerNodePrecheckVO check = doPrecheck(null, req);
                if (!check.ok()) {
                    String msg = check.issues().stream()
                            .filter(i -> "ERROR".equals(i.level()))
                            .map(ServerNodePrecheckVO.Issue::message)
                            .reduce((a, b) -> a + "；" + b)
                            .orElse("预检未通过");
                    failed++;
                    items.add(new ServerNodeTemplateVO.ImportResult.ImportItem(rawName, "", "failed", msg));
                    continue;
                }
                try {
                    ServerNodeProtocol protocol = requireProtocol(req);
                    requireUniqueName(req.getName(), null);
                    MsServerNode node = new MsServerNode();
                    applyRequest(node, req, protocol, null);
                    // 导入恒停止态：applyRequest 已按 enabled=0 落库，此处再钉一次防 req 被改
                    node.setEnabled(0);
                    nodeMapper.insert(node);
                    batchNames.add(req.getName());
                    createdCount++;
                    created.add(toView(node));
                    items.add(new ServerNodeTemplateVO.ImportResult.ImportItem(rawName, req.getName(), "created", "已导入（停止态）"));
                } catch (Exception e) {
                    failed++;
                    items.add(new ServerNodeTemplateVO.ImportResult.ImportItem(rawName, "", "failed", e.getMessage()));
                }
            }
            int requested = request.getNodes().size();
            ServerNodeTemplateVO.ImportResult result = new ServerNodeTemplateVO.ImportResult(
                    requested, createdCount, skipped, failed, items, created);
            if (failed > 0) {
                return ReturnResult.error(partialFailureCode(),
                        "导入完成：建成 " + createdCount + " / 跳过 " + skipped + " / 失败 " + failed, result);
            }
            return ReturnResult.ok(result);
        } catch (Exception e) {
            log.error("[ServerManage] 节点导入失败 - {}", e.getMessage(), e);
            return ReturnResult.error(e.getMessage());
        }
    }

    /** 导入改名：name-import、name-import-2… 找第一个未占用名，找不到返回 null */
    private String uniqueImportName(String base, Set<String> batchNames) {
        for (int i = 1; i <= 99; i++) {
            String candidate = i == 1 ? base + "-import" : base + "-import-" + i;
            if (!batchNames.contains(candidate) && findByName(candidate, null) == null) {
                return candidate;
            }
        }
        return null;
    }

    /** 深拷贝请求体（导入时改名/改启用态不污染入参对象） */
    private static ServerNodeRequest copyRequest(ServerNodeRequest src) {
        ServerNodeRequest copy = new ServerNodeRequest();
        copy.setName(src.getName());
        copy.setProtocol(src.getProtocol());
        copy.setEngine(src.getEngine());
        copy.setHost(src.getHost());
        copy.setPort(src.getPort());
        copy.setEnabled(src.getEnabled());
        copy.setRemark(src.getRemark());
        copy.setConfig(src.getConfig() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(src.getConfig()));
        copy.setFilters(src.getFilters() == null ? new ArrayList<>() : new ArrayList<>(src.getFilters()));
        return copy;
    }

    @Override
    public ReturnResult<ServerHotUpdateResult> hotUpdate(Long id, ServerNodeRequest request) {
        try {
            MsServerNode exists = nodeMapper.selectById(id);
            if (exists == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
            ServerNodeProtocol protocol = requireProtocol(request);
            requireUniqueName(request.getName(), id);

            boolean listeningChanged = listeningChanged(exists, request, protocol);
            RuntimeServer current = nodeRegistry.get(id);
            boolean wasRunning = current != null && current.isRunning();

            MsServerNode node = new MsServerNode();
            node.setId(id);
            applyRequest(node, request, protocol, exists);
            node.setCreateName(exists.getCreateName());
            node.setCreateBy(exists.getCreateBy());
            node.setCreateTime(exists.getCreateTime());

            ServerHotUpdateResult result = new ServerHotUpdateResult();
            if (!wasRunning) {
                // 未运行：先把定义落库
                nodeMapper.updateById(node);
                // 修复：此前未运行的节点一律「只保存、不启动」，于是对报错(ERROR)节点
                // 点「保存并热更新」等于什么都没做 —— 用户把端口从被占改成空闲后节点依旧
                // ERROR，必须再点一次「启动」，而验收（service-lifecycle-ui.spec E1）明确
                // 要求改端口后自愈为 RUNNING。这里与 create/update 的 startIfEnabled 对齐：
                // 节点处于启用态且（监听参数变更 或 上次启动失败）时按新配置拉起；
                // 纯备注/过滤器改动且节点本就未运行时仍只保存，避免把用户主动停止的节点
                // （enabled 未变、仍为 1）意外唤醒。
                boolean errored = current != null && current.getError() != null;
                if (isEnabledNode(node) && (listeningChanged || errored)) {
                    return bringUpAfterHotUpdate(id, node, result, listeningChanged);
                }
                result.setHotApplied(false);
                result.setRestarted(false);
                result.addAppliedItem("定义已保存(节点未运行, 下次启动生效)");
                result.setMessage("节点未运行, 配置已保存, 启动后生效");
                result.setNode(toView(node));
                return ReturnResult.ok(result);
            }

            // 运行中：先落到运行态、成功后再落库。运行态构造/装配失败（如过滤器参数非法）
            // 时抛错，此时尚未持久化，不会留下「库里存着非法值、运行态却是旧值」的分叉；
            // 那种分叉要等下次启动才暴露，而启动路径同样会因非法值报错、把节点直接打成 ERROR。
            // start/hotUpdateFilters 均使用内存中的 node，不回读数据库，故后移落库是安全的。
            if (listeningChanged) {
                // 监听参数变更：先停后起
                nodeRegistry.stop(id);
                nodeRegistry.start(node);
                nodeMapper.updateById(node);
                result.setHotApplied(false);
                result.setRestarted(true);
                result.addAppliedItem("监听参数变更, 服务器已重启");
                result.addAppliedItem("过滤器链已按新配置重建");
                result.setMessage("监听地址/端口/引擎已变更, 服务器已按新配置重启");
                result.setNode(toView(node));
                return ReturnResult.ok(result);
            }

            // 监听参数未变：仅热更新过滤器链
            nodeRegistry.hotUpdateFilters(node);
            nodeMapper.updateById(node);
            result.setHotApplied(true);
            result.setRestarted(false);
            result.addAppliedItem("过滤器链已热更新");
            result.setMessage("监听参数未变, 仅热更新过滤器链");
            result.setNode(toView(node));
            return ReturnResult.ok(result);
        } catch (Exception e) {
            log.error("[ServerManage] 热更新失败: id={} - {}", id, e.getMessage(), e);
            // 同类问题：过滤器参数此时已 updateById 落库，热应用失败只影响运行态。
            // 回传节点视图（含 id），调用方才能自行决定重试热更新还是回滚配置。
            // hotUpdate 的载荷是 ServerHotUpdateResult（不是 ServerNodeView），要单独包一层，
            // 并如实标记 hotApplied=false：调用方不能从「有载荷」推断成「已热生效」
            return hotUpdateFailure(id, e.getMessage(), view -> {
                ServerHotUpdateResult payload = new ServerHotUpdateResult();
                payload.setHotApplied(false);
                payload.setRestarted(false);
                payload.setMessage("配置已保存但热更新未生效");
                payload.setNode(view);
                return payload;
            });
        }
    }

    @Override
    public ReturnResult<ServerNodeView> hotToggleFilter(Long id, Integer index, Boolean enabled) {
        try {
            MsServerNode node = nodeMapper.selectById(id);
            if (node == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
            if (index == null || index < 0) {
                return ReturnResult.error("过滤器下标非法: " + index);
            }
            List<ServerFilterDescriptor> descriptors = nodeRegistry.parseFilters(node);
            if (index >= descriptors.size()) {
                return ReturnResult.error("过滤器下标越界: " + index);
            }
            boolean target = enabled == null || enabled;
            ServerFilterDescriptor old = descriptors.get(index);
            descriptors.set(index, new ServerFilterDescriptor(
                    old.name(), old.type(), old.order(), target, old.params()));
            node.setFilters(objectMapper.writeValueAsString(descriptors));
            nodeMapper.updateById(node);
            RuntimeServer runtime = nodeRegistry.get(id);
            if (runtime != null && runtime.isRunning()) {
                nodeRegistry.hotToggleFilter(node, index, target);
            }
            return ReturnResult.ok(toView(node));
        } catch (Exception e) {
            log.error("[ServerManage] 过滤器热启停失败: id={} index={} - {}", id, index, e.getMessage(), e);
            // 同上：enabled 已落库，热启停失败只影响运行态，回传节点视图供调用方处置
            return hotUpdateFailure(id, "过滤器热启停失败: " + e.getMessage(), java.util.function.Function.identity());
        }
    }

    @Override
    public ReturnResult<ServerNodeView> hotUpdateFilterParams(Long id, Integer index, Map<String, Object> params) {
        try {
            MsServerNode node = nodeMapper.selectById(id);
            if (node == null) {
                return ReturnResult.error("节点不存在: " + id);
            }
            if (index == null || index < 0) {
                return ReturnResult.error("过滤器下标非法: " + index);
            }
            List<ServerFilterDescriptor> descriptors = nodeRegistry.parseFilters(node);
            if (index >= descriptors.size()) {
                return ReturnResult.error("过滤器下标越界: " + index);
            }
            ServerFilterDescriptor descriptor = descriptors.get(index);
            Map<String, String> merged = new LinkedHashMap<>();
            if (descriptor.params() != null) {
                merged.putAll(descriptor.params());
            }
            if (params != null) {
                params.forEach((k, v) -> merged.put(k, v == null ? null : String.valueOf(v)));
            }
            descriptors.set(index, new ServerFilterDescriptor(
                    descriptor.name(), descriptor.type(), descriptor.order(), descriptor.enabled(), merged));
            node.setFilters(objectMapper.writeValueAsString(descriptors));
            nodeMapper.updateById(node);
            RuntimeServer runtime = nodeRegistry.get(id);
            if (runtime != null && runtime.isRunning()) {
                nodeRegistry.hotUpdateFilterParams(node, index, new LinkedHashMap<>(params == null ? Map.of() : params));
            }
            return ReturnResult.ok(toView(node));
        } catch (Exception e) {
            log.error("[ServerManage] 过滤器参数热更新失败: id={} index={} - {}", id, index, e.getMessage(), e);
            return ReturnResult.error("过滤器参数热更新失败: " + e.getMessage());
        }
    }

    /**
     * 判断本次更新是否触发了监听参数变更（需要重启服务器）。
     *
     * @param exists   原实体
     * @param request  新请求
     * @param protocol 协议枚举
     * @return 变更返回 真
     */
    private boolean listeningChanged(MsServerNode exists, ServerNodeRequest request, ServerNodeProtocol protocol) {
        if (!equalsText(exists.getProtocol(), request.getProtocol())) {
            return true;
        }
        String newEngine = request.getEngine() == null || request.getEngine().isBlank()
                ? (protocol == null ? request.getProtocol().trim().toLowerCase() : protocol.getDefaultEngine())
                : request.getEngine().trim().toLowerCase();
        if (!equalsText(exists.getEngine(), newEngine)) {
            return true;
        }
        String newHost = request.getHost() == null || request.getHost().isBlank()
                ? "0.0.0.0" : request.getHost().trim();
        if (!equalsText(exists.getHost(), newHost)) {
            return true;
        }
        Integer newPort = request.getPort() != null ? request.getPort()
                : (protocol == null ? null : protocol.getDefaultPort());
        return exists.getPort() == null ? newPort != null : !exists.getPort().equals(newPort);
    }

    /**
     * 忽略大小写的文本比较（双方均视为小写比较，避免仅大小写差异触发重启）。
     *
     * @param left  左值
     * @param right 右值
     * @return 相等返回 真
     */
    private boolean equalsText(String left, String right) {
        String l = left == null ? null : left.trim().toLowerCase();
        String r = right == null ? null : right.trim().toLowerCase();
        return l == null ? r == null : l.equals(r);
    }

    @Override
    public ReturnResult<List<ServerProtocolMetaVO>> protocols() {
        return ReturnResult.ok(ServerNodeRules.protocolCatalog());
    }

    /**
     * 过滤器类型 → 深度查看页路由（前端校验路由存在后才跳转）。
     *
     * <p>仅适用于「深度页面由当前宿主应用托管」的插件。file-storage 不在此列：
     * 其 SYSTEM 布局由 FileStorageServerFilter 自身在 {@code /{bucket}} 上直接托管 Vue 独立构建，
     * 与宿主应用无关，因此改走 {@link #FILTER_NODE_DETAIL_TYPES} 的节点地址直开。</p>
     */
    private static final Map<String, String> FILTER_DETAIL_PAGES = Map.of(
            "service-discovery", "/discovery");
    /**
     * 过滤器类型 → 深度查看目标为「节点自身访问地址」。
     *
     * <p>这些插件的深度页面由插件自己的 HTTP 服务提供（FileStorageServerFilter 的 SYSTEM 布局
     * 在 {@code {serverUrl}{bucket}} 上返回 classpath {@code static/index.html}），
     * 因此前端应新窗口直开节点地址，而不是跳宿主路由——宿主未挂载该页时同样可用，不会死链。</p>
     */
    private static final Set<String> FILTER_NODE_DETAIL_TYPES = Set.of("file-storage");
    /**
     * 过滤器类型 → 深度查看入口文案
    */
    private static final Map<String, String> FILTER_DETAIL_LABELS = Map.of(
            "file-storage", "打开文件管理器",
            "service-discovery", "查看服务实例");
    /**
     * 过滤器类型 → 前端分组（左栏归类）
    */
    private static final Map<String, String> FILTER_GROUPS = Map.of(
            "file-storage", "storage",
            "service-discovery", "discovery",
            "url-mapping", "routing",
            "shell-url-mapping", "routing");

    @Override
    public ReturnResult<List<ServerFilterTypeMetaVO>> filterTypes() {
        List<ServerFilterTypeMetaVO> result = new ArrayList<>();
        // 1. 内置预设: 文件服务器(FileStorageServerFilter)
        result.add(new ServerFilterTypeMetaVO("file-storage",
                "文件服务器插件(FileStorageServerFilter), 将 HTTP 服务器变为文件服务器",
                fileStorageParams(),
                "classpath 需包含 spring-support-filesystem-starter; 存储桶自动取容器中的 FileStorage Bean",
                groupOf(null, "file-storage"), detailPageOf("file-storage"), detailKindOf("file-storage"),
                detailLabelOf("file-storage"), false));
        // 2. 内置预设: 服务发现(ServiceDiscoveryServerFilter, 未注册为 ServerFilter SPI, 按别名装配)
        result.add(new ServerFilterTypeMetaVO("service-discovery",
                "服务发现插件(ServiceDiscoveryServerFilter), 按服务名把请求路由到已注册实例",
                serviceDiscoveryParams(),
                "classpath 需含 ServiceDiscovery SPI(内置 peerMesh); discoveryName 留空取 peerMesh",
                groupOf(null, "service-discovery"), detailPageOf("service-discovery"),
                detailKindOf("service-discovery"), detailLabelOf("service-discovery"), false));
        // 2.5 安全类：IP 黑白名单 / 防火墙（IP + 限流）。
        // 这两类在运行时能按别名实例化，但 SPI 定义枚举不到（下拉里看不到），所以与
        // file-storage / service-discovery 一样按预设显式登记，保证 UI 可选。
        result.add(new ServerFilterTypeMetaVO("ip",
                "IP 黑白名单过滤器(IpServerFilter)：白名单只放行列表内 IP，黑名单拒绝列表内 IP",
                List.of(new ServerPluginParamVO("mode", "blacklist", "blacklist=拒绝列表内 IP；whitelist=只允许列表内 IP", "string", null),
                        new ServerPluginParamVO("ips", "", "逗号或空格分隔的 IP 列表，如 10.0.0.1,10.0.0.2", "string", null)),
                null, "security", null, null, null, true));
        result.add(new ServerFilterTypeMetaVO("firewall",
                "防火墙(FirewallServerFilter)：IP 黑白名单 + 每 IP 限流，http 返回 403/429，tcp 与 proxy 直接断开",
                List.of(new ServerPluginParamVO("mode", "blacklist", "blacklist=拒绝列表内 IP；whitelist=只允许列表内 IP", "string", null),
                        new ServerPluginParamVO("ips", "", "逗号或空格分隔的 IP 列表", "string", null),
                        new ServerPluginParamVO("qps", "0", "每 IP 每秒允许请求数，0 表示不限流", "number", null),
                        new ServerPluginParamVO("burst", "0", "突发容量，0 表示与 qps 相同", "number", null)),
                null, "security", null, null, null, true));
        // 3. SPI 动态发现的 ServerFilter(仅暴露带 @SpiDescribe 元数据的对外过滤器)
        ServiceProvider.of(ServerFilter.class).forDefinitionEach(definition -> {
            String describe = definition.getDescribe();
            if (describe == null || describe.isBlank()) {
                // 无元数据的同包内部过滤器(如 Ip/Cors/Gzip)不暴露
                return;
            }
            String name = definition.getName();
            if (name == null || name.isBlank()) {
                return;
            }
            if (!instantiableByName(definition)) {
                // 有参构造的过滤器（如 ShellUrlServerFilter(ObjectContext)）按名取不到实例，
                // 列进「可添加插件」只会在保存时报「类型不可用」，故不暴露（2026-12-17 实测）。
                return;
            }
            result.add(new ServerFilterTypeMetaVO(name, describe, ServerNodeRules.paramsOf(definition), null,
                    groupOf(definition, name), detailPageOf(name), detailKindOf(name), detailLabelOf(name), true));
        });
        // 4. 通用插件: ServerFilter 全限定类名
        result.add(new ServerFilterTypeMetaVO("ServerFilter 全限定类名",
                "任意 ServerFilter 实现(优先无参构造, 其次 (ServerSetting) 构造); params 经 init(ServerFilterConfig) 注入",
                List.of(), null, "custom", null, null, null, false));
        return ReturnResult.ok(result);
    }

    /**
     * 该 SPI 定义能否按名称实例化。
     *
     * <p>{@code ServiceProvider#getExtension(name)} 只认无参构造；需要构造参数的过滤器
     * （如 {@code ShellUrlServerFilter(ObjectContext)}）按名取不到实例，列进「可添加插件」
     * 后保存时必然报「类型不可用」（2026-12-17 实测：目录里有、保存 200 但 hotApplied=false）。
     * 目录只暴露真正能按名创建的实现。</p>
     *
     * @param definition SPI 定义
     * @return true 表示实现类有无参构造（实现类未知时按旧行为放行）
     */
    static boolean instantiableByName(ServiceDefinition definition) {
        Class<?> impl = definition.getImplClass();
        if (impl == null) {
            return true;
        }
        try {
            impl.getDeclaredConstructor();
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    /**
     * 文件服务器预设参数（含枚举选项，前端可直接渲染下拉）。
     *
     * <p>与 {@code ServerFilterFactory} 的 {@code SETTING_BOOLEAN_KEYS} /
     * {@code SETTING_STRING_KEYS} 白名单严格一致：该白名单之外的键只会被
     * {@code applySettingParams} 记一条 WARN 后丢弃，即「声明了但不生效」。
     * 反之像 {@code layout} 这类必填开关若漏声明，前端 schema 驱动表单就渲染不出它，
     * 只能改数据库，用户无从开启（目录列表页曾因此恒为 404）。</p>
     *
     * <p>包级可见以便 {@code FileStorageParamSchemaTest} 直接断言这份清单，
     * 无需构造本服务（依赖 mapper/registry）。</p>
     *
     * @return 参数列表
     */
    static List<ServerPluginParamVO> fileStorageParams() {
        List<ServerPluginParamVO> params = new ArrayList<>();
        params.add(param("openPreview", "true", "是否允许内联预览", "boolean"));
        params.add(param("openDownload", "true", "是否允许附件下载", "boolean"));
        params.add(param("openRange", "true", "是否支持 Range 分段", "boolean"));
        params.add(param("openWatermark", "false", "是否启用水印", "boolean"));
        params.add(param("openRemoteFile", "false", "是否允许远程文件透传", "boolean"));
        params.add(paramEnum("thirdUrlPreview", "NONE", "三方 URL 预览能力（选择后台后 ?url= 才生效）", "enum",
                Arrays.asList("NONE", "SERVER")));
        params.add(param("openWebjars", "true", "是否开放 webjars", "boolean"));
        params.add(param("watermark", "", "水印文本", "string"));
        params.add(param("layout", "false", "是否开启目录列表页（关闭时访问目录返回 404）", "boolean"));
        params.add(param("showFormat", "true", "目录列表显示文件格式", "boolean"));
        params.add(param("showSize", "true", "目录列表显示文件大小", "boolean"));
        params.add(param("showTime", "true", "目录列表显示修改时间", "boolean"));
        params.add(paramEnum("layoutType", "SIMPLE", "目录列表布局", "enum",
                Arrays.asList("SIMPLE", "SYSTEM")));
        params.add(paramEnum("imageFilter", "NONE", "图片处理滤镜", "enum",
                Arrays.asList("NONE", "BLUR", "GRAYSCALE", "INVERT", "SATURATE", "SEPIA")));
        params.add(param("fileSettingKey", "jdk", "URL 参数能力（FileStorageFileSetting SPI 实现名）", "string"));
        return params;
    }

    /**
     * 服务发现预设参数（与 {@code ServerFilterFactory} 实际落位的 setter 一致）。
     *
     * @return 参数列表
     */
    private static List<ServerPluginParamVO> serviceDiscoveryParams() {
        List<ServerPluginParamVO> params = new ArrayList<>();
        params.add(param("discoveryName", "peerMesh", "ServiceDiscovery SPI 名", "string"));
        params.add(param("protocol", "", "限定发现协议(留空不限)", "string"));
        params.add(param("balance", "weight", "负载均衡策略", "string"));
        params.add(param("scatterId", "", "分组/散列标识", "string"));
        params.add(param("excludeServerId", "", "排除的服务标识", "string"));
        params.add(param("routes", "", "路由映射, 形如 /api/order=ORDER-SVC,/api/user=USER-SVC", "string"));
        return params;
    }

    /**
     * 构造一个普通参数描述。
     *
     * @param name         参数名
     * @param defaultValue 默认值
     * @param desc         说明
     * @param type         类型(boolean/string/number/enum)
     * @return 参数描述
     */
    private static ServerPluginParamVO param(String name, String defaultValue, String desc, String type) {
        return new ServerPluginParamVO(name, defaultValue, desc, type, null);
    }

    /**
     * 构造一个枚举参数描述（携带 options）。
     *
     * @param name         参数名
     * @param defaultValue 默认值
     * @param desc         说明
     * @param type         类型
     * @param options      可选项
     * @return 参数描述
     */
    private static ServerPluginParamVO paramEnum(String name, String defaultValue, String desc, String type,
                                          List<String> options) {
        return new ServerPluginParamVO(name, defaultValue, desc, type, options);
    }

    /**
     * 过滤器类型 → 深度查看页路由。
     *
     * @param type 过滤器类型
     * @return 路由，无则 空
     */
    private String detailPageOf(String type) {
        return type == null ? null : FILTER_DETAIL_PAGES.get(normalizeType(type));
    }

    /**
     * 过滤器类型 → 深度查看目标类型。
     *
     * <p>{@code node} 表示深度页面由插件自身 HTTP 服务提供，前端应新窗口直开节点访问地址；
     * {@code route} 表示深度页面由宿主应用托管，前端应校验路由存在后跳转；
     * 空 表示该插件没有深度查看入口。</p>
     *
     * @param type 过滤器类型
     * @return node / route / 空
     */
    private String detailKindOf(String type) {
        if (type == null) {
            return null;
        }
        String key = normalizeType(type);
        if (FILTER_NODE_DETAIL_TYPES.contains(key)) {
            return "node";
        }
        return FILTER_DETAIL_PAGES.containsKey(key) ? "route" : null;
    }

    /**
     * 过滤器类型 → 深度查看入口文案。
     *
     * @param type 过滤器类型
     * @return 文案，无则 空
     */
    private String detailLabelOf(String type) {
        return type == null ? null : FILTER_DETAIL_LABELS.get(normalizeType(type));
    }

    /**
     * 过滤器类型 → 前端分组：优先内置映射，其次 @SpiDescribe.type，最后 other。
     *
     * @param definition SPI 定义（内置预设传 空）
     * @param type       过滤器类型
     * @return 分组标识
     */
    private String groupOf(ServiceDefinition definition, String type) {
        String group = type == null ? null : FILTER_GROUPS.get(normalizeType(type));
        if (group != null) {
            return group;
        }
        if (definition != null) {
            String describeType = definition.getDescribeType();
            if (describeType != null && !describeType.isBlank()) {
                return describeType;
            }
        }
        return "other";
    }

    /**
     * 归一化过滤器类型，用于映射查找。
     *
     * <p>SPI 框架会把 {@code @Spi} 别名统一转成大写
     * （{@code ServiceDefinitionUtils} 中 {@code setName(alias.toUpperCase())}），
     * 而内置预设别名是小写（如 {@code file-storage}），因此查找前统一转小写，
     * 否则 SPI 发现的插件（SERVICE-DISCOVERY / REVERSE-PROXY 等）会全部匹配不上，
     * 导致分组落到 other、深度查看入口直接消失。</p>
     *
     * @param type 过滤器类型
     * @return 归一化后的类型
     */
    private static String normalizeType(String type) {
        return type.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /**
 * 「已落库但运行态操作失败」的业务码
 *
 * <p>刻意走三参重载 {@code error(code, msg, data)} 而非两参形式：两参的
 * {@code error(String, String)} 与「携带载荷」的语义在签名上无法区分 ——
 * 载荷类型恰好是 {@code String} 时，编译器会选中前者，把错误信息当成业务码、
 * 同时静默丢掉载荷。这是实测踩到的，不是推演。</p>
     *
     * @return 业务码
     */
    private static String partialFailureCode() {
        return ReturnCode.SYSTEM_SERVER_BUSINESS_ERROR.getCode();
    }

    /**
     * 构造「已落库但运行态操作失败」的失败结果，并把节点视图一并回传。
     *
     * <p>抽成方法是因为热更新与热启停两条路径犯的是同一个错：都先把变更
     * {@code updateById} 写进库，再执行运行态操作；后者失败时若只返回文字，
     * 调用方拿不到 id，既无法回滚配置、也无法定位是哪条记录出了问题。
     * 两条路径各写一遍的话，下一次新增路径又会漏掉。</p>
     *
     * <p>做成泛型 + 载荷构造器，是因为两条路径的载荷类型本就不一样：
     * {@code hotUpdate} 返回 {@link ServerHotUpdateResult}，而
     * {@code hotToggleFilter} 返回 {@link ServerNodeView}。曾试过把泛型写死成其中
     * 一个，编译期立刻报了另一个方法无法转换 —— 这正是把类型差异显式化的好处：
     * 写错当场编译失败，而不是等到线上序列化时才暴露。</p>
     *
     * <p>刻意按 id 重新查库，而不是复用 catch 块附近的局部变量：那些 node 可能已不是
     * 最新一次落库后的状态，重新查更贴近调用方随后实际会读到的内容。</p>
     *
     * @param id      节点 id
     * @param reason  失败原因
     * @param payload 由节点视图构造载荷的函数
     * @param <T>     载荷类型
     * @return 带载荷的失败结果；节点已查不到时退回不带载荷的形式
     */
    private <T> ReturnResult<T> hotUpdateFailure(Long id, String reason, java.util.function.Function<ServerNodeView, T> payload) {
        MsServerNode node = nodeMapper.selectById(id);
        if (node == null) {
            // 查不到说明记录已被回滚，此时没有半成品需要交代，按普通失败返回
            return ReturnResult.error(reason);
        }
        return ReturnResult.error(partialFailureCode(), reason, payload.apply(toView(node)));
    }

    /**
     * 启用=1 时按定义拉起节点并返回视图。
     *
     * <p>启动失败时<b>仍把已落库的节点视图放进 data 返回</b>：定义已经写进库了，
     * 调用方必须拿得到 id 才能自行决定是回滚删除、还是保留下来改配置后重试。
     * 此前这里只返回一段文字，于是响应里 {@code data=null} —— 而此时库里明明多了一条
     * 记录，调用方按 id 清理时会直接漏掉它，留下的僵尸节点只能靠人按名字猜着删。
     * 这正是「失败但留下半成品」时最需要把处置权交出去的地方。</p>
     *
     * @param node 节点定义
     * @return 节点视图
     */
    private ReturnResult<ServerNodeView> startIfEnabled(MsServerNode node) {
        if (node.getEnabled() != null && node.getEnabled() == 1) {
            try {
                nodeRegistry.start(node);
            } catch (Exception e) {
                // 定义已落库（用户能在列表里看到并修正），但运行态没起来。
                // 此时必须让 success=false：原先只记一条 WARN 后一律返回 ok，于是出现
                // 「HTTP 200 + success=true」而载荷里 status=ERROR 的自相矛盾结果，
                // 只看 success 的调用方（含前端列表刷新逻辑）会把失败当成成功。
                log.warn("[ServerManage] 节点 [{}] 启动失败(定义已保存): {}", node.getName(), e.getMessage());
                // 必须把已落库的节点视图放进 data：定义已经写进库了，调用方拿不到 id
                // 就无法自行回滚。此前只返回文字，响应里 data=null，而库里明明多了一条，
                // 调用方按 id 清理会直接漏掉它，留下只能靠人按名字猜着删的僵尸节点。
                return ReturnResult.error(partialFailureCode(), "节点已保存但启动失败: " + e.getMessage(), toView(node));
            }
            // start 未抛异常不等于真的起来了：SPI 内部会把实例化异常吞成 null，
            // 或服务器在 doStart 阶段静默失败。这里再核一次运行态，避免漏判。
            RuntimeServer runtime = nodeRegistry.get(node.getId());
            if (runtime == null || !"RUNNING".equals(runtime.status())) {
                String reason = runtime != null && runtime.getError() != null
                        ? runtime.getError() : "运行态未进入 RUNNING 状态";
                log.warn("[ServerManage] 节点 [{}] 启动未成功(定义已保存): {}", node.getName(), reason);
                // 同上：运行态没起来时定义仍在库里，必须把 id 回给调用方
                return ReturnResult.error(partialFailureCode(), "节点已保存但启动失败: " + reason, toView(node));
            }
        }
        return ReturnResult.ok(toView(node));
    }

    /**
     * 节点是否为启用态（{@code enabled=1}）。
     *
     * @param node 节点定义
     * @return true 表示启用
     */
    private boolean isEnabledNode(MsServerNode node) {
        return node.getEnabled() != null && node.getEnabled() == 1;
    }

    /**
     * 热更新时把「已落库但未运行」的启用节点按新配置拉起。
     *
     * <p>与 {@link #startIfEnabled(MsServerNode)} 同口径：拉起成功返回 {@code ok}
     * 并把 {@code restarted=true}；失败时定义仍在库里，故用
     * {@link #hotUpdateFailure(Long, String, java.util.function.Function)} 把节点视图
     * 一并回传给调用方（否则响应 {@code data=null}，调用方按 id 回滚/重试会漏掉这条记录）。</p>
     *
     * @param id               节点 id
     * @param node             已应用新配置的节点定义
     * @param result           预置的结果对象（复用其文案字段）
     * @param listeningChanged 本次是否为监听参数变更
     * @return 热更新结果
     */
    private ReturnResult<ServerHotUpdateResult> bringUpAfterHotUpdate(Long id, MsServerNode node,
                                                                      ServerHotUpdateResult result,
                                                                      boolean listeningChanged) {
        try {
            nodeRegistry.start(node);
            // start 未抛异常不等于真的起来了：SPI 可能把实例化异常吞成 null，
            // 或服务器在 doStart 阶段静默失败，这里再核一次运行态。
            RuntimeServer started = nodeRegistry.get(id);
            if (started != null && "RUNNING".equals(started.status())) {
                result.setHotApplied(false);
                result.setRestarted(true);
                result.addAppliedItem(listeningChanged
                        ? "监听参数变更且节点未运行, 已按新配置启动"
                        : "节点处于错误态, 已按新配置重新启动");
                result.addAppliedItem("过滤器链已按新配置重建");
                result.setMessage("节点未运行, 已按新配置启动");
                result.setNode(toView(node));
                return ReturnResult.ok(result);
            }
            String reason = started != null && started.getError() != null
                    ? started.getError() : "运行态未进入 RUNNING 状态";
            log.warn("[ServerManage] 节点 [{}] 热更新自拉起未成功: {}", node.getName(), reason);
            return hotUpdateFailure(id, "节点已保存但启动失败: " + reason,
                    partialHotUpdatePayload("配置已保存但启动失败"));
        } catch (Exception e) {
            log.error("[ServerManage] 节点 [{}] 热更新自拉起失败: {}", node.getName(), e.getMessage(), e);
            return hotUpdateFailure(id, "节点已保存但启动失败: " + e.getMessage(),
                    partialHotUpdatePayload("配置已保存但启动失败"));
        }
    }

    /**
     * 构造「已保存但热生效失败」的热更新载荷。
     *
     * @param message 提示文案
     * @return 载荷构造器
     */
    private static java.util.function.Function<ServerNodeView, ServerHotUpdateResult> partialHotUpdatePayload(String message) {
        return view -> {
            ServerHotUpdateResult payload = new ServerHotUpdateResult();
            payload.setHotApplied(false);
            payload.setRestarted(false);
            payload.setMessage(message);
            payload.setNode(view);
            return payload;
        };
    }

    /**
     * 解析并校验协议类型。
     *
     * @param request 请求体
     * @return 协议枚举（SPI 动态协议返回 空）
     */
    private ServerNodeProtocol requireProtocol(ServerNodeRequest request) {
        return ServerNodeRules.resolveProtocol(request.getProtocol());
    }

    /**
     * 校验节点名称唯一。
     *
     * @param name      名称
     * @param excludeId 排除的节点 标识(更新场景)
     */
    private void requireUniqueName(String name, Long excludeId) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("节点名称不能为空");
        }
        LambdaQueryWrapper<MsServerNode> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MsServerNode::getName, name.trim());
        if (excludeId != null) {
            wrapper.ne(MsServerNode::getId, excludeId);
        }
        if (nodeMapper.selectCount(wrapper) > 0) {
            throw new IllegalArgumentException("节点名称已存在: " + name);
        }
    }

    /**
     * 请求体 → 实体(全量替换)。
     *
     * @param node     目标实体
     * @param request  请求体
     * @param protocol 协议枚举
     * @param exists   更新/热更时的库中旧实体，新建传 null
     */
    private void applyRequest(MsServerNode node, ServerNodeRequest request, ServerNodeProtocol protocol, MsServerNode exists) {
        node.setName(request.getName().trim());
        node.setProtocol(request.getProtocol().trim().toLowerCase());
        String engine = request.getEngine() == null || request.getEngine().isBlank()
                ? (protocol == null ? request.getProtocol().trim().toLowerCase() : protocol.getDefaultEngine())
                : request.getEngine().trim().toLowerCase();
        node.setEngine(engine);
        node.setHost(request.getHost() == null || request.getHost().isBlank() ? "0.0.0.0" : request.getHost().trim());
        node.setPort(request.getPort() != null ? request.getPort() : (protocol == null ? null : protocol.getDefaultPort()));
        node.setEnabled(request.getEnabled() != null ? request.getEnabled() : 1);
        node.setRemark(request.getRemark());
        try {
            Map<String, Object> config = request.getConfig() == null
                    ? new LinkedHashMap<>() : new LinkedHashMap<>(request.getConfig());
            if (protocol == ServerNodeProtocol.FRP || protocol == ServerNodeProtocol.COM_PROXY) {
                applyNodeToken(config, exists);
            }
            node.setConfig(objectMapper.writeValueAsString(config));
            node.setFilters(objectMapper.writeValueAsString(
                    request.getFilters() == null ? List.of() : request.getFilters()));
        } catch (Exception e) {
            throw new IllegalArgumentException("config/filters JSON 序列化失败: " + e.getMessage(), e);
        }
    }

    /**
     * 节点认证令牌策略（落库前确保 config.token 恒有值，FRP 与 COM_PROXY 共用）：
     * <ol>
     *   <li>请求显式携带非空 token → 尊重用户值；</li>
     *   <li>更新/热更未携带 → 保留库中旧 token，避免编辑节点即轮换令牌、
     *       断开已接入客户端；</li>
     *   <li>新建未携带 → 生成 32 位随机 hex 令牌，落库后随节点视图下发前端展示，
     *       客户端按该令牌接入，不再依赖框架默认令牌兜底。</li>
     * </ol>
     *
     * @param config 请求配置（原地补齐 token）
     * @param exists 库中旧实体，新建为 null
     */
    private void applyNodeToken(Map<String, Object> config, MsServerNode exists) {
        Object token = config.get("token");
        if (token != null && !String.valueOf(token).isBlank()) {
            config.put("token", String.valueOf(token).trim());
            return;
        }
        String old = readConfigToken(exists);
        if (old != null && !old.isBlank()) {
            config.put("token", old);
            return;
        }
        config.put("token", randomToken());
    }

    /**
     * 读取库中节点已保存的 FRP 令牌。
     *
     * @param node 节点实体（可为 null）
     * @return token；无实体/无 config/解析失败返回 null
     */
    private String readConfigToken(MsServerNode node) {
        if (node == null || node.getConfig() == null || node.getConfig().isBlank()) {
            return null;
        }
        try {
            Map<?, ?> raw = objectMapper.readValue(node.getConfig(), Map.class);
            Object token = raw.get("token");
            return token == null ? null : String.valueOf(token);
        } catch (Exception e) {
            log.warn("[ServerManage] 节点 [{}] 旧 config 解析失败, 按无 token 处理: {}", node.getName(), e.getMessage());
            return null;
        }
    }

    /**
     * 生成 32 位随机 hex 令牌（16 字节，SecureRandom）。
     *
     * @return 随机令牌
     */
    private String randomToken() {
        byte[] buf = new byte[16];
        TOKEN_RANDOM.nextBytes(buf);
        StringBuilder sb = new StringBuilder(32);
        for (byte b : buf) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    /**
     * 实体 + 运行时 → 视图。
     *
     * @param node 节点定义
     * @return 视图
     */
    private ServerNodeView toView(MsServerNode node) {
        String protocolDesc;
        ServerNodeProtocol protocol = ServerNodeProtocol.of(node.getProtocol());
        if (protocol != null) {
            protocolDesc = protocol.getDesc();
        } else {
            // SPI 动态协议：取 @SpiDescribe 或类简单名
            ServiceDefinition def = ServiceProvider.of(Server.class).getDefinition(node.getProtocol());
            protocolDesc = def != null && def.getDescribe() != null
                    ? def.getDescribe() : node.getProtocol();
        }
        RuntimeServer runtime = nodeRegistry.get(node.getId());
        Map<String, Object> config;
        List<ServerFilterDescriptor> filters;
        try {
            config = nodeRegistry.parseConfig(node);
            filters = nodeRegistry.parseFilters(node);
        } catch (Exception e) {
            log.warn("[ServerManage] 节点 [{}] 配置解析失败: {}", node.getName(), e.getMessage());
            config = Map.of();
            filters = List.of();
        }
        return new ServerNodeView(
                node.getId(),
                node.getName(),
                node.getProtocol(),
                protocolDesc,
                node.getEngine(),
                node.getHost(),
                node.getPort(),
                node.getEnabled(),
                node.getRemark(),
                config,
                filters,
                runtime == null ? "STOPPED" : runtime.status(),
                runtime == null ? null : runtime.getError(),
                runtime == null ? null : runtime.getServerUrl(),
                serialStateOf(node, config, runtime),
                runtimeMetricsOf(runtime),
                nodeRegistry.resolvedSettingOf(node, config));
    }

    /**
     * 节点级运行指标快照（源为运行时 {@code Server.getMetrics()} 的只读派生值）。
     *
     * <p>未运行、运行时无 {@code Server} 实例或实现不支持指标（{@code getMetrics()==null}，
     * 如若干非 AbstractServer 系实现）时返回 null，前端据此显「暂无样本」而不是 0。
     * {@code averageRps} 与历史 {@code averageQps} 同值双写，与全站 RPS/QPS 双轨口径一致。</p>
     *
     * @param runtime 运行时（可为 null）
     * @return 指标映射；不可用时为 null
     */
    private Map<String, Object> runtimeMetricsOf(RuntimeServer runtime) {
        if (runtime == null || runtime.getServer() == null) {
            return null;
        }
        ServerMetrics metrics;
        try {
            metrics = runtime.getServer().getMetrics();
        } catch (RuntimeException e) {
            log.debug("[ServerManage] 节点 [{}] 指标读取失败: {}", runtime.getName(), e.getMessage());
            return null;
        }
        if (metrics == null) {
            return null;
        }
        java.util.LinkedHashMap<String, Object> state = new java.util.LinkedHashMap<>();
        double averageRps = metrics.getAverageRps();
        state.put("averageRps", averageRps);
        state.put("averageQps", metrics.getAverageQps());
        state.put("errorRate", metrics.getErrorRate());
        state.put("successRate", metrics.getSuccessRate());
        state.put("rejectRate", metrics.getConnectionRejectRate());
        state.put("p50Ms", metrics.getLatencyQuantileMillis(0.50d));
        state.put("p99Ms", metrics.getLatencyQuantileMillis(0.99d));
        state.put("maxMs", metrics.getMaxLatencyMillis());
        state.put("avgMs", metrics.getAverageLatencyMillis());
        state.put("activeRequests", metrics.getActiveRequests());
        state.put("peakActive", metrics.getPeakActive());
        state.put("totalRequests", metrics.getTotalRequests());
        state.put("errorCount", metrics.getErrorCount());
        state.put("activeConnections", metrics.getActiveConnections());
        state.put("peakConnections", metrics.getPeakConnections());
        state.put("totalConnections", metrics.getTotalConnections());
        state.put("rejectedConnections", metrics.getRejectedConnections());
        state.put("uptimeMillis", metrics.getUptime());
        return state;
    }

    /**
     * 串口类节点运行态快照（仅 com/com-proxy 非空，其余协议返回 null）。
     *
     * <p>字段：{@code device}（com 为本机设备，com-proxy 为展示名可空）、
     * {@code serialOpen}、{@code agentOnline}（仅 com-proxy）、
     * {@code tokenConfigured}（仅 com-proxy 是否已配置令牌，不回明文）、
     * {@code clientCount}、{@code lastError}。节点未运行返回带 device/tokenConfigured 的离线快照。</p>
     *
     * @param node    节点定义
     * @param config  已解析的节点配置
     * @param runtime 运行时（可为 null）
     * @return 状态映射；非串口协议返回 null
     */
    private Map<String, Object> serialStateOf(MsServerNode node, Map<String, Object> config, RuntimeServer runtime) {
        String value = node.getProtocol() == null ? "" : node.getProtocol().trim().toLowerCase();
        boolean isCom = "com".equals(value);
        boolean isProxy = "com-proxy".equals(value);
        if (!isCom && !isProxy) {
            return null;
        }
        java.util.LinkedHashMap<String, Object> state = new java.util.LinkedHashMap<>();
        Object device = config != null ? config.get("device") : null;
        state.put("device", device == null ? "" : String.valueOf(device));
        if (isProxy) {
            Object token = config != null ? config.get("token") : null;
            state.put("tokenConfigured", token != null && !String.valueOf(token).isBlank());
        }
        if (runtime == null || runtime.getServer() == null) {
            state.put("serialOpen", false);
            if (isProxy) {
                state.put("agentOnline", false);
            }
            state.put("clientCount", 0);
            state.put("lastError", runtime == null ? null : runtime.getError());
            return state;
        }
        Object server = runtime.getServer();
        if (server instanceof com.chua.starter.server.support.terminal.com.ComServer comServer) {
            state.put("serialOpen", comServer.isSerialOpen());
            state.put("clientCount", comServer.clientCount());
            String lastError = comServer.getLastSerialError();
            state.put("lastError", lastError == null || lastError.isBlank() ? null : lastError);
        } else if (server instanceof com.chua.common.support.network.com.ComProxyServer proxy) {
            state.put("serialOpen", proxy.isAgentOnline());
            state.put("agentOnline", proxy.isAgentOnline());
            state.put("clientCount", proxy.clientCount());
            state.put("lastError", null);
        } else {
            state.put("serialOpen", false);
            if (isProxy) {
                state.put("agentOnline", false);
            }
            state.put("clientCount", 0);
            state.put("lastError", null);
        }
        return state;
    }

    @Override
    public ReturnResult<FrpRuleManageVO> frpRules(Long id) {
        try {
            FrpServer frpServer = requireFrpServer(id);
            FrpRuleManageVO vo = new FrpRuleManageVO();
            vo.setClients(frpServer.getConnectedClients());
            vo.setExposes(frpServer.listExposeRules().stream()
                    .map(rule -> new FrpRuleManageVO.FrpRuleItem(
                            rule.ruleId(), rule.clientId(), rule.targetHost(), rule.targetPort(), rule.localPort()))
                    .toList());
            vo.setMaps(frpServer.listMapRules().stream()
                    .map(rule -> new FrpRuleManageVO.FrpRuleItem(
                            rule.ruleId(), rule.clientId(), rule.targetHost(), rule.targetPort(), rule.localPort()))
                    .toList());
            return ReturnResult.ok(vo);
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Void> frpPushRule(Long id, FrpRuleManageVO.FrpRuleRequest request) {
        try {
            if (request == null || request.getClientId() == null || request.getClientId().isBlank()
                    || request.getTargetHost() == null || request.getTargetHost().isBlank()
                    || request.getTargetPort() == null || request.getLocalPort() == null) {
                return ReturnResult.error("规则参数不完整: 需要 clientId / targetHost / targetPort / localPort");
            }
            int targetPort = request.getTargetPort();
            int localPort = request.getLocalPort();
            if (targetPort <= 0 || targetPort > 65535 || localPort <= 0 || localPort > 65535) {
                return ReturnResult.error("端口范围非法: 应为 1-65535");
            }
            boolean expose;
            if ("expose".equalsIgnoreCase(request.getType()) || "EXPOSE".equalsIgnoreCase(request.getType())) {
                expose = true;
            } else if ("map".equalsIgnoreCase(request.getType()) || "MAP".equalsIgnoreCase(request.getType())) {
                expose = false;
            } else {
                return ReturnResult.error("规则类型非法: " + request.getType() + "（仅支持 expose / map）");
            }
            String ruleId = UUID.randomUUID().toString();
            boolean pushed = requireFrpServer(id)
                    .pushRule(request.getClientId(), ruleId, request.getTargetHost(), targetPort, localPort, expose);
            if (!pushed) {
                return ReturnResult.error("下推失败: 客户端不在线: " + request.getClientId());
            }
            return ReturnResult.success();
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Void> frpRevokeRule(Long id, String type, String ruleId) {
        try {
            if (ruleId == null || ruleId.isBlank()) {
                return ReturnResult.error("规则标识不能为空");
            }
            FrpServer frpServer = requireFrpServer(id);
            boolean revoked;
            if ("expose".equalsIgnoreCase(type) || "EXPOSE".equalsIgnoreCase(type)) {
                // 需要 clientId：从规则表反查
                FrpServer.ExposeRuleView rule = frpServer.listExposeRules().stream()
                        .filter(r -> ruleId.equals(r.ruleId()))
                        .findFirst()
                        .orElse(null);
                if (rule == null) {
                    return ReturnResult.error("暴露规则不存在: " + ruleId);
                }
                revoked = frpServer.revokeExpose(rule.clientId(), ruleId);
            } else if ("map".equalsIgnoreCase(type) || "MAP".equalsIgnoreCase(type)) {
                FrpServer.MapRuleView rule = frpServer.listMapRules().stream()
                        .filter(r -> ruleId.equals(r.ruleId()))
                        .findFirst()
                        .orElse(null);
                if (rule == null) {
                    return ReturnResult.error("映射规则不存在: " + ruleId);
                }
                revoked = frpServer.revokeMap(rule.clientId(), ruleId);
            } else {
                return ReturnResult.error("规则类型非法: " + type + "（仅支持 expose / map）");
            }
            if (!revoked) {
                return ReturnResult.error("撤销失败: 客户端已离线或规则状态变化");
            }
            return ReturnResult.success();
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    /**
     * 取指定节点的 FRP 服务器实例（必须是运行中的 FRP 节点）。
     *
     * @param id 节点标识
     * @return FRP 服务器实例
     */
    private FrpServer requireFrpServer(Long id) {
        MsServerNode node = nodeMapper.selectById(id);
        if (node == null) {
            throw new IllegalArgumentException("节点不存在: " + id);
        }
        RuntimeServer runtime = nodeRegistry.get(id);
        if (runtime == null || runtime.getServer() == null || !(runtime.getServer() instanceof FrpServer frpServer)) {
            throw new IllegalArgumentException("节点未运行或不是 FRP 服务器: " + id + " (" + node.getProtocol() + ")");
        }
        return frpServer;
    }
}
