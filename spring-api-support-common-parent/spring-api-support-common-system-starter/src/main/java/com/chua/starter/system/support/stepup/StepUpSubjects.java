package com.chua.starter.system.support.stepup;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 二次验证令牌的会话主体解析。
 *
 * <p>step-up 令牌绑定的是「发起操作的那个登录会话」，不只是一个用户 id：
 * 同一用户的两个浏览器会话互不通用，A 用户换的令牌也不能通过 B 用户的请求。
 * 主体取当前请求提供的访问令牌（{@code x-oauth-token} / {@code Authorization: Bearer}
 * / 默认会话 Cookie {@code x-oauth-cookie}），再取其 SHA-256 摘要——原始访问令牌
 * 不会写进 step-up 令牌。</p>
 *
 * @author CH
 * @since 4.0.0.54
 */
public final class StepUpSubjects {

    private static final String TOKEN_HEADER = "x-oauth-token";

    private static final String AUTH_HEADER = "Authorization";

    private static final String BEARER_PREFIX = "Bearer ";

    private static final String SESSION_COOKIE = "x-oauth-cookie";

    private StepUpSubjects() {
    }

    /**
     * 取当前请求携带的访问令牌（与鉴权层同一来源）。
     *
     * @param request 当前请求
     * @return 访问令牌；拿不到时返回 null
     */
    public static String sessionToken(HttpServletRequest request) {
        String token = request.getHeader(TOKEN_HEADER);
        if (!StringUtils.hasText(token)) {
            String authorization = request.getHeader(AUTH_HEADER);
            if (authorization != null
                    && authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
                token = authorization.substring(BEARER_PREFIX.length()).trim();
            }
        }
        if (!StringUtils.hasText(token)) {
            Cookie[] cookies = request.getCookies();
            if (cookies != null) {
                for (Cookie cookie : cookies) {
                    if (SESSION_COOKIE.equals(cookie.getName()) && StringUtils.hasText(cookie.getValue())) {
                        token = cookie.getValue();
                        break;
                    }
                }
            }
        }
        return StringUtils.hasText(token) ? token : null;
    }

    /**
     * 把访问令牌归一成 step-up 主体（SHA-256 摘要），不保留原始令牌。
     *
     * @param sessionToken 访问令牌
     * @return 十六进制摘要
     */
    public static String subject(String sessionToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(sessionToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
