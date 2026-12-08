package com.chua.starter.system.pojo.feedback;

import com.chua.starter.entity.system.SysFeedback;
import com.chua.starter.mybatis.entity.Query;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 反馈请求
 *
 * @since 2024/8/20
 * @author CH
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "反馈请求")
public class FeedbackV1Request extends Query<SysFeedback> {

    /**
     * 反馈类型
     */
    @Schema(description = "反馈类型")
    /**
     * sysfeedback类型
    */
    private String sysFeedbackType;

    /**
     * 反馈内容
     */
    @Schema(description = "反馈内容")
    /**
     * sysfeedback内容
    */
    private String sysFeedbackContent;

    /**
     * 反馈图片
     */
    @Schema(description = "反馈图片")
    /**
     * sysfeedbackimages
    */
    private String sysFeedbackImages;

    /**
     * 优先级: 0-低 1-中 2-高 3-紧急
     */
    @Schema(description = "优先级: 0-低 1-中 2-高 3-紧急")
    /**
     * sysfeedback优先级
    */
    private Integer sysFeedbackPriority;

    /**
     * 创建时间范围-开始（yyyy-MM-dd）
     */
    @Schema(description = "创建时间范围-开始(yyyy-MM-dd)")
    private String createTimeStart;

    /**
     * 创建时间范围-结束（yyyy-MM-dd）
     */
    @Schema(description = "创建时间范围-结束(yyyy-MM-dd)")
    private String createTimeEnd;

    /**
     * 反馈来源（小程序 / App / 平台）
     */
    @Schema(description = "反馈来源（小程序/App/平台）")
    private String sysFeedbackPlatform;

    /**
     * 处理时间范围-开始（yyyy-MM-dd）
     */
    @Schema(description = "处理时间范围-开始(yyyy-MM-dd)")
    private String recoverTimeStart;

    /**
     * 处理时间范围-结束（yyyy-MM-dd）
     */
    @Schema(description = "处理时间范围-结束(yyyy-MM-dd)")
    private String recoverTimeEnd;

    /**
     * 评分(积分)精确过滤: 1-5 星
     */
    @Schema(description = "评分(积分)过滤: 1-5 星")
    private Integer sysFeedbackRating;

    /**
     * 是否已评分: true-仅已评分, false-仅未评分, null-不限
     */
    @Schema(description = "是否已评分: true-仅已评分, false-仅未评分, null-不限")
    private Boolean sysFeedbackRated;
}
