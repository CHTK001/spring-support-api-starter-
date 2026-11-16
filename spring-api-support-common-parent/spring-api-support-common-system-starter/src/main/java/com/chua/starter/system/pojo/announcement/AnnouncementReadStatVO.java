package com.chua.starter.system.pojo.announcement;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 公告已读统计
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的统计结果，字段名与原 Map 键
 * （readCount/unreadCount/totalUsers）完全一致，前端 {@code AnnouncementReadStat}
 * 类型声明与之一致，JSON 契约不变。</p>
 *
 * @param readCount   已读用户数（该公告的已读记录条数）
 * @param unreadCount 未读用户数；按「总用户数 - 已读用户数」计算，最小值截断为 0
 * @param totalUsers  系统用户总数
 *
 * @since 4.0.0.51
 * @author CH
 */
@Schema(description = "公告已读统计")
public record AnnouncementReadStatVO(
        @Schema(description = "已读用户数") long readCount,
        @Schema(description = "未读用户数") long unreadCount,
        @Schema(description = "用户总数") long totalUsers
) {
}
