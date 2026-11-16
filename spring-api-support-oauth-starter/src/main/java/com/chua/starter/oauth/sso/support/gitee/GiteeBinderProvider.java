package com.chua.starter.oauth.sso.support.gitee;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.oauth.client.support.user.UserResult;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.oauth.sso.support.check.LoginCheck;
import com.chua.starter.oauth.sso.support.condition.OnBeanCondition;
import com.chua.starter.oauth.sso.support.properties.AuthServerProperties;
import com.chua.starter.oauth.sso.support.properties.CasProperties;
import com.chua.starter.oauth.sso.support.properties.ThirdPartyBinderProperties;
import com.chua.starter.system.service.GiteeService;
import com.chua.starter.oauth.sso.support.token.TokenResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@RequestMapping("${plugin.auth.server.context-path:/gitee/bind}")
@Tag(name = "Gitee账号绑定", description = "提供将Gitee账号与系统账号绑定的功能")
public class GiteeBinderProvider implements InitializingBean, ApplicationContextAware {

    /**
     * 日志
     */
    private static final System.Logger LOG = System.getLogger(GiteeBinderProvider.class.getName());

    final CasProperties casProperties; // cas属性
    final ThirdPartyBinderProperties thirdPartyBinderProperties; // thirdpartybinder属性
    final LoginCheck loginCheck; // login检查
    final AuthServerProperties authServerProperties; // 认证服务端属性
    /**
     * 认证状态缓存
    */
    private final AuthStateCache authStateCache = AuthDefaultStateCache.INSTANCE;
    /**
     * Gitee服务
    */
    private GiteeService giteeService;
    /**
     * 认证请求
    */
    private AuthGiteeRequest authRequest;
    @Value("${plugin.auth.server.context-path:}")
    /**
     * 上下文路径
    */
    private String contextPath;

    /**
     * gitee页面
     *
     * @return 登录页
     */
    @GetMapping("/callback")
    @Operation(
            summary = "Gitee绑定回调",
            description = "接收Gitee授权后的回调请求，处理账号绑定",
            responses = {
                    @ApiResponse(responseCode = "302", description = "重定向到指定页面")
            }
    )
    /**
     * third索引
     * @param authCallback 认证callback
     * @param attributes attributes
     * @param request 请求
     * @param response 响应
     * @return 重定向视图
     */
    public RedirectView thirdIndex(
            @Parameter(description = "Gitee授权回调参数") AuthCallback authCallback,
            RedirectAttributes attributes,
            HttpServletRequest request,
            HttpServletResponse response) {
        RedirectView view = new RedirectView();
        view.setUrl("/");
//        view.addStaticAttribute("Set-Cookie", CookieUtil.toString(request.getCookies()));
        AuthResponse<AuthUser> authResponse = authRequest.login(authCallback);
        AuthUser data = authResponse.getData();
        if (null == data) {
            return view;
        }
        String state = authCallback.getState();
        String token = authStateCache.get(state + "_info");
        String callback = authStateCache.get(state + "_callback");
        if (StringUtils.isBlank(token)) {
            return view;
        }

        String tokenManagement = authServerProperties.getTokenManagement();
        TokenResolver tokenResolver = loginCheck.resolveTokenResolver(tokenManagement);
        ReturnResult<UserResume> result = tokenResolver.resolve(null, token);
        if (null != giteeService) {
            giteeService.binder(data, result.getData());
        }
        view.setUrl(callback);
        return view;
    }

    /**
     * gitee页面
     *
     * @return 登录页
     * @param @RequestParam("loginCode" @RequestParam("loginCode"
     * @param loginCode login编码，不允许为 null
     * @param callback 回调，不允许为 null
     */
    @ResponseBody
    @GetMapping("loginCodeType")
    public String gitee(@RequestParam("loginCode") String loginCode, String callback) {
        String state = AuthStateUtils.createState();
        authStateCache.cache(state + "_info", loginCode);
        authStateCache.cache(state + "_callback", URLDecoder.decode(callback, StandardCharsets.UTF_8));
        return authRequest.authorize(state);
    }

    @Override
    /**
     * 之后属性设置
    */
    public void afterPropertiesSet() throws Exception {
        this.authRequest = new AuthGiteeRequest(AuthConfig.builder()
                .clientId(thirdPartyBinderProperties.getGitee().getClientId())
                .clientSecret(thirdPartyBinderProperties.getGitee().getClientSecret())
                .redirectUri(thirdPartyBinderProperties.getGitee().getRedirectUri())
                .build(), authStateCache);
    }

    @Override
    /**
     * 设置application上下文
    */
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        try {
            giteeService = applicationContext.getBean(GiteeService.class);
        } catch (BeansException e) {
            LOG.log(System.Logger.Level.DEBUG, "[gitee] 获取 GiteeService 失败，已忽略: " + e.getMessage(), e);
        }
    }
}
