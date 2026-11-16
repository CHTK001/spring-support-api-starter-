package com.chua.starter.geo.pojo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 3D Tiles 下载结果
 *
 * <p>替代原先成功时 {@code {savePath, contentCount, totalTiles}} 与失败时
 * {@code {error}} 两种 {@code Map} 结构。通过 {@link JsonInclude} 的
 * {@code NON_NULL} 保持两种 JSON 形状与改造前一致：成功响应不含 {@code error}，
 * 失败响应不含三个结果字段。</p>
 *
 * @param savePath     导出目录，失败时为 null，不参与序列化
 * @param contentCount 已下载的内容文件数，失败时为 null，不参与序列化
 * @param totalTiles   瓦片总数，失败时为 null，不参与序列化
 * @param error        失败原因，成功时为 null，不参与序列化
 *
 * @since 1.0.0
 * @author CH
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Tiles3dDownloadVO(
        String savePath,
        Integer contentCount,
        Integer totalTiles,
        String error
) {
}
