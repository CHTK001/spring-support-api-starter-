package com.chua.starter.entity.system;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.chua.starter.mybatis.pojo.SysBase;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户头像搭配方案表
 *
 * <p>「我的搭配」云保存：一套方案 = 头像框（{@code frame_id}，0 表示不佩戴）
 * + 一组饰品编码（{@code ornament_codes}，逗号分隔，按佩戴顺序）。
 * 编码跨设备稳定，分享口令也只含编码，因此方案可随登录态跨设备漫游。
 * 每人最多保存 20 套，由接口侧限制。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Schema(description = "用户头像搭配方案表")
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_user_avatar_outfit")
public class SysUserAvatarOutfit extends SysBase {

    @TableId(value = "sys_user_avatar_outfit_id", type = IdType.AUTO)
    @Schema(description = "搭配方案ID")
    private Integer sysUserAvatarOutfitId;

    @TableField(value = "sys_user_id")
    @Schema(description = "用户ID")
    private Integer sysUserId;

    @TableField(value = "outfit_name")
    @Schema(description = "方案名称")
    private String outfitName;

    @TableField(value = "frame_id")
    @Schema(description = "头像框字典ID；0=不佩戴")
    private Integer frameId;

    @TableField(value = "ornament_codes")
    @Schema(description = "饰品编码集合（逗号分隔，按佩戴顺序）")
    private String ornamentCodes;
}
