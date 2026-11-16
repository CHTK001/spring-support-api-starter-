package com.chua.starter.geo.pojo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * DEM 下载任务响应
 *
 * <p>替代原先成功时 {@code {taskId, tileCount, source}} 与失败时 {@code {error}}
 * 两种 {@code Map} 结构。通过 {@link JsonInclude} 的 {@code NON_NULL} 保证：
 * 成功响应不含 {@code error}，失败响应不含 {@code taskId/tileCount/source}，
 * JSON 形状与改造前一致。</p>
 *
 * @param taskId    任务标识，失败时为 null，不参与序列化
 * @param tileCount 估算出的瓦片总数，失败时为 null，不参与序列化
 * @param source    DEM 数据源显示名，失败时为 null，不参与序列化
 * @param error     失败原因，成功时为 null，不参与序列化
 *
 * @since 1.0.0
 * @author CH
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DemDownloadTaskVO(
        String taskId,
        Integer tileCount,
        String source,
        String error
) {
}
