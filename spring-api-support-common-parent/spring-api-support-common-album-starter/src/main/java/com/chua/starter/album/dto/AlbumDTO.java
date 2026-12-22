package com.chua.starter.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 相册视图。
 *
 * @param id         相册ID
 * @param albumName  相册名称
 * @param coverKey   封面文件 key（/v2/file/upload 返回）
 * @param coverUrl   封面文件 url（/v2/file/view）
 * @param remark     备注
 * @param status     状态：1启用 0禁用
 * @param createTime 创建时间
 * @param photoCount 照片数（列表时聚合；可能为 null）
 * @since 4.0.0.52
 */
public record AlbumDTO(
        @Schema(description = "相册ID") Long id,
        @Schema(description = "相册名称") String albumName,
        @Schema(description = "封面文件 key（/v2/file/upload 返回）") String coverKey,
        @Schema(description = "封面文件 url（/v2/file/view）") String coverUrl,
        @Schema(description = "备注") String remark,
        @Schema(description = "状态：1启用 0禁用") Integer status,
        @Schema(description = "创建时间") LocalDateTime createTime,
        @Schema(description = "照片数") Integer photoCount) {
}
