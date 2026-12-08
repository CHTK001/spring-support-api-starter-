package com.chua.starter.system.model.feedback;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 统计反馈信息响应
 *
 * @param typeStatistics  反馈类型统计（用于饼图）
 * @param trendStatistics 反馈趋势统计（用于曲线图）
 * @param total           总反馈数
 * @param pending         待处理数
 * @param resolved        已处理数
 * @param todayCount      今日新增数
 * @param ratingStatistics 评分(积分)分布统计（1-5 星，用于评分概览与按星级筛选）
 * @param ratedCount      已评分反馈数
 * @param averageRating   平均评分（保留两位小数，无评分时为 0）
 * @since 2024/12/10
 * @author CH
 */
@Schema(description = "反馈统计响应")
public record FeedbackStatisticV1Response(
        @Schema(description = "反馈类型统计")
        List<TypeStatistic> typeStatistics,
        @Schema(description = "反馈趋势统计")
        List<TrendStatistic> trendStatistics,
        @Schema(description = "总反馈数")
        Long total,
        @Schema(description = "待处理数")
        Long pending,
        @Schema(description = "已处理数")
        Long resolved,
        @Schema(description = "今日新增数")
        Long todayCount,
        @Schema(description = "评分(积分)分布统计")
        List<RatingStatistic> ratingStatistics,
        @Schema(description = "已评分反馈数")
        Long ratedCount,
        @Schema(description = "平均评分")
        Double averageRating) {

    /**
     * 评分分布统计
     *
     * @param rating  星级: 1-5
     * @param count   该星级数量
     * @param percent 占比(百分比，保留两位小数)
     * @author CH
     * @since 4.0.0
     */
    @Schema(description = "评分分布统计")
    public record RatingStatistic(
            @Schema(description = "星级: 1-5")
            Integer rating,
            @Schema(description = "该星级数量")
            Long count,
            @Schema(description = "占比(百分比)")
            Double percent) {
    }

    /**
     * 类型统计
     *
     * @param name  类型名称
     * @param type  类型编码
     * @param value 数量
     * @author CH
     * @since 4.0.0
     */
    @Schema(description = "类型统计")
    public record TypeStatistic(
            @Schema(description = "类型名称")
            String name,
            @Schema(description = "类型编码")
            String type,
            @Schema(description = "数量")
            Long value) {
    }

    /**
     * 趋势统计
     *
     * @param date          日期
     * @param count         数量
     * @param pendingCount  未解决数量
     * @param resolvedCount 已解决数量
     * @author CH
     * @since 4.0.0
     */
    @Schema(description = "趋势统计")
    public record TrendStatistic(
            @Schema(description = "日期")
            String date,
            @Schema(description = "数量")
            Long count,
            @Schema(description = "未解决数量")
            Long pendingCount,
            @Schema(description = "已解决数量")
            Long resolvedCount) {
    }
}
