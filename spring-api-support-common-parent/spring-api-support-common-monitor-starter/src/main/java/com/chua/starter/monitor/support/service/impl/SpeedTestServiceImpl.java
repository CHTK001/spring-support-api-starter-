package com.chua.starter.monitor.support.service.impl;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.nativeapi.NativeServices;
import com.chua.common.support.nativeapi.SpeedTestDirection;
import com.chua.common.support.nativeapi.SpeedTestMode;
import com.chua.common.support.nativeapi.SpeedTestProvider;
import com.chua.common.support.nativeapi.SpeedTestReport;
import com.chua.common.support.nativeapi.SpeedTestRequest;
import com.chua.common.support.nativeapi.SpeedTestResult;
import com.chua.common.support.nativeapi.SpeedTestStatus;
import com.chua.common.support.nativeapi.SpeedTestSummary;
import com.chua.common.support.nativeapi.SpeedTestTarget;
import com.chua.common.support.nativeapi.SpeedTestTarget.TargetType;
import com.chua.starter.common.support.http.ChannelHttp;
import com.chua.starter.monitor.support.entity.MsMonitorConfig;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestCapabilityVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestReportVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestResultVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestRunRequest;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestSettingsVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestSummaryVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestTargetVO;
import com.chua.starter.monitor.support.service.MonitorConfigService;
import com.chua.starter.monitor.support.service.SpeedTestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 网络测速业务实现。
 *
 * <p>目标解析口径：</p>
 * <ul>
 *   <li>内网目标必须显式配置（{@code speedtest.lan.targets}，逗号分隔 {@code ip:port#标签}），
 *       支持多个 IP；缺失时返回空目标，业务层拒绝发起测速；</li>
 *   <li>互联网目标（{@code speedtest.internet.enabled=true}）从
 *       {@code https://raw.githubusercontent.com/spiritLHLS/speedtest.net-CN-ID/main/&lt;file&gt;.csv}
 *       实时拉取，按模块 {@code speedtest} 缓存（{@code speedtest:internet:&lt;file&gt;}，TTL 300 秒，
 *       CacheValue 可查看）；拉取失败退回缓存内容；缓存也没有时明确报配置缺失，不伪造目标；</li>
 *   <li>测速执行经 {@link NativeServices} 查找 {@link SpeedTestProvider}；未装配 native 实现时
 *       返回明确的能力不可用错误，不降级、不造假数据。</li>
 * </ul>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SpeedTestServiceImpl implements SpeedTestService {

    /**
     * CSV 默认文件（大陆节点）。
     */
    private static final String DEFAULT_CSV_FILE = "CN.csv";

    /**
     * 互联网目标缓存 key 前缀（模块 speedtest）。
     */
    private static final String CACHE_KEY_INTERNET = "speedtest:internet:";

    /**
     * 互联网目标缓存 TTL。
     */
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);

    /**
     * CSV 拉取超时。
     */
    private static final Duration CSV_TIMEOUT = Duration.ofSeconds(8);

    /**
     * Ookla 官方节点清单接口（返回 url/host/sponsor/country/name 的 JSON 数组）
     */
    private static final String OOKLA_SERVERS_API = "https://www.speedtest.net/api/js/servers?engine=js&limit=100";

    /**
     * 分运营商节点清单：{CSV 地址, 运营商名(null=用行内 operator 列)}。
     *
     * <p>加入两仓库六份 + cn 版合并表：</p>
     * <ul>
     *   <li>{@code speedtest.net-CN-ID}：Ookla 标准协议节点（{@code CN_Telecom.csv} / {@code CN_Unicom.csv} /
     *       {@code CN_Mobile.csv}，主机形如 {@code xxx.prod.hosts.ooklaserver.net:8080}，原生 Ookla 名多）；
     *       Ookla 公共 API 只剩电信，但此仓库仍保留联通（上海 5G / 北京）与移动（苏州）Ookla 节点。</li>
     *   <li>{@code speedtest.cn-CN-ID}：speedtest.cn 私有协议节点（{@code telecom.csv} / {@code unicom.csv} /
     *       {@code mobile.csv}，{@code host:51090}）+ 合并表 {@code CN.csv}
     *       （含 {@code node-111-20-163-124} 等分表里没有的走私节点，运营商取行内 operator 列）。</li>
     * </ul>
     * <p>provider 自动识别协议；按 {@code host:port} 去重。</p>
     */
    private static final Object[][] CN_CARRIER_FILES = {
            {"https://raw.githubusercontent.com/spiritLHLS/speedtest.net-CN-ID/main/CN_Telecom.csv", "电信"},
            {"https://raw.githubusercontent.com/spiritLHLS/speedtest.net-CN-ID/main/CN_Unicom.csv", "联通"},
            {"https://raw.githubusercontent.com/spiritLHLS/speedtest.net-CN-ID/main/CN_Mobile.csv", "移动"},
            {"https://raw.githubusercontent.com/spiritLHLS/speedtest.cn-CN-ID/main/telecom.csv", "电信"},
            {"https://raw.githubusercontent.com/spiritLHLS/speedtest.cn-CN-ID/main/unicom.csv", "联通"},
            {"https://raw.githubusercontent.com/spiritLHLS/speedtest.cn-CN-ID/main/mobile.csv", "移动"},
            {"https://raw.githubusercontent.com/spiritLHLS/speedtest.cn-CN-ID/main/CN.csv", null}
    };

    /**
     * 内置兜底节点（{host:port, 城市, 运营商}）：上游清单删掉但实测仍可达的节点补进池，
     * 避免「清单已下线、节点却还活着」时选不到。
     *
     * <p>2026-12-12 实测确认可达：联通南通 {@code node-111-20-163-124.speedtest.cn:51090}
     * （hello 200、下载可测）、联通无锡 {@code node-111-42-93-105/106}。与清单同按 {@code host:port} 去重。</p>
     */
    private static final String[][] BUILTIN_FALLBACK_NODES = {
            {"node-111-20-163-124.speedtest.cn:51090", "南通", "联通"},
            {"node-111-42-93-105.speedtest.cn:51090", "无锡", "联通"},
            {"node-111-42-93-106.speedtest.cn:51090", "无锡", "联通"}
    };

    /**
     * Ookla 接口超时（秒）
     */
    private static final int OOKLA_TIMEOUT_SECONDS = 20;

    /**
     * Ookla 接口要求的浏览器 UA（服务端对默认 UA 返回 403）
     */
    private static final String OOKLA_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/158.0.0.0 Safari/537.36";

    /**
     * 拉取 Ookla 节点清单用的 HTTP 客户端（连接超时回收，供缓存失效后重拉）
     */
    private static final java.net.http.HttpClient OOKLA_HTTP_CLIENT = java.net.http.HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(java.net.http.HttpClient.Redirect.NORMAL)
            .build();

    /**
     * 默认测速时长（秒）。
     */
    private static final int DEFAULT_DURATION_SECONDS = 10;

    /**
     * 默认并发数。
     */
    private static final int DEFAULT_PARALLELISM = 3;

    /**
     * 内网目标配置键（逗号分隔 ip:port#标签）。
     */
    private static final String KEY_LAN_TARGETS = "speedtest.lan.targets";

    /**
     * 互联网目标开关配置键。
     */
    private static final String KEY_INTERNET_ENABLED = "speedtest.internet.enabled";

    /**
     * CSV 文件名配置键。
     */
    private static final String KEY_INTERNET_FILE = "speedtest.internet.file";

    /**
     * 测速时长配置键（秒）。
     */
    private static final String KEY_DURATION = "speedtest.duration.seconds";

    /**
     * 方向默认配置键：down / up。
     */
    private static final String KEY_DIRECTION = "speedtest.direction";

    /**
     * 输出模式默认配置键：per-ip / total。
     */
    private static final String KEY_MODE = "speedtest.mode";

    /**
     * 并发数配置键。
     */
    private static final String KEY_PARALLELISM = "speedtest.parallelism";

    /**
     * 互联网目标来源配置键：builtin / url / file。
     */
    private static final String KEY_INTERNET_SOURCE = "speedtest.internet.source";

    /**
     * 自定义 CSV 地址配置键（source=url 时生效）。
     */
    private static final String KEY_INTERNET_URL = "speedtest.internet.url";

    /**
     * 本地 CSV 路径配置键（source=file 时生效）。
     */
    private static final String KEY_INTERNET_LIMIT = "speedtest.internet.limit";

    /**
     * 每运营商保留的节点数（按 TCP 连接延迟取最低的 N 个，0 或负数表示不筛选）。
     *
     * <p>公开节点存活率低，全测多半连不通；按运营商各取最低延迟的几个节点去测，
     * 命中率和数值都显著更好（对齐 spiritLHLS ecsspeed 的 select_nearest 做法）。</p>
     */
    private static final String KEY_INTERNET_TOP_N = "speedtest.internet.top-n";

    /**
     * 每个运营商默认保留的节点数
     */
    private static final int DEFAULT_INTERNET_TOP_N = 2;

    /**
     * 节点延迟探测并发度
     */
    private static final int NODE_PROBE_PARALLELISM = 12;

    /**
     * 节点 TCP 连接探测超时（毫秒）
     */
    private static final int NODE_PROBE_TIMEOUT_MS = 1500;

    private final MonitorConfigService configService;

    private final StringRedisTemplate redis;

    /**
     * 读取门户配置（门户「设置」抽屉的数据源）。
     *
     * @return 配置视图
     */
    @Override
    public ReturnResult<SpeedTestSettingsVO> settings() {
        return ReturnResult.ok(new SpeedTestSettingsVO(
                configService.getString(KEY_DIRECTION, "down"),
                configService.getString(KEY_MODE, "per-ip"),
                configService.getInt(KEY_DURATION, DEFAULT_DURATION_SECONDS),
                configService.getInt(KEY_PARALLELISM, DEFAULT_PARALLELISM),
                configService.getString(KEY_LAN_TARGETS, ""),
                configService.getBoolean(KEY_INTERNET_ENABLED, false),
                configService.getString(KEY_INTERNET_SOURCE, "ookla"),
                configService.getString(KEY_INTERNET_URL, ""),
                configService.getString(KEY_INTERNET_FILE, DEFAULT_CSV_FILE),
                configService.getInt(KEY_INTERNET_LIMIT, 0)));
    }

    /**
     * 保存门户配置：先整体校验，任一不合法即整单拒绝（不做部分写入）。
     *
     * @param settings 配置
     * @return 保存后的配置（回读库内真实值）
     */
    @Override
    public ReturnResult<SpeedTestSettingsVO> saveSettings(SpeedTestSettingsVO settings) {
        if (settings == null) {
            return ReturnResult.error("配置不能为空");
        }
        Integer duration = settings.durationSeconds();
        if (duration != null && (duration < 1 || duration > 300)) {
            return ReturnResult.error("测速时长必须在 1~300 秒之间");
        }
        Integer parallelism = settings.parallelism();
        if (parallelism != null && (parallelism < 1 || parallelism > 64)) {
            return ReturnResult.error("并发必须在 1~64 之间");
        }
        String direction = settings.direction();
        if (direction != null && !direction.isBlank()
                && !"down".equalsIgnoreCase(direction) && !"up".equalsIgnoreCase(direction)) {
            return ReturnResult.error("方向只能是 down 或 up");
        }
        String mode = settings.mode();
        if (mode != null && !mode.isBlank()
                && !"per-ip".equalsIgnoreCase(mode) && !"total".equalsIgnoreCase(mode)) {
            return ReturnResult.error("输出模式只能是 per-ip 或 total");
        }
        String source = settings.internetSource();
        if (source != null && !source.isBlank()
                && !"builtin".equalsIgnoreCase(source) && !"url".equalsIgnoreCase(source)
                && !"file".equalsIgnoreCase(source) && !"ookla".equalsIgnoreCase(source)) {
            return ReturnResult.error("互联网目标来源只能是 ookla / builtin / url / file");
        }
        String url = settings.internetUrl();
        if ("url".equalsIgnoreCase(source) && url != null && !url.isBlank()
                && !url.startsWith("http://") && !url.startsWith("https://")) {
            return ReturnResult.error("自定义 CSV 地址必须是 http(s) URL");
        }
        Integer limit = settings.internetLimit();
        if (limit != null && limit < 0) {
            return ReturnResult.error("互联网目标条数上限不能为负数");
        }
        // 内网目标格式预校验：每条必须是 ip:port 或 ip:port#label
        String lan = settings.lanTargets();
        if (lan != null && !lan.isBlank()) {
            for (String raw : lan.split("[,;\\r\\n]")) {
                String item = raw.trim();
                if (item.isEmpty()) {
                    continue;
                }
                String addr = item.contains("#") ? item.substring(0, item.indexOf('#')).trim() : item;
                if (!isValidAddress(addr)) {
                    return ReturnResult.error("内网目标格式不正确（应为 ip:port 或 ip:port#标签）: " + item);
                }
            }
        }

        writeConfig(KEY_DIRECTION, direction == null ? "down" : direction.trim().toLowerCase(Locale.ROOT), "测速默认方向");
        writeConfig(KEY_MODE, mode == null ? "per-ip" : mode.trim().toLowerCase(Locale.ROOT), "测速默认输出模式");
        if (duration != null) {
            writeConfig(KEY_DURATION, String.valueOf(duration), "测速默认时长（秒）");
        }
        if (parallelism != null) {
            writeConfig(KEY_PARALLELISM, String.valueOf(parallelism), "测速默认并发");
        }
        if (lan != null) {
            writeConfig(KEY_LAN_TARGETS, lan.trim(), "内网测速目标（ip:port#标签）");
        }
        if (settings.internetEnabled() != null) {
            writeConfig(KEY_INTERNET_ENABLED, String.valueOf(settings.internetEnabled()), "是否启用互联网测速目标");
        }
        if (source != null && !source.isBlank()) {
            writeConfig(KEY_INTERNET_SOURCE, source.trim().toLowerCase(Locale.ROOT), "互联网目标来源 ookla/builtin/url/file");
        }
        if (url != null) {
            writeConfig(KEY_INTERNET_URL, url.trim(), "自定义互联网目标 CSV 地址");
        }
        if (settings.internetFile() != null && !settings.internetFile().isBlank()) {
            writeConfig(KEY_INTERNET_FILE, settings.internetFile().trim(), "互联网目标 CSV 文件名/路径");
        }
        if (limit != null) {
            writeConfig(KEY_INTERNET_LIMIT, String.valueOf(limit), "互联网目标条数上限（0=全部）");
        }
        invalidateInternetCache();
        log.info("[SpeedTest] 门户配置已更新 direction={} mode={} duration={} parallelism={} internet={}/{}",
                direction, mode, duration, parallelism, settings.internetEnabled(), source);
        return settings();
    }

    /**
     * 写入一条配置（upsert，不存在则插入）。
     *
     * @param key   配置键
     * @param value 配置值
     * @param desc  配置说明
     */
    private void writeConfig(String key, String value, String desc) {
        MsMonitorConfig entity = new MsMonitorConfig();
        entity.setMonitorConfigKey(key);
        entity.setMonitorConfigValue(value);
        entity.setMonitorConfigDesc(desc);
        ReturnResult<MsMonitorConfig> result = configService.upsert(entity);
        if (!result.isSuccess()) {
            log.warn("[SpeedTest] 写入配置失败 key={} msg={}", key, result.getMsg());
        }
    }

    /**
     * 校验 {@code ip:port} 形式（IPv4 或主机名，端口 1~65535）。
     *
     * @param addr 地址
     * @return 是否合法
     */
    private static boolean isValidAddress(String addr) {
        int idx = addr.lastIndexOf(':');
        if (idx <= 0 || idx == addr.length() - 1) {
            return false;
        }
        String host = addr.substring(0, idx).trim();
        String port = addr.substring(idx + 1).trim();
        if (host.isEmpty() || !host.matches("[A-Za-z0-9.\\-]+")) {
            return false;
        }
        try {
            int p = Integer.parseInt(port);
            return p >= 1 && p <= 65535;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * 清空互联网目标缓存（配置变更后必须让下一次读取重新拉取）。
     */
    private void invalidateInternetCache() {
        try {
            var keys = redis.keys(CACHE_KEY_INTERNET + "*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            log.warn("清理互联网测速目标缓存失败: {}", e.getMessage());
        }
    }

    @Override
    public ReturnResult<SpeedTestCapabilityVO> capability() {
        SpeedTestProvider lanProvider = namedProvider("native");
        SpeedTestProvider internetProvider = namedProvider("ookla");
        boolean available = lanProvider != null || internetProvider != null;
        String version = lanProvider != null ? safeVersion(lanProvider)
                : (internetProvider != null ? safeVersion(internetProvider) : null);
        List<SpeedTestTargetVO> lan = lanTargets();
        boolean internetEnabled = configService.getBoolean(KEY_INTERNET_ENABLED, false);
        int internetCount = internetEnabled ? resolveInternetTargets().size() : 0;
        return ReturnResult.ok(new SpeedTestCapabilityVO(
                available,
                version,
                lan,
                internetEnabled,
                internetCount,
                configService.getInt(KEY_DURATION, DEFAULT_DURATION_SECONDS),
                directionName(normalizeDirection(configService.getString(KEY_DIRECTION, "down"))),
                modeName(normalizeMode(configService.getString(KEY_MODE, "per-ip"))),
                configService.getInt(KEY_PARALLELISM, DEFAULT_PARALLELISM)));
    }

    @Override
    public ReturnResult<List<SpeedTestTargetVO>> targets() {
        List<SpeedTestTargetVO> all = new ArrayList<>(lanTargets());
        boolean internetEnabled = configService.getBoolean(KEY_INTERNET_ENABLED, false);
        if (internetEnabled) {
            all.addAll(resolveInternetTargets());
        }
        return ReturnResult.ok(List.copyOf(all));
    }

    @Override
    public ReturnResult<SpeedTestReportVO> run(SpeedTestRunRequest request) {
        List<SpeedTestTargetVO> targets = new ArrayList<>();
        if (request != null && request.targets() != null && !request.targets().isEmpty()) {
            targets.addAll(request.targets());
        } else {
            targets.addAll(lanTargets());
        }
        boolean withInternet = request == null || request.withInternet() == null || request.withInternet();
        if (withInternet && configService.getBoolean(KEY_INTERNET_ENABLED, false)) {
            targets.addAll(selectNearestForRun(resolveInternetTargets()));
        }
        if (targets.isEmpty()) {
            return ReturnResult.error("未配置测速目标：请在 speedtest.lan.targets 配置内网目标，或开启互联网目标");
        }
        int duration = request != null && request.durationSeconds() != null
                ? request.durationSeconds() : configService.getInt(KEY_DURATION, DEFAULT_DURATION_SECONDS);
        if (duration <= 0) {
            return ReturnResult.error("测速时长必须为正数");
        }
        SpeedTestDirection direction = normalizeDirection(
                request != null && request.direction() != null ? request.direction()
                        : configService.getString(KEY_DIRECTION, "down"));
        SpeedTestMode mode = normalizeMode(
                request != null && request.mode() != null ? request.mode()
                        : configService.getString(KEY_MODE, "per-ip"));
        int parallelism = request != null && request.parallelism() != null
                ? request.parallelism() : configService.getInt(KEY_PARALLELISM, DEFAULT_PARALLELISM);
        if (parallelism <= 0) {
            return ReturnResult.error("并发数必须为正数");
        }
        List<SpeedTestTarget> lanTargetsContract = new ArrayList<>();
        List<SpeedTestTarget> internetTargetsContract = new ArrayList<>();
        for (SpeedTestTargetVO vo : targets) {
            SpeedTestTarget contract = new SpeedTestTarget(vo.ip(), vo.port(), vo.label(),
                    vo.category(), TargetType.valueOf(vo.category()));
            if (contract.type() == TargetType.INTERNET) {
                internetTargetsContract.add(contract);
            } else {
                lanTargetsContract.add(contract);
            }
        }
        Duration testDuration = Duration.ofSeconds(duration);
        List<SpeedTestResult> merged = new ArrayList<>(contractTargetsSize(lanTargetsContract, internetTargetsContract));
        if (!lanTargetsContract.isEmpty()) {
            SpeedTestProvider lanProvider = namedProvider("native");
            if (lanProvider == null) {
                return ReturnResult.error("内网测速需要 utils-support-native-iperf 制品（iperf3 原生桥），请安装后重启");
            }
            SpeedTestReport lanReport = lanProvider.measure(new SpeedTestRequest(
                    lanTargetsContract, testDuration, direction, mode, parallelism));
            merged.addAll(lanReport.results());
        }
        if (!internetTargetsContract.isEmpty()) {
            SpeedTestProvider internetProvider = namedProvider("ookla");
            if (internetProvider == null) {
                return ReturnResult.error("互联网测速需要 Ookla HTTP 测速实现（monitor 内置），当前未装配");
            }
            SpeedTestReport internetReport = internetProvider.measure(new SpeedTestRequest(
                    internetTargetsContract, testDuration, direction, mode, parallelism));
            merged.addAll(internetReport.results());
        }
        SpeedTestReport report = mode == SpeedTestMode.TOTAL
                ? new SpeedTestReport(List.of(), SpeedTestSummary.of(merged))
                : new SpeedTestReport(merged, SpeedTestSummary.empty());
        return ReturnResult.ok(toReportVO(report));
    }

    /**
     * 按 SPI 名取测速实现（无参构造）。
     *
     * <p>{@link NativeServices#get(Class)} 只返回优先级最高的那一个，
     * 而内网（iperf3）与互联网（Ookla）是两套实现，必须按名分别取。</p>
     *
     * @param name SPI 名（{@code native} / {@code ookla}）
     * @return 实现；未注册或实例化失败返回 {@code null}
     */
    private SpeedTestProvider namedProvider(String name) {
        try {
            SpeedTestProvider provider = com.chua.common.support.spi.ServiceProvider
                    .of(SpeedTestProvider.class)
                    .getExtension(name);
            if (provider != null && provider.available()) {
                return provider;
            }
        } catch (Exception e) {
            log.warn("取测速实现失败 [{}]: {}", name, e.getMessage());
        }
        return null;
    }

    /**
     * 合并前预估结果容量，避免集合反复扩容。
     *
     * @param groups 目标分组
     * @return 目标总数
     */
    private static int contractTargetsSize(List<SpeedTestTarget>... groups) {
        int total = 0;
        for (List<SpeedTestTarget> group : groups) {
            total += group.size();
        }
        return total;
    }

    /**
     * 已配置的内网目标（显式配置，缺失即空）。
     *
     * @return 内网目标列表
     */
    private List<SpeedTestTargetVO> lanTargets() {
        List<SpeedTestTargetVO> result = new ArrayList<>();
        String raw = configService.getString(KEY_LAN_TARGETS, "");
        // 与 saveSettings 的校验口径保持一致：逗号 / 分号 / 换行都可作分隔符
        for (String item : raw.split("[,;\\r\\n]")) {
            String trimmed = item.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String ip;
            int port = 5201;
            String label = "";
            int colon = trimmed.lastIndexOf(':');
            int tag = trimmed.indexOf('#');
            if (tag >= 0) {
                label = trimmed.substring(tag + 1).trim();
                trimmed = trimmed.substring(0, tag).trim();
                colon = trimmed.lastIndexOf(':');
            }
            if (colon > 0) {
                ip = trimmed.substring(0, colon).trim();
                try {
                    port = Integer.parseInt(trimmed.substring(colon + 1).trim());
                } catch (NumberFormatException ignored) {
                    log.warn("内网测速目标端口非法，已按默认 5201 处理: {}", trimmed);
                }
            } else {
                ip = trimmed;
            }
            if (ip.isEmpty()) {
                continue;
            }
            result.add(new SpeedTestTargetVO(ip, port, label.isEmpty() ? ip : label, "LAN"));
        }
        return result;
    }

    /**
     * 解析互联网目标：先查缓存（模块 speedtest），未命中实时拉取 CSV 并回写缓存。
     *
     * @return 互联网目标列表；开关关闭、拉取失败且无缓存时为空
     */
    private List<SpeedTestTargetVO> resolveInternetTargets() {
        String source = configService.getString(KEY_INTERNET_SOURCE, "ookla");
        String file = configService.getString(KEY_INTERNET_FILE, DEFAULT_CSV_FILE);
        String customUrl = configService.getString(KEY_INTERNET_URL, "");
        String cacheKey = CACHE_KEY_INTERNET + source + ":" + ("url".equalsIgnoreCase(source) ? customUrl : file);

        String cached = null;
        try {
            cached = redis.opsForValue().get(cacheKey);
        } catch (Exception e) {
            log.warn("读互联网测速目标缓存失败: {}", e.getMessage());
        }
        if (cached != null && !cached.isBlank()) {
            List<SpeedTestTargetVO> parsed = limitTargets(parseCsv(cached), Math.max(0,
                    configService.getInt(KEY_INTERNET_LIMIT, 0)));
            if (!parsed.isEmpty()) {
                return parsed;
            }
        }

        String body = loadInternetCsv(source, file, customUrl);
        if (body == null || body.isBlank()) {
            return List.of();
        }
        List<SpeedTestTargetVO> targets = parseCsv(body);
        if (targets.isEmpty()) {
            return List.of();
        }
        try {
            redis.opsForValue().set(cacheKey, body, CACHE_TTL);
        } catch (Exception e) {
            log.warn("写互联网测速目标缓存失败: {}", e.getMessage());
        }
        return limitTargets(targets, Math.max(0, configService.getInt(KEY_INTERNET_LIMIT, 0)));
    }

    /**
     * 测速前对互联网目标做「按运营商选最低延迟 N 个」筛选（{@code speedtest.internet.top-n}，
     * 默认 2，{@code <=0} 关闭）。
     *
     * <p>只在实际测速时调用，不进入 {@link #capability()} / {@link #targets()} 的列表路径，
     * 避免每开一次页面就全网探测一遍。公开节点存活率低，按运营商保留延迟最低的几个再测，
     * 命中率与数值都更好（对齐 spiritLHLS ecsspeed 的 select_nearest）。</p>
     *
     * @param internet 互联网目标（VO）
     * @return 筛选后的互联网目标
     */
    private List<SpeedTestTargetVO> selectNearestForRun(List<SpeedTestTargetVO> internet) {
        int topN = configService.getInt(KEY_INTERNET_TOP_N, DEFAULT_INTERNET_TOP_N);
        if (topN <= 0 || internet.size() <= topN) {
            return internet;
        }
        return selectNearestPerSupplier(internet, topN);
    }

    /**
     * 按运营商分组，各取 HTTP {@code /hello} 延迟最低的 {@code topN} 个节点。
     *
     * <p>用应用层 /hello 延迟（https 优先、回落 http）而不是裸 TCP 建连——很多节点
     * 能完成 TCP 握手但应用层不响应，按 TCP 排序会挑到「假活」节点。运营商从标签最后一个
     * 「 · 」之后取；Ookla API 节点是英文 sponsor，归「其他」组、不参与运营商内淘汰。</p>
     *
     * @param targets 目标
     * @param topN    每运营商保留数
     * @return 筛选后的目标（保持运营商分组顺序）
     */
    private List<SpeedTestTargetVO> selectNearestPerSupplier(List<SpeedTestTargetVO> targets, int topN) {
        java.util.Map<String, List<SpeedTestTargetVO>> bySupplier = new java.util.LinkedHashMap<>();
        for (SpeedTestTargetVO t : targets) {
            bySupplier.computeIfAbsent(supplierOf(t.label()), k -> new ArrayList<>()).add(t);
        }
        List<SpeedTestTargetVO> result = new ArrayList<>(targets.size());
        java.util.concurrent.ExecutorService pool = new java.util.concurrent.ThreadPoolExecutor(
                Math.min(NODE_PROBE_PARALLELISM, Math.max(1, targets.size())),
                Math.min(NODE_PROBE_PARALLELISM, Math.max(1, targets.size())),
                0L, java.util.concurrent.TimeUnit.MILLISECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>(), r -> {
                    Thread th = new Thread(r, "speedtest-probe");
                    th.setDaemon(true);
                    return th;
                });
        try {
            for (List<SpeedTestTargetVO> group : bySupplier.values()) {
                if (group.size() <= topN) {
                    result.addAll(group);
                    continue;
                }
                List<java.util.concurrent.Future<Long>> futures = new ArrayList<>(group.size());
                for (SpeedTestTargetVO t : group) {
                    futures.add(pool.submit(() -> helloLatency(t.ip(), t.port())));
                }
                List<Long> latencies = new ArrayList<>(group.size());
                for (int i = 0; i < group.size(); i++) {
                    try {
                        latencies.add(futures.get(i).get(NODE_PROBE_TIMEOUT_MS + 2000L,
                                java.util.concurrent.TimeUnit.MILLISECONDS));
                    } catch (Exception e) {
                        latencies.add(Long.MAX_VALUE);
                    }
                }
                List<Integer> order = new ArrayList<>(group.size());
                for (int i = 0; i < group.size(); i++) {
                    order.add(i);
                }
                order.sort((a, b) -> Long.compare(latencies.get(a), latencies.get(b)));
                for (int i = 0; i < Math.min(topN, group.size()); i++) {
                    result.add(group.get(order.get(i)));
                }
            }
        } finally {
            pool.shutdownNow();
        }
        log.info("互联网目标按运营商筛选：{} → {} 个（每运营商 top {}）", targets.size(), result.size(), topN);
        return result;
    }

    /**
     * 探测节点应用层 /hello 延迟（https 优先，回落 http）。
     *
     * @param host 主机
     * @param port 端口
     * @return 毫秒；两者都不通返回 {@link Long#MAX_VALUE}
     */
    private static long helloLatency(String host, int port) {
        long https = probeLatencyOnce("https", host, port);
        if (https != Long.MAX_VALUE) {
            return https;
        }
        return probeLatencyOnce("http", host, port);
    }

    /**
     * 单次 {@code scheme://host:port/hello} 探测，返回耗时或失败。
     *
     * @param scheme http/https
     * @param host   主机
     * @param port   端口
     * @return 2xx 时返回毫秒，否则 {@link Long#MAX_VALUE}
     */
    private static long probeLatencyOnce(String scheme, String host, int port) {
        java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                .connectTimeout(java.time.Duration.ofMillis(NODE_PROBE_TIMEOUT_MS))
                .version(java.net.http.HttpClient.Version.HTTP_1_1)
                .build();
        long start = System.nanoTime();
        try {
            java.net.http.HttpRequest req = java.net.http.HttpRequest.newBuilder(
                            java.net.URI.create(scheme + "://" + host + ":" + port + "/hello"))
                    .timeout(java.time.Duration.ofMillis(NODE_PROBE_TIMEOUT_MS))
                    .GET()
                    .build();
            int code = client.send(req, java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode();
            long ms = (System.nanoTime() - start) / 1_000_000L;
            return code / 100 == 2 ? ms : Long.MAX_VALUE;
        } catch (Exception e) {
            return Long.MAX_VALUE;
        } finally {
            client.shutdownNow();
        }
    }

    /**
     * 从标签取运营商名：取最后一个「 · 」之后的内容；没有则整段。
     *
     * @param label 标签（形如「杭州 · 联通」）
     * @return 运营商（如「联通」）
     */
    private static String supplierOf(String label) {
        if (label == null) {
            return "其他";
        }
        int idx = label.lastIndexOf(" · ");
        return idx >= 0 ? label.substring(idx + 3).trim() : label.trim();
    }

    /**
     * 按来源读取 CSV 原文：builtin（GitHub 官方目录）/ url（自定义地址）/ file（本地文件）。
     *
     * @param source    来源
     * @param file      builtin 模式下的文件名
     * @param customUrl url 模式下的地址
     * @return CSV 原文；失败返回 null
     */
    private String loadInternetCsv(String source, String file, String customUrl) {
        if ("file".equalsIgnoreCase(source)) {
            String path = file == null || file.isBlank() ? DEFAULT_CSV_FILE : file.trim();
            try {
                java.nio.file.Path p = java.nio.file.Paths.get(path);
                if (!java.nio.file.Files.isRegularFile(p)) {
                    log.warn("互联网测速目标本地 CSV 不存在: {}", p.toAbsolutePath());
                    return null;
                }
                return java.nio.file.Files.readString(p, java.nio.charset.StandardCharsets.UTF_8);
            } catch (Exception e) {
                log.warn("读取互联网测速目标本地 CSV 失败: {}", e.getMessage());
                return null;
            }
        }
        String url;
        if ("ookla".equalsIgnoreCase(source)) {
            return loadOoklaCsv();
        }
        if ("url".equalsIgnoreCase(source)) {
            if (customUrl == null || customUrl.isBlank()) {
                log.warn("互联网目标来源为 url 但未配置 speedtest.internet.url");
                return null;
            }
            url = customUrl.trim();
        } else {
            String name = file == null || file.isBlank() ? DEFAULT_CSV_FILE : file.trim();
            url = "https://raw.githubusercontent.com/spiritLHLS/speedtest.net-CN-ID/main/" + name;
        }
        try {
            return ChannelHttp.getJson(url, null, CSV_TIMEOUT);
        } catch (Exception e) {
            log.warn("拉取互联网测速目标 CSV 失败 url={}: {}", url, e.getMessage());
            return null;
        }
    }

    /**
     * 合并三处来源的中国测速节点，转成 CSV（ip,port,city,supplier）。
     *
     * <p>来源：Ookla 公共 API 的 {@code country=China} 节点 + {@code speedtest.net-CN-ID} 的三份分运营商清单
     * （Ookla 标准协议：电信/联通/移动）+ {@code speedtest.cn-CN-ID} 的三份分运营商清单
     * （speedtest.cn 私有协议 {@code :51090}）。两者都按 {@code host:port} 拆列，运营商直接写进 supplier 列；
     * 去重后交给运行期探活（provider 自动识别 Ookla / speedtest.cn 协议）。</p>
     *
     * <p>任一来源失败不影响其余——单个拉不到时仍返回能拿到的那部分；全空才返回 {@code null}。</p>
     *
     * @return CSV 原文；全部失败返回 {@code null}
     */
    private String loadOoklaCsv() {
        StringBuilder csv = new StringBuilder("ip,port,city,supplier\n");
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
        int count = 0;
        count += appendOoklaApiNodes(csv, seen);
        count += appendSpeedtestCnNodes(csv, seen);
        // 内置兜底：上游清单删掉、但节点仍活着的补进池（按 host:port 去重，不重复）
        for (String[] node : BUILTIN_FALLBACK_NODES) {
            if (appendHostRow(csv, seen, node[0], node[1], node[2])) {
                count++;
            }
        }
        if (count == 0) {
            log.warn("Ookla API 与 spiritLHLS 两仓库均未返回中国节点");
            return null;
        }
        log.info("测速节点源合并完成，去重后 {} 个", count);
        return csv.toString();
    }

    /**
     * 追加 Ookla 公共 API 的中国节点（当前基本只剩电信）。
     *
     * @param csv  目标 CSV
     * @param seen 去重集合（host:port）
     * @return 追加条数
     */
    private int appendOoklaApiNodes(StringBuilder csv, java.util.Set<String> seen) {
        try {
            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder(
                            java.net.URI.create(OOKLA_SERVERS_API))
                    .timeout(java.time.Duration.ofSeconds(OOKLA_TIMEOUT_SECONDS))
                    .header("User-Agent", OOKLA_USER_AGENT)
                    .GET()
                    .build();
            java.net.http.HttpResponse<String> response = OOKLA_HTTP_CLIENT.send(request,
                    java.net.http.HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("Ookla 节点 API 返回 {}", response.statusCode());
                return 0;
            }
            com.fasterxml.jackson.databind.JsonNode root =
                    new com.fasterxml.jackson.databind.ObjectMapper().readTree(response.body());
            if (root == null || !root.isArray()) {
                log.warn("Ookla 节点 API 响应不是数组");
                return 0;
            }
            int count = 0;
            for (com.fasterxml.jackson.databind.JsonNode node : root) {
                if (!"China".equalsIgnoreCase(node.path("country").asText(""))) {
                    continue;
                }
                String host = node.path("host").asText("");
                if (appendHostRow(csv, seen, host,
                        sanitizeCsvField(node.path("name").asText("")),
                        sanitizeCsvField(node.path("sponsor").asText("")))) {
                    count++;
                }
            }
            log.info("Ookla 节点 API 返回中国节点 {} 个", count);
            return count;
        } catch (Exception e) {
            log.warn("拉取 Ookla 节点失败: {}", e.getMessage());
            return 0;
        }
    }

    /**
     * 追加两仓库六份分运营商节点清单（net 版 Ookla 标准协议 + cn 版私有协议，各带运营商名）。
     *
     * <p>每行 {@code host} 形如 {@code xxx.prod.hosts.ooklaserver.net:8080}（net 版）
     * 或 {@code node-x.speedtest.cn:51090}（cn 版），运营商直接取数组里的名字。</p>
     *
     * @param csv  目标 CSV
     * @param seen 去重集合（host:port）
     * @return 追加条数
     */
    private int appendSpeedtestCnNodes(StringBuilder csv, java.util.Set<String> seen) {
        int total = 0;
        for (Object[] carrierFile : CN_CARRIER_FILES) {
            String url = (String) carrierFile[0];
            String carrier = (String) carrierFile[1];
            total += appendCarrierNodes(csv, seen, url, carrier);
        }
        return total;
    }

    /**
     * 拉取单个分运营商 CSV（telecom/unicom/mobile 或 CN_Telecom/CN_Unicom/CN_Mobile），
     * 把 {@code host/city} 行追加进合并 CSV。
     *
     * <p>运营商直接取数组里写定的名字（文件名对应），不依赖 CSV 的 operator/supplier 列
     * ——该列在合并前偶有错位/乱码，按清单判定更可靠。</p>
     *
     * @param csv     目标合并 CSV
     * @param seen    去重集合（host:port）
     * @param url     分运营商 CSV 地址
     * @param carrier 运营商名覆盖（电信/联通/移动）；{@code null} 表示取行内 {@code operator} 列（CN.csv 合并表）
     * @return 追加条数
     */
    private int appendCarrierNodes(StringBuilder csv, java.util.Set<String> seen, String url, String carrier) {
        try {
            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder(
                            java.net.URI.create(url))
                    .timeout(java.time.Duration.ofSeconds(OOKLA_TIMEOUT_SECONDS))
                    .header("User-Agent", OOKLA_USER_AGENT)
                    .GET()
                    .build();
            java.net.http.HttpResponse<String> response = OOKLA_HTTP_CLIENT.send(request,
                    java.net.http.HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("speedtest.cn 分运营商节点清单 {} 返回 {}", carrier, response.statusCode());
                return 0;
            }
            String[] lines = response.body().split("\\r?\\n");
            if (lines.length < 2) {
                return 0;
            }
            int hostCol = -1;
            int cityCol = -1;
            int operatorCol = -1;
            int ipCol = -1;
            int portCol = -1;
            String[] header = lines[0].split(",", -1);
            for (int i = 0; i < header.length; i++) {
                String h = header[i].trim().toLowerCase(Locale.ROOT);
                switch (h) {
                    case "host" -> hostCol = i;
                    case "city" -> cityCol = i;
                    case "operator" -> operatorCol = i;
                    case "supplier" -> operatorCol = i;
                    case "ip" -> ipCol = i;
                    case "port" -> portCol = i;
                    default -> {
                    }
                }
            }
            if (hostCol < 0 && ipCol < 0) {
                log.warn("speedtest.cn {} 节点清单缺少 host/ip 列", carrier);
                return 0;
            }
            int count = 0;
            for (int i = 1; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] cols = line.split(",", -1);
                String hostVal = hostCol >= 0 && hostCol < cols.length ? cols[hostCol].trim() : "";
                String ipVal = ipCol >= 0 && ipCol < cols.length ? cols[ipCol].trim() : "";
                String portVal = portCol >= 0 && portCol < cols.length ? cols[portCol].trim() : "";
                // 端点优先级：host 自带端口 > host+port 列 > ip+port 列。
                // net-CN-ID 的 host 列不带端口（prod.hosts 域名），端口在独立 port 列，
                // 只认 host:port 形式会把整批 Ookla 节点静默丢掉。
                String hostPort;
                if (hostVal.contains(":")) {
                    hostPort = hostVal;
                } else if (!hostVal.isEmpty() && !portVal.isEmpty()) {
                    hostPort = hostVal + ":" + portVal;
                } else if (!ipVal.isEmpty() && !portVal.isEmpty()) {
                    hostPort = ipVal + ":" + portVal;
                } else {
                    continue;
                }
                String city = cityCol >= 0 && cityCol < cols.length ? sanitizeCsvField(cols[cityCol]) : "";
                String rowCarrier = carrier;
                if (rowCarrier == null && operatorCol >= 0 && operatorCol < cols.length) {
                    rowCarrier = sanitizeCsvField(cols[operatorCol]);
                }
                if (appendHostRow(csv, seen, hostPort, city, rowCarrier == null ? "" : rowCarrier)) {
                    count++;
                }
            }
            log.info("speedtest.cn {} 节点清单返回 {} 个", carrier, count);
            return count;
        } catch (Exception e) {
            log.warn("拉取 speedtest.cn {} 节点失败: {}", carrier, e.getMessage());
            return 0;
        }
    }

    /**
     * 把 {@code host:port} 拆成 ip/port 两列追加到 CSV，按 {@code host:port} 去重。
     *
     * @param csv      目标 CSV
     * @param seen     去重集合
     * @param hostPort {@code host:port}
     * @param city     城市
     * @param supplier 运营商
     * @return 追加成功返回 true
     */
    private static boolean appendHostRow(StringBuilder csv, java.util.Set<String> seen,
                                         String hostPort, String city, String supplier) {
        if (hostPort == null) {
            return false;
        }
        String host = hostPort.trim();
        int colon = host.lastIndexOf(':');
        if (colon <= 0 || colon == host.length() - 1) {
            return false;
        }
        String ip = host.substring(0, colon).trim();
        String port = host.substring(colon + 1).trim();
        if (ip.isEmpty() || port.isEmpty()) {
            return false;
        }
        if (!seen.add(ip + ":" + port)) {
            return false;
        }
        csv.append(ip).append(',').append(port).append(',')
                .append(city).append(',').append(supplier).append('\n');
        return true;
    }

    /**
     * 去掉字段中的逗号与换行，避免破坏 CSV 列结构。
     *
     * @param raw 原始文本
     * @return 清理后的文本
     */
    private static String sanitizeCsvField(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace(',', ' ').replace('\r', ' ').replace('\n', ' ').trim();
    }

    /**
     * 按上限截断（0 表示全部）。
     *
     * @param targets 目标
     * @param limit   上限
     * @return 截断后的列表
     */
    private static List<SpeedTestTargetVO> limitTargets(List<SpeedTestTargetVO> targets, int limit) {
        if (limit <= 0 || targets.size() <= limit) {
            return targets;
        }
        return new ArrayList<>(targets.subList(0, limit));
    }

    /**
     * 解析 CSV：表头定位 ip / port / supplier / city 列，数据行映射为互联网目标。
     *
     * @param csv CSV 原文
     * @return 目标列表；空内容返回空列表
     */
    private List<SpeedTestTargetVO> parseCsv(String csv) {
        List<SpeedTestTargetVO> result = new ArrayList<>();
        if (csv == null || csv.isBlank()) {
            return result;
        }
        String[] lines = csv.split("\\r?\\n");
        if (lines.length == 0) {
            return result;
        }
        int ipCol = -1;
        int portCol = -1;
        int cityCol = -1;
        int supplierCol = -1;
        String[] header = lines[0].split(",", -1);
        for (int i = 0; i < header.length; i++) {
            String h = header[i].trim().toLowerCase(Locale.ROOT);
            switch (h) {
                case "ip" -> ipCol = i;
                case "port" -> portCol = i;
                case "city" -> cityCol = i;
                case "supplier" -> supplierCol = i;
                default -> {
                }
            }
        }
        if (ipCol < 0) {
            log.warn("互联网测速目标 CSV 缺少 ip 列，忽略全部行");
            return result;
        }
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] cols = line.split(",", -1);
            String ip = ipCol < cols.length ? cols[ipCol].trim() : "";
            if (ip.isEmpty()) {
                continue;
            }
            int port = portCol >= 0 && portCol < cols.length ? parsePort(cols[portCol]) : 8080;
            String city = cityCol >= 0 && cityCol < cols.length ? cols[cityCol].trim() : "";
            String supplier = supplierCol >= 0 && supplierCol < cols.length ? cols[supplierCol].trim() : "";
            String label = city + " · " + supplier;
            result.add(new SpeedTestTargetVO(ip, port, label, "INTERNET"));
        }
        return result;
    }

    /**
     * 解析端口，失败回退 8080（speedtest.net 节点默认端口）。
     *
     * @param raw 原始文本
     * @return 端口
     */
    private int parsePort(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 8080;
        }
    }

    /**
     * 方向名归一化：down / up，非法值回退 down。
     *
     * @param raw 原始配置值
     * @return 契约方向
     */
    private SpeedTestDirection normalizeDirection(String raw) {
        return "up".equalsIgnoreCase(raw) ? SpeedTestDirection.UP : SpeedTestDirection.DOWN;
    }

    /**
     * 模式名归一化：per-ip / total，非法值回退 per-ip。
     *
     * @param raw 原始配置值
     * @return 契约模式
     */
    private SpeedTestMode normalizeMode(String raw) {
        return "total".equalsIgnoreCase(raw) ? SpeedTestMode.TOTAL : SpeedTestMode.PER_IP;
    }

    /**
     * 方向枚举转界面口径名：down / up。
     *
     * @param direction 契约方向
     * @return 界面口径名
     */
    private String directionName(SpeedTestDirection direction) {
        return direction == SpeedTestDirection.UP ? "up" : "down";
    }

    /**
     * 模式枚举转界面口径名：per-ip / total。
     *
     * @param mode 契约模式
     * @return 界面口径名
     */
    private String modeName(SpeedTestMode mode) {
        return mode == SpeedTestMode.TOTAL ? "total" : "per-ip";
    }

    /**
     * 报告转对外视图。
     *
     * @param report 契约报告
     * @return 对外报告
     */
    private SpeedTestReportVO toReportVO(SpeedTestReport report) {
        List<SpeedTestResultVO> results = new ArrayList<>(report.results().size());
        for (SpeedTestResult r : report.results()) {
            results.add(new SpeedTestResultVO(
                    r.ip(), r.port(), r.label(), r.category(),
                    r.bitsPerSecond(), r.bitsPerSecond() / 1_000_000.0,
                    Double.isNaN(r.jitterMillis()) ? null : r.jitterMillis(),
                    r.lossPercent(),
                    r.status() == null ? "FAILED" : r.status().name(),
                    r.error()));
        }
        SpeedTestSummary s = report.summary() == null ? SpeedTestSummary.empty() : report.summary();
        SpeedTestSummaryVO summary = new SpeedTestSummaryVO(
                s.aggregateBitsPerSecond(), s.aggregateBitsPerSecond() / 1_000_000.0,
                s.averageBitsPerSecond(), s.averageBitsPerSecond() / 1_000_000.0,
                s.total(), s.success(), s.failed());
        return new SpeedTestReportVO(results, summary);
    }

    /**
     * 读取实现版本字符串，异常时返回 null。
     *
     * @param provider 实现
     * @return 版本或 null
     */
    private String safeVersion(SpeedTestProvider provider) {
        try {
            return provider.version();
        } catch (Exception e) {
            return null;
        }
    }
}