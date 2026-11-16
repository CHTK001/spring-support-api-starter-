package com.chua.starter.system.pojo.error;

import java.util.List;

/**
 * 异常日志综合统计 DTO
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的统计结果。顶层字段名与原 Map 键
 * （total/todayCount/pendingCount/handledCount/ignoredCount/handleRate/sourceStats/topErrors）
 * 保持一致，前端 JSON 契约不变。</p>
 *
 * <p>注意：前端 {@code ErrorLogStatistic.sourceStats} 目前声明为
 * {@code Record<string, number>}，而后端实际返回的是 {@code [{source,count}]} 数组，
 * 这是改造前就存在的类型声明差异，本次不改变后端结构，仅记录在此。</p>
 *
 * @param total        异常日志总数
 * @param todayCount   今日新增数量
 * @param pendingCount 未处理数量（状态 0）
 * @param handledCount 已处理数量（状态 1）
 * @param ignoredCount 已忽略数量（状态 2）
 * @param handleRate   处理率百分比，保留两位小数；总数为 0 时为 0.0
 * @param sourceStats  按来源分组的统计列表，无数据时为空列表
 * @param topErrors    按错误 Key 分组数量降序的前 5 条，无数据时为空列表
 *
 * @since 4.0.0.43
 * @author CH
 */
public record ErrorLogStatisticDTO(
        long total,
        long todayCount,
        long pendingCount,
        long handledCount,
        long ignoredCount,
        double handleRate,
        List<SourceStat> sourceStats,
        List<TopError> topErrors
) {

    /**
     * 按来源分组的统计项
     *
     * @param source 异常来源标识，数据库允许为 null
     * @param count  该来源的异常数量
     */
    public record SourceStat(
            String source,
            long count
    ) {
    }

    /**
     * 高频错误统计项
     *
     * @param errorKey 错误标识，数据库允许为 null
     * @param message  错误消息，数据库允许为 null
     * @param source   异常来源标识，数据库允许为 null
     * @param count    该错误的出现次数
     */
    public record TopError(
            String errorKey,
            String message,
            String source,
            long count
    ) {
    }
}
