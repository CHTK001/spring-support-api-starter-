package com.chua.starter.system.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.lang.json.Json;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.utils.DigestUtils;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.user.SecondFactorChallenge;
import com.chua.starter.system.event.SecondFactorEvent;
import com.chua.starter.system.pojo.verify.VerifyCodeSentVO;
import com.chua.starter.system.properties.VerifyCodeProperties;
import com.chua.starter.system.support.verify.SecondFactorChannel;
import com.chua.starter.system.support.verify.VerifyCodeStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 统一二次认证：全局只看 Setting 总闸，用户自选 SMS / EMAIL / TOTP 三选一。
 *
 * <p>全局 {@code other.secondFactor.enable} 关闭时全部放行（含已开启用户）；
 * 开启时仅对已选方式且就绪的用户发挑战，未选/未就绪用户直接放行不锁死。
 * 挑战只存身份引用，不持有任何正式令牌。</p>
 *
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SecondFactorService {
    /** 共享挑战键前缀。 */
    private static final String PREFIX = "auth:second-factor:";
    /** 挑战有效期（固定 5 分钟，与全局配置解耦）。 */
    private static final Duration CHALLENGE_TTL = Duration.ofMinutes(5);
    /** 全局总闸 Setting 码（config 分组，运行时热读）。 */
    public static final String GLOBAL_ENABLE_CODE = "other.secondFactor.enable";
    /** 验证错误次数上限与码长。 */
    private final VerifyCodeProperties verifyProperties;
    /** 共享 CAS 存储。 */
    private final VerifyCodeStorage storage;
    /** 生命周期扩展点。 */
    private final ApplicationEventPublisher publisher;
    /** Setting 读取（总闸）。 */
    private final com.chua.starter.service.SysSettingService sysSettingService;

    /**
     * 创建挑战；总闸关闭或用户未选/未就绪时返回 null（放行），渠道不可用时明确拒绝。
     *
     * @param user 首次校验通过的账号
     * @param tenantId 已建立的租户上下文
     * @param authType 首次登录方式
     * @param ext 服务端生成的登录归因
     * @return 挑战，或放行时 null
     */
    public SecondFactorChallenge begin(SysUser user, String tenantId, AuthType authType, Map<String, Object> ext) {
        if (!globalEnabled()) {
            return null;
        }
        String method = effectiveMethod(user);
        if (method == null) {
            return null;
        }
        SecondFactorChannel channel = provider(method);
        if (channel == null || !channel.configured()) {
            throw new IllegalStateException("二次认证" + label(method) + "渠道未配置或不可用");
        }
        if (!channel.readyFor(user)) {
            // 用户已选但未就绪（被解绑目标等）：不锁死登录，与未选同口径放行并留痕
            log.warn("[second-factor] 用户已选方式未就绪，放行 userId={} method={}", user.getSysUserId(), method);
            return null;
        }
        String target = targetOf(user, method);
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        long expiresAt = System.currentTimeMillis() + CHALLENGE_TTL.toMillis();
        Pending pending = new Pending(user.getSysUserId(), tenantId, method, target,
                authType, ext, expiresAt, 0, false);
        if (!storage.engine().compareAndSet(key(token), null, Json.toJson(pending), CHALLENGE_TTL)) {
            throw new IllegalStateException("二次认证挑战创建失败，请重新登录");
        }
        publish(pending, SecondFactorEvent.Phase.CHALLENGED);
        return new SecondFactorChallenge(token, method, channel.maskedTarget(user),
                expiresAt, verifyProperties.length());
    }

    /**
     * 全局总闸：Setting {@code other.secondFactor.enable}，缺行默认关闭。
     *
     * @return true 表示开启
     */
    public boolean globalEnabled() {
        try {
            var rows = sysSettingService.list(new com.chua.starter.service.pojo.setting.SysSettingUpdate(), null);
            if (rows != null) {
                for (var row : rows) {
                    if (GLOBAL_ENABLE_CODE.equals(row.getSysSettingCode())) {
                        return "true".equalsIgnoreCase(String.valueOf(row.getSysSettingValue()).trim());
                    }
                }
            }
        } catch (RuntimeException e) {
            log.debug("[second-factor] 读取全局总闸失败，按关闭处理: {}", e.getMessage());
        }
        return false;
    }

    /**
     * 用户实际生效方式：显式选择优先；未选时已绑 TOTP 密钥者推断为 TOTP（兼容存量）。
     *
     * @param user 账号
     * @return SMS/EMAIL/TOTP 或 null（未启用）
     */
    public String effectiveMethod(SysUser user) {
        return user == null ? null : user.effectiveSecondFactorMethod();
    }

    /**
     * 就绪检查：逐个启用用户看其所选方式是否就绪（未选视为就绪，不锁死）。
     *
     * @param users 全部用户（调用方负责过滤启用态）
     * @return 就绪结果（channel 回填所选方式分布的代表值，未选不计缺失）
     */
    public Readiness readiness(java.util.List<SysUser> users) {
        boolean enabled = globalEnabled();
        boolean channelReady = true;
        java.util.List<String> missing = new java.util.ArrayList<>();
        if (users != null) {
            for (SysUser user : users) {
                if (user == null || StringUtils.isBlank(user.getSysUserUsername())) {
                    continue;
                }
                String method = effectiveMethod(user);
                if (method == null) {
                    continue;
                }
                SecondFactorChannel channel = provider(method);
                boolean ok = channel != null && channel.configured() && channel.readyFor(user);
                if (channel != null && !channel.configured()) {
                    channelReady = false;
                }
                if (!ok) {
                    missing.add(user.getSysUserUsername());
                }
            }
        }
        boolean ready = !enabled || (channelReady && missing.isEmpty());
        return new Readiness(enabled, "USER", channelReady, ready, missing);
    }

    /**
     * 就绪检查结果。
     *
     * @param enabled 当前是否已开（总闸）
     * @param channel 固定为 USER（按用户选择）
     * @param channelReady 所涉渠道是否都可用
     * @param ready 是否全部就绪（总闸关时恒 true）
     * @param missing 未就绪用户名单（仅已选未就绪者）
     */
    public record Readiness(boolean enabled, String channel, boolean channelReady, boolean ready,
                            java.util.List<String> missing) {
        public Readiness {
            missing = missing == null ? java.util.List.of() : java.util.List.copyOf(missing);
        }
    }

    /**
     * 向挑战绑定目标下发验证码（TOTP 无下发，直接返回成功策略）。
     *
     * @param token 挑战凭证
     * @return 真实投递结果
     */
    public ReturnResult<VerifyCodeSentVO> send(String token) {
        Pending pending = pending(token);
        if (pending == null || pending.processing()) {
            return ReturnResult.error("二次认证已失效，请重新登录");
        }
        SecondFactorChannel channel = provider(pending.channel());
        if (channel == null) {
            return ReturnResult.error("二次认证方式不可用");
        }
        if ("TOTP".equals(pending.channel())) {
            publish(pending, SecondFactorEvent.Phase.CODE_SENT);
            return ReturnResult.ok(new VerifyCodeSentVO("验证器 App", verifyProperties.length(),
                    60, 0));
        }
        try {
            // send 内部已走 VerifyCodeService 落存储；此处仅触发下发
            channel.send(new SysUser() {{
                setSysUserId(pending.userId());
                setSysUserPhone("SMS".equals(pending.channel()) ? pending.target() : null);
                setSysUserEmail("EMAIL".equals(pending.channel()) ? pending.target() : null);
                setSysUserEmailVerified(1);
            }}, biz(token));
        } catch (Exception e) {
            return ReturnResult.error(e.getMessage() == null ? "验证码发送失败" : e.getMessage());
        }
        publish(pending, SecondFactorEvent.Phase.CODE_SENT);
        int expireSeconds = 300;
        return ReturnResult.ok(new VerifyCodeSentVO(channel.maskedTarget(new SysUser() {{
            setSysUserPhone("SMS".equals(pending.channel()) ? pending.target() : null);
            setSysUserEmail("EMAIL".equals(pending.channel()) ? pending.target() : null);
        }}), verifyProperties.length(), 60, expireSeconds));
    }

    /**
     * 查询服务端身份引用；调用方须在签发前回读账号状态及绑定目标。
     *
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
     * TOTP 需要真实密钥：调用方须先回读用户行再传入（见 SysLoginServiceImpl）。
     *
     * @param token 挑战凭证
     * @param code 验证码
     * @param user 已回读的用户行（TOTP 取密钥、SMS/EMAIL 取目标）
     * @return 成功核销的身份，失败为 null
     */
    public Pending consume(String token, String code, SysUser user) {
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
        SecondFactorChannel channel = provider(pending.channel());
        if (channel == null) {
            return null;
        }
        SysUser carrier = new SysUser();
        carrier.setSysUserId(pending.userId());
        carrier.setSysUserPhone("SMS".equals(pending.channel()) ? pending.target() : null);
        carrier.setSysUserEmail("EMAIL".equals(pending.channel()) ? pending.target() : null);
        carrier.setSysUserEmailVerified(1);
        carrier.setSysUserTotpCode("TOTP".equals(pending.channel()) ? pending.target() : null);
        String submitted = "EMAIL".equals(pending.channel())
                ? code.trim().toUpperCase(java.util.Locale.ROOT) : code.trim();
        boolean formatOk = "SMS".equals(pending.channel()) || "TOTP".equals(pending.channel())
                ? submitted.matches("^[0-9]+$")
                : submitted.matches("^[A-Z0-9]+$");
        if (!formatOk) {
            return null;
        }
        Pending reserved = new Pending(pending.userId(), pending.tenantId(), pending.channel(), pending.target(),
                pending.authType(), pending.ext(), pending.expiresAt(), pending.attempts() + 1, true);
        String next = Json.toJson(reserved);
        if (!engine.compareAndSet(key, value, next, null)) {
            return null;
        }
        boolean ok;
        if ("TOTP".equals(pending.channel())) {
            ok = user != null && channel.verify(user, biz(token), submitted);
        } else {
            ok = channel.verify(carrier, biz(token), submitted);
        }
        if (!ok) {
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
                && ("SMS".equals(pending.channel()) || "EMAIL".equals(pending.channel())
                || "TOTP".equals(pending.channel()))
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

    private SecondFactorChannel provider(String method) {
        if (method == null) {
            return null;
        }
        try {
            return ServiceProvider.of(SecondFactorChannel.class).getExtension(method);
        } catch (RuntimeException e) {
            log.debug("[second-factor] 取方式实现失败: method={}, exception={}", method, e.getClass().getSimpleName());
            return null;
        }
    }

    private String targetOf(SysUser user, String method) {
        if ("EMAIL".equals(method)) {
            return user.getSysUserEmail() == null ? null : user.getSysUserEmail().trim();
        }
        if ("SMS".equals(method)) {
            return user.getSysUserPhone();
        }
        return "TOTP";
    }

    private String label(String method) {
        return switch (method) {
            case "EMAIL" -> "邮箱";
            case "TOTP" -> "动态口令";
            default -> "短信";
        };
    }

    /**
     * 服务端挑战快照。
     *
     * @param userId 用户 ID
     * @param tenantId 租户标识
     * @param channel 验证方式（SMS / EMAIL / TOTP，沿用字段名 channel）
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
