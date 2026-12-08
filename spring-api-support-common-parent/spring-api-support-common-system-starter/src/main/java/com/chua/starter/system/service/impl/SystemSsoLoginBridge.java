package com.chua.starter.system.service.impl;

import com.chua.spring.support.utils.RequestUtils;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.entity.system.SysUserThirdParty;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.service.SimpleSysUserService;
import com.chua.starter.sso.pojo.UserInfoVO;
import com.chua.starter.sso.service.SsoLoginBridge;
import com.chua.starter.sso.service.SysUserThirdPartyService;
import com.chua.starter.sso.support.ThirdPartyPendingBindStore;
import com.chua.starter.system.constant.SystemConstant;
import com.chua.starter.system.properties.SystemSecurityProperties;
import com.chua.starter.system.service.SysLoginService;
import com.chua.starter.common.support.security.PasswordUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.dao.DataAccessException;

import java.util.UUID;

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

    /**
     * 账号撞名时短后缀重试次数
     */
    private static final int USERNAME_SUFFIX_RETRY = 5;

    final SimpleSysUserService simpleSysUserService;
    final SysLoginService sysLoginService;
    final SysUserThirdPartyService sysUserThirdPartyService;
    final TransactionTemplate transactionTemplate;
    final SystemSecurityProperties securityProperties;
    /** 手机号注册与关联的唯一实现。 */
    final com.chua.starter.system.service.VerifiedPhoneIdentityService phoneIdentityService;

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
        if (!Integer.valueOf(SystemConstant.USER_STATUS_ENABLED).equals(user.getSysUserStatus())
                || !Integer.valueOf(SystemConstant.NOT_DELETED).equals(user.getSysUserDelete())) {
            log.warn("SSO 登录失败: 账户已禁用 - {}", user.getSysUserUsername());
            return false;
        }
        // 口令校验: 与密码登录共用 PasswordUtils, 算法不一致会导致改密后三方登录失败
        return PasswordUtils.matches(rawPassword, user.getSysUserSalt(), user.getSysUserPassword());
    }

    @Override
    public void updateUser(SysUser user) {
        if (!simpleSysUserService.updateById(user)) {
            throw new IllegalStateException("绑定账号资料更新失败");
        }
    }

    @Override
    public boolean bindVerifiedPhone(SysUser user, String phone) {
        if (user == null || phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            return false;
        }
        TransactionTemplate phoneTransaction = new TransactionTemplate(transactionTemplate.getTransactionManager());
        phoneTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        phoneTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
        try {
            return Boolean.TRUE.equals(phoneTransaction.execute(status -> {
            // 锁住完整手机号范围（包括未命中的间隙），防止跨用户同时绑定或同时注册。
            var owners = simpleSysUserService.lambdaQuery().eq(SysUser::getSysUserPhone, phone)
                    .last("FOR UPDATE").list();
            if (owners.stream().anyMatch(owner -> !user.getSysUserId().equals(owner.getSysUserId()))) {
                return false;
            }
            boolean updated = simpleSysUserService.lambdaUpdate()
                    .eq(SysUser::getSysUserId, user.getSysUserId())
                    .eq(SysUser::getSysUserStatus, SystemConstant.USER_STATUS_ENABLED)
                    .eq(SysUser::getSysUserDelete, SystemConstant.NOT_DELETED)
                    .and(query -> query.isNull(SysUser::getSysUserPhone)
                            .or().eq(SysUser::getSysUserPhone, "")
                            .or().eq(SysUser::getSysUserPhone, phone))
                    .set(SysUser::getSysUserPhone, phone).update();
            if (updated) {
                user.setSysUserPhone(phone);
            }
            return updated;
            }));
        } catch (DataAccessException e) {
            log.warn("手机号绑定事务冲突: userId={}, exception={}",
                    user.getSysUserId(), e.getClass().getSimpleName());
            return false;
        }
    }

    @Override
    public LoginAuthResult issueLocalToken(SysUser user) {
        return sysLoginService.issueLocalToken(user);
    }

    @Override
    public SysUser resolveVerifiedPhone(String phone, HttpServletRequest request) {
        return phoneIdentityService.resolve(phone, request);
    }

    @Override
    public LoginAuthResult issueVerifiedLogin(SysUser user,
            com.chua.starter.oauth.client.support.enums.AuthType type, java.util.Map<String, Object> ext) {
        return sysLoginService.issueVerifiedLogin(user, type, ext);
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

    @Override
    public SysUser registerThirdPartyUser(ThirdPartyPendingBindStore.PendingBind pending, HttpServletRequest request) {
        if (pending == null || StringUtils.isBlank(pending.uid())) {
            log.warn("三方自动注册失败: 三方身份或 uid 缺失");
            return null;
        }
        // 用户名直接用三方内部 id（GitHub 数字 id），不加盐值前缀；撞名追加短后缀，不中断登录
        String base = pending.uid().trim();
        String username = base;
        boolean renamed = false;
        for (int attempt = 0; findByUsername(username) != null; attempt++) {
            if (attempt >= USERNAME_SUFFIX_RETRY) {
                log.warn("三方自动注册失败: 账号撞名且后缀重试耗尽 - uid={}", base);
                return null;
            }
            username = base + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 4);
            renamed = true;
        }
        // 随机不可用口令：明文不落任何地方，该账号只能经三方登录，无法用密码登录
        String rawPassword = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        SysUser user = new SysUser();
        user.setSysUserUsername(username);
        user.setSysUserNickname(StringUtils.isNotBlank(pending.nickname()) ? pending.nickname() : username);
        user.setSysUserAvatar(StringUtils.isNotBlank(pending.avatar()) ? pending.avatar() : null);
        user.setSysUserEmail(StringUtils.isNotBlank(pending.email()) ? pending.email() : null);
        user.setSysUserSalt(UUID.randomUUID().toString().replace("-", "")
                .substring(0, securityProperties.getSaltLength()));
        user.setSysUserPassword(PasswordUtils.encrypt(rawPassword, user.getSysUserSalt()));
        user.setSysUserInSystem(SystemConstant.IN_SYSTEM_NO);
        user.setSysUserDelete(SystemConstant.NOT_DELETED);
        user.setSysUserStatus(SystemConstant.USER_STATUS_ENABLED);
        // 新建账号的邮箱一律未验证；默认值口径与 saveUser 对齐
        user.setSysUserEmailVerified(0);
        user.setSysUserEmailVerifyTime(null);
        user.setSysUserLongCount(0);
        user.setSysUserMustChangePassword(0);
        user.setSysUserRegisterIp(RequestUtils.getIpAddress(request));
        try {
            transactionTemplate.execute(status -> {
                if (!simpleSysUserService.save(user) || user.getSysUserId() == null) {
                    throw new IllegalStateException("三方账号保存失败");
                }
                SysUserThirdParty thirdParty = new SysUserThirdParty();
                thirdParty.setSysUserId(user.getSysUserId());
                thirdParty.setSysUserThirdPartyType(pending.bindType());
                thirdParty.setSysUserThirdPartyName(StringUtils.defaultString(
                        StringUtils.isNotBlank(pending.username()) ? pending.username() : pending.nickname(),
                        pending.bindType()));
                thirdParty.setSysUserThirdPartyUid(pending.uid());
                thirdParty.setSysUserThirdPartyValue(pending.email());
                if (!sysUserThirdPartyService.save(thirdParty)) {
                    throw new IllegalStateException("三方身份保存失败");
                }
                return Boolean.TRUE;
            });
        } catch (Exception e) {
            log.error("三方自动注册失败: platform={}, uid={}", pending.extLoginType(), pending.uid(), e);
            return null;
        }
        if (renamed) {
            log.warn("三方自动注册账号撞名: uid={} 已改用账号 {}", base, username);
        }
        log.info("三方自动注册完成: platform={}, uid={}, userId={}", pending.extLoginType(), pending.uid(), user.getSysUserId());
        return user;
    }
}
