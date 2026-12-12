package com.chua.starter.system.login;

import com.chua.starter.account.manage.login.SysLoginAccount;
import com.chua.starter.account.manage.service.SysLoginAccountService;
import com.chua.starter.entity.system.SysUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 登录账号桥接。
 *
 * <p>优先使用 account-starter 的登录账号；账号服务未装配或查询异常时返回空，
 * 调用方据此回退到 sys_user 旧字段。桥接只做查询与触达，不改写旧用户表口径，
 * 避免登录路径因账号表缺失（旧库未回填）整体不可用。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
public class LoginAccountBridge {

    private final SysLoginAccountService loginAccountService;

    public LoginAccountBridge(SysLoginAccountService loginAccountService) {
        this.loginAccountService = loginAccountService;
    }

    /**
     * 按登录主体（用户名 / 手机号 / 邮箱）查登录账号。
     *
     * @param principal 登录主体
     * @return 登录账号；未启用或查不到时返回空
     */
    public SysLoginAccount findAccount(String principal) {
        if (loginAccountService == null) {
            return null;
        }
        try {
            return loginAccountService.findByPrincipal(principal);
        } catch (Exception e) {
            log.debug("[login-account] 查询账号失败, principal={}, reason={}", principal, e.getMessage());
            return null;
        }
    }

    /**
     * 校验登录账号口令摘要。
     *
     * @param account 登录账号
     * @param credential 客户端提交的口令
     * @return 匹配返回 true
     */
    public boolean matches(SysLoginAccount account, String credential) {
        try {
            return loginAccountService.matches(account, credential);
        } catch (Exception e) {
            log.debug("[login-account] 口令校验失败, account={}, reason={}",
                    account == null ? null : account.getAccountId(), e.getMessage());
            return false;
        }
    }

    /**
     * 更新登录账号最近登录时间。
     *
     * @param account 登录账号
     */
    public void touch(SysLoginAccount account) {
        try {
            loginAccountService.touchLastLogin(account.getAccountId());
        } catch (Exception e) {
            log.debug("[login-account] 更新登录时间失败, account={}, reason={}",
                    account == null ? null : account.getAccountId(), e.getMessage());
        }
    }

    /**
     * 为旧库用户补建登录账号（PASSWORD / PHONE / EMAIL 三种标识）。
     *
     * @param user 系统用户
     */
    public void ensureAccount(SysUser user) {
        if (user == null || user.getSysUserId() == null) {
            return;
        }
        try {
            ensure(user, SysLoginAccount.TYPE_PASSWORD, user.getSysUserUsername(), 0);
            ensure(user, SysLoginAccount.TYPE_PHONE, user.getSysUserPhone(), 0);
            Integer verified = user.getSysUserEmailVerified();
            ensure(user, SysLoginAccount.TYPE_EMAIL, user.getSysUserEmail(),
                    verified == null ? 0 : verified.intValue());
        } catch (Exception e) {
            log.debug("[login-account] 补建账号失败, user={}, reason={}",
                    user.getSysUserId(), e.getMessage());
        }
    }

    private void ensure(SysUser user, String type, String identifier, int verified) {
        if (identifier == null || identifier.isBlank()) {
            return;
        }
        loginAccountService.ensureAccount(user.getSysUserId(), type, identifier,
                user.getSysUserPassword(), user.getSysUserSalt(),
                user.getSysUserStatus() == null ? Integer.valueOf(1) : user.getSysUserStatus(),
                Integer.valueOf(verified));
    }
}
