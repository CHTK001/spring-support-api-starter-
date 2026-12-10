package com.chua.starter.server.support.model;

import java.util.Locale;

/**
 * 主机画像历史查询条件。
 *
 * <p>{@code from} / {@code to} 接受三种写法：ISO 日期时间（{@code 2026-12-10T08:00:00}）、
 * 空格分隔的日期时间（{@code 2026-12-10 08:00:00}）与毫秒时间戳；留空时由服务端按
 * 「最近 24 小时」兜底，不会返回全表。{@code step} 只允许 {@code raw} / {@code 1m} /
 * {@code 5m} / {@code 1h}，非法值按 {@code raw} 处理。</p>
 *
 * <p>本类型作为 {@code @ModelAttribute} 的绑定目标，走 Spring 6.1+ 的 record 构造器绑定，
 * 因此不新增 {@code @RequestParam} 参数堆叠。</p>
 *
 * @param from 区间起点（可空）
 * @param to   区间终点（可空）
 * @param step 聚合粒度（raw / 1m / 5m / 1h）
 * @author CH
 * @since 4.0.0.58
 */
public record HostHistoryQuery(String from, String to, String step) {

    /**
     * 原始分辨率：直接返回采集点
     */
    public static final String STEP_RAW = "raw";

    /**
     * 每分钟一帧
     */
    public static final String STEP_1M = "1m";

    /**
     * 每五分钟一帧
     */
    public static final String STEP_5M = "5m";

    /**
     * 每小时一帧
     */
    public static final String STEP_1H = "1h";

    /**
     * 规范构造器：粒度归一化，空串统一为 null 便于服务端判空。
     *
     * @param from 区间起点（可空）
     * @param to   区间终点（可空）
     * @param step 聚合粒度（raw / 1m / 5m / 1h）
     */
    public HostHistoryQuery {
        from = blankToNull(from);
        to = blankToNull(to);
        step = normalizeStep(step);
    }

    /**
     * 归一化聚合粒度。
     *
     * @param raw 原始入参
     * @return 合法粒度，非法或为空时返回 {@link #STEP_RAW}
     */
    public static String normalizeStep(String raw) {
        String text = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return switch (text) {
            case STEP_1M -> STEP_1M;
            case STEP_5M -> STEP_5M;
            case STEP_1H -> STEP_1H;
            default -> STEP_RAW;
        };
    }

    /**
     * 空串转 null（只处理空白，不做其它改写）。
     *
     * @param text 原始文本
     * @return 去空白后的文本，空白时返回 null
     */
    private static String blankToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
