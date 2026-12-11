package com.chua.starter.account.manage.event;

import com.chua.starter.account.manage.mapper.SysAccountAkSkMapper;
import com.chua.starter.account.manage.mapper.SysAccountAppKeyMapper;
import com.chua.starter.account.manage.store.SysAccountAkSk;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * OAuth 凭据实时推送服务。
 *
 * <p>两类事件，均经 {@link AccountEventSseService} 的<b>单一广播点</b>同时投递到
 * SSE 与宿主 Socket 两条通道（前端 {@code useOAuthRealtime} 优先 socket、回退 SSE）：</p>
 * <ul>
 *   <li><b>{@code credential-changed}</b>：凭据增删改、轮换、重置额度后立即广播，
 *       前端据此静默重载列表（不闪骨架）</li>
 *   <li><b>{@code credential-stats}</b>：每 5 秒静默计算一次数据事实
 *       （总数 / 启用数 / 已过期数 / 额度用尽数 / 归属用户数 / 近 5 分钟活跃用户数），
 *       有变化才广播——这样「鉴权成功累加 callCount」也能在页面上实时反映</li>
 * </ul>
 *
 * <p><b>只广播数据事实，不复制状态机</b>：状态推导（有效 / 即将到期 / 已过期 / 额度用尽 / 停用）
 * 仍只在前端 {@code utils/credential.ts} 的 {@code badgeOf} 一处实现，避免两套口径。</p>
 *
 * @author CH
 * @since 4.0.0.63
 */
@Slf4j
@Service
public class CredentialRealtimeService {

    /**
     * 统计轮询间隔（秒）：只在数据变化时广播，无变化不产生流量
     */
    private static final long STATS_INTERVAL_SECONDS = 5L;

    /**
     * 活跃用户的判定窗口（毫秒，5 分钟）
     */
    private static final long ACTIVE_WINDOW_MS = 5 * 60 * 1000L;

    /**
     * 强制心跳间隔（毫秒）：即使数据无变化也至少这么久广播一次统计。
     *
     * <p>否则页面首次打开时若库内数据恰好无变化，订阅端永远拿不到统计快照，
     * 表现为「实时标记有了但活跃用户一直空」。</p>
     */
    private static final long STATS_FORCE_INTERVAL_MS = 10_000L;

    /**
     * AppKey 映射器
     */
    private final SysAccountAppKeyMapper appKeyMapper;

    /**
     * AK/SK 映射器
     */
    private final SysAccountAkSkMapper akSkMapper;

    /**
     * 统一事件推送（SSE + Socket 双通道）
     */
    private final AccountEventSseService eventService;

    /**
     * 上一次广播的统计签名（用于变化检测）
     */
    private final AtomicReference<String> lastSignature = new AtomicReference<>("");

    /**
     * 上一次广播统计的时刻（毫秒，用于强制心跳）
     */
    private final java.util.concurrent.atomic.AtomicLong lastStatsAt = new java.util.concurrent.atomic.AtomicLong(0L);

    /**
     * 统计线程（守护线程，宿主退出即结束）
     */
    private final ScheduledExecutorService statsExecutor = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "account-credential-stats");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * 创建服务。
     *
     * @param appKeyMapper AppKey 映射器
     * @param akSkMapper   AK/SK 映射器
     * @param eventService 统一事件推送
     */
    public CredentialRealtimeService(SysAccountAppKeyMapper appKeyMapper,
                                     SysAccountAkSkMapper akSkMapper,
                                     AccountEventSseService eventService) {
        this.appKeyMapper = appKeyMapper;
        this.akSkMapper = akSkMapper;
        this.eventService = eventService;
    }

    /**
     * 启动统计轮询。
     */
    @PostConstruct
    public void start() {
        statsExecutor.scheduleAtFixedRate(this::publishStatsIfChanged,
                STATS_INTERVAL_SECONDS, STATS_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * 停止统计轮询。
     */
    @PreDestroy
    public void stop() {
        statsExecutor.shutdownNow();
    }

    /**
     * 广播「凭据已变更」：增删改 / 轮换 / 重置额度后调用。
     *
     * <p>前端收到后静默重载列表；不携带凭据内容，避免把 Secret 之类敏感数据带上任何通道。</p>
     *
     * @param action 变更动作（{@code create} / {@code update} / {@code rotate} / {@code reset} / {@code delete}）
     */
    public void publishChanged(String action) {
        Map<String, Object> data = new LinkedHashMap<>(4);
        data.put("action", action);
        data.put("timestamp", System.currentTimeMillis());
        try {
            eventService.broadcast("credential-changed", data);
        } catch (Exception e) {
            // 实时通道故障不影响业务
            log.debug("[account] 凭据变更广播失败: action={}, error={}", action, e.getMessage());
        }
    }

    /**
     * 事务提交后再广播「凭据已变更」+ 统计快照。
     *
     * <p>必须在提交后发：前端收到事件会立即重载列表，若在提交前发，回读到的仍是旧数据，
     * 表现为「实时刷新没生效」。非事务上下文（如单测）直接发。</p>
     *
     * @param action 变更动作
     */
    public void publishChangedAfterCommit(String action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publishChanged(action);
                    publishStats();
                }
            });
        } else {
            publishChanged(action);
            publishStats();
        }
    }

    /**
     * 立即广播一次统计快照（供变更后主动推送；轮询里另有变化检测版本）。
     */
    public void publishStats() {
        try {
            Map<String, Object> stats = snapshot();
            lastSignature.set(signatureOf(stats));
            lastStatsAt.set(System.currentTimeMillis());
            eventService.broadcast("credential-stats", stats);
        } catch (Exception e) {
            log.debug("[account] 凭据统计广播失败: {}", e.getMessage());
        }
    }

    /**
     * 轮询入口：统计签名有变化、或距上次广播超过强制心跳间隔时广播。
     */
    private void publishStatsIfChanged() {
        try {
            Map<String, Object> stats = snapshot();
            String signature = signatureOf(stats);
            long now = System.currentTimeMillis();
            boolean changed = !signature.equals(lastSignature.get());
            boolean heartbeat = now - lastStatsAt.get() >= STATS_FORCE_INTERVAL_MS;
            if (!changed && !heartbeat) {
                return;
            }
            lastSignature.set(signature);
            lastStatsAt.set(now);
            eventService.broadcast("credential-stats", stats);
        } catch (Exception e) {
            // 统计失败只记日志，不打断轮询
            log.debug("[account] 凭据统计轮询失败: {}", e.getMessage());
        }
    }

    /**
     * 计算数据事实快照（不含状态推导）。
     *
     * @return 统计快照
     */
    private Map<String, Object> snapshot() {
        long now = System.currentTimeMillis();
        List<SysAccountAppKey> appKeys = appKeyMapper.selectList(null);
        List<SysAccountAkSk> akSks = akSkMapper.selectList(null);

        long total = appKeys.size() + akSks.size();
        long enabled = 0;
        long expired = 0;
        long quotaExhausted = 0;
        long callCountSum = 0;
        long lastUpdatedAt = 0L;
        Set<String> owners = new LinkedHashSet<>();
        Set<String> activeOwners = new LinkedHashSet<>();

        for (SysAccountAppKey key : appKeys) {
            enabled += key.getStatus() != null && key.getStatus() == 1 ? 1 : 0;
            expired += isExpired(key.getExpireAt(), now) ? 1 : 0;
            long limit = key.getCallLimit() == null ? 0L : key.getCallLimit();
            long used = key.getCallCount() == null ? 0L : key.getCallCount();
            quotaExhausted += limit > 0 && used >= limit ? 1 : 0;
            callCountSum += used;
            lastUpdatedAt = maxOf(lastUpdatedAt, key.getUpdatedAt());
            collectOwner(owners, key.getOwner());
            if (isActive(key.getLastUsedAt(), now)) {
                collectOwner(activeOwners, key.getOwner());
            }
        }
        for (SysAccountAkSk akSk : akSks) {
            enabled += akSk.getStatus() != null && akSk.getStatus() == 1 ? 1 : 0;
            expired += isExpired(akSk.getExpireAt(), now) ? 1 : 0;
            long limit = akSk.getCallLimit() == null ? 0L : akSk.getCallLimit();
            long used = akSk.getCallCount() == null ? 0L : akSk.getCallCount();
            quotaExhausted += limit > 0 && used >= limit ? 1 : 0;
            callCountSum += used;
            lastUpdatedAt = maxOf(lastUpdatedAt, akSk.getUpdatedAt());
            collectOwner(owners, akSk.getOwner());
            if (isActive(akSk.getLastUsedAt(), now)) {
                collectOwner(activeOwners, akSk.getOwner());
            }
        }

        Map<String, Object> stats = new LinkedHashMap<>(12);
        stats.put("total", total);
        stats.put("appKeys", appKeys.size());
        stats.put("akSks", akSks.size());
        stats.put("enabled", enabled);
        stats.put("expired", expired);
        stats.put("quotaExhausted", quotaExhausted);
        stats.put("callCountSum", callCountSum);
        stats.put("owners", owners.size());
        stats.put("activeOwners", activeOwners.size());
        stats.put("lastUpdatedAt", lastUpdatedAt);
        stats.put("timestamp", now);
        return stats;
    }

    /**
     * 变化检测签名：任一数据事实变化即改变。
     *
     * @param stats 统计快照
     * @return 签名
     */
    private String signatureOf(Map<String, Object> stats) {
        return stats.get("total") + "|" + stats.get("enabled") + "|" + stats.get("expired") + "|"
                + stats.get("quotaExhausted") + "|" + stats.get("callCountSum") + "|"
                + stats.get("owners") + "|" + stats.get("activeOwners") + "|" + stats.get("lastUpdatedAt");
    }

    /**
     * 是否已过期。
     *
     * @param expireAt 到期时间（毫秒，空或 0 = 永不过期）
     * @param now      当前时间
     * @return 已过期返回 true
     */
    private boolean isExpired(Long expireAt, long now) {
        return expireAt != null && expireAt > 0 && expireAt <= now;
    }

    /**
     * 是否在活跃窗口内。
     *
     * @param lastUsedAt 最近使用时间
     * @param now        当前时间
     * @return 活跃返回 true
     */
    private boolean isActive(Long lastUsedAt, long now) {
        return lastUsedAt != null && lastUsedAt > 0 && now - lastUsedAt <= ACTIVE_WINDOW_MS;
    }

    /**
     * 归属去重计数：空白 / {@code 0} / {@code admin} 视为部署级共享，单独占一位。
     *
     * @param owners 归属集合
     * @param owner  归属标识
     */
    private void collectOwner(Set<String> owners, String owner) {
        if (owner == null || owner.isBlank() || "0".equals(owner) || "admin".equals(owner)) {
            owners.add("shared");
        } else {
            owners.add(owner);
        }
    }

    /**
     * 取较大值（忽略 null）。
     *
     * @param current 当前值
     * @param next    候选值
     * @return 较大值
     */
    private long maxOf(long current, Long next) {
        return next != null && next > current ? next : current;
    }
}
