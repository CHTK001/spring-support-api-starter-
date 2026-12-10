package com.chua.starter.ai.support.channel.support;

import com.chua.common.support.ai.chat.aggregate.MemberQuota;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 单个 Key / 账号（成员）的配额解析：并发、余额、token 三项 AND 限制。
 *
 * <p>配置落点与「成员」一一对应：</p>
 * <ul>
 *   <li>账号连接行的 {@code extra.member_limits}：{@code {concurrency, balance_limit, token_limit, weight, expire_at}}；</li>
 *   <li>渠道级 {@code extra.member_limits[key 的最后 4 位]}：覆盖同渠道未单独配置的 Key；</li>
 *   <li>都未配置 → 不限额（{@link MemberQuota#UNLIMITED}）。</li>
 * </ul>
 *
 * <p>渠道 {@code credentials.api_key} 里的多 Key 没有独立配置位，只能用渠道级按尾号覆盖，
 * 这是有意的：一个字符串里塞多 Key 时操作系统无法区分「哪个 Key 想限多少」。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public final class MemberLimits {

    /** 渠道级覆盖表在 extra 里的键。 */
    private static final String EXTRA_KEY = "member_limits";

    private MemberLimits() {
    }

    /**
     * 解析成员的配额。
     *
     * @param connectionExtra 连接行 extra（可为 null）
     * @param channelExtra    渠道 extra（可为 null）
     * @param key             该成员的原始 Key（可为 null，免费渠道）
     * @return 配额；无条件可配时返回 {@link MemberQuota#UNLIMITED}
     */
    public static MemberQuota resolve(Map<String, Object> connectionExtra, Map<String, Object> channelExtra, String key) {
        Map<?, ?> own = nested(connectionExtra, EXTRA_KEY);
        if (own.isEmpty()) {
            Map<?, ?> overrides = nested(channelExtra, EXTRA_KEY);
            Object bySuffix = tailKey(key) == null ? null : overrides.get(tailKey(key));
            own = bySuffix instanceof Map<?, ?> m ? m : Map.of();
        }
        if (own.isEmpty()) {
            return MemberQuota.UNLIMITED;
        }
        return new MemberQuota(
                positive(own.get("concurrency")),
                balance(own.get("balance_limit")),
                positiveLong(own.get("token_limit")),
                positive(firstPresent(own, "weight")),
                time(own.get("expire_at")));
    }

    /**
     * 批量解析某渠道全部成员的配额（键为原始 Key）。
     *
     * @param channelExtra 渠道 extra
     * @param connectionExtras 连接行 extra 列表（与 Key 一一对应，可为 null）
     * @param keys 成员 Key（顺序对齐 connectionExtras）
     * @return Key → 配额（仅包含有配置的成员）
     */
    public static Map<String, MemberQuota> resolveAll(Map<String, Object> channelExtra,
                                                      java.util.List<Map<String, Object>> connectionExtras,
                                                      java.util.List<String> keys) {
        Map<String, MemberQuota> result = new LinkedHashMap<>();
        if (keys == null) {
            return result;
        }
        for (int index = 0; index < keys.size(); index++) {
            Map<String, Object> connExtra = connectionExtras != null && index < connectionExtras.size()
                    ? connectionExtras.get(index) : null;
            MemberQuota quota = resolve(connExtra, channelExtra, keys.get(index));
            if (!quota.unlimited()) {
                result.put(keys.get(index), quota);
            }
        }
        return result;
    }

    /**
     * Key 的尾 4 位（渠道级覆盖表的写法；不给整串 Key 落进配置）。
     *
     * @param key 原始 Key
     * @return 尾 4 位；空 Key 返回 null
     */
    public static String tailKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String trimmed = key.trim();
        return trimmed.length() <= 4 ? trimmed : trimmed.substring(trimmed.length() - 4);
    }

    /**
     * 取 extra 里的嵌套对象。
     *
     * @param extra extra
     * @param key   子键
     * @return 子对象；不是对象时返回空 Map
     */
    private static Map<?, ?> nested(Map<String, Object> extra, String key) {
        if (extra == null) {
            return Map.of();
        }
        Object child = extra.get(key);
        return child instanceof Map<?, ?> map ? map : Map.of();
    }

    /**
     * 取第一个非空值（兼容 weight / weights 两种写法）。
     *
     * @param map 配置
     * @param key 主键
     * @return 值；没有时返回 null
     */
    private static Object firstPresent(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value == null ? map.get(key + "s") : value;
    }

    /**
     * 解析非负整数。
     *
     * @param raw 原值
     * @return 非负整数
     */
    private static int positive(Object raw) {
        if (raw == null) {
            return 0;
        }
        try {
            int value = new BigDecimal(String.valueOf(raw).trim()).intValueExact();
            return Math.max(0, value);
        } catch (NumberFormatException | ArithmeticException ignored) {
            return 0;
        }
    }

    /**
     * 解析非负长整数。
     *
     * @param raw 原值
     * @return 非负长整数
     */
    private static long positiveLong(Object raw) {
        if (raw == null) {
            return 0L;
        }
        try {
            long value = new BigDecimal(String.valueOf(raw).trim()).longValueExact();
            return Math.max(0L, value);
        } catch (NumberFormatException | ArithmeticException ignored) {
            return 0L;
        }
    }

    /**
     * 解析余额上限（正数；非正数视为不限）。
     *
     * @param raw 原值
     * @return 金额；不限额返回 null
     */
    private static BigDecimal balance(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(String.valueOf(raw).trim());
            return value.signum() > 0 ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * 解析到期时间（毫秒；非正数视为无到期）。
     *
     * @param raw 原值
     * @return 毫秒；无到期返回 null
     */
    private static Long time(Object raw) {
        long value = positiveLong(raw);
        return value > 0 ? value : null;
    }
}
