package com.chua.starter.system.service.impl;

import com.chua.starter.entity.system.SysUser;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.service.SimpleSysUserService;
import com.chua.starter.sso.pojo.UserInfoVO;
import com.chua.starter.sso.service.SsoLoginBridge;
import com.chua.starter.system.constant.SystemConstant;
import com.chua.starter.system.service.SysLoginService;
import com.chua.starter.system.util.PasswordUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * SSO 登录桥接实现（system 宿主侧）
 *
 * <p>把 sso 模块的第三方登录编排接到本系统的本地账号体系：
 * 账号查询 / 口令校验 / 令牌签发 / 用户信息组装均复用密码登录同源逻辑。</p>
 *
 * <p>依赖方向：system → sso（本类实现 sso 的 {@link SsoLoginBridge} SPI）。</p>
 *
 * @since 2026/11/24
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SystemSsoLoginBridge implements SsoLoginBridge {

    final SimpleSysUserService simpleSysUserService;
    final SysLoginService sysLoginService;

    @Override
    public SysUser findByUsername(String username) {
        return simpleSysUserService.lambdaQuery()
                .eq(SysUser::getSysUserUsername, username)
                .one();
    }

    @Override
    public SysUser getById(Integer userId) {
        return simpleSysUserService.getById(userId);
    }

    @Override
    public boolean verifyPassword(SysUser user, String rawPassword) {
        if (user == null) {
            return false;
        }
        if (SystemConstant.USER_STATUS_ENABLED != user.getSysUserStatus()) {
            log.warn("SSO 登录失败: 账户已禁用 - {}", user.getSysUserUsername());
            return false;
        }
        // 口令校验: 与密码登录共用 PasswordUtils, 算法不一致会导致改密后三方登录失败
        return PasswordUtils.matches(rawPassword, user.getSysUserSalt(), user.getSysUserPassword());
    }

    @Override
    public void updateUser(SysUser user) {
        simpleSysUserService.updateById(user);
    }

    @Override
    public LoginAuthResult issueLocalToken(SysUser user) {
        return sysLoginService.issueLocalToken(user);
    }

    @Override
    public UserInfoVO buildUserInfo(UserResume userResume) {
        return sysLoginService.buildUserInfo(userResume);
    }

    @Override
    public UserInfoVO getUserLoginInfo(String token) {
        return sysLoginService.getUserLoginInfo(token);
    }

    @Override
    public SysUser getCallbackUser(String userId) {
        return simpleSysUserService.getById(userId);
    }

    @Override
    public void updateCallbackUser(SysUser user) {
        simpleSysUserService.updateById(user);
    }
}
