package com.chua.starter.payment.config;

import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.oauth.client.support.wrapper.OAuthHttpServletRequestWrapper;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 宿主鉴权打通：把所有请求包装为「本地管理员」身份。
 *
 * <p>{@code PaymentAccountPrincipalResolver} 只认 {@link OAuthHttpServletRequestWrapper}
 * 或 {@code OAuthPrincipal}，而 {@code plugin.oauth.local-admin-fallback} 兜底路径
 * 传递的是原始 request（未包装），resolver 取不到身份。这里以最高优先级过滤器
 * 提前包装请求，使业务侧鉴权解析器拿到管理员身份；同时开启 fallback，
 * 让 AuthFilter 对无令牌请求放行（包装请求原样穿过 fallback 分支）。</p>
 *
 * <p>仅限内网验收 / 联调环境使用，严禁照搬到对外环境。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Configuration
public class PaymentHostAuthFilterConfig {

    @Bean
    public FilterRegistrationBean<HostAuthFilter> hostAuthFilterRegistration() {
        FilterRegistrationBean<HostAuthFilter> registration = new FilterRegistrationBean<>(new HostAuthFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        registration.setName("paymentHostAuthFilter");
        registration.setAsyncSupported(true);
        return registration;
    }

    /**
     * 本地管理员请求包装过滤器。
     */
    static class HostAuthFilter implements Filter {

        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            if (request instanceof OAuthHttpServletRequestWrapper) {
                chain.doFilter(request, response);
                return;
            }
            UserResume resume = adminResume();
            OAuthHttpServletRequestWrapper wrapped =
                    OAuthHttpServletRequestWrapper.authenticated((HttpServletRequest) request, resume, "OAUTH_LOCAL");
            wrapped.setAttribute("userId", resume.getUserId());
            wrapped.setAttribute("username", resume.getUsername());
            RequestContextHolder.setRequestAttributes(
                    new ServletRequestAttributes(wrapped, (HttpServletResponse) response));
            chain.doFilter(wrapped, response);
        }
    }

    /**
     * 构建内置管理员身份（口径与 AuthFilter#applyLocalAdminFallback 一致）。
     *
     * @return 管理员 UserResume
     */
    static UserResume adminResume() {
        UserResume resume = new UserResume();
        resume.setUserId("1");
        resume.setUid("1");
        resume.setUsername("admin");
        resume.setRoles(Set.of("SUPER_ADMIN", "ADMIN"));
        resume.setPermission(Set.of("ADMIN"));
        Map<String, Object> ext = new HashMap<>(8);
        ext.put("sysUserId", 1L);
        ext.put("sysUserUsername", "admin");
        ext.put("sysUserNickname", "本地管理员");
        resume.setExt(ext);
        return resume;
    }
}
