package com.chua.starter.system.login;

import com.chua.starter.account.manage.login.SysLoginAccount;
import com.chua.starter.account.manage.login.SysLoginAccountThirdParty;
import com.chua.starter.account.manage.service.SysLoginAccountService;
import com.chua.starter.entity.system.SysUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 登录账号第三方绑定桥接。
 *
 * <p>第三方登录优先按登录账号的第三方绑定查用户；没有绑定时由调用方回退旧
 * sys_user_third_party。登录成功后补齐绑定（ensureBinding），使下次登录走账号路径。
 * 桥接失败只记 debug，不拦截本次登录。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
public class LoginAccountThirdPartyBridge {

    private final SysLoginAccountService loginAccountService;

    public LoginAccountThirdPartyBridge(SysLoginAccountService loginAccountService) {
        this.loginAccountService = loginAccountService;
    }

    /**
     * 按第三方提供方与 openId 查登录账号。
     *
     * @param provider 提供方（如 DINGTALK / GITHUB）
     * @param openId 第三方用户标识
     * @return 登录账号；查不到或异常时返回空
     */
    public SysLoginAccount findAccount(String provider, String openId) {
        try {
            SysLoginAccountThirdParty binding = loginAccountService.findThirdParty(normalize(provider), openId);
            if (binding == null) {
                return null;
            }
            return loginAccountService.findById(binding.getAccountId());
        } catch (Exception e) {
            log.debug("[login-account] 查询第三方绑定失败, provider={}, reason={}", provider, e.getMessage());
            return null;
        }
    }

    /**
     * 为已登录用户补齐第三方绑定（已有绑定则跳过）。
     *
     * @param provider 提供方
     * @param user 系统用户
     * @param openId 第三方用户标识
     */
    public void ensureBinding(String provider, SysUser user, String openId) {
        if (provider == null || openId == null || openId.isBlank()
                || user == null || user.getSysUserId() == null) {
            return;
        }
        String normalized = normalize(provider);
        try {
            if (loginAccountService.findThirdParty(normalized, openId) != null) {
                return;
            }
            SysLoginAccount account = loginAccountService.ensureAccount(user.getSysUserId(),
                    SysLoginAccount.TYPE_THIRD_PARTY, normalized + ":" + openId, null, null,
                    user.getSysUserStatus() == null ? Integer.valueOf(1) : user.getSysUserStatus(),
                    Integer.valueOf(1));
            if (account == null) {
                return;
            }
            SysLoginAccountThirdParty binding = new SysLoginAccountThirdParty();
            binding.setAccountId(account.getAccountId());
            binding.setProvider(normalized);
            binding.setOpenId(openId);
            loginAccountService.bindThirdParty(binding);
        } catch (Exception e) {
            log.debug("[login-account] 写入第三方绑定失败, provider={}, user={}, reason={}",
                    normalized, user.getSysUserId(), e.getMessage());
        }
    }

    private String normalize(String provider) {
        return provider == null ? "" : provider.trim().toUpperCase(Locale.ROOT);
    }
}
