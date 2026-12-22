package com.chua.starter.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 手动标签写入入参。
 *
 * @param tags 标签列表（覆盖式写入）
 * @since 4.0.0.52
 */
public record AlbumPhotoTagRequest(
        @Schema(description = "标签列表（覆盖式写入）") List<String> tags) {

    public AlbumPhotoTagRequest {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
