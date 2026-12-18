package com.chua.starter.system.controller;

import com.chua.common.support.annotation.Ignore;
import com.chua.common.support.utils.IdUtils;
import com.chua.captcha.verify.CaptchaCodeStore;
import com.chua.starter.common.support.api.annotation.TokenForIgnore;
import com.chua.starter.captcha.support.captcha.CaptchaIssuer;
import com.chua.starter.captcha.support.properties.CaptchaProperties;
import com.chua.starter.oauth.client.support.constants.AuthConstant;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 图形校验码端点（{@code /v2/captcha}）。
 *
 * <p>出题与答案存储统一走 {@link CaptchaIssuer} + {@link CaptchaCodeStore}（与 {@code /v1/captcha} 同一实现），
 * 校验统一走 utils 验证门户的 graphical。旧实现在这里又写了一份「按类型 new 验证码」的 switch，
 * 且把答案文本当 key 直接回传，等于把答案交给客户端，已移除。</p>
 *
 * @author CH
 * @since 4.0.0.50
 */
@RestController
@Slf4j
@Api(tags = "校验码")
@Tag(name = "校验码")
@Ignore
@RequestMapping("/v2/captcha")
public class CaptchaController {

    @Autowired
    private CaptchaProperties captchaProperties;

    @Autowired
    private CaptchaIssuer captchaIssuer;

    @Autowired
    private CaptchaCodeStore captchaCodeStore;

    /**
     * 以 Base64 返回验证码图片，并给出服务端签发的验证码标识。
     *
     * @param request 请求
     * @return 图片与标识
     */
    @TokenForIgnore
    @Operation(summary = "获取验证码")
    @ApiOperation("获取验证码")
    @GetMapping
    public CaptchaResult captcha(HttpServletRequest request) {
        CaptchaIssuer.IssuedCaptcha issued = captchaIssuer.issue();
        String key = IdUtils.simpleUuid();
        long ttlMillis = Math.max(0, captchaProperties.getTtl()) * 1000L;
        captchaCodeStore.save(key, issued.text(), ttlMillis);
        // 兼容旧会话式校验路径（统计登录与旧客户端仍在读 session）
        request.getSession().setAttribute(AuthConstant.CAPTCHA_SESSION_KEY, issued.text());

        CaptchaResult result = new CaptchaResult();
        result.setVerifyCodeKey(key);
        result.setVerifyCodeBase64(issued.base64());
        return result;
    }

    /**
     * 验证码响应对象。
     *
     * @author haoxr
     * @since 2023/03/24
     */
    public static class CaptchaResult {
        /** 验证码标识（服务端签发，不是答案） */
        private String verifyCodeKey;
        /** 验证码图片（Base64） */
        private String verifyCodeBase64;

        public String getVerifyCodeKey() {
            return verifyCodeKey;
        }

        public void setVerifyCodeKey(String verifyCodeKey) {
            this.verifyCodeKey = verifyCodeKey;
        }

        public String getVerifyCodeBase64() {
            return verifyCodeBase64;
        }

        public void setVerifyCodeBase64(String verifyCodeBase64) {
            this.verifyCodeBase64 = verifyCodeBase64;
        }
    }
}
