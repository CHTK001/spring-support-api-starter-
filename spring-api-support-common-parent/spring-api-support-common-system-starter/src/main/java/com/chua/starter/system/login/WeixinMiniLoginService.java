package com.chua.starter.system.login;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.utils.DigestUtils;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.entity.system.SysUserThirdParty;
import com.chua.starter.account.manage.login.SysLoginAccount;
import com.chua.starter.oauth.client.support.annotation.LoginType;
import com.chua.starter.oauth.client.support.user.UserResult;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.system.constant.SystemConstant;
import com.chua.starter.sso.service.SysUserThirdPartyService;
import com.chua.starter.sso.service.SysWechatUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 微信小程序登录服务
 * <p>处理微信小程序用户的登录验证与授权</p>
 *
 * @since 2024/12/2
 * @author CH
 */
@Slf4j
@Service
@Spi("wechat_mini")
@LoginType("WECHAT")
@Tag(name = "微信小程序登录", description = "基于微信小程序OpenID的用户登录验证")
public class WeixinMiniLoginService extends AbstractUserLoginService {

    /**
     * 登录类型前缀
     */
    private static final String LOGIN_TYPE_PREFIX = "wechat";

    /**
     * 打开id映射缓存过期时间（分钟）
     */
    private static final long OPENID_CACHE_EXPIRE = 60L;

    /**
     * 打开id映射缓存键前缀
     */
    private static final String OPENID_CACHE_PREFIX = "miniapp:openid:";

    @Autowired
    /**
     * SYS用户thirdpartymapper
    */
    private SysUserThirdPartyService sysUserThirdPartyService;

    @Autowired
    /**
     * syswechat用户映射器
    */
    private SysWechatUserService sysWechatUserService;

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
        String baseId = user.getSysUserId() + "WECHAT";
        return new String[]{
                DigestUtils.md5Hex(baseId) + "WECHAT",
                DigestUtils.md5Hex(baseId)
        };
    }

    @Override
    /**
     * 校验Login
    */
    public UserResume checkLogin(String openId, String password, String address, Object ext) {
        log.debug("微信小程序登录请求: OpenID={}, IP={}", openId, address);

        String cacheKey = OPENID_CACHE_PREFIX + openId;
        ValueOperations<String, String> ops = stringRedisTemplate.opsForValue();

        // 优先按登录账号的第三方绑定查用户；没有账号绑定时回退缓存/旧 sys_user_third_party
        Integer sysUserId = null;
        SysLoginAccount account = loginAccountThirdPartyBridge.findAccount("WX_MINI_APP", openId);
        if (account != null) {
            sysUserId = account.getSysUserId();
            if (sysUserId != null) {
                ops.set(cacheKey, sysUserId.toString(), OPENID_CACHE_EXPIRE, TimeUnit.MINUTES);
            }
        } else {
            // 尝试从缓存获取用户标识
            String cachedUserId = ops.get(cacheKey);
            if (cachedUserId != null) {
                log.debug("OpenID缓存命中: {}", openId);
                sysUserId = Integer.valueOf(cachedUserId);
            } else {
                long startTime = System.currentTimeMillis();
                SysUserThirdParty thirdPartyUser = sysUserThirdPartyService.getByThirdPartyUid(
                        SysUserThirdParty.Type.WX_MINI_APP.name(), openId);
                log.debug("小程序用户查询耗时: {}ms", System.currentTimeMillis() - startTime);

                if (thirdPartyUser == null) {
                    log.warn("微信小程序登录失败: 未找到关联用户 OpenID={}", openId);
                    return new UserResume("账号不存在");
                }

                sysUserId = thirdPartyUser.getSysUserId();
                if (sysUserId != null) {
                    ops.set(cacheKey, sysUserId.toString(), OPENID_CACHE_EXPIRE, TimeUnit.MINUTES);
                }
            }
        }

        if (sysUserId == null) {
            log.warn("微信小程序登录失败: 关联记录中缺少用户ID OpenID={}", openId);
            return new UserResume("账号不存在");
        }

        SysUser user = sysUserMapper.selectById(sysUserId);
        if (null == user) {
            log.warn("微信小程序登录失败: 关联的系统用户不存在 ID={}", sysUserId);
            return new UserResume("账号不存在");
        }

        if (SystemConstant.USER_STATUS_ENABLED != user.getSysUserStatus()) {
            log.warn("微信小程序登录失败: 账户已禁用 ID={}", sysUserId);
            return new UserResume("账号已被禁用");
        }

        // 记录或更新微信用户基础信息
        sysWechatUserService.saveOrUpdateForUser(sysUserId, openId);

        log.info("微信小程序登录成功: {} (ID:{}), OpenID={}", user.getSysUserUsername(), user.getSysUserId(), openId);
        loginAccountThirdPartyBridge.ensureBinding("WX_MINI_APP", user, openId);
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
