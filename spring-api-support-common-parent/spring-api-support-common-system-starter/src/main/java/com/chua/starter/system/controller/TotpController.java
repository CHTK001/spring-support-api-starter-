package com.chua.starter.system.controller;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.annotations.SysLog;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.oauth.client.support.annotation.UserValue;
import com.chua.starter.service.SimpleSysUserService;
import io.swagger.annotations.Api;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.chua.starter.oauth.client.support.constants.AuthConstant.ADMIN;
import static com.chua.starter.oauth.client.support.constants.AuthConstant.SUPER_ADMIN;

/**
 * 2fa密钥管理
 * @since 2024/12/10
 * @author CH
 */
@RestController
@Slf4j
@Api(tags = "2fa密钥管理")
@Tag(name = "2fa密钥管理")
@RequestMapping("/v2/user/totp")
@RequiredArgsConstructor
public class TotpController {


    final SimpleSysUserService simpleSysUserService; // 简单sys用户服务
    /**
     * 绑定
     * @param sysUserId sys用户id
     * @return ReturnResult
     * @param true true
     */
    @Operation(summary = "绑定2fa密钥")
    @PutMapping("/bind")
    @SysLog(module = "绑定")
    public ReturnResult<Boolean> bind(@Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId) {
        return simpleSysUserService.bind(sysUserId);
    }


    /**
     * 解绑
     * @param sysUserId sys用户id
     * @return ReturnResult
     * @param true true
     */
    @Operation(summary = "解绑2fa密钥")
    @PutMapping("/unbind")
    @SysLog(module = "解绑")
    public ReturnResult<Boolean> unbind(@Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId) {
        return simpleSysUserService.unbind(sysUserId);
    }

    /**
     * 管理员强制解绑指定用户的 2FA 密钥
     * <p>与 {@link #unbind(Integer)} 不同：本接口按参数操作目标用户，仅限管理员调用，
     * 避免管理员代用户解绑时误伤自己的密钥。</p>
     *
     * @param sysUserId 目标用户 id
     * @return ReturnResult
     */
    @Operation(summary = "管理员强制解绑2fa密钥")
    @PutMapping("/admin/unbind")
    @SysLog(module = "解绑")
    @Permission(role = {ADMIN, SUPER_ADMIN})
    public ReturnResult<Boolean> unbindForUser(
            @Parameter(description = "目标用户id") @RequestParam("sysUserId") Integer sysUserId) {
        return simpleSysUserService.unbind(sysUserId);
    }

    /**
     * 查询当前用户 2FA 状态
     * @param sysUserId sys用户id
     * @return ReturnResult
     * @param true true
     */
    @Operation(summary = "查询2fa状态")
    @GetMapping("/status")
    public ReturnResult<Boolean> status(@Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId) {
        return simpleSysUserService.status(sysUserId);
    }

    /**
     * 生成
     * @param sysUserId sys用户id
     * @return ReturnResult
     * @param true true
     */
    @Operation(summary = "生成2fa密钥")
    @GetMapping("/generate")
    public ReturnResult<byte[]> generate(@Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId) {
        return simpleSysUserService.generate(sysUserId);
    }
    /**
     * 生成
     * @param sysUserId sys用户id
     * @return ReturnResult
     * @param true true
     */
    @Operation(summary = "生成2fa密钥URI")
    @GetMapping("/generateUri")
    public ReturnResult<String> generateUri(@Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId) {
        return simpleSysUserService.generateUri(sysUserId);
    }

    /**
     * 验证 TOTP 验证码
     * @param code 验证码（6位数字）
     * @param username 用户名
     * @return ReturnResult
     */
    @Operation(summary = "验证2fa验证码")
    @GetMapping("/verify")
    public ReturnResult<Boolean> verify(
            @Parameter(description = "验证码") String code,
            @Parameter(description = "用户名") String username) {
        return simpleSysUserService.verify(code, username);
    }

}
