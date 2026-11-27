// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.system.support.restful;

import com.chua.starter.system.pojo.restful.RestfulApiStatsVO;
import com.chua.starter.system.pojo.restful.RestfulIpCountVO;
import com.chua.starter.system.pojo.restful.RestfulStatsSummaryVO;
import com.chua.starter.system.pojo.restful.RestfulTopIpVO;
import com.chua.starter.system.pojo.restful.RestfulTopUrlVO;
import com.chua.starter.system.pojo.restful.RestfulTrendPointVO;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import com.chua.common.support.utils.StringUtils;

/**
 * RESTful 实时请求统计（内存环形缓冲，方案 A 旁路采集）。
 * <p>
 * 按秒聚合请求数 / 成功失败 / 耗时，保留最近 60 个点供监控大盘趋势图使用；
 * 同时维护 URL 级累计计数供 Top 接口列表展示。不落库、不依赖 report-client。
 * </p>
 *
 * @since 4.0.0.42
 * @author CH
 */
public final class RestfulStatsCollector {

    /**
     * 单例
     */
    private static final RestfulStatsCollector INSTANCE = new RestfulStatsCollector();

    /**
     * 趋势点保留秒数
     */
    private static final int MAX_POINTS = 60;

    /**
     * Top URL 数量上限
     */
    private static final int TOP_URL_LIMIT = 20;

    /**
     * IP 排行数量上限
     */
    private static final int IP_RANK_LIMIT = 20;

    /**
     * 单个 URL 最多记录的不同来源 IP 数
     *
     * <p>无界会让 {@code UrlAccum.ipCounts} 随扫描型接口（每个 id 一个 URL）无限膨胀，
     * 故设上限；已在上限内的 IP 继续累加，只是不再引入新 IP。</p>
     */
    private static final int URL_IP_LIMIT = 10;

    /**
     * 趋势点内单个秒点最多输出的 IP 明细数
     */
    private static final int TREND_IP_LIMIT = 8;

    /**
     * IP 累计统计 Key: 来源 IP
     */
    private final ConcurrentHashMap<String, IpAccum> ipAccums = new ConcurrentHashMap<>();

    /**
     * 秒级趋势点（队首最旧）
     */
    private final Deque<SecondPoint> points = new ArrayDeque<>();

    /**
     * URL 累计统计 Key: METHOD + " " + url
     */
    private final ConcurrentHashMap<String, UrlAccum> urlAccums = new ConcurrentHashMap<>();

    /**
     * 当前秒内累计
     */
    private volatile SecondPoint current = new SecondPoint(System.currentTimeMillis() / 1000L);

    /**
     * 进程内总请求数
     */
    private final AtomicLong totalRequests = new AtomicLong();

    /**
     * 进程内成功数
     */
    private final AtomicLong totalSuccess = new AtomicLong();

    /**
     * 进程内失败数
     */
    private final AtomicLong totalFail = new AtomicLong();

    /**
     * 进程内总耗时 ms
     */
    private final AtomicLong totalDurationMs = new AtomicLong();

    private RestfulStatsCollector() {
    }

    /**
     * 获取单例
     *
     * @return collector
     */
    public static RestfulStatsCollector getInstance() {
        return INSTANCE;
    }

    /**
     * 记录一次请求完成
     *
     * @param url      归一化 URL
     * @param method   HTTP 方法
     * @param duration 耗时 ms
     * @param success  是否成功
     */
    public void record(String url, String method, long duration, boolean success) {
        record(url, method, duration, success, null);
    }

    /**
     * 记录一次请求完成（带来源 IP）
     *
     * <p>{@code ip} 会同时进入三处统计：秒级点的本秒 IP 明细（供趋势图下钻）、
     * URL 维度的来源 IP 计数（受 {@link #URL_IP_LIMIT} 限制）、以及全局 IP 排行累计。
     * {@code ip} 为空时只统计前两者的 URL/总量，不产生排行数据。</p>
     *
     * @param url      归一化 URL
     * @param method   HTTP 方法
     * @param duration 耗时 ms
     * @param success  是否成功
     * @param ip       来源 IP，可为空
     */
    public void record(String url, String method, long duration, boolean success, String ip) {
        if (StringUtils.isEmpty(url)) {
            return;
        }
        String m = StringUtils.isEmpty(method) ? "GET" : method;
        String clientIp = StringUtils.isEmpty(ip) ? null : ip;
        long second = System.currentTimeMillis() / 1000L;

        synchronized (this) {
            SecondPoint c = this.current;
            if (c.second != second) {
                points.addLast(c);
                while (points.size() > MAX_POINTS) {
                    points.removeFirst();
                }
                this.current = new SecondPoint(second);
                c = this.current;
            }
            c.count++;
            c.durationSum += Math.max(0, duration);
            if (success) {
                c.success++;
            } else {
                c.fail++;
            }
            if (clientIp != null) {
                c.recordIp(clientIp);
            }
        }

        totalRequests.incrementAndGet();
        totalDurationMs.addAndGet(Math.max(0, duration));
        if (success) {
            totalSuccess.incrementAndGet();
        } else {
            totalFail.incrementAndGet();
        }

        String key = m + " " + url;
        urlAccums.computeIfAbsent(key, k -> new UrlAccum(url, m)).record(duration, success, clientIp, URL_IP_LIMIT);
        if (clientIp != null) {
            ipAccums.computeIfAbsent(clientIp, IpAccum::new).record(url, duration, success);
        }
    }

    /**
     * 快照：最近趋势点 + 汇总 + Top URL（不重置累计）
     *
     * @return RestfulStatsVO 视图 Map
     */
    public RestfulApiStatsVO snapshot() {
        List<RestfulTrendPointVO> trend;
        long windowCount;
        long windowSuccess;
        long windowFail;
        long windowDuration;

        synchronized (this) {
            trend = new ArrayList<>(points.size() + 1);
            for (SecondPoint p : points) {
                if (p.count <= 0) {
                    continue;
                }
                trend.add(toTrendRow(p));
            }
            SecondPoint c = this.current;
            if (c.count > 0) {
                trend.add(toTrendRow(c));
            }

            long wc = 0, ws = 0, wf = 0, wd = 0;
            for (SecondPoint p : points) {
                wc += p.count;
                ws += p.success;
                wf += p.fail;
                wd += p.durationSum;
            }
            wc += c.count;
            ws += c.success;
            wf += c.fail;
            wd += c.durationSum;
            windowCount = wc;
            windowSuccess = ws;
            windowFail = wf;
            windowDuration = wd;
        }

        List<RestfulTopUrlVO> topUrls = new ArrayList<>();
        for (Map.Entry<String, UrlAccum> e : urlAccums.entrySet()) {
            UrlAccum a = e.getValue();
            topUrls.add(new RestfulTopUrlVO(
                    e.getKey(), a.url, a.method,
                    a.count.get(), a.success.get(), a.fail.get(),
                    a.count.get() > 0 ? a.durationMs.get() / a.count.get() : 0,
                    topIps(a.ipCounts, URL_IP_LIMIT)));
        }
        topUrls.sort((x, y) -> Long.compare(y.count(), x.count()));
        if (topUrls.size() > TOP_URL_LIMIT) {
            topUrls = new ArrayList<>(topUrls.subList(0, TOP_URL_LIMIT));
        }

        // IP 排行（按请求数）
        List<RestfulTopIpVO> topIps = new ArrayList<>();
        for (IpAccum a : ipAccums.values()) {
            PendingRow first = topOne(a.urls);
            topIps.add(new RestfulTopIpVO(
                    a.ip, a.count.get(), a.success.get(), a.fail.get(),
                    a.count.get() > 0 ? a.durationMs.get() / a.count.get() : 0,
                    a.lastTime, first == null ? "" : first.key));
        }
        topIps.sort((x, y) -> Long.compare(y.count(), x.count()));
        if (topIps.size() > IP_RANK_LIMIT) {
            topIps = new ArrayList<>(topIps.subList(0, IP_RANK_LIMIT));
        }

        RestfulStatsSummaryVO summary = new RestfulStatsSummaryVO(
                totalRequests.get(), totalSuccess.get(), totalFail.get(),
                totalRequests.get() > 0 ? totalDurationMs.get() / totalRequests.get() : 0,
                windowCount, windowSuccess, windowFail,
                windowCount > 0 ? windowDuration / windowCount : 0,
                windowCount);

        return new RestfulApiStatsVO(trend, summary, topUrls, topIps);
    }

    /**
     * 秒级点 → 趋势行（含本秒各 IP 请求数）。
     *
     * @param p 秒级点
     * @return 趋势行
     */
    private RestfulTrendPointVO toTrendRow(SecondPoint p) {
        // 本秒 IP 明细（按次数降序，最多 TREND_IP_LIMIT 个）
        List<RestfulIpCountVO> ipRows = new ArrayList<>(p.ipCounts.size());
        for (Map.Entry<String, Integer> e : p.ipCounts.entrySet()) {
            ipRows.add(new RestfulIpCountVO(e.getKey(), e.getValue()));
        }
        ipRows.sort((x, y) -> Long.compare(y.count(), x.count()));
        return new RestfulTrendPointVO(p.second, p.count, p.success, p.fail,
                p.count > 0 ? p.durationSum / p.count : 0,
                p.count,
                ipRows.size() > TREND_IP_LIMIT ? new ArrayList<>(ipRows.subList(0, TREND_IP_LIMIT)) : ipRows);
    }

    /**
     * 计数器 Map → Top N 列表（按次数降序）。
     *
     * @param src   来源计数器
     * @param limit 最大条数
     * @return Top N 列表
     */
    private List<RestfulIpCountVO> topIps(ConcurrentHashMap<String, AtomicLong> src, int limit) {
        List<RestfulIpCountVO> list = new ArrayList<>(src.size());
        src.forEach((ip, n) -> list.add(new RestfulIpCountVO(ip, n.get())));
        list.sort((x, y) -> Long.compare(y.count(), x.count()));
        return list.size() > limit ? new ArrayList<>(list.subList(0, limit)) : list;
    }

    /**
     * 取计数器中次数最大的项。
     *
     * @param src 来源计数器
     * @return 次数最大的项；空表返回 null
     */
    private PendingRow topOne(ConcurrentHashMap<String, AtomicLong> src) {
        PendingRow best = null;
        for (Map.Entry<String, AtomicLong> e : src.entrySet()) {
            if (best == null || e.getValue().get() > best.count) {
                best = new PendingRow(e.getKey(), e.getValue().get());
            }
        }
        return best;
    }

    /** 计数项 */
    private static final class PendingRow {
        final String key;
        final long count;

        /**
         * 构造计数项。
         *
         * @param key   键
         * @param count 次数
         */
        PendingRow(String key, long count) {
            this.key = key;
            this.count = count;
        }
    }

    /**
     * 秒级点
     */
    private static final class SecondPoint {
        /**
         * Unix 秒
         */
        final long second;
        /**
         * 请求数
         */
        long count;
        /**
         * 成功
         */
        long success;
        /**
         * 失败
         */
        long fail;
        /**
         * 耗时合计
         */
        long durationSum;
        /**
         * 本秒内各来源 IP 请求数（有界，用于 IP 趋势）
         */
        final Map<String, Integer> ipCounts = new java.util.HashMap<>(4);

        /**
     * 构造秒级点。
     *
     * @param second Unix 秒
     */
    SecondPoint(long second) {
            this.second = second;
        }

        /**
         * 记录一次来源 IP 请求。
         *
         * @param ip 来源 IP
         */
        void recordIp(String ip) {
            if (ipCounts.size() < 32 || ipCounts.containsKey(ip)) {
                ipCounts.merge(ip, 1, Integer::sum);
            }
        }
    }

    /**
     * URL 累计
     */
    private static final class UrlAccum {
        /**
         * URL
         */
        final String url;
        /**
         * Method
         */
        final String method;
        /**
         * 次数
         */
        final AtomicLong count = new AtomicLong();
        /**
         * 成功
         */
        final AtomicLong success = new AtomicLong();
        /**
         * 失败
         */
        final AtomicLong fail = new AtomicLong();
        /**
         * 耗时合计
         */
        final AtomicLong durationMs = new AtomicLong();
        /**
         * 来源 IP 请求数（有界，用于 URL→IP 明细）
         */
        final ConcurrentHashMap<String, AtomicLong> ipCounts = new ConcurrentHashMap<>();

        /**
     * 构造 URL 累计。
     *
     * @param url    URL
     * @param method HTTP 方法
     */
    UrlAccum(String url, String method) {
            this.url = url;
            this.method = method;
        }

        /**
         * 记录一次请求（不带 IP）。
         *
         * @param duration 耗时毫秒
         * @param ok       是否成功
         */
        void record(long duration, boolean ok) {
            record(duration, ok, null, 0);
        }

        /**
         * 记录一次请求（带来源 IP）。
         *
         * @param duration 耗时毫秒
         * @param ok       是否成功
         * @param ip       来源 IP
         * @param ipLimit  IP 明细上限
         */
        void record(long duration, boolean ok, String ip, int ipLimit) {
            count.incrementAndGet();
            durationMs.addAndGet(Math.max(0, duration));
            if (ok) {
                success.incrementAndGet();
            } else {
                fail.incrementAndGet();
            }
            if (StringUtils.isNotEmpty(ip) && (ipCounts.size() < ipLimit || ipCounts.containsKey(ip))) {
                ipCounts.computeIfAbsent(ip, k -> new AtomicLong()).incrementAndGet();
            }
        }
    }

    /**
     * IP 累计
     */
    private static final class IpAccum {
        /**
         * IP
         */
        final String ip;
        /**
         * 该 IP 总请求数
         */
        final AtomicLong count = new AtomicLong();
        /**
         * 成功
         */
        final AtomicLong success = new AtomicLong();
        /**
         * 失败
         */
        final AtomicLong fail = new AtomicLong();
        /**
         * 耗时合计
         */
        final AtomicLong durationMs = new AtomicLong();
        /**
         * 最近访问 URL（有界）
         */
        final ConcurrentHashMap<String, AtomicLong> urls = new ConcurrentHashMap<>();
        /**
         * 最近访问时间
         */
        volatile long lastTime;

        /**
     * 构造 IP 累计。
     *
     * @param ip IP 地址
     */
    IpAccum(String ip) {
            this.ip = ip;
        }

        /**
         * 记录一次请求。
         *
         * @param url      访问 URL
         * @param duration 耗时毫秒
         * @param ok       是否成功
         */
        void record(String url, long duration, boolean ok) {
            count.incrementAndGet();
            durationMs.addAndGet(Math.max(0, duration));
            if (ok) {
                success.incrementAndGet();
            } else {
                fail.incrementAndGet();
            }
            lastTime = System.currentTimeMillis();
            if (StringUtils.isNotEmpty(url) && (urls.size() < 10 || urls.containsKey(url))) {
                urls.computeIfAbsent(url, k -> new AtomicLong()).incrementAndGet();
            }
        }
    }
}