package com.chua.starter.system.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.utils.DigestUtils;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.oauth.client.support.annotation.UserValue;
import com.chua.starter.system.properties.StepUpProperties;
import com.chua.starter.system.service.SysUserService;
import com.chua.starter.system.support.stepup.StepUpService;
import com.chua.starter.system.support.stepup.StepUpSettings;
import com.chua.starter.system.support.stepup.StepUpSubjects;
import com.chua.starter.system.support.verify.SecondFactorChannel;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 高危操作二次验证（step-up）入口。
 *
 * <p>支持 TOTP / SMS / EMAIL 三种方式（复用登录二次认证的 {@link SecondFactorChannel}）：
 * 未显式指定方式时取用户偏好（{@code sys_user_second_factor_method}），偏好不可用则按
 * TOTP → SMS → EMAIL 顺序回落。验证通过后签发 5 分钟短期令牌，前端放入
 * {@code X-Step-Up-Token} 重放被 {@code @RequireStepUp} 保护的请求。</p>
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
     * 支持的验证方式（顺序即回落顺序）。
     */
    private static final List<String> METHODS = List.of("TOTP", "SMS", "EMAIL");

    /**
     * 用户服务。
     */
    private final SysUserService sysUserService;

    /**
     * 二次验证令牌服务。
     */
    private final StepUpService stepUpService;

    /**
     * 二次验证配置。
     */
    private final StepUpProperties stepUpProperties;

    /**
     * 运行时开关（系统配置优先，yml 兜底）。
     */
    private final StepUpSettings stepUpSettings;

    /**
     * 查询二次验证开关、令牌 TTL 与当前用户可用方式。
     *
     * @param sysUserId 当前用户 id
     * @return enabled / ttlSeconds / preferred / methods
     */
    @Operation(summary = "查询二次验证状态与可用方式")
    @GetMapping("/step-up/status")
    public ReturnResult<Map<String, Object>> status(
            @Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("enabled", stepUpSettings.enabled());
        data.put("ttlSeconds", stepUpProperties.getTtlSeconds());
        SysUser user = loadUser(sysUserId);
        List<Map<String, Object>> methods = new ArrayList<>();
        if (user != null) {
            for (String method : METHODS) {
                methods.add(describe(user, method));
            }
        }
        data.put("methods", methods);
        data.put("preferred", user == null ? "TOTP" : resolveMethod(user, null));
        return ReturnResult.ok(data);
    }

    /**
     * 向当前用户所选方式下发验证码；TOTP 无下发，返回 {@code sent=false}。
     *
     * @param request   方式（可空，取偏好）
     * @param sysUserId 当前用户 id
     * @param httpRequest 当前请求（取会话主体做业务隔离）
     * @return 下发结果
     */
    @Operation(summary = "下发二次验证码")
    @PostMapping("/step-up/send")
    public ReturnResult<Map<String, Object>> send(
            @RequestBody(required = false) StepUpSendRequest request,
            @Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId,
            HttpServletRequest httpRequest) {
        if (!stepUpSettings.enabled()) {
            return ReturnResult.error("二次验证未启用");
        }
        SysUser user = loadUser(sysUserId);
        if (user == null) {
            return ReturnResult.error("未登录或登录已失效");
        }
        String method = resolveMethod(user, request == null ? null : request.method());
        SecondFactorChannel channel = channel(method);
        if (channel == null || !channel.configured() || !channel.readyFor(user)) {
            return ReturnResult.error("验证方式不可用：" + method);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("method", method);
        data.put("maskedTarget", channel.maskedTarget(user));
        data.put("cooldownSeconds", 60);
        if ("TOTP".equals(method)) {
            data.put("sent", false);
            return ReturnResult.ok(data);
        }
        try {
            channel.send(user, biz(httpRequest));
        } catch (Exception e) {
            log.warn("[step-up] 验证码下发失败: method={}, userId={}, error={}", method, sysUserId, e.getMessage());
            return ReturnResult.error(e.getMessage() == null ? "验证码发送失败" : e.getMessage());
        }
        data.put("sent", true);
        return ReturnResult.ok(data);
    }

    /**
     * 校验验证码并签发短期令牌。
     *
     * @param request     方式（可空，取偏好）与验证码
     * @param sysUserId   当前用户 id
     * @param username    当前用户名
     * @param httpRequest 当前请求
     * @return 令牌与过期时间
     */
    @Operation(summary = "签发二次验证令牌")
    @PostMapping("/step-up")
    public ReturnResult<StepUpService.StepUpResult> stepUp(
            @RequestBody(required = false) StepUpRequest request,
            @Parameter(hidden = true) @UserValue("sysUserId") Integer sysUserId,
            @Parameter(hidden = true) @UserValue("username") String username,
            HttpServletRequest httpRequest) {
        if (!stepUpSettings.enabled()) {
            return ReturnResult.error("二次验证未启用");
        }
        SysUser user = loadUser(sysUserId);
        if (user == null) {
            return ReturnResult.error("未登录或登录已失效");
        }
        String method = resolveMethod(user, request == null ? null : request.method());
        SecondFactorChannel channel = channel(method);
        if (channel == null || !channel.configured() || !channel.readyFor(user)) {
            return ReturnResult.error("验证方式不可用：" + method);
        }
        String code = request == null ? null : request.code();
        if (!StringUtils.hasText(code)) {
            return ReturnResult.error("验证码不能为空");
        }
        boolean verified;
        try {
            verified = channel.verify(user, biz(httpRequest), code.trim());
        } catch (RuntimeException e) {
            log.warn("[step-up] 验证异常: method={}, userId={}, error={}", method, sysUserId, e.getMessage());
            verified = false;
        }
        if (!verified) {
            return ReturnResult.error("验证码错误或已过期");
        }
        String sessionToken = StepUpSubjects.sessionToken(httpRequest);
        if (!StringUtils.hasText(sessionToken)) {
            return ReturnResult.error("无法识别当前会话，请重新登录后再试");
        }
        StepUpService.StepUpResult result = stepUpService.issue(StepUpSubjects.subject(sessionToken));
        log.info("[step-up] 已签发二次验证令牌: userId={}, method={}, ttl={}s",
                sysUserId, method, result.ttlSeconds());
        return ReturnResult.ok(result);
    }

    private SysUser loadUser(Integer sysUserId) {
        if (sysUserId == null || sysUserId <= 0) {
            return null;
        }
        return sysUserService.getById(sysUserId);
    }

    private SecondFactorChannel channel(String method) {
        if (!StringUtils.hasText(method)) {
            return null;
        }
        try {
            return ServiceProvider.of(SecondFactorChannel.class).getExtension(method);
        } catch (RuntimeException e) {
            log.debug("[step-up] 取验证方式失败: method={}, error={}", method, e.getMessage());
            return null;
        }
    }

    private Map<String, Object> describe(SysUser user, String method) {
        SecondFactorChannel channel = channel(method);
        boolean configured = channel != null && channel.configured();
        boolean ready = configured && channel.readyFor(user);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("method", method);
        item.put("configured", configured);
        item.put("ready", ready);
        item.put("maskedTarget", ready ? channel.maskedTarget(user) : "");
        return item;
    }

    /**
     * 解析实际使用的方式：显式请求 > 用户偏好 > 按 TOTP/SMS/EMAIL 回落。
     */
    private String resolveMethod(SysUser user, String requested) {
        String method = requested == null ? "" : requested.trim().toUpperCase(Locale.ROOT);
        if (!METHODS.contains(method)) {
            method = user.effectiveSecondFactorMethod();
        }
        if (method == null) {
            method = "TOTP";
        }
        SecondFactorChannel channel = channel(method);
        if (channel != null && channel.configured() && channel.readyFor(user)) {
            return method;
        }
        for (String candidate : METHODS) {
            SecondFactorChannel fallback = channel(candidate);
            if (fallback != null && fallback.configured() && fallback.readyFor(user)) {
                return candidate;
            }
        }
        return method;
    }

    /**
     * 验证码业务场景：按会话隔离，避免与登录二次认证或其它会话的码混用。
     */
    private String biz(HttpServletRequest request) {
        String sessionToken = StepUpSubjects.sessionToken(request);
        String subject = sessionToken == null ? "anonymous" : StepUpSubjects.subject(sessionToken);
        return "stepup:" + DigestUtils.sha256(subject);
    }

    /**
     * 下发请求体。
     *
     * @param method 验证方式（TOTP/SMS/EMAIL）
     */
    public record StepUpSendRequest(String method) {
    }

    /**
     * 校验请求体。
     *
     * @param method 验证方式（可空，取用户偏好）
     * @param code   验证码
     */
    public record StepUpRequest(String method, String code) {
    }
}
