package com.chua.starter.system.pojo.role;

import com.chua.starter.system.validator.group.SelectGroup;
import com.chua.starter.system.validator.group.UpdateGroup;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * 角色菜单更新入参
 *
 * @param roleId 角色标识
 * @param menuId 菜单标识
 * @since 2024/8/8
 * @author CH
 */
@Schema(description = "角色菜单")
public record RoleMenuUpdate(

        @NotNull(message = "角色ID不能为空", groups = {UpdateGroup.class, SelectGroup.class})
        @Schema(description = "角色ID")
        Integer roleId,

        @NotNull(message = "菜单ID不能为空", groups = {UpdateGroup.class})
        @Schema(description = "菜单ID")
        List<Integer> menuId) {
}
