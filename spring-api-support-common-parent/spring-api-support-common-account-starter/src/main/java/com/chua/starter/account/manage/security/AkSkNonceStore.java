package com.chua.starter.account.manage.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/**
 * AK/SK nonce 防重放存储。
 *
 * <p>默认进程内实现：一次请求的 nonce 在时间窗内只能用一次。多实例部署时进程内
 * 存储只能挡住同一实例的重放，应由宿主提供共享实现（如 Redis / KvEngine）；
 * 该扩展点保持为独立 Bean，后续替换不影响验签逻辑。</p>
 *
 * @author CH
 * @since 4.0.0.60
 */
public class AkSkNonceStore {

    /**
     * nonce 保留时长：覆盖 5 分钟时间窗，留一倍余量。
     */
    private static final Duration TTL = Duration.ofMinutes(10);

    /**
     * 条目上限。
     */
    private static final long MAX_ENTRIES = 200_000L;

    /**
     * nonce 缓存：key = SHA-256(ak + ":" + nonce)，value = TRUE。
     */
    private final Cache<String, Boolean> nonces = Caffeine.newBuilder()
            .expireAfterWrite(TTL)
            .maximumSize(MAX_ENTRIES)
            .build();

    /**
     * 原子占用一个 nonce。
     *
     * @param ak    AccessKeyId
     * @param nonce 一次性随机值
     * @return true 表示首次使用；false 表示重放
     */
    public boolean tryUse(String ak, String nonce) {
        String digest = sha256Hex(ak + ":" + nonce);
        return nonces.asMap().putIfAbsent(digest, Boolean.TRUE) == null;
    }

    /**
     * SHA-256 十六进制。
     *
     * @param value 原值
     * @return 小写十六进制
     */
    private static String sha256Hex(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("nonce 摘要算法不可用", exception);
        }
    }
}
