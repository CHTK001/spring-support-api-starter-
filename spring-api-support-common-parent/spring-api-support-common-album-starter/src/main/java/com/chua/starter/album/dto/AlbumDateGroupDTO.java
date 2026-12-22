package com.chua.starter.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

/**
 * 按日期分组的一组照片。
 *
 * @param date   分组日期（优先拍摄日期，缺失按上传日期）
 * @param photos 该日期下的照片（按时间倒序）
 * @since 4.0.0.52
 */
public record AlbumDateGroupDTO(
        @Schema(description = "分组日期") LocalDate date,
        @Schema(description = "该日期下的照片") List<AlbumPhotoDTO> photos) {
}
