package com.chua.starter.oauth.sso.support.gitee;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.system.service.GiteeService;
import com.chua.common.support.network.net.NetAddress;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.utils.LocaleUtils;
import com.chua.starter.common.support.utils.RequestUtils;
import com.chua.starter.oauth.client.support.user.LoginResult;
import com.chua.starter.oauth.sso.support.check.LoginCheck;
import com.chua.starter.oauth.sso.support.condition.OnBeanCondition;
import com.chua.starter.oauth.sso.support.properties.AuthServerProperties;
import com.chua.starter.oauth.sso.support.properties.CasProperties;
import com.chua.starter.oauth.sso.support.properties.ThirdPartyLoginProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import me.zhyd.oauth.cache.AuthDefaultStateCache;
import me.zhyd.oauth.cache.AuthStateCache;
import me.zhyd.oauth.config.AuthConfig;
import me.zhyd.oauth.model.AuthCallback;
import me.zhyd.oauth.model.AuthResponse;
import me.zhyd.oauth.model.AuthUser;
import me.zhyd.oauth.request.AuthGiteeRequest;
import me.zhyd.oauth.utils.AuthStateUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * gitee绑定账号
 *
 * @author CH
 * @since 4.0.0
 */
@Controller
@Conditional(OnBeanCondition.class)
@RequiredArgsConstructor
@RequestMapping("${plugin.auth.server.context-path:/gitee/login}")
@Tag(name = "Gitee登录", description = "提供Gitee第三方账号登录功能")
public class GiteeLoginProvider implements InitializingBean, ApplicationContextAware {

    /**
     * 日志
     */
    private static final System.Logger LOG = System.getLogger(GiteeLoginProvider.class.getName());

    final CasProperties casProperties; // cas属性
    final ThirdPartyLoginProperties thirdPartyLoginProperties; // thirdpartylogin属性
    final LoginCheck loginCheck; // login检查
    final AuthServerProperties authServerProperties; // 认证服务端属性
    private final AuthStateCache authStateCache = AuthDefaultStateCache.INSTANCE; // 认证状态缓存
    private GiteeService giteeService; // gitee服务
    private AuthGiteeRequest authRequest; // 认证请求
    @Value("${plugin.auth.server.context-path:}")
    private String contextPath; // 上下文路径

    /**
     * gitee页面
     *
     * @return 登录页
     */
    @GetMapping("/callback")
    /**
     * Gitee 登录回调处理。
     *
     * @param authCallback Gitee授权回调参数
     * @param attributes 重定向属性
     * @param request 请求
     * @param response 响应
     * @return 重定向视图
     */
    @Operation(
            summary = "Gitee登录回调",
            description = "接收Gitee登录后的回调请求，处理用户登录信息",
            responses = {
                    @ApiResponse(responseCode = "302", description = "重定向到指定页面")
            }
    )
    public RedirectView thirdIndex(
            @Parameter(description = "Gitee授权回调参数") AuthCallback authCallback,
            RedirectAttributes attributes,
            HttpServletRequest request,
            HttpServletResponse response) {
        AuthResponse<AuthUser> authResponse = authRequest.login(authCallback);
        RedirectView view = new RedirectView();
        String state = authCallback.getState();
        String loginCode = authStateCache.get(state + "_info");
        view.setUrl(loginCode);
        AuthUser data = authResponse.getData();
        if (null == data) {
            return view;
        }
        String callback = authStateCache.get(state + "_callback");
        ReturnResult<LoginResult> gitee = loginCheck.doLogin(RequestUtils.getIpAddress(request), data.getUuid(), data.getUsername(), "gitee", data);
        if (null != gitee && gitee.isOk()) {
            LoginResult data1 = gitee.getData();
            Cookie cookie = new Cookie(authServerProperties.getCookieName(), data1.getToken());
            cookie.setPath("/");
            NetAddress netAddress = NetAddress.of(callback);
            cookie.setDomain(netAddress.getHost());
            cookie.setMaxAge(Integer.MAX_VALUE);
            cookie.setSecure(true);
            response.addCookie(cookie);
//            response.addHeader("Set-Cookie", CookieUtil.toString(cookie) + "; SameSite = None; Secure;");
            response.setHeader("Access-Control-Allow-Credentials", "true");
            view.setUrl(StringUtils.defaultString(callback, "/"));
        } else {
            Cookie cookie = null;
            cookie = new Cookie("Access-Message", URLEncoder.encode(URLEncoder.encode(LocaleUtils.getMessage("message.login.binder"),
                StandardCharsets.UTF_8), StandardCharsets.UTF_8));
            cookie.setPath("/");
            NetAddress netAddress = NetAddress.of(callback);
            cookie.setDomain(netAddress.getHost());
            cookie.setMaxAge(Integer.MAX_VALUE);
            cookie.setSecure(true);
            response.addCookie(cookie);
        }
        return view;
    }

    /**
     * gitee页面
     *
     * @param loginCode 登录代码
     * @param callback 回调URL
     * @return 登录页 URL
     */
    @ResponseBody
    @GetMapping("loginCodeType")
    @Operation(
            summary = "获取Gitee登录URL",
            description = "获取跳转到Gitee登录页面的URL",
            responses = {
                    @ApiResponse(responseCode = "200", description = "返回Gitee登录URL")
            }
    )
    public String gitee(
            @Parameter(description = "登录代码", required = true) @RequestParam("loginCode") String loginCode,
            @Parameter(description = "回调URL") String callback) {
        String state = AuthStateUtils.createState();
        authStateCache.cache(state + "_info", URLDecoder.decode(loginCode, StandardCharsets.UTF_8));
        authStateCache.cache(state + "_callback", URLDecoder.decode(callback, StandardCharsets.UTF_8));
        return authRequest.authorize(state);
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        this.authRequest = new AuthGiteeRequest(AuthConfig.builder()
                .clientId(thirdPartyLoginProperties.getGitee().getClientId())
                .clientSecret(thirdPartyLoginProperties.getGitee().getClientSecret())
                .redirectUri(thirdPartyLoginProperties.getGitee().getRedirectUri())
                .build(), authStateCache);
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        try {
            giteeService = applicationContext.getBean(GiteeService.class);
        } catch (BeansException e) {
            LOG.log(System.Logger.Level.DEBUG, "[gitee] 获取 GiteeService 失败，已忽略: " + e.getMessage(), e);
        }
    }
}
