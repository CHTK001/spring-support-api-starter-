package com.chua.starter.system.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.oauth.client.support.annotation.UserValue;
import com.chua.starter.service.SimpleSysUserService;
import com.chua.starter.system.properties.StepUpProperties;
import com.chua.starter.system.support.stepup.StepUpService;
import com.chua.starter.system.support.stepup.StepUpSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 高危操作二次验证（step-up）入口。
 *
 * <p>{@code POST /v2/security/step-up} 在用户完成 TOTP 校验后签发 5 分钟短期令牌；
 * 前端把它放进 {@code X-Step-Up-Token} 重放被 {@code @RequireStepUp} 保护的请求。
 * 用户未绑定 TOTP 时沿用平台既有语义（跳过验证码），否则必须校验 6 位码。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Slf4j
@RestController
@Tag(name = "安全中心")
@RequestMapping("/v2/security")
@RequiredArgsConstructor
public class StepUpController {

    /**
     * 简单用户服务（TOTP 状态与校验）。
     */
    private final SimpleSysUserService simpleSysUserService;

    /**
     * 二次验证令牌服务。
     */
    private final StepUpService stepUpService;

    /**
     * 二次验证配置。
     */
    private final StepUpProperties stepUpProperties;

    /**
     * 查询二次验证是否启用与令牌有效期，供前端决定是否先换令牌。
     *
     * @return enabled / ttlSeconds
     */
    @Operation(summary = "查询二次验证状态")
    @GetMapping("/step-up/status")
    public ReturnResult<Map<String, Object>> status() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("enabled", stepUpProperties.isEnabled());
        data.put("ttlSeconds", stepUpProperties.getTtlSeconds());
        return ReturnResult.ok(data);
    }

    /**
     * 校验 TOTP 并签发短期令牌。
     *
     * @param request    验证码（未绑定 TOTP 时可为空）
     * @param sysUserId  当前用户 id
     * @param username   当前用户名
     * @return 令牌与过期时间
     */
    @Operation(summary = "签发二次验证令牌")
    @PostMapping("/step-up")
    public ReturnResult<StepUpService.StepUpResult> stepUp(
            @RequestBody(required = false) StepUpRequest request,
            @Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId,
            @Parameter(hidden = true) @UserValue("username") String username,
            HttpServletRequest httpRequest) {
        if (!stepUpProperties.isEnabled()) {
            return ReturnResult.error("二次验证未启用");
        }
        if (sysUserId == null || sysUserId <= 0) {
            return ReturnResult.error("未登录或登录已失效");
        }
        ReturnResult<Boolean> totpStatus = simpleSysUserService.status(sysUserId);
        if (totpStatus == null || !totpStatus.isOk()) {
            return ReturnResult.error("无法查询二次验证状态，请稍后重试");
        }
        boolean totpBound = Boolean.TRUE.equals(totpStatus.getData());
        if (totpBound) {
            String code = request == null ? null : request.code();
            ReturnResult<Boolean> verified = simpleSysUserService.verify(code, username);
            if (verified == null || !verified.isOk()) {
                return ReturnResult.error(verified == null ? "验证码校验失败" : verified.getMsg());
            }
        }
        String sessionToken = StepUpSubjects.sessionToken(httpRequest);
        if (!StringUtils.hasText(sessionToken)) {
            return ReturnResult.error("无法识别当前会话，请重新登录后再试");
        }
        StepUpService.StepUpResult result = stepUpService.issue(StepUpSubjects.subject(sessionToken));
        log.info("[step-up] 已签发二次验证令牌: userId={}, ttl={}s", sysUserId, result.ttlSeconds());
        return ReturnResult.ok(result);
    }

    /**
     * 二次验证请求体。
     *
     * @param code TOTP 验证码（未绑定 TOTP 时可为空）
     */
    public record StepUpRequest(String code) {
    }
}
