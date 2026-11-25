package com.chua.starter.system.pojo.wallpaper;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 记录一次壁纸上传
 *
 * @param url  图片地址（/v2/file/upload 返回的 url）
 * @param name 展示名
 * @author CH
 * @since 4.0.0
 */
@Schema(description = "壁纸上传记录")
public record WallpaperUploadRequest(

        @Schema(description = "图片地址（/v2/file/upload 返回的 url）")
        String url,

        @Schema(description = "展示名")
        String name) {
}
