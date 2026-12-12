package com.chua.starter.system.service.impl;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.lang.datasource.kv.KvEngine;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.system.pojo.verify.VerifyCodeSentVO;
import com.chua.starter.system.properties.VerifyCodeProperties;
import com.chua.starter.system.service.VerifyCodeService;
import com.chua.starter.system.support.verify.VerifyCodeChannel;
import com.chua.starter.system.support.verify.VerifyCodeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.chua.starter.system.support.verify.VerifyCodeStorage;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

/**
 * 共用验证码服务。所有实例通过同一 KV 的原子比较更新控制消费、重发和失败次数。
 *
 * <p>验证码和错误次数放在同一个值中，错误更新保留原 TTL；
 * 正确码只有原子删除成功的请求可以通过。发信占位不参与校验。</p>
 *
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerifyCodeServiceImpl implements VerifyCodeService {

    /** 验证码状态前缀。 */
    private static final String CODE_KEY_PREFIX = "verify:code:";
    /** 发送间隔按渠道、目标共享，不能切换业务场景绕过。 */
    private static final String LIMIT_KEY_PREFIX = "verify:limit:";
    /** CAS 冲突的有界重试次数，超过预算拒绝本次校验。 */
    private static final int CAS_RETRIES = 128;
    /** 不可预测的数字验证码随机源。 */
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * 字母数字混排字符集（去掉易混淆的 0/O/1/I），供二次认证这类人工抄录场景使用。
     */
    private static final String LETTER_DIGITS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    /** 引擎按配置 Bean 名选择，空配置使用默认类型装配。 */
    private final VerifyCodeStorage storage;
    /** 共用配置。 */
    private final VerifyCodeProperties properties;

    @Override
    public boolean configured(String channel) {
        VerifyCodeChannel provider = resolve(channel);
        return provider != null && provider.configured();
    }

    @Override
    public ReturnResult<VerifyCodeSentVO> send(String channel, String bizType, String target) {
        return send(channel, bizType, target, false);
    }

    @Override
    public ReturnResult<VerifyCodeSentVO> send(String channel, String bizType, String target, boolean letters) {
        if (StringUtils.isBlank(target) || StringUtils.isBlank(bizType)) {
            return ReturnResult.illegal("验证目标和业务场景不能为空");
        }
        VerifyCodeChannel provider = resolve(channel);
        if (provider == null || !provider.configured()) {
            return ReturnResult.error("验证码渠道未配置或不可用: " + channel);
        }
        KvEngine engine = engine();
        String normalized = target.trim();
        String channelKey = channel.trim().toUpperCase(Locale.ROOT);
        String limitKey = LIMIT_KEY_PREFIX + channelKey + ":" + normalized;
        String codeKey = codeKey(channelKey, bizType, normalized);
        // 必须在争抢发送权之前取快照，迟到线程不能读到后继状态后再将其覆盖。
        String previous = engine.get(codeKey);
        String reservation = UUID.randomUUID().toString();
        Duration reservationTtl = properties.ttl().compareTo(properties.sendInterval()) > 0
                ? properties.ttl() : properties.sendInterval();
        if (!engine.compareAndSet(limitKey, null, reservation, reservationTtl)) {
            return ReturnResult.error("发送过于频繁，请稍后重试");
        }
        String pending = "pending:" + reservation;
        boolean published = false;
        try {
            // 先建立不可校验的占位，发信异常或迟到的回执不能覆盖后续的新验证码。
            if (!engine.compareAndSet(codeKey, previous, pending, reservationTtl)) {
                return ReturnResult.error("验证码状态已变化，请重新获取");
            }
            // 投递期间保留有限租约：不能提前清掉 TTL，否则进程在渠道调用期间崩溃会留下
            // 永不过期的限频占位，永久阻塞该目标的后续发码。租约到期后 CAS 会失败，
            // 迟到的渠道回执也不能覆盖新的验证码状态。
            String code = randomCode(letters);
            // permanent 时码不设 TTL（null）：永不过期、校验成功即删（verify 内 matches 分支写 null）。
            Duration codeTtl = properties.permanent() ? null : properties.ttl();
            int expireSeconds = properties.permanent() ? 0 : Math.toIntExact(properties.ttl().toSeconds());
            provider.send(new VerifyCodeMessage(normalized, bizType, code, expireSeconds));
            if (!engine.compareAndSet(limitKey, reservation, reservation, properties.sendInterval())) {
                return ReturnResult.error("验证码发送处理超时，请重新获取");
            }
            String state = reservation + ":" + code + ":0";
            published = engine.compareAndSet(codeKey, pending, state, codeTtl);
            if (!published) {
                return ReturnResult.error("验证码发送处理超时，请重新获取");
            }
            if (properties.permanent()) {
                // CAS 的 null ttl 表示保留原有效期（占位租约），永久模式须再以无 TTL 写入清除过期；
                // 值不变、仅去 TTL，窗口内校验读到状态值比对即可，不改变原子性结论。
                engine.put(codeKey, state);
            }
            return ReturnResult.ok(new VerifyCodeSentVO(mask(normalized),
                    expireSeconds,
                    Math.toIntExact(properties.sendInterval().toSeconds()), properties.length()));
        } catch (Exception e) {
            // 不把渠道异常原文回传或写日志，避免 SDK 异常包含短信正文与明文验证码。
            log.warn("验证码下发失败: channel={}, bizType={}, exception={}",
                    channelKey, bizType, e.getClass().getSimpleName());
            return ReturnResult.error("验证码发送失败，请稍后重试");
        } finally {
            if (!published) {
                release(engine, codeKey, pending);
                release(engine, limitKey, reservation);
            }
        }
    }

    /**
     * 仅清理本次占位；存储异常不得覆盖已经确定的投递结果，残留由 TTL 回收。
     * @param engine 存储引擎
     * @param key 占位键
     * @param expected 本次占位值
     */
    private void release(KvEngine engine, String key, String expected) {
        try {
            engine.compareAndSet(key, expected, null, null);
        } catch (Exception e) {
            log.warn("验证码占位清理失败，等待过期回收: exception={}", e.getClass().getSimpleName());
        }
    }

    @Override
    public boolean verify(String channel, String bizType, String target, String code) {
        if (StringUtils.isBlank(channel) || StringUtils.isBlank(bizType)
                || StringUtils.isBlank(target) || StringUtils.isBlank(code)) {
            return false;
        }
        KvEngine engine = engine();
        String key = codeKey(channel, bizType, target.trim());
        for (int retry = 0; retry < CAS_RETRIES; retry++) {
            String stored = engine.get(key);
            if (stored == null || stored.startsWith("pending:")) {
                return false;
            }
            String[] state = stored.split(":", -1);
            if (state.length != 3) {
                return false;
            }
            int failures;
            try {
                failures = Integer.parseInt(state[2]);
            } catch (NumberFormatException e) {
                return false;
            }
            boolean matches = state[1].equals(code.trim());
            if (failures < 0 || failures >= properties.maxAttempts()) {
                engine.compareAndSet(key, stored, null, null);
                return false;
            }
            String next = matches || failures + 1 >= properties.maxAttempts()
                    ? null : state[0] + ":" + state[1] + ":" + (failures + 1);
            if (engine.compareAndSet(key, stored, next, null)) {
                return matches;
            }
        }
        return false;
    }

    /**
     * 选择支持 TTL 与原子比较更新的引擎；配置错误不静默降级为进程内存储。
     *
     * @return 已校验能力的共享引擎
     */
    private KvEngine engine() {
        return storage.engine();
    }

    /**
     * 按名称查找渠道，拒绝 SPI 缺失时回落其它投递渠道。
     *
     * @param channel 渠道名称
     * @return 渠道实例，未安装返回 null
     */
    private VerifyCodeChannel resolve(String channel) {
        if (StringUtils.isBlank(channel)) {
            return null;
        }
        String key = channel.trim().toUpperCase(Locale.ROOT);
        ServiceProvider<VerifyCodeChannel> provider = ServiceProvider.of(VerifyCodeChannel.class);
        return provider.getExtensions().contains(key) ? provider.getExtension(key) : null;
    }

    /** @return 配置长度的数字验证码，保留前导零 */
    private String randomCode(boolean letters) {
        StringBuilder builder = new StringBuilder(properties.length());
        for (int i = 0; i < properties.length(); i++) {
            if (letters) {
                builder.append(LETTER_DIGITS.charAt(RANDOM.nextInt(LETTER_DIGITS.length())));
            } else {
                builder.append(RANDOM.nextInt(10));
            }
        }
        return builder.toString();
    }

    /**
     * 构建按渠道、场景、目标隔离的验证码键。
     * @param channel 渠道
     * @param bizType 业务场景
     * @param target 目标
     * @return KV 键
     */
    private String codeKey(String channel, String bizType, String target) {
        return CODE_KEY_PREFIX + channel.trim().toUpperCase(Locale.ROOT) + ":" + bizType + ":" + target;
    }

    /**
     * 脱敏投递目标。
     * @param target 原目标
     * @return 邮箱保留首字符和域名，手机号保留后四位
     */
    private String mask(String target) {
        int at = target.indexOf('@');
        if (at > 0) {
            return target.substring(0, 1) + "***" + target.substring(at);
        }
        return target.length() <= 4 ? "****" : "****" + target.substring(target.length() - 4);
    }
}
