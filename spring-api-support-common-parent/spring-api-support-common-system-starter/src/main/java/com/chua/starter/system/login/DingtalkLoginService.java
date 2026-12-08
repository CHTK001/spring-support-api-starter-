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
 * 钉钉登录服务
 * <p>处理钉钉用户的登录验证与授权</p>
 *
 * @since 2024/12/28
 * @author CH
 */
@Slf4j
@Service
@LoginType("DINGTALK")
@Tag(name = "钉钉登录", description = "基于钉钉OAuth的用户登录验证")
public class DingtalkLoginService extends AbstractUserLoginService {

    /**
     * 登录类型前缀
     */
    private static final String LOGIN_TYPE_PREFIX = "dingtalk";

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
        String baseId = user.getSysUserId() + "DINGTALK";
        return new String[]{
                DigestUtils.md5Hex(baseId) + "DINGTALK",
                DigestUtils.md5Hex(baseId)
        };
    }

    /**
     * 钉钉用户登录验证
     *
     * @param dingtalkId 钉钉用户唯一标识（unionid或打开id）
     * @param password   不使用，可为空
     * @param address    客户端IP地址
     * @param ext        扩展参数，可为空
     * @return 用户信息，若验证失败则message字段包含错误信息
     */
    @Override
    public UserResume checkLogin(String dingtalkId, String password, String address, Object ext) {
        log.debug("钉钉登录请求: dingtalkId={}, IP={}", dingtalkId, address);

        // 优先按登录账号的第三方绑定查用户；没有账号绑定时回退旧 sys_user_third_party
        SysUser user = null;
        SysLoginAccount account = loginAccountThirdPartyBridge.findAccount("DINGTALK", dingtalkId);
        if (account != null) {
            user = sysUserMapper.selectById(account.getSysUserId());
        } else {
            SysUserThirdParty thirdParty = sysUserThirdPartyService.getByThirdPartyUid(
                    SysUserThirdParty.Type.DINGTALK.name(), dingtalkId);
            if (thirdParty != null && thirdParty.getSysUserId() != null) {
                user = sysUserMapper.selectById(thirdParty.getSysUserId());
            }
        }

        if (null == user) {
            log.warn("钉钉登录失败: 未找到关联用户 dingtalkId={}", dingtalkId);
            return new UserResume("账号未绑定，请先绑定钉钉账号");
        }

        if (SystemConstant.USER_STATUS_ENABLED != user.getSysUserStatus()) {
            log.warn("钉钉登录失败: 账户已禁用 userId={}", user.getSysUserId());
            return new UserResume("账号已被禁用");
        }

        log.info("钉钉登录成功: {} (ID:{}), dingtalkId={}", user.getSysUserUsername(), user.getSysUserId(), dingtalkId);
        loginAccountThirdPartyBridge.ensureBinding("DINGTALK", user, dingtalkId);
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
