// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.system.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.lang.json.Json;
import com.chua.common.support.lang.json.JsonObject;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.network.ip.GeoCity;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.account.mail.MailboxSendRequest;
import com.chua.starter.account.mail.MailboxService;
import com.chua.starter.account.manage.store.AccountKind;
import com.chua.starter.account.manage.store.SysAccount;
import com.chua.starter.common.support.utils.CookieUtil;
import com.chua.starter.common.support.utils.RequestUtils;
import com.chua.starter.common.support.service.IptablesService;
import com.chua.starter.entity.project.SysSmsLog;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.async.SmsLogAsyncWriter;
import com.chua.starter.system.mapper.SysUserMapper;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.execute.AuthClientExecute;
import com.chua.starter.oauth.client.support.properties.AuthClientProperties;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.system.pojo.LoginResult;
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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * 短信验证码服务实现
 * <p>使用 Redis 存储验证码；发信通道取账号管理中 kind={@code SMS} 的默认账号，
 * 由 {@link MailboxService} 统一选厂商并注入密钥 / 签名 / 模板，本类不再读取 sms 分组。</p>
 *
 * @since 2024/12/11
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsCodeServiceImpl implements SmsCodeService {

    /**
     * Redis 验证码 键 前缀
     */
    private static final String SMS_CODE_KEY_PREFIX = "sms:code:";

    /**
     * 验证码有效期（分钟）
     */
    private static final int CODE_EXPIRE_MINUTES = 5;

    /**
     * 验证码长度
     */
    private static final int CODE_LENGTH = 6;

    /**
     * 发送间隔时间（秒）
     */
    private static final int SEND_INTERVAL_SECONDS = 60;

    /**
     * 日志_消息_最大_长度
    */
    private static final int LOG_MESSAGE_MAX_LENGTH = 255;
    /**
     * 日志_参数_最大_长度
    */
    private static final int LOG_PARAM_MAX_LENGTH = 255;

    /**
     * 短信注册账号的默认角色编码（sys_role.sys_role_code 的「普通用户」）
     */
    private static final String SMS_REGISTER_DEFAULT_ROLE_CODE = "USER";

    /**
     * 验证码随机源（SecureRandom，替代可预测的 {@code Math.random()}）
     */
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * 字符串Redis模板
    */
    private final StringRedisTemplate stringRedisTemplate;
    /**
     * SYS用户映射器
    */
    private final SysUserMapper sysUserMapper;
    /**
     * syslogin服务
    */
    private final SysLoginService sysLoginService;
    /**
     * 短信日志异步写入器
    */
    private final SmsLogAsyncWriter smsLogAsyncWriter;
    /**
     * 认证客户端配置（用于判断 static / 远程协议）
    */
    private final AuthClientProperties authClientProperties;

    /**
     * 账号模块的发信门面：短信通道与账号由它统一维护
     */
    private final MailboxService mailboxService;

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
    public ReturnResult<Boolean> sendCode(SmsCodeRequest request) {
        String phone = request.phone();
        String bizType = request.bizType();
        log.debug("发送短信验证码: phone={}, bizType={}", phone, bizType);

        // 检查发送频率
        String intervalKey = SMS_CODE_KEY_PREFIX + "interval:" + phone;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(intervalKey))) {
            log.warn("短信验证码发送过于频繁: phone={}", phone);
            return ReturnResult.error("验证码发送过于频繁，请稍后再试");
        }

        // 短信发信账号由账号管理统一维护（kind=SMS 的默认账号）
        if (!mailboxService.sendable(AccountKind.SMS)) {
            log.error("短信账号未配置或不可用");
            return ReturnResult.error("短信服务未配置，请联系管理员在账号管理中添加短信账号并设为默认");
        }
        SysAccount account = mailboxService.defaultAccount(AccountKind.SMS);

        // 登录业务：未注册手机号也允许获取验证码（登录验证通过后自动注册）；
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

        // 生成验证码(6位数字)
        String code = String.format("%0" + CODE_LENGTH + "d", SECURE_RANDOM.nextInt((int) Math.pow(10, CODE_LENGTH)));
        log.info("生成短信验证码: phone={}, bizType={}", phone, bizType);

        // 发送短信：模板码与签名取账号配置，验证码作为模板变量传入
        Map<String, Object> result = null;
        try {
            MailboxSendRequest sendRequest = new MailboxSendRequest();
            sendRequest.setTo(phone);
            sendRequest.setContent("您的验证码是：" + code + "，5分钟内有效。");
            sendRequest.setTemplateParams(Map.of("code", code));
            result = mailboxService.sendByKind(AccountKind.SMS, sendRequest);
            saveSmsLog(phone, code, bizType, account, result);
            if (!isSuccess(result)) {
                log.error("短信发送失败: phone={}, msg={}", phone, messageOf(result));
                return ReturnResult.error("短信发送失败: " + messageOf(result));
            }

            log.info("短信发送成功: phone={}", phone);
        } catch (Exception e) {
            log.error("短信发送异常: phone={}", phone, e);
            saveSmsLog(phone, code, bizType, account, result);
            return ReturnResult.error("短信发送失败: " + e.getMessage());
        }

        // 存储验证码到 Redis
        String codeKey = SMS_CODE_KEY_PREFIX + bizType + ":" + phone;
        stringRedisTemplate.opsForValue().set(codeKey, code, CODE_EXPIRE_MINUTES, TimeUnit.MINUTES);

        // 设置发送间隔
        stringRedisTemplate.opsForValue().set(intervalKey, "1", SEND_INTERVAL_SECONDS, TimeUnit.SECONDS);

        return ReturnResult.ok(true);
    }

    @Override
    /**
     * 验证编码
    */
    public boolean verifyCode(String phone, String code, String bizType) {
        if (StringUtils.isEmpty(phone) || StringUtils.isEmpty(code)) {
            return false;
        }

        String codeKey = SMS_CODE_KEY_PREFIX + bizType + ":" + phone;
        String storedCode = stringRedisTemplate.opsForValue().get(codeKey);

        if (StringUtils.isEmpty(storedCode)) {
            log.warn("验证码不存在或已过期: phone={}", phone);
            return false;
        }

        boolean valid = code.equals(storedCode);
        if (valid) {
            // 验证成功后删除验证码
            stringRedisTemplate.delete(codeKey);
            log.info("短信验证码验证成功: phone={}", phone);
        } else {
 // 不打印用户输入的 编码,只记录失败次数
            log.warn("短信验证码验证失败: phone={}", phone);
        }

        return valid;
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

        // 根据手机号查询启用中的用户；未注册时自动注册（验证码校验通过即视为机主本人）
        SysUser user = sysUserMapper.selectList(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getSysUserPhone, phone)
                        .eq(SysUser::getSysUserStatus, USER_STATUS_ENABLED)
        ).stream().findFirst().orElse(null);

        if (user == null) {
            // 同手机号已有账号但非启用态：不自动注册，直接拒绝
            SysUser existing = sysUserMapper.selectList(
                    Wrappers.<SysUser>lambdaQuery()
                            .eq(SysUser::getSysUserPhone, phone)
            ).stream().findFirst().orElse(null);
            if (existing != null) {
                log.warn("手机号对应账号已被禁用: phone={}", phone);
                return ReturnResult.error("该账号已被禁用，请联系管理员");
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
            return transactionTemplate.execute(status -> {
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

    /**
     * 保存sms日志（异步落库，不阻塞发送主流程）
     * @param phone phone
     * @param code 编码
     * @param bizType biz类型
     * @param account 发信账号（可为空）
     * @param result 发送结果
     */
    private void saveSmsLog(String phone,
                            String code,
                            String bizType,
                            SysAccount account,
                            Map<String, Object> result) {
        try {
            SysSmsLog sysSmsLog = new SysSmsLog();
            sysSmsLog.setSysSmsLogTarget(phone);
            sysSmsLog.setSysSmsLogContent("bizType=" + bizType);
            sysSmsLog.setSysSmsLogParam(truncate(Json.toJson(JsonObject.create()
                    .fluentPut("bizType", bizType)
                    .fluentPut("code", code)), LOG_PARAM_MAX_LENGTH));
            // 账号上的厂商 / 签名 / 应用 ID 回填到日志列（列名沿用历史口径）
            sysSmsLog.setSysSmsAppType(account == null ? null : account.getVendor());
            sysSmsLog.setSysSmsAppId(account == null ? null : configString(account, "appId"));
            sysSmsLog.setSysSmsAppSign(account == null ? null : configString(account, "signName"));
            sysSmsLog.setSysSmsCode(isSuccess(result) ? "SUCCESS" : "FAILURE");
            sysSmsLog.setSysSmsMessage(truncate(isSuccess(result) ? "发送成功" : messageOf(result), LOG_MESSAGE_MAX_LENGTH));
            smsLogAsyncWriter.write(sysSmsLog);
        } catch (Exception e) {
            log.warn("保存短信发送日志失败: phone={}, error={}", phone, e.getMessage());
        }
    }

    /**
     * 发送结果是否成功
     *
     * @param result 发信门面返回的结果
     * @return 成功返回 {@code true}
     */
    private boolean isSuccess(Map<String, Object> result) {
        return result != null && Boolean.TRUE.equals(result.get("success"));
    }

    /**
     * 取发信结果里的失败原因
     *
     * @param result 发信门面返回的结果
     * @return 原因文本；无返回时为默认文案
     */
    private String messageOf(Map<String, Object> result) {
        Object message = result == null ? null : result.get("message");
        if (message == null) {
            return "短信发送失败";
        }
        String text = String.valueOf(message).trim();
        return text.isEmpty() ? "短信发送失败" : text;
    }

    /**
     * 读取账号配置字符串
     *
     * @param account 账号
     * @param key     配置键
     * @return 配置值；不存在返回 {@code null}
     */
    private String configString(SysAccount account, String key) {
        Object value = account == null || account.getConfig() == null ? null : account.getConfig().get(key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * Truncate
     *
     * @param value 值
     * @param maxLength 最大长度
     * @return truncate的结果
     */
    private String truncate(String value, int maxLength) {
        if (StringUtils.isEmpty(value) || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}