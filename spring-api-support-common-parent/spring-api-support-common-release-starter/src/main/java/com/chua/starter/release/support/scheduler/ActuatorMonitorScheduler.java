package com.chua.starter.release.support.scheduler;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.release.support.service.ReleaseService;
import com.chua.starter.release.support.sse.ReleaseSseHub;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 发布项目的 Actuator 定时采集调度器。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActuatorMonitorScheduler {
    private final ReleaseService releaseService;
    private final ReleaseSseHub sseHub;
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
    private static final ExecutorService VIRTUAL_EXECUTOR =
            Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("release-actuator-monitor-").factory());
    private static final Set<Long> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final Map<Long, Long> NEXT_AT = new ConcurrentHashMap<>();
    private static final long DEFAULT_INTERVAL_SECONDS = 30L;

    @Scheduled(fixedDelay = 5000L)
    public void tick() {
        try {
            List<Map<String, Object>> monitors = releaseService.listActuatorMonitors();
            if (monitors.isEmpty()) { NEXT_AT.clear(); return; }
            long now = System.currentTimeMillis();
            Set<Long> configured = new HashSet<>();
            for (Map<String, Object> monitor : monitors) {
                Long projectId = toLong(monitor.get("projectId"));
                if (projectId == null) continue;
                configured.add(projectId);
                long interval = (toLong(monitor.get("intervalSeconds")) == null
                        ? DEFAULT_INTERVAL_SECONDS : toLong(monitor.get("intervalSeconds"))) * 1000L;
                if (now < NEXT_AT.getOrDefault(projectId, now)) continue;
                NEXT_AT.put(projectId, now + interval);
                if (IN_FLIGHT.add(projectId)) CompletableFuture.runAsync(() -> collect(projectId), VIRTUAL_EXECUTOR);
            }
            NEXT_AT.keySet().retainAll(configured);
        } catch (Exception e) { log.warn("[release-actuator] 扫描异常: {}", e.getMessage()); }
    }

    private void collect(Long projectId) {
        try {
            ReturnResult<Map<String, Object>> result = releaseService.probeProjectEndpoints(projectId);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("projectId", projectId);
            payload.put("at", System.currentTimeMillis());
            if (result != null && result.isOk() && result.getData() != null) payload.putAll(result.getData());
            else payload.put("message", result == null ? "端点探测失败" : result.getMsg());
            sseHub.broadcast(ReleaseSseHub.EVENT_PROJECT_ENDPOINTS, JSON.writeValueAsString(payload));
        } catch (Exception e) { log.debug("[release-actuator] 采集失败 projectId={}: {}", projectId, e.getMessage()); }
        finally { IN_FLIGHT.remove(projectId); }
    }

    private Long toLong(Object raw) {
        if (raw == null) return null;
        try { return Long.valueOf(String.valueOf(raw).trim()); }
        catch (NumberFormatException e) { return null; }
    }
}
