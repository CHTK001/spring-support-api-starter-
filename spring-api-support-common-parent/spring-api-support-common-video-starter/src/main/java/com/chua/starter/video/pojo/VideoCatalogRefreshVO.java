package com.chua.starter.video.pojo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 视频连载详情刷新结果
 *
 * <p>替代 {@code VideoCatalogSyncService#refreshDetails()} 原先返回的 {@code Map}。
 * 本地索引不可用时返回 {@code {enabled, message}}，正常时返回
 * {@code {enabled, requested, refreshed}}；用可空组件 +
 * {@link JsonInclude.Include#NON_NULL} 保持两种形状不变。</p>
 *
 * @param enabled   本地索引是否可用
 * @param message   不可用时的说明，仅不可用分支出现
 * @param requested 本次请求刷新的连载数，正常分支出现
 * @param refreshed 实际更新的连载数，正常分支出现
 *
 * @since 4.0.0.42
 * @author CH
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record VideoCatalogRefreshVO(
        Boolean enabled,
        String message,
        Integer requested,
        Integer refreshed
) {
}
