package com.chua.starter.account.manage.support;

import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.auth.PrincipalContext;
import com.chua.starter.common.support.auth.PrincipalScope;
import com.chua.starter.account.manage.security.AppKeyJwtException;
import com.chua.starter.account.manage.security.AppKeyJwtService;
import com.chua.starter.account.manage.service.AkSkVerifyResult;
import com.chua.starter.account.manage.service.SysAccountAkSkService;
import com.chua.starter.account.manage.service.SysAccountAppKeyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 外部 API 凭据过滤器。
 *
 * <p>按配置的前缀（默认 {@code /api/open/**}）保护接口，支持三种凭据：</p>
 * <ul>
 *   <li><b>AK/SK</b>：{@code X-Ak / X-Time / X-Random / X-Sign}，走 HMAC 验签；</li>
 *   <li><b>AppKey</b>：{@code X-App-Key / X-App-Secret}，直接比对；</li>
 *   <li><b>AppKey JWT</b>：{@code Authorization: Bearer <jwt>}，按 AppKey 的签名密钥校验（密钥存 KvEngine）。</li>
 * </ul>
 *
 * <p>默认关闭；启用需 {@code plugin.account.api-credential.enabled=true}。保护路径需要
 * 从宿主 OAuth 令牌鉴权中豁免（探针端点用 {@code @TokenForIgnore}），否则会在本过滤器前
 * 被令牌过滤器拒绝。</p>
 *
 * @author CH
 * @since 4.0.0.60
 */
@Order(Ordered.HIGHEST_PRECEDENCE + 40)
public class AccountApiCredentialFilter extends OncePerRequestFilter {

    /**
     * 凭据类型属性。
     */
    public static final String ATTR_TYPE = "account.credential.type";

    /**
     * 凭据归属属性。
     */
    public static final String ATTR_OWNER = "account.credential.owner";

    private static final String HEADER_AK = "X-Ak";
    private static final String HEADER_TIME = "X-Time";
    private static final String HEADER_NONCE = "X-Random";
    private static final String HEADER_SIGN = "X-Sign";
    private static final String HEADER_APP_KEY = "X-App-Key";
    private static final String HEADER_APP_SECRET = "X-App-Secret";
    private static final String HEADER_AUTHORIZATION = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final SysAccountAppKeyService appKeyService;
    private final SysAccountAkSkService akSkService;
    private final AppKeyJwtService appKeyJwtService;
    private final boolean enabled;
    private final String[] prefixes;
    private final AntPathMatcher matcher = new AntPathMatcher();

    /**
     * 构造过滤器。
     *
     * @param appKeyService   AppKey 服务
     * @param akSkService     AK/SK 服务
     * @param appKeyJwtService AppKey JWT 服务
     * @param enabled         是否启用
     * @param prefixes        保护前缀（逗号分隔）
     */
    public AccountApiCredentialFilter(SysAccountAppKeyService appKeyService,
                                      SysAccountAkSkService akSkService,
                                      AppKeyJwtService appKeyJwtService,
                                      @Value("${plugin.account.api-credential.enabled:false}") boolean enabled,
                                      @Value("${plugin.account.api-credential.prefixes:/api/open/**}") String prefixes) {
        this.appKeyService = appKeyService;
        this.akSkService = akSkService;
        this.appKeyJwtService = appKeyJwtService;
        this.enabled = enabled;
        this.prefixes = prefixes == null ? new String[0] : prefixes.split(",");
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String path = request.getRequestURI();
        for (String prefix : prefixes) {
            String pattern = prefix.trim();
            if (!pattern.isEmpty() && matcher.match(pattern, path)) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader(HEADER_AUTHORIZATION);
        if (authorization != null && authorization.regionMatches(true, 0, BEARER_PREFIX, 0,
                BEARER_PREFIX.length())) {
            String token = authorization.substring(BEARER_PREFIX.length()).trim();
            if (token.chars().filter(c -> c == '.').count() == 2) {
                try {
                    AppKeyJwtService.AppKeyJwtPrincipal principal =
                            appKeyJwtService.verify(token, remoteIp(request));
                    request.setAttribute(ATTR_TYPE, "jwt");
                    request.setAttribute(ATTR_OWNER, principal.owner());
                    // 纯凭据接入方：写身份域 TEAM（无登录态），供 @Permission(scope = TEAM) 判定
                    PrincipalContext.set(PrincipalScope.TEAM, principal.owner(), "jwt");
                    filterChain.doFilter(request, response);
                    return;
                } catch (AppKeyJwtException e) {
                    int status = "APP_KEY_UNUSABLE".equals(e.getCode())
                            ? HttpServletResponse.SC_FORBIDDEN : HttpServletResponse.SC_UNAUTHORIZED;
                    if ("JWT_UNAVAILABLE".equals(e.getCode())) {
                        status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
                    }
                    reject(response, status, e.getCode(), e.getMessage());
                    return;
                }
            }
        }
        String ak = request.getHeader(HEADER_AK);
        if (StringUtils.isNotBlank(ak)) {
            byte[] body = request.getInputStream().readAllBytes();
            String query = request.getQueryString();
            AkSkVerifyResult result = akSkService.verify(ak, request.getMethod(), request.getRequestURI(),
                    query, new String(body, StandardCharsets.UTF_8), request.getHeader(HEADER_TIME),
                    request.getHeader(HEADER_NONCE), request.getHeader(HEADER_SIGN), remoteIp(request));
            if (!result.success()) {
                reject(response, statusOf(result.code()), result.code(), result.message());
                return;
            }
            request.setAttribute(ATTR_TYPE, "aksk");
            request.setAttribute(ATTR_OWNER, result.owner());
            // 纯凭据接入方：写身份域 TEAM（无登录态），供 @Permission(scope = TEAM) 判定
            PrincipalContext.set(PrincipalScope.TEAM, result.owner(), "aksk");
            filterChain.doFilter(new CachedBodyHttpServletRequest(request, body), response);
            return;
        }
        String appKey = request.getHeader(HEADER_APP_KEY);
        String appSecret = request.getHeader(HEADER_APP_SECRET);
        if (StringUtils.isNotBlank(appKey) && StringUtils.isNotBlank(appSecret)) {
            if (!appKeyService.authenticate(appKey, appSecret, remoteIp(request))) {
                reject(response, HttpServletResponse.SC_UNAUTHORIZED, "APP_KEY_INVALID", "AppKey 校验失败");
                return;
            }
            request.setAttribute(ATTR_TYPE, "appkey");
            request.setAttribute(ATTR_OWNER, null);
            // 纯凭据接入方：写身份域 TEAM（无登录态），供 @Permission(scope = TEAM) 判定
            PrincipalContext.set(PrincipalScope.TEAM, null, "appkey");
            filterChain.doFilter(request, response);
            return;
        }
        reject(response, HttpServletResponse.SC_UNAUTHORIZED, "CREDENTIAL_MISSING", "缺少 API 凭据");
    }

    /**
     * 失败码到 HTTP 状态。
     *
     * @param code 失败码
     * @return 状态码
     */
    private int statusOf(String code) {
        if ("AK_DISABLED".equals(code) || "AK_EXPIRED".equals(code)
                || "IP_DENIED".equals(code) || "AK_SCOPE_DENIED".equals(code)) {
            return HttpServletResponse.SC_FORBIDDEN;
        }
        return HttpServletResponse.SC_UNAUTHORIZED;
    }

    /**
     * 写失败响应。
     *
     * @param response 响应
     * @param status   状态码
     * @param code     失败码
     * @param message  失败说明
     * @throws IOException 写失败
     */
    private void reject(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"code\":\"" + code
                + "\",\"error\":\"" + message + "\"}");
    }

    /**
     * 取调用方 IP（优先 X-Forwarded-For 首个值）。
     *
     * @param request 请求
     * @return IP
     */
    private String remoteIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.isNotBlank(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
