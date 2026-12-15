package com.chua.starter.ai.support.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.starter.ai.support.entity.SysAiServiceAccessLog;
import com.chua.starter.ai.support.entity.SysAiServiceInstance;
import com.chua.starter.ai.support.mapper.SysAiServiceAccessLogMapper;
import com.chua.starter.ai.support.mapper.SysAiServiceInstanceMapper;
import com.chua.starter.ai.support.service.RuntimeLogService;
import com.chua.starter.ai.support.service.ServiceInstanceManager;
import com.chua.starter.ai.support.util.AiUserContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 对外服务管理控制器。
 *
 * <p>负责聚合 ChatClient 对外服务实例的管理（多端口、启停、协议开关、访问日志）。
 * 真正的 OpenAI / Claude / Gemini 协议面运行在每个实例独立绑定的端口上（见
 * {@link ServiceInstanceManager}），不在主端口重复暴露协议端点；鉴权凭证统一是 AppKey。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ServiceApiController {

    /**
     * 端口卡统计窗口（小时）。{@code listInstances} 的默认值，页面可覆盖。
     */
    private static final int DEFAULT_STATS_WINDOW_HOURS = 24;

    /**
     * 端口卡折线的桶数：窗口再长也画 24 个点。
     */
    private static final int SPARK_BUCKETS = 24;

    private final SysAiServiceInstanceMapper instanceMapper;
    private final SysAiServiceAccessLogMapper accessLogMapper;
    private final ServiceInstanceManager instanceManager;
    private final RuntimeLogService runtimeLogService;

    /** 独立协议端口对外主机名；留空使用管理接口收到的主机名。 */
    @Value("${plugin.ai.service.advertised-host:}")
    private String advertisedHost;

    /**
     * 应用就绪后恢复启用的服务实例（默认低优先级，晚于注册中心初始化）。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverOnReady() {
        try {
            instanceManager.recoverInstances();
        } catch (Exception e) {
            log.error("[ServiceApi] 启动恢复服务实例失败: {}", e.getMessage(), e);
        }
    }

    // ==================== 实例管理（admin） ====================

    /**
     * 列出全部对外服务实例及其运行状态。
     *
     * @param hours 统计窗口小时数（1-720，默认 24，越界自动收敛）
     * @param request 管理接口请求，用于确定服务端对外主机名
     * @return 服务实例列表响应（instances + statsWindowHours）
     */
    @GetMapping("/v2/service/instances")
    public Map<String, Object> listInstances(
            @RequestParam(defaultValue = "" + DEFAULT_STATS_WINDOW_HOURS) int hours,
            HttpServletRequest request) {
        int windowHours = Math.min(Math.max(hours, 1), 720);
        List<SysAiServiceInstance> list = instanceMapper.selectList(null);
        Map<String, SysAiServiceAccessLogMapper.InstanceStatRow> stats = loadInstanceStats(windowHours);
        Map<String, long[]> series = loadInstanceSeries(windowHours);
        Map<String, Long> p95 = loadInstanceP95(windowHours);
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysAiServiceInstance i : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("instanceId", i.getInstanceId());
            m.put("instanceName", i.getInstanceName());
            m.put("port", i.getPort());
            String host = advertisedHost == null || advertisedHost.isBlank()
                    ? request.getServerName() : advertisedHost.trim();
            m.put("endpoint", UriComponentsBuilder.newInstance().scheme("http")
                    .host(host).port(i.getPort()).path("/v1").build().toUriString());
            m.put("enabled", i.getEnabled());
            m.put("running", instanceManager.isRunning(i.getInstanceId()));
            // 端点级开关（一个接口一个开关）：null 视为开启，与运行期判定同口径
            m.put("chatEnabled", i.getChatEnabled());
            m.put("responsesEnabled", i.getResponsesEnabled());
            m.put("claudeEnabled", i.getClaudeEnabled());
            m.put("systemoneEnabled", i.getSystemoneEnabled());
            m.put("geminiEnabled", i.getGeminiEnabled());
            m.put("modelsEnabled", i.getModelsEnabled());
            m.put("pricingEnabled", i.getPricingEnabled());
            m.put("recordUsage", i.getRecordUsage());
            // 端口卡上的四个读数：来自访问日志按 instance_id 的聚合，不做任何猜测
            SysAiServiceAccessLogMapper.InstanceStatRow stat = stats.get(i.getInstanceId());
            long calls = stat == null || stat.calls() == null ? 0L : stat.calls();
            long ok = stat == null || stat.successCalls() == null ? 0L : stat.successCalls();
            m.put("calls", calls);
            m.put("successCalls", ok);
            m.put("errors", Math.max(calls - ok, 0L));
            m.put("tokens", stat == null || stat.tokens() == null ? 0L : stat.tokens());
            m.put("avgLatencyMs", stat == null || stat.avgLatencyMs() == null
                    ? null : Math.round(stat.avgLatencyMs()));
            m.put("lastAt", stat == null ? null : toMillis(stat.lastAt()));
            long[] spark = series.get(i.getInstanceId());
            m.put("spark", spark == null ? new long[SPARK_BUCKETS] : spark);
            m.put("p95Ms", p95.get(i.getInstanceId()));
            result.add(m);
        }
        Map<String, Object> response = new LinkedHashMap<>(4);
        response.put("instances", result);
        response.put("statsWindowHours", windowHours);
        return response;
    }

    /**
     * 本地时间 → 毫秒时间戳（前端按毫秒比较新旧）。
     *
     * @param time 本地时间，可为 null
     * @return 毫秒时间戳；{@code null} 原样返回
     */
    private static Long toMillis(LocalDateTime time) {
        return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /**
     * 读取「近 windowHours 小时」的实例聚合。
     *
     * <p>统计失败不能把实例列表打挂：日志表结构异常时返回空表，页面退化成
     * 「只有端口和状态」而不是整块空白。</p>
     *
     * @param windowHours 统计窗口小时数
     * @return instanceId → 聚合行
     */
    private Map<String, SysAiServiceAccessLogMapper.InstanceStatRow> loadInstanceStats(int windowHours) {
        try {
            List<SysAiServiceAccessLogMapper.InstanceStatRow> rows =
                    accessLogMapper.selectInstanceStats(LocalDateTime.now().minusHours(windowHours));
            Map<String, SysAiServiceAccessLogMapper.InstanceStatRow> map = new HashMap<>(Math.max(rows.size(), 4));
            for (SysAiServiceAccessLogMapper.InstanceStatRow row : rows) {
                if (row.instanceId() != null && !row.instanceId().isBlank()) {
                    map.put(row.instanceId(), row);
                }
            }
            return map;
        } catch (Exception e) {
            log.warn("[ServiceApi] 读取实例统计失败，列表仅返回状态: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 读取实例请求量分桶序列（固定 {@link #SPARK_BUCKETS} 个桶）。
     *
     * @param windowHours 统计窗口（小时）
     * @return instanceId → 长度固定的桶数组；没有样本的实例不在 Map 里
     */
    private Map<String, long[]> loadInstanceSeries(int windowHours) {
        try {
            int bucketMinutes = Math.max(1, (int) Math.round(windowHours * 60.0 / SPARK_BUCKETS));
            List<SysAiServiceAccessLogMapper.InstanceSeriesRow> rows = accessLogMapper.selectInstanceSeries(
                    LocalDateTime.now().minusHours(windowHours), bucketMinutes);
            Map<String, long[]> map = new HashMap<>(Math.max(rows.size(), 4));
            for (SysAiServiceAccessLogMapper.InstanceSeriesRow row : rows) {
                if (row.instanceId() == null || row.bucket() == null) {
                    continue;
                }
                long[] buckets = map.computeIfAbsent(row.instanceId(), k -> new long[SPARK_BUCKETS]);
                int index = row.bucket();
                if (index >= 0 && index < SPARK_BUCKETS) {
                    buckets[index] += row.calls() == null ? 0L : row.calls();
                }
            }
            return map;
        } catch (Exception e) {
            log.warn("[ServiceApi] 读取实例请求序列失败，折线退化为空: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 读取实例 P95 耗时。
     *
     * @param windowHours 统计窗口（小时）
     * @return instanceId → P95 毫秒；没有可用样本的实例不在 Map 里
     */
    private Map<String, Long> loadInstanceP95(int windowHours) {
        try {
            List<SysAiServiceAccessLogMapper.InstanceP95Row> rows =
                    accessLogMapper.selectInstanceP95(LocalDateTime.now().minusHours(windowHours));
            Map<String, Long> map = new HashMap<>(Math.max(rows.size(), 4));
            for (SysAiServiceAccessLogMapper.InstanceP95Row row : rows) {
                if (row.instanceId() != null && row.p95Ms() != null) {
                    map.put(row.instanceId(), row.p95Ms());
                }
            }
            return map;
        } catch (Exception e) {
            log.warn("[ServiceApi] 读取实例 P95 失败，性能列显示为空: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 创建对外服务实例。
     *
     * @param body 实例名称、端口、端点开关和用量记录配置
     * @return 新建实例信息
     */
    @PostMapping("/v2/service/instances")
    public Map<String, Object> createInstance(@RequestBody Map<String, Object> body) {
        SysAiServiceInstance inst = new SysAiServiceInstance();
        inst.setInstanceId(UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        inst.setInstanceName(String.valueOf(body.getOrDefault("name", "新实例")));
        inst.setPort(Integer.valueOf(String.valueOf(body.getOrDefault("port", 8790))));
        inst.setEnabled(0);
        // 端点级开关；请求体缺省时按「开」处理（与运行期 null=开启同口径）
        inst.setChatEnabled(switchOf(body, "chat"));
        inst.setResponsesEnabled(switchOf(body, "responses"));
        inst.setClaudeEnabled(switchOf(body, "claude"));
        inst.setSystemoneEnabled(switchOf(body, "systemone"));
        inst.setGeminiEnabled(switchOf(body, "gemini"));
        inst.setModelsEnabled(switchOf(body, "models"));
        inst.setPricingEnabled(switchOf(body, "pricing"));
        inst.setRecordUsage(Boolean.TRUE.equals(body.getOrDefault("recordUsage", true)) ? 1 : 0);
        inst.setUserId(AiUserContext.currentUserId());
        instanceMapper.insert(inst);
        return Map.of("ok", true, "instance", inst);
    }

    /**
     * 读取端点开关：缺省为 1（开），显式传 false 才关。
     *
     * @param body 请求体
     * @param key  端点键（chat/responses/claude/systemone/gemini/models/pricing）
     * @return 1 开 / 0 关
     */
    private static Integer switchOf(Map<String, Object> body, String key) {
        Object v = body == null ? null : body.get(key);
        if (v == null) {
            return 1;
        }
        if (v instanceof Boolean b) {
            return b ? 1 : 0;
        }
        String s = String.valueOf(v).trim();
        return "false".equalsIgnoreCase(s) || "0".equals(s) ? 0 : 1;
    }

    /**
     * 更新指定实例的端点开关（运行中立即生效，无需重启实例）。
     *
     * @param id   服务实例标识
     * @param body 需要变更的开关（chat/responses/claude/systemone/gemini/models/pricing）
     * @return 更新后的开关快照
     */
    @PutMapping("/v2/service/instances/{id}")
    public Map<String, Object> updateInstance(@PathVariable String id,
                                              @RequestBody Map<String, Object> body) {
        SysAiServiceInstance inst = instanceMapper.selectById(id);
        if (inst == null) {
            return Map.of("ok", false, "error", "实例不存在");
        }
        if (body == null) {
            return Map.of("ok", false, "error", "请求体为空");
        }
        // 只改传了的键：未传保持原值，避免整表覆盖把别处刚改的开关打回默认
        if (body.containsKey("chat")) {
            inst.setChatEnabled(switchOf(body, "chat"));
        }
        if (body.containsKey("responses")) {
            inst.setResponsesEnabled(switchOf(body, "responses"));
        }
        if (body.containsKey("claude")) {
            inst.setClaudeEnabled(switchOf(body, "claude"));
        }
        if (body.containsKey("systemone")) {
            inst.setSystemoneEnabled(switchOf(body, "systemone"));
        }
        if (body.containsKey("gemini")) {
            inst.setGeminiEnabled(switchOf(body, "gemini"));
        }
        if (body.containsKey("models")) {
            inst.setModelsEnabled(switchOf(body, "models"));
        }
        if (body.containsKey("pricing")) {
            inst.setPricingEnabled(switchOf(body, "pricing"));
        }
        instanceMapper.updateById(inst);
        return Map.of("ok", true, "instance", inst);
    }

    /**
     * 启动指定对外服务实例。
     *
     * @param id 服务实例标识
     * @return 启动结果
     */
    @PostMapping("/v2/service/instances/{id}/start")
    public Map<String, Object> startInstance(@PathVariable String id) {
        SysAiServiceInstance inst = instanceMapper.selectById(id);
        if (inst == null) {
            return Map.of("ok", false, "error", "实例不存在");
        }
        boolean ok = instanceManager.startInstance(inst);
        if (ok) {
            inst.setEnabled(1);
            instanceMapper.updateById(inst);
        }
        return Map.of("ok", ok);
    }

    /**
     * 停止指定对外服务实例。
     *
     * @param id 服务实例标识
     * @return 停止结果
     */
    @PostMapping("/v2/service/instances/{id}/stop")
    public Map<String, Object> stopInstance(@PathVariable String id) {
        SysAiServiceInstance inst = instanceMapper.selectById(id);
        instanceManager.stopInstance(id);
        if (inst != null) {
            inst.setEnabled(0);
            instanceMapper.updateById(inst);
        }
        return Map.of("ok", true);
    }

    /**
     * 连通测试：对该实例已启用的端点发一次真实探测请求。
     *
     * <p>只判「端口是否在听、端点是否可达」，不伪造上游模型结论：
     * 优先已启用的模型清单端点，返回 HTTP 状态码与耗时；未运行或连接失败
     * 明确回 {@code ok:false} 与可读错误，前端据此提示排查。</p>
     *
     * @param id 服务实例标识
     * @return 探测结果（ok/status/latencyMs/endpoint/error）
     */
    @PostMapping("/v2/service/instances/{id}/test")
    public Map<String, Object> testInstance(@PathVariable String id) {
        SysAiServiceInstance inst = instanceMapper.selectById(id);
        if (inst == null) {
            return Map.of("ok", false, "error", "实例不存在");
        }
        Map<String, Object> result = new LinkedHashMap<>(6);
        result.put("instanceId", id);
        result.put("port", inst.getPort());
        if (!instanceManager.isRunning(id)) {
            result.put("ok", false);
            result.put("error", "实例未运行，请先启动");
            return result;
        }
        String path = pickProbePath(inst);
        long started = System.nanoTime();
        String endpoint = "http://127.0.0.1:" + inst.getPort() + path;
        result.put("endpoint", endpoint);
        try {
            if (path != null && path.startsWith("/v1/models")) {
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(3))
                        .build();
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(java.net.URI.create(endpoint))
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                result.put("status", response.statusCode());
                result.put("ok", response.statusCode() < 500);
                if (response.statusCode() >= 500) {
                    result.put("error", "上游端点返回 HTTP " + response.statusCode());
                }
            } else {
                try (Socket socket = new Socket()) {
                    socket.connect(new InetSocketAddress("127.0.0.1", inst.getPort()), 3000);
                    result.put("ok", true);
                    result.put("status", 0);
                }
            }
        } catch (Exception e) {
            result.put("ok", false);
            result.put("error", "连接失败：" + e.getMessage());
        } finally {
            result.put("latencyMs", (System.nanoTime() - started) / 1_000_000);
        }
        return result;
    }

    /**
     * 选探测路径：优先已启用的模型清单，没有则回落裸端口探测。
     *
     * @param inst 服务实例
     * @return 探测路径或 null（仅端口探测）
     */
    private static String pickProbePath(SysAiServiceInstance inst) {
        Integer models = inst.getModelsEnabled();
        if (models == null || models == 1) {
            return "/v1/models";
        }
        Integer pricing = inst.getPricingEnabled();
        if (pricing != null && pricing == 1) {
            return "/v1/pricing";
        }
        return null;
    }

    /**
     * 删除已停止的对外服务实例及其关联数据。
     *
     * @param id 服务实例标识
     * @return 删除结果
     */
    @DeleteMapping("/v2/service/instances/{id}")
    public Map<String, Object> deleteInstance(@PathVariable String id) {
        SysAiServiceInstance inst = instanceMapper.selectById(id);
        if (inst == null) {
            return Map.of("ok", false, "error", "实例不存在");
        }
        // 必须先停止（运行中或仍处于启用态）才能删除，防止误删对外服务
        if (instanceManager.isRunning(id)
                || (inst.getEnabled() != null && inst.getEnabled() == 1)) {
            return Map.of("ok", false, "error", "请先停止该服务实例，再删除");
        }
        // 清理关联的访问日志，避免孤儿数据
        accessLogMapper.delete(new LambdaQueryWrapper<SysAiServiceAccessLog>()
                .eq(SysAiServiceAccessLog::getInstanceId, id));
        instanceManager.stopInstance(id);
        instanceMapper.deleteById(id);
        return Map.of("ok", true);
    }

    // ==================== 网关提示词（admin） ====================

    /**
     * 读取服务实例网关提示词。
     *
     * @return 提示词正文（未配置时为空串）
     */
    @GetMapping("/v2/service/gateway-prompt")
    public Map<String, Object> getGatewayPrompt() {
        if (!AiUserContext.isAdmin()) {
            return Map.of("ok", false, "error", "无权限：仅管理员可查看网关提示词");
        }
        return Map.of("ok", true, "prompt", instanceManager.gatewayPrompt());
    }

    /**
     * 保存服务实例网关提示词：所有经实例转发的请求都会追加这段 system 提示词。
     *
     * <p>保存后运行中的实例在下一次请求即生效，不需要重启实例。</p>
     *
     * @param body 请求体，键 {@code prompt} 为提示词正文（空串表示关闭注入）
     * @return 保存结果
     */
    @PutMapping("/v2/service/gateway-prompt")
    public Map<String, Object> saveGatewayPrompt(@RequestBody Map<String, Object> body) {
        if (!AiUserContext.isAdmin()) {
            return Map.of("ok", false, "error", "无权限：仅管理员可修改网关提示词");
        }
        Object raw = body == null ? null : body.get("prompt");
        instanceManager.saveGatewayPrompt(raw == null ? "" : String.valueOf(raw));
        return Map.of("ok", true);
    }

    // ==================== 访问日志（admin） ====================

    /**
     * 查询服务访问日志。
     *
     * @param instanceId 服务实例标识，为空时不限定实例
     * @param limit      返回记录数上限
     * @param hours      统计窗口小时数（1-720，默认 24）
     * @param onlyFailed 是否只看失败（status &gt;= 400）
     * @return 访问日志列表响应（logs + windowHours）
     */
    @GetMapping("/v2/service/logs")
    public Map<String, Object> listLogs(@RequestParam(required = false) String instanceId,
                                        @RequestParam(defaultValue = "20") int limit,
                                        @RequestParam(defaultValue = "24") int hours,
                                        @RequestParam(defaultValue = "false") boolean onlyFailed) {
        LambdaQueryWrapper<SysAiServiceAccessLog> wrapper = new LambdaQueryWrapper<>();
        // 空串等于「不限定实例」：前端下拉的「全部实例」value 是 ''，
        // 若照旧 eq(instance_id, '') 会一条都查不到（历史缺陷）。
        if (instanceId != null && !instanceId.isBlank()) {
            wrapper.eq(SysAiServiceAccessLog::getInstanceId, instanceId);
        }
        int windowHours = Math.min(Math.max(hours, 1), 720);
        wrapper.ge(SysAiServiceAccessLog::getCreateTime, LocalDateTime.now().minusHours(windowHours));
        if (onlyFailed) {
            wrapper.ge(SysAiServiceAccessLog::getStatus, 400);
        }
        int size = Math.min(Math.max(limit, 1), 500);
        wrapper.orderByDesc(SysAiServiceAccessLog::getCreateTime).last("LIMIT " + size);
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("logs", accessLogMapper.selectList(wrapper));
        result.put("windowHours", windowHours);
        return result;
    }

    // ==================== 运行日志 / 系统日志（admin） ====================

    /**
     * 读取当前后端进程的运行日志（tail），用于在服务配置页排查卡住 / 报错。
     *
     * @param source out=标准输出（默认），err=标准错误
     * @param lines  返回的最大行数
     * @return 运行日志结果（path/exists/lastModified/truncated/lines）
     */
    @GetMapping("/v2/service/runtime-logs")
    public Map<String, Object> runtimeLogs(@RequestParam(defaultValue = "out") String source,
                                           @RequestParam(defaultValue = "300") int lines) {
        if (!AiUserContext.isAdmin()) {
            return Map.of("ok", false, "error", "无权限：仅管理员可查看运行日志");
        }
        RuntimeLogService.TailResult result = runtimeLogService.tail(source, lines);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("path", result.path());
        m.put("exists", result.exists());
        m.put("lastModified", result.lastModified());
        m.put("truncated", result.truncated());
        List<Map<String, Object>> lineList = new ArrayList<>();
        for (RuntimeLogService.LogLine l : result.lines()) {
            Map<String, Object> lm = new LinkedHashMap<>();
            lm.put("raw", l.raw());
            lm.put("level", l.level());
            lineList.add(lm);
        }
        m.put("lines", lineList);
        return m;
    }
}
