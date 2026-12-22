package com.chua.starter.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 单张照片元数据入参（文件本体由宿主 /v2/file/upload 承载）。
 *
 * @param fileKey   文件 key（/v2/file/upload 返回）
 * @param fileUrl   文件 url（/v2/file/view）
 * @param shootTime 拍摄时间（为空时按上传时间归组）
 * @since 4.0.0.52
 */
public record AlbumPhotoItem(
        @Schema(description = "文件 key（/v2/file/upload 返回）") String fileKey,
        @Schema(description = "文件 url（/v2/file/view）") String fileUrl,
        @Schema(description = "拍摄时间（为空按上传时间）") LocalDateTime shootTime) {
}
