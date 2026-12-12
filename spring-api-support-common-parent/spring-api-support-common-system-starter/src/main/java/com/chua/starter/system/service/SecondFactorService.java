package com.chua.starter.system.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.lang.json.Json;
import com.chua.common.support.utils.DigestUtils;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.user.SecondFactorChallenge;
import com.chua.starter.system.event.SecondFactorEvent;
import com.chua.starter.system.pojo.verify.VerifyCodeSentVO;
import com.chua.starter.system.properties.SecondFactorProperties;
import com.chua.starter.system.properties.VerifyCodeProperties;
import com.chua.starter.system.support.verify.VerifyCodeStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 首次身份校验后的短信二次认证。挑战只存身份引用，不持有任何正式令牌。
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SecondFactorService {
    /** 共享挑战键前缀。 */
    private static final String PREFIX = "auth:second-factor:";
    /** 总开关与挑战有效期。 */
    private final SecondFactorProperties properties;
    /** 验证错误次数上限。 */
    private final VerifyCodeProperties verifyProperties;
    /** 共享 CAS 存储。 */
    private final VerifyCodeStorage storage;
    /** 真实验证码渠道。 */
    private final VerifyCodeService verifyCodeService;
    /** 生命周期扩展点。 */
    private final ApplicationEventPublisher publisher;

    /**
     * 创建挑战；关闭时返回 null，配置缺失时明确拒绝。
     * @param user 首次校验通过的账号
     * @param tenantId 已建立的租户上下文
     * @param authType 首次登录方式
     * @param ext 服务端生成的登录归因
     * @return 挑战，或关闭时 null
     */
    public SecondFactorChallenge begin(SysUser user, String tenantId, AuthType authType, Map<String, Object> ext) {
        if (!properties.enabled()) {
            return null;
        }
        String channel = properties.channel();
        String target = resolveTarget(user, channel);
        if (!verifyCodeService.configured(channel)) {
            throw new IllegalStateException("二次认证" + ("EMAIL".equals(channel) ? "邮箱" : "短信") + "渠道未配置或不可用");
        }
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        long expiresAt = System.currentTimeMillis() + properties.ttl().toMillis();
        Pending pending = new Pending(user.getSysUserId(), tenantId, channel, target,
                authType, ext, expiresAt, 0, false);
        if (!storage.engine().compareAndSet(key(token), null, Json.toJson(pending), properties.ttl())) {
            throw new IllegalStateException("二次认证挑战创建失败，请重新登录");
        }
        publish(pending, SecondFactorEvent.Phase.CHALLENGED);
        return new SecondFactorChallenge(token, channel, maskTarget(target, channel),
                expiresAt, verifyProperties.length());
    }

    /**
     * 按渠道取投递目标。
     *
     * <p>SMS 取已绑定手机号、EMAIL 取已绑定邮箱；目标缺失或格式不合法时明确拒绝，
     * <b>不做跨渠道降级</b>——把 OTP 发到用户没预期的位置比拒绝登录更危险。</p>
     *
     * @param user    账号
     * @param channel 渠道（SMS / EMAIL）
     * @return 投递目标
     */
    private String resolveTarget(SysUser user, String channel) {
        if ("EMAIL".equals(channel)) {
            String email = user.getSysUserEmail();
            if (StringUtils.isBlank(email) || !email.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new IllegalStateException("账号未绑定可用邮箱，请先在个人中心绑定邮箱或联系管理员");
            }
            return email.trim();
        }
        String phone = user.getSysUserPhone();
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new IllegalStateException("账号未绑定可用手机号，请联系管理员配置二次认证");
        }
        return phone;
    }

    /**
     * 脱敏展示：邮箱保留首字符与域名，手机号保留后四位。
     *
     * @param target  投递目标
     * @param channel 渠道
     * @return 脱敏串
     */
    private String maskTarget(String target, String channel) {
        if ("EMAIL".equals(channel)) {
            int at = target.indexOf('@');
            return at <= 0 ? "****" : target.charAt(0) + "****" + target.substring(at);
        }
        return "****" + target.substring(target.length() - 4);
    }

    /**
     * 只向挑战内的已绑定手机号发送验证码，客户端不能指定投递目标。
     * @param token 挑战凭证
     * @return 真实投递结果
     */
    public ReturnResult<VerifyCodeSentVO> send(String token) {
        Pending pending = pending(token);
        if (pending == null || pending.processing()) {
            return ReturnResult.error("二次认证已失效，请重新登录");
        }
        // 仅邮箱 OTP 使用字母数字混排；短信保持纯数字，避免接收端输错/识别率问题。
        boolean letters = "EMAIL".equals(pending.channel());
        ReturnResult<VerifyCodeSentVO> result = verifyCodeService.send(pending.channel(), biz(token), pending.target(), letters);
        if (result.isOk()) {
            publish(pending, SecondFactorEvent.Phase.CODE_SENT);
        }
        return result;
    }

    /**
     * 查询服务端身份引用；调用方须在签发前回读账号状态及绑定目标。
     * @param token 挑战凭证
     * @return 未失效挑战或 null
     */
    public Pending pending(String token) {
        if (StringUtils.isBlank(token) || token.length() > 100) {
            return null;
        }
        String value = storage.engine().get(key(token));
        return decode(value);
    }

    /**
     * 有界记次后校验验证码并原子核销挑战；并发请求最多一个成功。
     * @param token 挑战凭证
     * @param code 短信验证码
     * @return 成功核销的身份，失败为 null
     */
    public Pending consume(String token, String code) {
        if (StringUtils.isBlank(token) || token.length() > 100 || code == null
                || code.length() != verifyProperties.length()) {
            return null;
        }
        var engine = storage.engine();
        String key = key(token);
        String value = engine.get(key);
        Pending pending = decode(value);
        if (pending == null || pending.processing() || pending.attempts() >= verifyProperties.maxAttempts()) {
            return null;
        }
        // 邮箱 OTP 为字母数字混排（后端 LETTER_DIGITS），统一转大写后比对；短信仍为纯数字。
        String submitted = "EMAIL".equals(pending.channel()) ? code.trim().toUpperCase(java.util.Locale.ROOT) : code.trim();
        boolean formatOk = "EMAIL".equals(pending.channel())
                ? submitted.matches("^[A-Z0-9]+$")
                : submitted.matches("^[0-9]+$");
        if (!formatOk) {
            return null;
        }
        Pending reserved = new Pending(pending.userId(), pending.tenantId(), pending.channel(), pending.target(),
                pending.authType(), pending.ext(), pending.expiresAt(), pending.attempts() + 1, true);
        String next = Json.toJson(reserved);
        if (!engine.compareAndSet(key, value, next, null)) {
            return null;
        }
        if (!verifyCodeService.verify(pending.channel(), biz(token), pending.target(), submitted)) {
            Pending retry = new Pending(pending.userId(), pending.tenantId(), pending.channel(), pending.target(),
                    pending.authType(), pending.ext(), pending.expiresAt(), reserved.attempts(), false);
            engine.compareAndSet(key, next, reserved.attempts() >= verifyProperties.maxAttempts()
                    ? null : Json.toJson(retry), null);
            publish(pending, SecondFactorEvent.Phase.REJECTED);
            return null;
        }
        if (!engine.compareAndSet(key, next, null, null)) {
            return null;
        }
        publish(pending, SecondFactorEvent.Phase.VERIFIED);
        return pending;
    }

    /** @return 仅接受未过期且格式完整的存储快照 */
    private Pending decode(String value) {
        if (value == null) {
            return null;
        }
        Pending pending = Json.fromJson(value, Pending.class);
        return pending != null && pending.userId() != null && pending.authType() != null
                && ("SMS".equals(pending.channel()) || "EMAIL".equals(pending.channel()))
                && pending.expiresAt() > System.currentTimeMillis() ? pending : null;
    }

    /** @return 不在存储键中暴露挑战原文 */
    private String key(String token) {
        return PREFIX + DigestUtils.sha256(token);
    }

    /** @return 每个挑战独立的验证码场景 */
    private String biz(String token) {
        return "second-factor:" + DigestUtils.sha256(token);
    }

    /** 扩展监听器失败不能改变已经确认的验证状态。 */
    private void publish(Pending pending, SecondFactorEvent.Phase phase) {
        try {
            publisher.publishEvent(new SecondFactorEvent(pending.userId(), pending.tenantId(), pending.channel(), phase));
        } catch (Exception e) {
            log.warn("二次认证事件处理失败: phase={}, exception={}", phase, e.getClass().getSimpleName());
        }
    }

    /**
     * 服务端挑战快照。
     * @param userId 用户 ID
     * @param tenantId 租户标识
     * @param channel 验证渠道
     * @param target 创建时的绑定目标
     * @param authType 首次身份验证方式
     * @param ext 服务端归因信息
     * @param expiresAt 到期毫秒
     * @param attempts 已使用校验次数
     * @param processing 校验处理中，阻止其它请求改写该次核销快照；异常时等待挑战过期
     */
    public record Pending(Integer userId, String tenantId, String channel, String target, AuthType authType,
                          Map<String, Object> ext, long expiresAt, int attempts, boolean processing) {
        /** 防御性复制，禁止后续更改身份归因。 */
        public Pending {
            ext = ext == null ? Map.of() : Collections.unmodifiableMap(new HashMap<>(ext));
        }
    }
}
