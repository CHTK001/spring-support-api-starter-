package com.chua.starter.server.support.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.server.support.model.HostResourceSummaryVO;
import com.chua.starter.server.support.sse.HostAssetsSseHub;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 主机资源摘要与分区增量 SSE 推送（句柄数 / inode / 进程 / 端口 / 服务 / 磁盘 / 网络）
 *
 * <p>底部状态条原先每 30 秒 GET 一次
 * {@code /ms/server/host/profile/{hostId}/summary}，现在改为服务端推送：
 * 前端在主机资产页建立唯一 SSE 连接，选中主机时调用订阅接口，服务端在
 * 订阅后立即采一次、之后按 {@code ms_server_push_config} 配置的间隔采一次，
 * 经 {@link HostAssetsSseHub} 以 {@code host-summary} 事件下发。
 * 同一台主机被多个客户端关注时只采集一次。</p>
 *
 * <p><b>推送节奏由配置决定，不是固定 30 秒</b>：开关与间隔都从
 * {@link PushConfigService} 读取（主机级优先、全局 {@code host_id=0} 兜底、
 * 间隔最小 3 秒），改动下一轮生效。本类不再持有任何硬编码间隔常量。</p>
 *
 * <p>采集走主机现有采集通道，可能耗时数秒，因此订阅时的首推放在独立线程执行，
 * 不阻塞订阅接口；采集失败时下发一份各字段为 -1 的负载，前端显示「—」，
 * 与「这台机器句柄为 0」区分开。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HostSummarySseService {

    /**
     * 摘要推送事件名
     */
    private static final String EVENT_HOST_SUMMARY = "host-summary";

    /**
     * 分区增量推送事件名
     */
    private static final String EVENT_HOST_SECTION = "host-section";

    /**
     * 资源摘要事件的分区标识
     */
    private static final String SECTION_SUMMARY = PushConfigService.SECTION_SUMMARY;

    /**
     * 分区推送单页条数（与前端分页默认页宽一致，避免推送与翻页口径分裂）
     */
    private static final int SECTION_PUSH_PAGE_SIZE = 50;

    /**
     * 连接分区推送条数：连接页一次展示全量（上限同 HostProfileService.MAX_SECTION_SIZE），
     * 推送若只带首页 50 条会把页面上的全量连接表越推越少，故与画像页取数口径保持一致。
     */
    private static final int PORTS_PUSH_PAGE_SIZE = 500;


    /**
     * 磁盘 IO 分区的有效推送间隔下限（毫秒）。
     *
     * <p>该分区走 WMI {@code Win32_PerfRawData}，冷启动实测 37 秒；按配置的 3 秒最小间隔
     * 推送会在目标机上堆起超时任务。累计计数本身也不需要在秒级刷新。</p>
     */
    private static final long DISK_IO_MIN_INTERVAL_MS = 15_000L;

    /**
     * 磁盘 IO 分区名（与 {@code HostProfileService.SECTION_DISK_IO} 一致）
     */
    private static final String SECTION_DISK_IO = "disk-io";

    private final Map<String, Long> lastSectionPushAt = new ConcurrentHashMap<>();
    private final Set<String> sectionInFlight = ConcurrentHashMap.newKeySet();

    /**
     * 取不到值时的占位（前端按 -1 显示「—」）
     */
    private static final long UNKNOWN = -1L;

    /**
     * SSE 通道
     */
    private final HostAssetsSseHub sseHub;

    /**
     * 主机画像服务（摘要采集入口）
     */
    private final HostProfileService profileService;

    /**
     * JSON 序列化
     */
    private final ObjectMapper objectMapper;

    /**
     * 统一时间轮
     */
    private final HostPushWheelService wheel;

    /**
     * 推送配置
     */
    private final PushConfigService pushConfigService;

    /**
     * 各主机上次推送时刻
     */
    private final Map<Long, Long> lastPushAt = new ConcurrentHashMap<>();

    /**
     * 客户端标识 → 关注的主机标识
     */
    private final Map<String, Long> subscriptions = new ConcurrentHashMap<>();

    /**
     * 正在采集中的主机（避免慢链路下同一台主机的采集任务堆叠）
     */
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    /**
     * 首推线程：单线程串行采集，避免同时订阅多台主机时把采集通道打满
     */
    private final ExecutorService pushExecutor = new ThreadPoolExecutor(1, 1, 0L, // 显式线程池替代 Executors 包装
            TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(1024), runnable -> {
        Thread thread = new Thread(runnable, "host-summary-sse-push");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * 订阅某台主机的资源摘要。
     *
     * @param clientId 客户端标识
     * @param hostId   主机标识
     */
    public void subscribe(String clientId, Long hostId) {
        if (clientId == null || clientId.isBlank() || hostId == null) {
            return;
        }
        subscriptions.put(clientId, hostId);
        // 首推由时间轮下一轮按配置间隔触发；这里不再单独入队，否则订阅后固定双倍采集
        // （首次推送 + 紧接着 tick 再推一次），慢链路下代价明显
    }

    /**
     * 取消该客户端的摘要订阅。
     *
     * @param clientId 客户端标识
     */
    public void unsubscribe(String clientId) {
        if (clientId != null) {
            subscriptions.remove(clientId);
        }
    }

    /**
     * 周期推送：每轮按主机去重，采集放到独立线程，避免慢链路（SSH/WinRM）把调度线程占住。
     * <p>同一台主机上一轮还没采完时跳过本轮，避免任务堆叠；同时清理已断开客户端留下的订阅。</p>
     */
    /**
     * 启动 1 秒 tick；实际推送节奏由每台主机的配置决定。
     */
    @PostConstruct
    public void startWheel() {
        wheel.scheduleAtFixedRate(this::pushTick, 1L);
    }

    public void pushTick() {
        if (subscriptions.isEmpty()) {
            return;
        }
        Map<Long, List<String>> byHost = groupByHost();
        pushSummaries(byHost);
        pushSections(byHost);
    }

    /**
     * 把「客户端 → 主机」订阅表按主机归并，并顺手清理已断开客户端的订阅。
     *
     * <p>每轮只遍历一次订阅表：此前摘要与分区两段各遍历一次，主机数上来后
     * 是 O(订阅 × 2) 的无谓重复。归并结果供两段推送共用。</p>
     *
     * @return 主机标识 → 关注该主机的客户端列表
     */
    private Map<Long, List<String>> groupByHost() {
        Map<Long, List<String>> byHost = new HashMap<>(subscriptions.size());
        for (Map.Entry<String, Long> entry : subscriptions.entrySet()) {
            if (!sseHub.isConnected(entry.getKey())) {
                subscriptions.remove(entry.getKey());
                continue;
            }
            byHost.computeIfAbsent(entry.getValue(), key -> new ArrayList<>()).add(entry.getKey());
        }
        return byHost;
    }

    /**
     * 推送资源摘要（{@code host-summary}）。
     *
     * @param byHost 主机 → 客户端列表
     */
    private void pushSummaries(Map<Long, List<String>> byHost) {
        for (Map.Entry<Long, List<String>> entry : byHost.entrySet()) {
            Long hostId = entry.getKey();
            List<String> clientIds = entry.getValue();
            if (!pushConfigService.enabled(hostId, SECTION_SUMMARY)) {
                continue;
            }
            long interval = pushConfigService.intervalMs(hostId, SECTION_SUMMARY);
            Long last = lastPushAt.get(hostId);
            long now = System.currentTimeMillis();
            if (last != null && now - last < interval) {
                continue;
            }
            lastPushAt.put(hostId, now);
            if (!inFlight.add(hostId)) {
                continue;
            }
            try {
                pushExecutor.execute(() -> {
                    try {
                        String payload = collectPayload(hostId);
                        for (String clientId : clientIds) {
                            sseHub.send(clientId, EVENT_HOST_SUMMARY, payload);
                        }
                    } finally {
                        inFlight.remove(hostId);
                    }
                });
            } catch (RuntimeException e) {
                // 队列满被拒绝时任务体不会执行，finally 也不会跑：
                // 不在这里摘掉占位，这台主机的摘要推送会永久停摆
                inFlight.remove(hostId);
                log.debug("[host-summary-sse] 摘要任务入队被拒 hostId={}: {}", hostId, e.getMessage());
            }
        }
    }

    /**
     * 推送分区增量（{@code host-section}）。
     *
     * <p>分区清单取自 {@link PushConfigService#DETAIL_SECTIONS}，与系统配置页签、
     * 推送配置同一来源，新增分区不需要改这里。</p>
     *
     * @param byHost 主机 → 客户端列表
     */
    private void pushSections(Map<Long, List<String>> byHost) {
        for (Map.Entry<Long, List<String>> entry : byHost.entrySet()) {
            Long hostId = entry.getKey();
            List<String> clientIds = entry.getValue();
            for (String section : PushConfigService.DETAIL_SECTIONS) {
                if (!pushConfigService.enabled(hostId, section)) {
                    continue;
                }
                long interval = pushConfigService.intervalMs(hostId, section);
                // 磁盘 IO 走 WMI 且是累计计数：间隔太短会让目标机首轮预热时反复超时，
                // 首轮实测 37s，因此该分区有效间隔不低于 15s（不影响用户在配置页看到的间隔值）
                if (SECTION_DISK_IO.equals(section)) {
                    interval = Math.max(interval, DISK_IO_MIN_INTERVAL_MS);
                }
                String key = hostId + ":" + section;
                Long last = lastSectionPushAt.get(key);
                long now = System.currentTimeMillis();
                if (last != null && now - last < interval) {
                    continue;
                }
                lastSectionPushAt.put(key, now);
                if (!sectionInFlight.add(key)) {
                    continue;
                }
                try {
                    pushExecutor.execute(() -> {
                        try {
                            Object data = collectSection(hostId, section);
                            // 兼容分区服务把结果序列化成字符串返回的情况：二次编码会让前端拿到 string
                            if (data instanceof String textData) {
                                try {
                                    data = objectMapper.readTree(textData);
                                } catch (Exception ignored) {
                                    // 不是 JSON 就保留原字符串
                                }
                            }
                            Map<String, Object> payload = new LinkedHashMap<>();
                            payload.put("hostId", hostId);
                            payload.put("section", section);
                            payload.put("data", data);
                            putPageFields(payload, data);
                            payload.put("collectedAt", java.time.Instant.now().toString());
                            String text = objectMapper.writeValueAsString(payload);
                            for (String clientId : clientIds) {
                                sseHub.send(clientId, EVENT_HOST_SECTION, text);
                            }
                        } catch (Exception e) {
                            log.debug("[host-section-sse] 采集失败 hostId={} section={}: {}", hostId, section, e.getMessage());
                        } finally {
                            sectionInFlight.remove(key);
                        }
                    });
                } catch (RuntimeException e) {
                    // 队列满被拒绝时任务体不会执行，finally 也不会跑：
                    // 不摘占位会让该主机该分区从此永久停推，直到进程重启
                    sectionInFlight.remove(key);
                    log.debug("[host-section-sse] 分区任务入队被拒 hostId={} section={}: {}",
                            hostId, section, e.getMessage());
                }
            }
        }
    }

    /**
     * 把分页口径补进推送负载。
     *
     * <p>推送只带首页 {@link #SECTION_PUSH_PAGE_SIZE} 条。前端在推送模式下翻页需要
     * 知道「总共有多少条、这是第几页」，否则会把首页 50 条当成全量，
     * 显示成「共 50 条」而实际有几百条。非分页分区（磁盘 / 网络）不带这些字段。</p>
     *
     * @param payload 推送负载
     * @param data    分区数据
     */
    private void putPageFields(Map<String, Object> payload, Object data) {
        if (!(data instanceof com.chua.starter.server.support.model.SectionPage<?> page)) {
            return;
        }
        payload.put("page", page.page());
        payload.put("pageSize", page.size());
        payload.put("total", page.total());
        payload.put("truncated", page.truncated());
    }

    /**
     * 采集一个分区（分页分区只推首页，避免大 payload）。
     *
     * @param hostId  主机 id
     * @param section 分区
     * @return 分区数据；失败返回 null
     */
    private Object collectSection(Long hostId, String section) {
        com.chua.common.support.lang.code.ReturnResult<?> result = switch (section) {
            case "processes" -> profileService.processes(hostId, 1, SECTION_PUSH_PAGE_SIZE, null);
            case "ports" -> profileService.ports(hostId, 1, PORTS_PUSH_PAGE_SIZE, null);
            case "services" -> profileService.services(hostId, 1, SECTION_PUSH_PAGE_SIZE, null);
            case "disks" -> profileService.disks(hostId);
            case "network" -> profileService.network(hostId);
            case "gpus" -> profileService.gpus(hostId);
            case "sensors" -> profileService.sensors(hostId);
            case "memory-modules" -> profileService.memoryModules(hostId);
            case "disk-io" -> profileService.diskIo(hostId);
            case "batteries" -> profileService.batteries(hostId);
            case "perf" -> profileService.perf(hostId);
            case "startup" -> profileService.startupItems(hostId);
            default -> null;
        };
        return result == null || !result.isOk() ? null : result.getData();
    }

    /**
     * 停服时释放首推线程。
     */
    @PreDestroy
    public void shutdown() {
        pushExecutor.shutdownNow();
    }

    /**
     * 采集并序列化一台主机的资源摘要。
     *
     * @param hostId 主机标识
     * @return JSON 文本（失败时为全 -1 负载）
     */
    private String collectPayload(Long hostId) {
        HostResourceSummaryVO summary = null;
        try {
            ReturnResult<HostResourceSummaryVO> result = profileService.summary(hostId);
            if (result != null && result.isOk()) {
                summary = result.getData();
            }
        } catch (Exception e) {
            log.debug("[host-summary-sse] 摘要采集失败 hostId={}: {}", hostId, e.getMessage());
        }
        Map<String, Object> payload = new LinkedHashMap<>(8);
        payload.put("hostId", hostId);
        payload.put("handleCount", summary == null ? UNKNOWN : summary.handleCount());
        payload.put("inodeUsed", summary == null ? UNKNOWN : summary.inodeUsed());
        payload.put("inodeTotal", summary == null ? UNKNOWN : summary.inodeTotal());
        payload.put("inodePercent", summary == null ? UNKNOWN : summary.inodePercent());
        payload.put("inodeMount", summary == null || summary.inodeMount() == null ? "" : summary.inodeMount());
        payload.put("collectedAt", summary == null || summary.collectedAt() == null ? "" : summary.collectedAt());
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.debug("[host-summary-sse] 摘要序列化失败 hostId={}: {}", hostId, e.getMessage());
            return "{\"hostId\":" + hostId + "}";
        }
    }
}
