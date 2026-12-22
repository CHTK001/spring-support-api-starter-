package com.chua.starter.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 相册创建/更新入参（主键为空=新建，非空=更新）。
 *
 * @param id        相册ID（更新时必填，新建为空）
 * @param albumName 相册名称
 * @param coverKey  封面文件 key（/v2/file/upload 返回）
 * @param coverUrl  封面文件 url（/v2/file/view）
 * @param remark    备注
 * @since 4.0.0.52
 */
public record AlbumSaveRequest(
        @Schema(description = "相册ID（更新时必填，新建为空）") Long id,
        @Schema(description = "相册名称") String albumName,
        @Schema(description = "封面文件 key（/v2/file/upload 返回）") String coverKey,
        @Schema(description = "封面文件 url（/v2/file/view）") String coverUrl,
        @Schema(description = "备注") String remark) {
}
