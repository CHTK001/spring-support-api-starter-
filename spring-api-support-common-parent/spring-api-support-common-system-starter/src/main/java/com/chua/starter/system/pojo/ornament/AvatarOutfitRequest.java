package com.chua.starter.system.pojo.ornament;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 保存 / 更新搭配方案的请求体
 *
 * <p>{@code id} 为空表示新增；非空表示更新自己的方案（只允许改本人的方案）。</p>
 *
 * @param id            方案ID（为空新增，非空更新）
 * @param name          方案名称
 * @param frameId       头像框字典ID；0 = 不佩戴
 * @param ornamentCodes 饰品编码集合（按佩戴顺序）
 * @author CH
 * @since 4.0.0
 */
@Schema(description = "搭配方案保存请求")
public record AvatarOutfitRequest(

        @Schema(description = "方案ID（为空新增，非空更新）")
        Integer id,

        @Schema(description = "方案名称")
        String name,

        @Schema(description = "头像框字典ID；0 = 不佩戴")
        Integer frameId,

        @Schema(description = "饰品编码集合（按佩戴顺序）")
        List<String> ornamentCodes) {
}
