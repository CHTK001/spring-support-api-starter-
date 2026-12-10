package com.chua.starter.ai.support.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

/**
 * appKey 运行时读数（进程内，不持久化）。
 *
 * <p><b>为什么需要：</b>AppKey 台账里的「余额 / 已用 Token」只在调用结束后落库，
 * 一次长对话跑起来时页面上半天不动，用户看不出「这个 Key 现在正被谁用、用了多少」。
 * 这里把「当前有多少个请求在跑」「从进程启动到现在累计用了多少」放在内存里，
 * 由前端自己算实时增量。</p>
 *
 * <p><b>为什么不落库：</b>这些是过程量，不是账。落库会引入「持久化值 / 运行时值」
 * 两套真值互相打架；刷新页面回到持久化值才是可信口径（用户定版：刷新仍以持久化为主）。</p>
 *
 * <p><b>口径边界：</b>只统计本 JVM 发起过的调用（多实例部署时各实例各算各的），
 * 读数带 {@code scope=process} 如实告知前端，不冒充全局。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Component
public class AppKeyRuntimeRegistry {

    /**
     * 单个 appKey 的运行时读数。
     */
    private static final class Entry {
        /** 正在执行的调用数（进程内）。 */
        private final AtomicInteger active = new AtomicInteger();
        /** 从进程启动累计的 Token。 */
        private final LongAdder tokens = new LongAdder();
        /** 从进程启动累计的费用（元，与台账同口径）。 */
        private final LongAdder costMicros = new LongAdder();
    }

    /** appKey → 运行时读数。只在该 key 出现过调用后才有条目。 */
    private final Map<String, Entry> byAppKey = new ConcurrentHashMap<>();
    /** provider → 累计 Token（前端按提供商汇总用）。 */
    private final Map<String, LongAdder> providerTokens = new ConcurrentHashMap<>();

    /**
     * 一次调用开始：并发 +1。
     *
     * @param appKey appKey 值，为空时忽略
     */
    public void begin(String appKey) {
        if (appKey == null || appKey.isBlank()) {
            return;
        }
        entry(appKey).active.incrementAndGet();
    }

    /**
     * 一次调用结束：并发 -1（不低于 0）。
     *
     * <p>释放点可能被「完成 / 失败 / 超时 / 客户端断开」多路触发，
     * 调用方必须自己保证只释放一次；这里再做一次下限兜底，避免计数被打成负数后
     * 页面显示「-1 个请求在跑」。</p>
     *
     * @param appKey appKey 值，为空时忽略
     */
    public void end(String appKey) {
        if (appKey == null || appKey.isBlank()) {
            return;
        }
        Entry entry = byAppKey.get(appKey);
        if (entry == null) {
            return;
        }
        entry.active.updateAndGet(current -> current > 0 ? current - 1 : 0);
    }

    /**
     * 记一次调用的用量（Token 与费用）。
     *
     * <p>只在拿到真实 {@code AiUsage} 后调用：没有用量就没有读数，
     * 不按请求数去估一个 Token 出来。</p>
     *
     * @param appKey   appKey 值，可为空（后台直连未带 Key 的调用不记）
     * @param provider 提供商标识，可为空
     * @param tokens   Token 数，非正数忽略
     * @param cost     费用（元），负数按 0
     */
    public void recordUsage(String appKey, String provider, long tokens, double cost) {
        if (tokens <= 0 && cost <= 0) {
            return;
        }
        if (appKey != null && !appKey.isBlank()) {
            Entry entry = entry(appKey);
            if (tokens > 0) {
                entry.tokens.add(tokens);
            }
            if (cost > 0) {
                entry.costMicros.add(Math.round(cost * 1_000_000d));
            }
        }
        if (provider != null && !provider.isBlank() && tokens > 0) {
            providerTokens.computeIfAbsent(provider, ignored -> new LongAdder()).add(tokens);
        }
    }

    /**
     * 当前运行时快照。
     *
     * @return 按 appKey 与按 provider 的读数
     */
    public Snapshot snapshot() {
        List<KeyReading> keys = new ArrayList<>(byAppKey.size());
        byAppKey.forEach((key, entry) -> keys.add(new KeyReading(
                key,
                entry.active.get(),
                entry.tokens.sum(),
                entry.costMicros.sum() / 1_000_000d
        )));
        // 并发高的排前面，其次累计 Token 大的 —— 前端默认顺序就能看到最忙的 Key
        keys.sort((a, b) -> {
            int byActive = Integer.compare(b.active(), a.active());
            return byActive != 0 ? byActive : Long.compare(b.tokens(), a.tokens());
        });
        List<ProviderReading> providers = new ArrayList<>(providerTokens.size());
        providerTokens.forEach((provider, adder) -> providers.add(new ProviderReading(provider, adder.sum())));
        providers.sort((a, b) -> Long.compare(b.tokens(), a.tokens()));
        return new Snapshot(keys, providers, System.currentTimeMillis());
    }

    /**
     * 取（必要时创建）某个 appKey 的读数。
     *
     * @param appKey 非空 appKey
     * @return 读数条目
     */
    private Entry entry(String appKey) {
        return byAppKey.computeIfAbsent(appKey, ignored -> new Entry());
    }

    /**
     * 单个 appKey 的运行时读数。
     *
     * @param appKey appKey 值
     * @param active 进程内正在执行的调用数
     * @param tokens 从进程启动累计的 Token
     * @param cost   从进程启动累计的费用（元）
     */
    public record KeyReading(String appKey, int active, long tokens, double cost) {
    }

    /**
     * 单个 provider 的累计读数。
     *
     * @param provider 提供商标识
     * @param tokens   从进程启动累计的 Token
     */
    public record ProviderReading(String provider, long tokens) {
    }

    /**
     * 运行时快照。
     *
     * @param keys       按 appKey 的读数（并发降序）
     * @param providers  按 provider 的读数（Token 降序）
     * @param observedAt 采样时刻（毫秒）
     */
    public record Snapshot(List<KeyReading> keys, List<ProviderReading> providers, long observedAt) {
    }
}
