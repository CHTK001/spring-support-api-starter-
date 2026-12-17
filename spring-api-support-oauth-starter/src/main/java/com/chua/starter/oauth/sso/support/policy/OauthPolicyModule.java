package com.chua.starter.oauth.sso.support.policy;

import com.chua.starter.common.support.api.policy.PolicyApplyResult;
import com.chua.starter.common.support.api.policy.PolicyKeyMeta;
import com.chua.starter.common.support.api.policy.PolicyModule;
import com.chua.starter.common.support.api.policy.PolicyValidationResult;
import com.chua.starter.common.support.api.policy.PolicyValues;
import com.chua.starter.oauth.sso.support.properties.AuthServerProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 认证会话策略模块（注册进统一策略中心）。
 *
 * <p>会话并发与令牌有效期本来就是 {@link AuthServerProperties} 的运行态字段，
 * 管理端 {@code /admin/online-mode} 已在做热切换；本适配器只把它们接进统一策略中心，
 * 不复制任何在线控制逻辑：{@link #apply(String, Map)} 直接调既有 setter，保存即生效。</p>
 *
 * <p>键：{@code onlineMode}（SINGLE/MULTIPLE/LIMIT）、{@code maxOnlineCount}（单用户最大在线设备数）、
 * {@code tokenExpireSeconds}（令牌绝对过期）、{@code refreshExpireSeconds}（刷新令牌过期）、
 * {@code renew}（是否自动续期）、{@code idleTimeoutMinutes}（空闲超时，0=关闭）、
 * {@code idleTimeoutEnforce}（空闲超时是否强制执行，默认只观察）。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OauthPolicyModule implements PolicyModule {

    /**
     * 模块键。
     */
    public static final String NAME = "oauth";

    /**
     * 单用户最大在线设备数上限（与 {@code AdminController} 同口径）。
     */
    private static final int MAX_ONLINE_COUNT_LIMIT = 100;

    /**
     * 空闲超时分钟数上限：一年。
     */
    private static final long MAX_IDLE_TIMEOUT_MINUTES = 525_600L;

    /**
     * 令牌有效期上限：一年（秒）。
     */
    private static final long MAX_TOKEN_EXPIRE_SECONDS = 31_536_000L;

    /**
     * 认证服务器运行态配置（会话并发/令牌有效期/空闲超时都落在它上面）。
     */
    private final AuthServerProperties properties;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String displayName() {
        return "认证会话（oauth）";
    }

    @Override
    public List<String> keys() {
        return List.of("onlineMode", "maxOnlineCount", "tokenExpireSeconds", "refreshExpireSeconds",
                "renew", "idleTimeoutMinutes", "idleTimeoutEnforce");
    }

    @Override
    public PolicyApplyResult apply(String trigger, Map<String, Object> config) {
        AuthServerProperties.Online onlineMode = properties.getOnline();
        String modeText = PolicyValues.text(config, "onlineMode", onlineMode.name());
        try {
            onlineMode = AuthServerProperties.Online.valueOf(modeText.toUpperCase());
        } catch (IllegalArgumentException e) {
            // 非法枚举不覆盖运行态：策略保存前的 validate 已拦，这里只做兜底
            log.warn("[policy:oauth] 非法在线模式 {}，保持 {}", modeText, onlineMode);
        }
        int maxOnlineCount = clamp(
                (int) PolicyValues.number(config, "maxOnlineCount", properties.getMaxOnlineCount()),
                1, MAX_ONLINE_COUNT_LIMIT);
        long tokenExpire = clamp(PolicyValues.number(config, "tokenExpireSeconds", properties.getExpire()),
                1, MAX_TOKEN_EXPIRE_SECONDS);
        long refreshExpire = clamp(
                PolicyValues.number(config, "refreshExpireSeconds", properties.getRefreshExpire()),
                1, MAX_TOKEN_EXPIRE_SECONDS);
        boolean renew = PolicyValues.bool(config, "renew", properties.isRenew());
        long idleMinutes = clamp(PolicyValues.number(config, "idleTimeoutMinutes",
                properties.getIdleTimeoutMinutes()), 0, MAX_IDLE_TIMEOUT_MINUTES);
        boolean idleEnforce = PolicyValues.bool(config, "idleTimeoutEnforce",
                properties.isIdleTimeoutEnforce());

        properties.setOnline(onlineMode);
        properties.setMaxOnlineCount(maxOnlineCount);
        properties.setExpire(tokenExpire);
        properties.setRefreshExpire(refreshExpire);
        properties.setRenew(renew);
        properties.setIdleTimeoutMinutes(idleMinutes);
        properties.setIdleTimeoutEnforce(idleEnforce);

        log.info("[policy:oauth] 认证会话已应用: mode={}, maxOnline={}, expire={}s, refreshExpire={}s, "
                        + "renew={}, idle={}min, idleEnforce={}, trigger={}",
                onlineMode, maxOnlineCount, tokenExpire, refreshExpire, renew, idleMinutes, idleEnforce, trigger);
        return PolicyApplyResult.ok(NAME);
    }

    @Override
    public PolicyValidationResult validate(String configKey, Object value) {
        return switch (configKey) {
            case "onlineMode" -> {
                String text = value == null ? "" : String.valueOf(value).trim().toUpperCase();
                boolean valid = "SINGLE".equals(text) || "MULTIPLE".equals(text) || "LIMIT".equals(text);
                yield valid ? PolicyValidationResult.ok(NAME)
                        : PolicyValidationResult.rejected(NAME,
                        "在线模式只能是 SINGLE / MULTIPLE / LIMIT，当前: " + value);
            }
            case "maxOnlineCount" -> numberInRange(configKey, value, 1, MAX_ONLINE_COUNT_LIMIT, "单用户最大在线设备数");
            case "tokenExpireSeconds" -> numberInRange(configKey, value, 1, MAX_TOKEN_EXPIRE_SECONDS, "令牌有效期（秒）");
            case "refreshExpireSeconds" -> numberInRange(configKey, value, 1, MAX_TOKEN_EXPIRE_SECONDS,
                    "刷新令牌有效期（秒）");
            case "idleTimeoutMinutes" -> numberInRange(configKey, value, 0, MAX_IDLE_TIMEOUT_MINUTES, "空闲超时（分钟）");
            default -> PolicyValidationResult.ok(NAME);
        };
    }

    @Override
    public Map<String, PolicyKeyMeta> keyMetas() {
        Map<String, PolicyKeyMeta> metas = new LinkedHashMap<>();
        metas.put("onlineMode", PolicyKeyMeta.options(
                "SINGLE 只允许一台设备；MULTIPLE 不限；LIMIT 按最大在线数踢最早设备",
                "SINGLE", "MULTIPLE", "LIMIT"));
        metas.put("maxOnlineCount", PolicyKeyMeta.number("仅 LIMIT 模式生效，1~100", 1, MAX_ONLINE_COUNT_LIMIT));
        metas.put("tokenExpireSeconds", PolicyKeyMeta.number("令牌绝对过期（秒），保存后新登录生效",
                1, MAX_TOKEN_EXPIRE_SECONDS));
        metas.put("refreshExpireSeconds", PolicyKeyMeta.number("刷新令牌过期（秒）",
                1, MAX_TOKEN_EXPIRE_SECONDS));
        metas.put("renew", PolicyKeyMeta.of("bool", "每次访问是否自动续期令牌 TTL"));
        metas.put("idleTimeoutMinutes", PolicyKeyMeta.number("空闲超过该分钟数视为超时，0=关闭",
                0, MAX_IDLE_TIMEOUT_MINUTES));
        metas.put("idleTimeoutEnforce", PolicyKeyMeta.of("bool",
                "关闭时只记 idle-would-expire 日志（灰度观察），开启后命中即吊销会话"));
        return metas;
    }

    private PolicyValidationResult numberInRange(String key, Object value, long min, long max, String label) {
        if (value == null) {
            return PolicyValidationResult.rejected(NAME, label + "不能为空");
        }
        long number;
        try {
            number = value instanceof Number num ? num.longValue() : Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return PolicyValidationResult.rejected(NAME, label + "必须是整数，当前: " + value);
        }
        if (number < min || number > max) {
            return PolicyValidationResult.rejected(NAME, label + "必须在 " + min + "~" + max + " 之间，当前: " + number);
        }
        return PolicyValidationResult.ok(NAME);
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }
}
