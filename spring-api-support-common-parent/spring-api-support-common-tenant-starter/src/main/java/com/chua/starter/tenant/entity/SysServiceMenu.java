package com.chua.starter.tenant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.chua.starter.mybatis.pojo.SysBase;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 服务菜单/按钮配置实体。
 *
 * <p>服务卖的是「菜单 + 按钮」的组合。老口径 {@code sys_service_module_item}
 * 只能表达「模块 → 一个菜单」，无法直接挑按钮；本表按菜单粒度记录，
 * {@code sys_menu_id} 既可以是菜单，也可以是按钮（{@code sys_menu_type = 3}）。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@ApiModel(description = "服务菜单/按钮配置")
@Schema(description = "服务菜单/按钮配置")
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "sys_service_menu")
public class SysServiceMenu extends SysBase {

    /**
     * 配置标识
     */
    @TableId(value = "sys_service_menu_id", type = IdType.AUTO)
    @ApiModelProperty(value = "配置ID")
    @Schema(description = "配置ID")
    private Integer sysServiceMenuId;

    /**
     * 所属服务标识
     */
    @TableField(value = "sys_service_id")
    @ApiModelProperty(value = "服务ID")
    @Schema(description = "所属服务ID")
    private Integer sysServiceId;

    /**
     * 菜单标识，可指向菜单或按钮
     */
    @TableField(value = "sys_menu_id")
    @ApiModelProperty(value = "菜单ID")
    @Schema(description = "菜单ID: 可指向菜单或按钮(sys_menu_type=3)")
    private Integer sysMenuId;
}
