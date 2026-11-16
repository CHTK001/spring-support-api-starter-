package com.chua.starter.system.pojo.message;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 站内消息统计（管理端）
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的统计结果，字段名与原 Map 键
 * （total/read/unread）完全一致，后端 JSON 契约不变。</p>
 *
 * <p>注意：前端 {@code MessageStatistic}（pages/system/src/api/types.ts）声明的是
 * {@code total/readCount/unreadCount}，与后端实际返回的 {@code read/unread} 不一致，
 * 该差异在改造前即存在。本次严格保留后端原有键名，不借机改契约。</p>
 *
 * @param total  站内消息总条数
 * @param read   已读消息条数（sys_message_read = 1）
 * @param unread 未读消息条数（sys_message_read = 0）
 *
 * @since 4.0.0.51
 * @author CH
 */
@Schema(description = "站内消息统计")
public record MessageStatisticVO(
        @Schema(description = "消息总条数") long total,
        @Schema(description = "已读条数") long read,
        @Schema(description = "未读条数") long unread
) {
}
