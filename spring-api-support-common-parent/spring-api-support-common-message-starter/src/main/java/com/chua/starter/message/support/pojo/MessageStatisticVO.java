package com.chua.starter.message.support.pojo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 站内消息统计
 *
 * <p>字段名与系统侧历史 VO 保持一致（total/read/unread），便于兼容路由直接转换。</p>
 *
 * @param total  消息总数
 * @param read   已读条数
 * @param unread 未读条数
 *
 * @author CH
 * @since 4.0.0.51
 */
@Schema(description = "站内消息统计")
public record MessageStatisticVO(
        @Schema(description = "消息总条数") long total,
        @Schema(description = "已读条数") long read,
        @Schema(description = "未读条数") long unread
) {
}
