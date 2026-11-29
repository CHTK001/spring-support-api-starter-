package com.chua.payment.support.support;

import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import org.springframework.beans.factory.ObjectProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Set;
import com.chua.common.support.utils.CollectionUtils;
/**
 * 通过公共鉴权契约解析当前请求的登录账户。
 *
 * @author CH
 * @since 4.0.0.50
 */

@Component
public class PaymentAccountPrincipalResolver {

    private final ObjectProvider<AuthService> authServiceProvider;

    public PaymentAccountPrincipalResolver(ObjectProvider<AuthService> authServiceProvider) {
        this.authServiceProvider = authServiceProvider;
    }

    /**
     * 解析当前登录用户
     * @param request 请求
     * @return 返回值
    */
    public CurrentUser resolve(HttpServletRequest request) {
        AuthService authService = authServiceProvider.getIfAvailable();
        CurrentUser user = authService == null ? null : authService.getCurrentUser();
        if (user == null || !StringUtils.hasText(user.getUserId()) || "0".equals(user.getUserId().trim())) {
            return null;
        }
        return user;
    }

    /**
     * 解析用户标识
     *
     * @param request 请求
     * @return 解析出的用户标识
     */
    public Long resolveUserId(HttpServletRequest request) {
        return parseUserId(resolve(request));
    }

    /**
     * 解析用户标识
     *
     * @param userResume 用户信息
     * @return 解析出的用户标识
     */
    public Long parseUserId(CurrentUser userResume) {
        if (userResume == null || !StringUtils.hasText(userResume.getUserId())) {
            return null;
        }
        try {
            return Long.parseLong(userResume.getUserId().trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * 是否为管理员
     *
     * @param userResume 用户信息
     * @return 是否为管理员
     */
    public boolean isAdmin(CurrentUser userResume) {
        if (userResume == null) {
            return false;
        }
        Set<String> roles = userResume.getRoles();
        if (CollectionUtils.isEmpty(roles)) {
            return false;
        }
        return roles.stream().map(it -> it == null ? "" : it.trim().toUpperCase(Locale.ROOT))
                .anyMatch(it -> "ADMIN".equals(it) || "SUPER_ADMIN".equals(it) || "SUPERADMIN".equals(it));
    }
}
