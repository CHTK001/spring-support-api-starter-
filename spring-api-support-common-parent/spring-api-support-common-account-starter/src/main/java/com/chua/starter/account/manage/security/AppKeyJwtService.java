package com.chua.starter.account.manage.security;

import com.chua.common.support.lang.datasource.kv.KvEngine;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.account.manage.service.SysAccountAppKeyService;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AppKey JWT 签发与校验。
 *
 * <p>密钥按 AppKey 生成并存于 {@link KvEngine}（键 {@code account:appkey:jwt:secret:<appKey>}），
 * <b>不新增数据库表/列</b>；令牌本身无状态，吊销靠停用 AppKey（每次校验都检查启用/过期/调用上限）。</p>
 *
 * <p>适用场景：调用方先用 AppKey 凭据换一个短期 JWT，之后以 {@code Authorization: Bearer <jwt>}
 * 调用 {@code /api/open/**}，避免每次请求回传 Secret。</p>
 *
 * @author CH
 * @since 4.0.0.61
 */
@Slf4j
public class AppKeyJwtService {

    /** 密钥在 KV 中的键前缀。 */
    public static final String SECRET_PREFIX = "account:appkey:jwt:secret:";
    /** 默认签发者。 */
    public static final String DEFAULT_ISSUER = "chua-account";
    /** 默认受众。 */
    public static final String DEFAULT_AUDIENCE = "account-api";

    private static final long MIN_TTL_SECONDS = 60L;
    private static final long MAX_TTL_SECONDS = 7L * 24 * 3600;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SysAccountAppKeyService appKeyService;
    private final ObjectProvider<KvEngine> kvProvider;
    private final String issuer;
    private final String audience;
    private final long defaultTtlSeconds;

    private volatile KvEngine kvEngine;

    /**
     * 构造。
     *
     * @param appKeyService     AppKey 服务
     * @param kvProvider        KV 引擎（宿主未显式注册时回落 SPI {@code bean-jdbc}）
     * @param issuer            签发者
     * @param audience          受众
     * @param defaultTtlSeconds 默认有效期（秒）
     */
    public AppKeyJwtService(SysAccountAppKeyService appKeyService,
                            ObjectProvider<KvEngine> kvProvider,
                            @Value("${plugin.account.app-key.jwt.issuer:" + DEFAULT_ISSUER + "}") String issuer,
                            @Value("${plugin.account.app-key.jwt.audience:" + DEFAULT_AUDIENCE + "}") String audience,
                            @Value("${plugin.account.app-key.jwt.ttl-seconds:3600}") long defaultTtlSeconds) {
        this.appKeyService = appKeyService;
        this.kvProvider = kvProvider;
        this.issuer = issuer == null || issuer.isBlank() ? DEFAULT_ISSUER : issuer;
        this.audience = audience == null || audience.isBlank() ? DEFAULT_AUDIENCE : audience;
        this.defaultTtlSeconds = clampTtl(defaultTtlSeconds);
    }

    /**
     * 为指定 AppKey 签发 JWT。
     *
     * @param appKeyId   密钥标识
     * @param ttlSeconds 有效期（秒，可空；范围 60 ~ 604800）
     * @return 令牌
     */
    public AppKeyJwtToken issue(String appKeyId, Long ttlSeconds) {
        SysAccountAppKey key = appKeyService.getById(appKeyId);
        if (key == null) {
            throw new AppKeyJwtException("APP_KEY_NOT_FOUND", "访问密钥不存在: " + appKeyId);
        }
        if (!Integer.valueOf(1).equals(key.getStatus())) {
            throw new AppKeyJwtException("APP_KEY_DISABLED", "访问密钥已停用，不能签发令牌");
        }
        long nowMillis = System.currentTimeMillis();
        if (key.getExpireAt() != null && key.getExpireAt() > 0 && key.getExpireAt() <= nowMillis) {
            throw new AppKeyJwtException("APP_KEY_EXPIRED", "访问密钥已过期，不能签发令牌");
        }
        long ttl = ttlSeconds == null || ttlSeconds <= 0 ? defaultTtlSeconds : clampTtl(ttlSeconds);
        long issuedAt = nowMillis / 1000L;
        long expiresAt = issuedAt + ttl;
        String jti = AppKeyJwtCodec.newTokenId();

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", issuer);
        claims.put("aud", audience);
        claims.put("sub", key.getAppKey());
        claims.put("iat", issuedAt);
        claims.put("exp", expiresAt);
        claims.put("jti", jti);
        if (key.getName() != null && !key.getName().isBlank()) {
            claims.put("name", key.getName());
        }
        if (key.getScope() != null && !key.getScope().isBlank()) {
            claims.put("scope", key.getScope());
        }
        if (key.getOwner() != null && !key.getOwner().isBlank()) {
            claims.put("owner", key.getOwner());
        }
        String token = AppKeyJwtCodec.encode(claims, secretOf(key.getAppKey()));
        log.info("[account] 已签发 AppKey JWT: appKey={}, jti={}, ttl={}s", key.getAppKey(), jti, ttl);
        return new AppKeyJwtToken(token, "Bearer", ttl, expiresAt, jti);
    }

    /**
     * 校验 JWT 并执行 AppKey 的启用/过期/IP/调用上限检查（通过后累加调用次数）。
     *
     * @param token    紧凑 JWT
     * @param remoteIp 调用方 IP（可空）
     * @return 令牌身份
     */
    public AppKeyJwtPrincipal verify(String token, String remoteIp) {
        Map<String, Object> peeked = AppKeyJwtCodec.peek(token);
        Object subject = peeked.get("sub");
        if (subject == null || String.valueOf(subject).isBlank()) {
            throw new AppKeyJwtException("TOKEN_SUBJECT_MISSING", "令牌缺少 sub");
        }
        String appKey = String.valueOf(subject);
        SysAccountAppKey key = appKeyService.getByAppKey(appKey);
        if (key == null) {
            throw new AppKeyJwtException("APP_KEY_NOT_FOUND", "令牌对应的访问密钥不存在");
        }
        String secret = kv().get(SECRET_PREFIX + appKey);
        if (secret == null || secret.isBlank()) {
            throw new AppKeyJwtException("APP_KEY_SECRET_MISSING",
                    "访问密钥未初始化 JWT 签名密钥，请先在访问密钥页生成一次令牌");
        }
        Map<String, Object> claims = AppKeyJwtCodec.decode(token, Base64.getDecoder().decode(secret),
                issuer, audience);
        if (!appKeyService.consume(appKey, remoteIp)) {
            throw new AppKeyJwtException("APP_KEY_UNUSABLE", "访问密钥已停用、过期、IP 受限或达到调用上限");
        }
        return new AppKeyJwtPrincipal(appKey,
                claims.get("owner") == null ? null : String.valueOf(claims.get("owner")),
                claims.get("scope") == null ? null : String.valueOf(claims.get("scope")),
                claims.get("jti") == null ? null : String.valueOf(claims.get("jti")),
                claims);
    }

    /**
     * 取（或惰性创建）AppKey 的 JWT 签名密钥。
     *
     * @param appKey 访问 Key
     * @return 密钥字节（32 字节随机数的 Base64 解码值）
     */
    private byte[] secretOf(String appKey) {
        String key = SECRET_PREFIX + appKey;
        KvEngine engine = kv();
        String stored = engine.get(key);
        if (stored == null || stored.isBlank()) {
            byte[] raw = new byte[32];
            RANDOM.nextBytes(raw);
            String generated = Base64.getEncoder().encodeToString(raw);
            engine.put(key, generated);
            // 并发首建时以最后一次写入为准，保证后续签名/校验用同一份
            stored = engine.get(key);
            if (stored == null || stored.isBlank()) {
                stored = generated;
            }
            log.info("[account] 已为访问密钥生成 JWT 签名密钥: appKey={}", appKey);
        }
        return Base64.getDecoder().decode(stored);
    }

    /**
     * 解析 KV 引擎：优先宿主 Bean，其次 SPI {@code bean-jdbc}（复用宿主 DataSource）。
     *
     * @return KV 引擎
     */
    private KvEngine kv() {
        KvEngine resolved = kvEngine;
        if (resolved != null) {
            return resolved;
        }
        synchronized (this) {
            if (kvEngine != null) {
                return kvEngine;
            }
            KvEngine bean = kvProvider == null ? null : kvProvider.getIfAvailable();
            if (bean == null) {
                bean = ServiceProvider.of(KvEngine.class).getExtension("bean-jdbc");
            }
            if (bean == null) {
                throw new AppKeyJwtException("JWT_UNAVAILABLE",
                        "宿主未提供 KvEngine，无法启用 AppKey JWT（请装配 spring-support-datasource-starter 或注册 KvEngine Bean）");
            }
            kvEngine = bean;
            return bean;
        }
    }

    private long clampTtl(long seconds) {
        if (seconds <= 0) {
            return 3600L;
        }
        return Math.max(MIN_TTL_SECONDS, Math.min(MAX_TTL_SECONDS, seconds));
    }

    /**
     * 签发结果。
     *
     * @param accessToken 令牌
     * @param tokenType   类型（Bearer）
     * @param expiresIn   有效期（秒）
     * @param expiresAt   到期时间（秒级时间戳）
     * @param jti         令牌标识
     */
    public record AppKeyJwtToken(String accessToken, String tokenType, long expiresIn, long expiresAt, String jti) {
    }

    /**
     * 校验结果。
     *
     * @param appKey 访问 Key（sub）
     * @param owner  归属用户
     * @param scope  授权范围
     * @param jti    令牌标识
     * @param claims 全部声明
     */
    public record AppKeyJwtPrincipal(String appKey, String owner, String scope, String jti,
                                     Map<String, Object> claims) {

        /**
         * 紧凑构造器：声明做防御性拷贝。
         */
        public AppKeyJwtPrincipal {
            claims = claims == null ? Map.of() : Map.copyOf(claims);
        }
    }
}
