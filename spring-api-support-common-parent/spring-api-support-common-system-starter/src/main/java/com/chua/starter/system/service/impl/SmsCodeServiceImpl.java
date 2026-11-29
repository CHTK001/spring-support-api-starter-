// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.system.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.utils.CookieUtil;
import com.chua.spring.support.utils.RequestUtils;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.mapper.SysUserMapper;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.sso.pojo.LoginResult;
import com.chua.starter.sso.service.SsoSettingService;
import com.chua.starter.sso.support.ThirdPartyPendingBindStore;
import com.chua.starter.system.pojo.verify.VerifyCodeSentVO;
import com.chua.starter.system.service.VerifyCodeService;
import com.chua.starter.system.pojo.SmsCodeRequest;
import com.chua.starter.system.pojo.SmsLoginRequest;
import com.chua.starter.system.service.SmsCodeService;
import com.chua.starter.system.service.SysLoginService;
import com.chua.starter.system.service.VerifiedPhoneIdentityService;
import static com.chua.starter.system.constant.SystemConstant.USER_STATUS_ENABLED;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 短信验证码服务实现
 * <p>验证码生成、存储、限频与消费复用通用验证码服务；本类负责本地账号登录与注册。</p>
 *
 * @since 2024/12/11
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsCodeServiceImpl implements SmsCodeService {

    /** 此公开入口实际支持的验证码场景；二次认证由服务端内部创建独立场景。 */
    private static final String BIZ_LOGIN = "login";

    /** 共用验证码策略。 */
    private final VerifyCodeService verifyCodeService;
    /** 手机号自动注册开关。 */
    private final SsoSettingService ssoSettingService;
    /**
     * SYS用户映射器
    */
    private final SysUserMapper sysUserMapper;
    /**
     * syslogin服务
    */
    private final SysLoginService sysLoginService;
    /** 短信与小程序共用的手机号账号注册规则。 */
    private final VerifiedPhoneIdentityService phoneIdentityService;
    private final ThirdPartyPendingBindStore pendingBinds;

    @Override
    /**
     * 发送编码
    */
    public ReturnResult<VerifyCodeSentVO> sendCode(SmsCodeRequest request) {
        String phone = request.phone();
        String bizType = request.bizType();
        if (!BIZ_LOGIN.equals(bizType)) {
            return ReturnResult.illegal("暂不支持的短信验证码场景");
        }
        log.debug("发送短信验证码: phone={}, bizType={}", phone, bizType);

        // 登录业务：未注册手机号也允许获取验证码（验证后按开关自动注册或绑定已有账号）；
        // 同手机号已存在账号但处于禁用态时仍拦截，避免给禁用账号发码
        if (BIZ_LOGIN.equals(bizType)) {
            SysUser user = sysUserMapper.selectList(
                    Wrappers.<SysUser>lambdaQuery()
                            .eq(SysUser::getSysUserPhone, phone)
            ).stream().findFirst().orElse(null);
            if (user != null && !Integer.valueOf(USER_STATUS_ENABLED).equals(user.getSysUserStatus())) {
                log.warn("手机号对应账号已被禁用: phone={}", phone);
                return ReturnResult.error("该账号已被禁用，请联系管理员");
            }
        }

        return verifyCodeService.send("SMS", bizType, phone);
    }

    @Override
    /**
     * 验证编码
    */
    public boolean verifyCode(String phone, String code, String bizType) {
        return verifyCodeService.verify("SMS", bizType, phone, code);
    }

    @Override
    /**
     * Login
    */
    public ReturnResult<LoginResult> login(SmsLoginRequest request, HttpServletRequest httpRequest, HttpServletResponse response) {
        String phone = request.phone();
        String code = request.code();
        log.debug("短信验证码登录: phone={}", phone);

        // 验证验证码
        if (!verifyCode(phone, code, "login")) {
            return ReturnResult.error("验证码错误或已过期");
        }

        // 不允许历史重复手机号随机命中一个账号。
        var owners = sysUserMapper.selectList(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getSysUserPhone, phone)
        );
        if (owners.size() > 1) {
            return ReturnResult.error("手机号关联多个账号，请联系管理员处理");
        }
        SysUser user = owners.isEmpty() ? null : owners.getFirst();
        if (user != null && !Integer.valueOf(USER_STATUS_ENABLED).equals(user.getSysUserStatus())) {
            return ReturnResult.error("该账号已被禁用，请联系管理员");
        }

        if (user == null) {
            if (!ssoSettingService.isAutoRegisterEnabled("Phone")) {
                String bindToken = pendingBinds.create(new ThirdPartyPendingBindStore.PendingBind(
                        "PHONE", "phone", phone, "****" + phone.substring(phone.length() - 4),
                        "手机用户", null, null));
                return ReturnResult.ok(LoginResult.builder().bindToken(bindToken).build());
            }
            // 自动注册：以手机号创建账号并授予默认角色
            try {
                user = phoneIdentityService.resolve(phone, httpRequest);
            } catch (RuntimeException e) {
                log.warn("手机号注册未完成: exception={}", e.getClass().getSimpleName());
                return ReturnResult.error("账号自动注册失败，请稍后重试");
            }
            if (user == null) {
                log.error("手机号自动注册失败: phone={}", phone);
                return ReturnResult.error("账号自动注册失败，请稍后重试");
            }
            log.info("手机号未注册，已自动注册并登录: phone={}, userId={}", phone, user.getSysUserId());
        }

        Map<String, Object> ext = new HashMap<>();
        ext.put("loginType", "sms");
        ext.put("address", RequestUtils.getIpAddress(httpRequest));
        LoginAuthResult accessToken = sysLoginService.issueVerifiedLogin(user, AuthType.SMS, ext);
        if (accessToken != null && accessToken.getSecondFactor() != null) {
            return ReturnResult.ok(LoginResult.builder().secondFactor(accessToken.getSecondFactor()).build());
        }

        if (accessToken == null || StringUtils.isEmpty(accessToken.getToken())) {
            log.error("获取 Token 失败: phone={}", phone);
            return ReturnResult.error("登录失败，请重试");
        }

        // 构建登录结果
        LoginResult loginResult = LoginResult.builder()
                .userInfo(accessToken.getUserResume() != null
                        ? sysLoginService.buildUserInfo(accessToken.getUserResume())
                        : sysLoginService.getUserLoginInfo(accessToken.getToken()))
                .tokenType("Bearer")
                .accessToken(accessToken.getToken())
                .refreshToken(accessToken.getRefreshToken())
                .build();

        // 设置 Cookie
        CookieUtil.set(response, "x-oauth-cookie", accessToken.getToken(), true);

        log.info("短信验证码登录成功: phone={}, userId={}", phone, user.getSysUserId());
        return ReturnResult.ok(loginResult);
    }

}
