package com.chua.starter.system.pojo.online;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 在线用户列表视图对象（含取数口径标记）
 *
 * <p>列表接口此前直接返回裸名单，取数失败与样本截断都不可见：
 * OAuth 失败被吞成空列表、超过上限被截到 1000 行却按全量展示。
 * 本对象把这两件事显式带回前端，失败时由控制器走真实错误返回，
 * 截断时前端在口径行提示「样本 X / 总数 Y」，不再拿样本冒充全量。</p>
 *
 * @param users               本页返回的在线会话（样本口径，受上限截断）
 * @param total               后端在线会话总数（未截断口径，可为 null 表示取数失败）
 * @param truncated           是否因上限截断（样本数小于总数时为 true）
 * @param loginActivityReady  登录历史是否已补齐；false 表示登录日志查询失败，
 *                            近 30 天统计按 0 口径展示，前端应在口径行明示
 * @since 2026-12-14
 */
@Schema(description = "在线用户列表视图对象")
public record OnlineListVO(
        @Schema(description = "在线会话样本列表") List<OnlineUserVO> users,
        @Schema(description = "在线会话总数（未截断）") Integer total,
        @Schema(description = "样本是否被上限截断") boolean truncated,
        @Schema(description = "登录历史是否可用") boolean loginActivityReady) {
}
