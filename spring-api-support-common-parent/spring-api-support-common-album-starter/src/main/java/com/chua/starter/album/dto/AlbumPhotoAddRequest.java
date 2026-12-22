package com.chua.starter.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 照片元数据批量入账（一次可批量登记多张）。
 *
 * @param albumId 相册ID
 * @param photos  照片元数据列表
 * @since 4.0.0.52
 */
public record AlbumPhotoAddRequest(
        @Schema(description = "相册ID") Long albumId,
        @Schema(description = "照片元数据列表") List<AlbumPhotoItem> photos) {

    public AlbumPhotoAddRequest {
        photos = photos == null ? List.of() : List.copyOf(photos);
    }
}
