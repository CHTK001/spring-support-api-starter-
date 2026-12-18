package com.chua.starter.system.support.stepup;

import com.chua.starter.system.properties.StepUpProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

/**
 * 二次验证（step-up）令牌服务：无状态 HMAC 签发与校验，不落库。
 *
 * <p>令牌格式 {@code v1.<userId>.<expireEpoch>.<nonce>.<hmacHex>}；有效期取
 * {@link StepUpProperties#getTtlSeconds()}。密钥优先取配置，留空时进程启动随机生成
 * （多实例部署必须显式配置同一密钥，否则各节点互不认对方的令牌）。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Slf4j
@Component
public class StepUpService {

    private static final String VERSION = "v1";

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private static final int MIN_TTL_SECONDS = 30;

    private final StepUpProperties properties;

    private final byte[] secret;

    public StepUpService(StepUpProperties properties) {
        this.properties = properties;
        if (StringUtils.hasText(properties.getSecret())) {
            this.secret = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        } else {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            this.secret = random;
            log.warn("[step-up] 未配置 {}，已生成临时随机密钥；多实例部署请显式配置同一密钥", StepUpProperties.PRE + ".secret");
        }
    }

    /**
     * 为指定会话主体签发短期令牌。
     *
     * @param subject 会话主体（`StepUpSubjects#subject` 的摘要），不是裸用户 id
     * @return 令牌、绝对过期秒与 TTL
     */
    public StepUpResult issue(String subject) {
        long ttl = Math.max(MIN_TTL_SECONDS, properties.getTtlSeconds());
        long expireAt = Instant.now().getEpochSecond() + ttl;
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String payload = VERSION + "." + subject + "." + expireAt + "." + nonce;
        return new StepUpResult(payload + "." + hmac(payload), expireAt, ttl);
    }

    /**
     * 校验令牌是否有效。
     *
     * @param token   请求头里的令牌
     * @param subject 期望绑定的会话主体（null 表示不校验绑定）
     * @return true 表示未过期且签名正确
     */
    public boolean verify(String token, String subject) {
        if (!StringUtils.hasText(token)) {
            return false;
        }
        int index = token.lastIndexOf('.');
        if (index <= 0 || index == token.length() - 1) {
            return false;
        }
        String payload = token.substring(0, index);
        String signature = token.substring(index + 1);
        String[] parts = payload.split("\\.");
        if (parts.length != 4 || !VERSION.equals(parts[0])) {
            return false;
        }
        if (StringUtils.hasText(subject) && !subject.equals(parts[1])) {
            return false;
        }
        long expireAt;
        try {
            expireAt = Long.parseLong(parts[2]);
        } catch (NumberFormatException e) {
            return false;
        }
        if (Instant.now().getEpochSecond() > expireAt) {
            return false;
        }
        byte[] expected = hmac(payload).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8));
    }

    private String hmac(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("step-up 令牌签名失败", e);
        }
    }

    /**
     * 签发结果。
     *
     * @param token      短期令牌
     * @param expireAt   绝对过期秒
     * @param ttlSeconds 有效期（秒）
     */
    public record StepUpResult(String token, long expireAt, long ttlSeconds) {
    }
}
