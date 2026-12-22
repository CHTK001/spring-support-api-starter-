package com.chua.starter.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 照片元数据视图。
 *
 * @param id         照片ID
 * @param albumId    相册ID
 * @param fileKey    文件 key（/v2/file/upload 返回）
 * @param fileUrl    文件 url（/v2/file/view）
 * @param shootTime  拍摄时间（按日期分组依据）
 * @param uploadTime 上传时间
 * @param tags       手动标签
 * @param aiTags     AI 标注标签
 * @param aiStatus   AI 标注状态：NONE/PENDING/DONE/FAILED
 * @param aiModel    AI 标注所用模型
 * @param createTime 创建时间
 * @since 4.0.0.52
 */
public record AlbumPhotoDTO(
        @Schema(description = "照片ID") Long id,
        @Schema(description = "相册ID") Long albumId,
        @Schema(description = "文件 key（/v2/file/upload 返回）") String fileKey,
        @Schema(description = "文件 url（/v2/file/view）") String fileUrl,
        @Schema(description = "拍摄时间（按日期分组依据）") LocalDateTime shootTime,
        @Schema(description = "上传时间") LocalDateTime uploadTime,
        @Schema(description = "手动标签") List<String> tags,
        @Schema(description = "AI 标注标签") List<String> aiTags,
        @Schema(description = "AI 标注状态：NONE/PENDING/DONE/FAILED") String aiStatus,
        @Schema(description = "AI 标注所用模型") String aiModel,
        @Schema(description = "创建时间") LocalDateTime createTime) {
}
