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
import com.chua.starter.monitor.support.model.speedtest.SpeedTestCapabilityVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestReportVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestResultVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestRunRequest;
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

    private final MonitorConfigService configService;

    private final StringRedisTemplate redis;

    @Override
    public ReturnResult<SpeedTestCapabilityVO> capability() {
        SpeedTestProvider provider = NativeServices.get(SpeedTestProvider.class);
        List<SpeedTestTargetVO> lan = lanTargets();
        boolean internetEnabled = configService.getBoolean(KEY_INTERNET_ENABLED, false);
        int internetCount = internetEnabled ? resolveInternetTargets().size() : 0;
        return ReturnResult.ok(new SpeedTestCapabilityVO(
                provider != null,
                provider != null ? safeVersion(provider) : null,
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
        SpeedTestProvider provider = NativeServices.get(SpeedTestProvider.class);
        if (provider == null) {
            return ReturnResult.error("测速原生能力未装配：请安装 utils-support-native-iperf 制品后重启");
        }
        List<SpeedTestTargetVO> targets = new ArrayList<>();
        if (request != null && request.targets() != null && !request.targets().isEmpty()) {
            targets.addAll(request.targets());
        } else {
            targets.addAll(lanTargets());
        }
        boolean withInternet = request == null || request.withInternet() == null || request.withInternet();
        if (withInternet && configService.getBoolean(KEY_INTERNET_ENABLED, false)) {
            targets.addAll(resolveInternetTargets());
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
        List<SpeedTestTarget> contractTargets = new ArrayList<>(targets.size());
        for (SpeedTestTargetVO vo : targets) {
            contractTargets.add(new SpeedTestTarget(vo.ip(), vo.port(), vo.label(),
                    vo.category(), TargetType.valueOf(vo.category())));
        }
        SpeedTestReport report = provider.measure(new SpeedTestRequest(
                contractTargets, Duration.ofSeconds(duration), direction, mode, parallelism));
        return ReturnResult.ok(toReportVO(report));
    }

    /**
     * 已配置的内网目标（显式配置，缺失即空）。
     *
     * @return 内网目标列表
     */
    private List<SpeedTestTargetVO> lanTargets() {
        List<SpeedTestTargetVO> result = new ArrayList<>();
        String raw = configService.getString(KEY_LAN_TARGETS, "");
        for (String item : raw.split(",")) {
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
        String file = configService.getString(KEY_INTERNET_FILE, DEFAULT_CSV_FILE);
        String cacheKey = CACHE_KEY_INTERNET + file;
        String cached = null;
        try {
            cached = redis.opsForValue().get(cacheKey);
        } catch (Exception e) {
            log.warn("读互联网测速目标缓存失败: {}", e.getMessage());
        }
        if (cached != null && !cached.isBlank()) {
            List<SpeedTestTargetVO> parsed = parseCsv(cached);
            if (!parsed.isEmpty()) {
                return parsed;
            }
        }
        String url = "https://raw.githubusercontent.com/spiritLHLS/speedtest.net-CN-ID/main/" + file;
        String body;
        try {
            body = ChannelHttp.getJson(url, null, CSV_TIMEOUT);
        } catch (Exception e) {
            log.warn("拉取互联网测速目标 CSV 失败: {}", e.getMessage());
            return List.of();
        }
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
        return targets;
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