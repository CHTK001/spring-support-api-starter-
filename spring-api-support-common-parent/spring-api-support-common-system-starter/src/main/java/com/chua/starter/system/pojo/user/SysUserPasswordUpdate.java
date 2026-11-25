package com.chua.starter.system.pojo.user;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 用户密码修改
 *
 * @param oldPassword     旧密码
 * @param newPassword     新密码
 * @param confirmPassword 确认密码
 * @since 2024/8/20
 * @author CH
 */
@Schema(description = "用户密码修改")
public record SysUserPasswordUpdate(

        @Schema(description = "旧密码")
        String oldPassword,

        @Schema(description = "新密码")
        String newPassword,

        @Schema(description = "确认密码")
        String confirmPassword) {
}
