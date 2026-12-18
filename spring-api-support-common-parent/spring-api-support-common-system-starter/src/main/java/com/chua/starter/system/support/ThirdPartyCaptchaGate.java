package com.chua.starter.system.support;

import com.chua.captcha.verify.CaptchaVerifyResult;
import com.chua.starter.captcha.support.captcha.ThirdPartyCaptchaService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 第三方人机验证闸门：登录与发信前调用一次，返回可读错误文案或 null（放行）。
 *
 * <p>校验服务由 {@code spring-support-common-starter} 装配；宿主没引 common 或没配凭据时
 * {@link ThirdPartyCaptchaService} 不可用/未启用，本闸门直接放行，不阻断既有登录链路。</p>
 *
 * <p>返回给用户的文案只区分「没做验证」和「验证没通过」，服务商原始错误码与报文只进日志，
 * 避免把配置/网络细节暴露到登录页。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Slf4j
@Component
public class ThirdPartyCaptchaGate {

    /** 未携带凭证时的提示 */
    private static final String MISSING = "请先完成人机验证";

    /** 校验失败时的通用提示 */
    private static final String FAILED = "人机验证未通过，请重试";

    private final ObjectProvider<ThirdPartyCaptchaService> serviceProvider;

    public ThirdPartyCaptchaGate(ObjectProvider<ThirdPartyCaptchaService> serviceProvider) {
        this.serviceProvider = serviceProvider;
    }

    /**
     * 登录前置校验（账号密码 / 短信 / 邮箱登录都走这里）。
     *
     * @param request HTTP 请求
     * @return 拦截文案，放行返回 null
     */
    public String checkLogin(HttpServletRequest request) {
        return check(request, true);
    }

    /**
     * 发送短信/邮箱验证码前置校验。
     *
     * @param request HTTP 请求
     * @return 拦截文案，放行返回 null
     */
    public String checkCodeSend(HttpServletRequest request) {
        return check(request, false);
    }

    /**
     * 按开关执行校验。
     *
     * @param request HTTP 请求
     * @param login   true=登录点，false=发信点
     * @return 拦截文案，放行返回 null
     */
    private String check(HttpServletRequest request, boolean login) {
        ThirdPartyCaptchaService service = serviceProvider == null ? null : serviceProvider.getIfAvailable();
        if (service == null) {
            return null;
        }
        boolean protect = login ? service.loginProtected() : service.codeSendProtected();
        if (!protect) {
            return null;
        }
        CaptchaVerifyResult result = service.verify(request);
        if (result.success()) {
            return null;
        }
        log.warn("[人机验证] 校验未通过 provider={} code={} detail={} uri={}",
                service.provider(), result.code(), result.message(),
                request == null ? "" : request.getRequestURI());
        return "EMPTY_TOKEN".equals(result.code()) ? MISSING : FAILED;
    }
}
