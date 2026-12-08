package com.chua.starter.system.login;

import com.chua.common.support.utils.DigestUtils;
import com.chua.starter.account.manage.login.SysLoginAccount;
import com.chua.starter.oauth.client.support.annotation.LoginType;
import com.chua.starter.oauth.client.support.user.UserResult;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.entity.system.SysUserThirdParty;
import com.chua.starter.system.constant.SystemConstant;
import com.chua.starter.sso.service.SysUserThirdPartyService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * GitHub 登录服务
 * <p>处理 Github 用户的登录验证与授权</p>
 *
 * @since 2024/12/28
 * @author CH
 */
@Slf4j
@Service
@LoginType("github")
@Tag(name = "Github登录", description = "基于Github OAuth的用户登录验证")
public class GithubLoginService extends AbstractUserLoginService {

    /**
     * 登录类型前缀
     */
    private static final String LOGIN_TYPE_PREFIX = "github";

    @Autowired
    /**
     * SYS用户thirdpartymapper
    */
    private SysUserThirdPartyService sysUserThirdPartyService;

    /** 登录账号第三方绑定桥接。 */
    @Autowired
    private LoginAccountThirdPartyBridge loginAccountThirdPartyBridge;

    @Override
    /**
     * 获取login类型前缀
    */
    protected String getLoginTypePrefix() {
        return LOGIN_TYPE_PREFIX;
    }

    @Override
    /**
     * generate用户标识
    */
    protected String[] generateUserIds(SysUser user) {
        String baseId = user.getSysUserId() + "GITHUB";
        return new String[]{
                DigestUtils.md5Hex(baseId) + "GITHUB",
                DigestUtils.md5Hex(baseId)
        };
    }

    /**
     * GitHub 用户登录验证
     *
     * @param githubId   GitHub 用户唯一标识
     * @param password   不使用，可为空
     * @param address    客户端IP地址
     * @param ext        扩展参数，可为空
     * @return 用户信息，若验证失败则message字段包含错误信息
     */
    @Override
    public UserResume checkLogin(String githubId, String password, String address, Object ext) {
        log.debug("Github登录请求: githubId={}, IP={}", githubId, address);

        // 优先按登录账号的第三方绑定查用户；没有账号绑定时回退旧 sys_user_third_party
        SysUser user = null;
        SysLoginAccount account = loginAccountThirdPartyBridge.findAccount(
                SysUserThirdParty.Type.GITHUB.name(), githubId);
        if (account != null) {
            user = sysUserMapper.selectById(account.getSysUserId());
        } else {
            SysUserThirdParty thirdParty = sysUserThirdPartyService.getByThirdPartyUid(
                    SysUserThirdParty.Type.GITHUB.name(), githubId);
            if (thirdParty != null && thirdParty.getSysUserId() != null) {
                user = sysUserMapper.selectById(thirdParty.getSysUserId());
            }
        }

        if (null == user) {
            log.warn("Github登录失败: 未找到关联用户 githubId={}", githubId);
            return new UserResume("账号未绑定，请先绑定Github账号");
        }

        if (SystemConstant.USER_STATUS_ENABLED != user.getSysUserStatus()) {
            log.warn("Github登录失败: 账户已禁用 userId={}", user.getSysUserId());
            return new UserResume("账号已被禁用");
        }

        log.info("Github登录成功: {} (ID:{}), githubId={}", user.getSysUserUsername(), user.getSysUserId(), githubId);
        loginAccountThirdPartyBridge.ensureBinding(SysUserThirdParty.Type.GITHUB.name(), user, githubId);
        return loginInfo(user.getSysUserUsername(), user, address);
    }

    @Override
    /**
     * Upgrade
    */
    public UserResume upgrade(UserResult userResult) {
        SysUser user = sysUserMapper.selectById(userResult.getUserId());
        if (null == user) {
            return new UserResume("账号不存在");
        }
        if (SystemConstant.USER_STATUS_ENABLED != user.getSysUserStatus()) {
            return new UserResume("账号已被禁用");
        }
        UserResume result = loginInfo(userResult.getUsername(), user, null);
        result.setLoginType(userResult.getLoginType());
        return result;
    }
}
