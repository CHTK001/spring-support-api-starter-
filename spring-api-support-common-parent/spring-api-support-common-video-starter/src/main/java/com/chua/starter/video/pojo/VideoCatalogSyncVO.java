package com.chua.starter.video.pojo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 视频目录同步结果
 *
 * <p>替代 {@code VideoCatalogSyncService#sync()} 原先返回的 {@code Map}。本地索引不可用时
 * 返回 {@code {enabled, message}}，正常时返回
 * {@code {enabled, pages, fetched, upserted, total}}；用可空组件 +
 * {@link JsonInclude.Include#NON_NULL} 保持两种形状不变。</p>
 *
 * @param enabled  本地索引是否可用
 * @param message  不可用时的说明，仅不可用分支出现
 * @param pages    本次抓取的目录页数，正常分支出现
 * @param fetched  抓取到的条目数（按原始 id 去重后），正常分支出现
 * @param upserted 实际写入或更新的条目数，正常分支出现
 * @param total    同步后本地索引的总条目数，正常分支出现
 *
 * @since 4.0.0.42
 * @author CH
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record VideoCatalogSyncVO(
        Boolean enabled,
        String message,
        Integer pages,
        Integer fetched,
        Integer upserted,
        Long total
) {
}
