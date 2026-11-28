// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.system.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.network.ip.GeoCity;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.utils.CookieUtil;
import com.chua.spring.support.utils.RequestUtils;
import com.chua.starter.common.support.service.IptablesService;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.mapper.SysUserMapper;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.execute.AuthClientExecute;
import com.chua.starter.oauth.client.support.properties.AuthClientProperties;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.sso.pojo.LoginResult;
import com.chua.starter.sso.service.SsoSettingService;
import com.chua.starter.sso.support.ThirdPartyPendingBindStore;
import com.chua.starter.system.pojo.verify.VerifyCodeSentVO;
import com.chua.starter.system.service.VerifyCodeService;
import com.chua.starter.system.pojo.SmsCodeRequest;
import com.chua.starter.system.pojo.SmsLoginRequest;
import com.chua.starter.system.properties.SystemSecurityProperties;
import com.chua.starter.system.service.SmsCodeService;
import com.chua.starter.system.service.SysLoginService;
import com.chua.starter.system.service.SysUserRoleService;
import com.chua.starter.system.util.PasswordUtils;
import static com.chua.starter.system.constant.SystemConstant.IN_SYSTEM_NO;
import static com.chua.starter.system.constant.SystemConstant.NOT_DELETED;
import static com.chua.starter.system.constant.SystemConstant.USER_STATUS_ENABLED;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.TransactionDefinition;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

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

    /**
     * 短信注册账号的默认角色编码（sys_role.sys_role_code 的「普通用户」）
     */
    private static final String SMS_REGISTER_DEFAULT_ROLE_CODE = "USER";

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
    /**
     * 认证客户端配置（用于判断 static / 远程协议）
    */
    private final AuthClientProperties authClientProperties;

    /**
     * 用户角色服务：自动注册时给新账号授予默认角色
     */
    private final SysUserRoleService sysUserRoleService;

    /**
     * 事务模板：自动注册的用户与角色同事务落库
     */
    private final TransactionTemplate transactionTemplate;

    /**
     * 安全属性：密码盐长度
     */
    private final SystemSecurityProperties securityProperties;

    /**
     * IP 归属地服务：自动注册时记录注册地址
     */
    private final IptablesService iptablesService;

    @Override
    /**
     * 发送编码
    */
    public ReturnResult<VerifyCodeSentVO> sendCode(SmsCodeRequest request) {
        String phone = request.phone();
        String bizType = request.bizType();
        log.debug("发送短信验证码: phone={}, bizType={}", phone, bizType);

        // 登录业务：未注册手机号也允许获取验证码（验证后按开关自动注册或绑定已有账号）；
        // 同手机号已存在账号但处于禁用态时仍拦截，避免给禁用账号发码
        if ("login".equals(bizType)) {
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
                String bindToken = ThirdPartyPendingBindStore.create(new ThirdPartyPendingBindStore.PendingBind(
                        "PHONE", "phone", phone, "****" + phone.substring(phone.length() - 4),
                        "手机用户", null, null));
                return ReturnResult.ok(LoginResult.builder().bindToken(bindToken).build());
            }
            // 自动注册：以手机号创建账号并授予默认角色
            user = autoRegisterByPhone(phone, httpRequest);
            if (user == null) {
                log.error("手机号自动注册失败: phone={}", phone);
                return ReturnResult.error("账号自动注册失败，请稍后重试");
            }
            log.info("手机号未注册，已自动注册并登录: phone={}, userId={}", phone, user.getSysUserId());
        }

 // 获取 access令牌：static 复用本地令牌构建；远程协议经 OAuth 按用户标识签发
        LoginAuthResult accessToken;
        if (authClientProperties != null && "static".equalsIgnoreCase(authClientProperties.getProtocol())) {
            accessToken = sysLoginService.issueLocalToken(user);
        } else {
            Map<String, Object> ext = new HashMap<>();
            ext.put("loginType", "sms");
            ext.put("phone", phone);
            ext.put("address", RequestUtils.getIpAddress(httpRequest));
            accessToken = AuthClientExecute.getInstance()
                    .getAccessToken(String.valueOf(user.getSysUserId()), "", AuthType.SMS, ext);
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

    /**
     * 手机号自动注册：验证码校验通过后，以手机号创建启用态账号并授予默认角色。
     * <p>用户、角色同事务落库；密码为随机值（短信注册用户走验证码登录，密码不对外发放）。</p>
     *
     * @param phone   手机号
     * @param request 当前请求（用于记录注册 IP）
     * @return 新建的用户；失败返回 {@code null}
     */
    private SysUser autoRegisterByPhone(String phone, HttpServletRequest request) {
        try {
            // 串行化范围锁覆盖“未找到手机号”的间隙，与绑定路径使用同一索引范围。
            TransactionTemplate phoneTransaction = new TransactionTemplate(transactionTemplate.getTransactionManager());
            phoneTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            phoneTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
            return phoneTransaction.execute(status -> {
                var owners = sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getSysUserPhone, phone).last("FOR UPDATE"));
                if (!owners.isEmpty()) {
                    return owners.size() == 1
                            && Integer.valueOf(USER_STATUS_ENABLED).equals(owners.getFirst().getSysUserStatus())
                            ? owners.getFirst() : null;
                }
                SysUser user = new SysUser();
                user.setSysUserUsername(generateUsername(phone));
                user.setSysUserNickname("用户" + phone.substring(Math.max(0, phone.length() - 4)));
                String salt = java.util.UUID.randomUUID().toString().replace("-", "")
                        .substring(0, securityProperties.getSaltLength());
                user.setSysUserSalt(salt);
                user.setSysUserPassword(PasswordUtils.encrypt(java.util.UUID.randomUUID().toString().replace("-", ""), salt));
                user.setSysUserPhone(phone);
                user.setSysUserInSystem(IN_SYSTEM_NO);
                user.setSysUserDelete(NOT_DELETED);
                user.setSysUserStatus(USER_STATUS_ENABLED);
                // 新建账号的邮箱一律未验证，只能由验证码接口改写
                user.setSysUserEmailVerified(0);
                user.setSysUserEmailVerifyTime(null);
                user.setSysUserLongCount(0);
                String ip = RequestUtils.getIpAddress(request);
                user.setSysUserRegisterIp(ip);
                user.setSysUserRegisterAddress(resolveGeoAddress(ip));
                sysUserMapper.insert(user);
                // 授予默认角色「普通用户」
                sysUserRoleService.saveUserRole(user.getSysUserId(), SMS_REGISTER_DEFAULT_ROLE_CODE);
                return user;
            });
        } catch (Exception e) {
            log.error("手机号自动注册异常: phone={}", phone, e);
            return null;
        }
    }

    /**
     * 生成注册账号名：默认直接用手机号，重名时追加随机后缀
     *
     * @param phone 手机号
     * @return 唯一账号名
     */
    private String generateUsername(String phone) {
        String username = phone;
        if (sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getSysUserUsername, username)) > 0L) {
            username = phone + "_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        }
        return username;
    }

    /**
     * 解析 IP 归属地（与用户管理保存口径一致，失败不影响注册）
     *
     * @param rawIp 原始 IP
     * @return 归属地文本；解析失败返回 {@code null}
     */
    private String resolveGeoAddress(String rawIp) {
        if (StringUtils.isEmpty(rawIp)) {
            return null;
        }
        try {
            ReturnResult<GeoCity> result = iptablesService.transferAddress(rawIp);
            if (result == null || !result.isOk() || result.getData() == null) {
                return null;
            }
            GeoCity city = result.getData();
            String address = (Optional.ofNullable(city.getProvince()).orElse("") + " "
                    + Optional.ofNullable(city.getCity()).orElse("")).trim();
            return address.isEmpty() ? null : address;
        } catch (Exception e) {
            log.warn("解析IP归属地失败: ip={}", rawIp);
            return null;
        }
    }

}
