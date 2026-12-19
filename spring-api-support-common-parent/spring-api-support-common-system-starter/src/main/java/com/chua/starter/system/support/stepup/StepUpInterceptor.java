package com.chua.starter.system.support.stepup;

import com.chua.starter.system.properties.StepUpProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * 二次验证拦截器：只拦 {@link RequireStepUp} 标注的端点。
 *
 * <p>令牌由 {@link com.chua.starter.system.controller.StepUpController} 在 TOTP 校验通过后签发。
 * 校验失败返回 403 + {@code X-Step-Up-Required: 1}，前端据此弹验证码并重试，
 * 不用 401（401 会被前端当成会话失效踢回登录页）。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StepUpInterceptor implements HandlerInterceptor {

    /**
     * 二次验证开关与令牌头配置。
     */
    private final StepUpProperties properties;

    /**
     * 令牌签发/校验服务。
     */
    private final StepUpService stepUpService;

    /**
     * 运行时开关（系统配置优先，yml 兜底）。
     */
    private final StepUpSettings stepUpSettings;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RequireStepUp required = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), RequireStepUp.class);
        if (required == null) {
            required = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), RequireStepUp.class);
        }
        if (required == null) {
            return true;
        }
        if (!stepUpSettings.enabled()) {
            return true;
        }
        String token = request.getHeader(properties.getHeader());
        String sessionToken = StepUpSubjects.sessionToken(request);
        if (sessionToken != null && stepUpService.verify(token, StepUpSubjects.subject(sessionToken))) {
            return true;
        }
        log.info("[step-up] 拒绝 {} {}：缺少或无效的二次验证令牌", request.getMethod(), request.getRequestURI());
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("X-Step-Up-Required", "1");
        response.getWriter().write("{\"code\":\"STEP_UP_REQUIRED\",\"success\":false,\"message\":\"该操作需要二次验证\"}");
        return false;
    }
}
