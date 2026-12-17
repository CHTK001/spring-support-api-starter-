package com.chua.starter.account.manage.security;

import com.chua.common.support.lang.json.Json;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AppKey 访问令牌（JWT / HS256）编解码。
 *
 * <p>只做令牌本身的签名与声明校验，不涉及存储：签名密钥由 {@link AppKeyJwtService}
 * 从 {@code KvEngine} 取用。校验项：{@code alg=HS256}、签名、{@code exp}/{@code nbf}（30 秒时钟偏移）、
 * {@code iss} 与 {@code aud}。</p>
 *
 * <p>不支持的形态显式拒绝：{@code alg=none}、RS/ES 等非 HS256 算法、分段数不为 3。</p>
 *
 * @author CH
 * @since 4.0.0.61
 */
public final class AppKeyJwtCodec {

    /** 令牌算法（固定 HS256，避免 algorithm confusion）。 */
    public static final String ALGORITHM = "HS256";

    private static final long SKEW_SECONDS = 30L;

    private AppKeyJwtCodec() {
    }

    /**
     * 签发令牌。
     *
     * @param claims 声明（调用方负责 {@code iss/aud/sub/iat/exp/jti}）
     * @param secret 签名密钥
     * @return 紧凑 JWT
     */
    public static String encode(Map<String, Object> claims, byte[] secret) {
        if (claims == null || claims.isEmpty()) {
            throw new IllegalArgumentException("JWT claims 不能为空");
        }
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", ALGORITHM);
        header.put("typ", "JWT");
        String encodedHeader = base64Url(Json.toJson(header).getBytes(StandardCharsets.UTF_8));
        String encodedPayload = base64Url(Json.toJson(claims).getBytes(StandardCharsets.UTF_8));
        String signingInput = encodedHeader + "." + encodedPayload;
        return signingInput + "." + base64Url(sign(signingInput, secret));
    }

    /**
     * 校验令牌。
     *
     * @param token     紧凑 JWT
     * @param secret    签名密钥
     * @param issuer    期望 iss（可空表示不校验）
     * @param audience  期望 aud（可空表示不校验）
     * @return 声明
     * @throws AppKeyJwtException 结构、算法、签名或声明不合法
     */
    public static Map<String, Object> decode(String token, byte[] secret, String issuer, String audience) {
        if (token == null || token.isBlank()) {
            throw new AppKeyJwtException("TOKEN_MISSING", "令牌为空");
        }
        String[] parts = token.trim().split("\\.", -1);
        if (parts.length != 3) {
            throw new AppKeyJwtException("TOKEN_MALFORMED", "令牌结构不合法");
        }
        Map<String, Object> header = parseJson(base64UrlDecodeToString(parts[0]));
        Map<String, Object> claims = parseJson(base64UrlDecodeToString(parts[1]));
        if (header == null || claims == null) {
            throw new AppKeyJwtException("TOKEN_MALFORMED", "令牌头部或载荷无法解析");
        }
        Object alg = header.get("alg");
        if (!ALGORITHM.equals(String.valueOf(alg))) {
            throw new AppKeyJwtException("TOKEN_ALG_UNSUPPORTED", "仅支持 HS256，实际: " + alg);
        }
        byte[] expected = sign(parts[0] + "." + parts[1], secret);
        byte[] actual = base64UrlDecode(parts[2]);
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new AppKeyJwtException("TOKEN_SIGNATURE_INVALID", "令牌签名校验失败");
        }
        long now = System.currentTimeMillis() / 1000L;
        long exp = number(claims.get("exp"), 0);
        long nbf = number(claims.get("nbf"), 0);
        if (exp > 0 && now - SKEW_SECONDS > exp) {
            throw new AppKeyJwtException("TOKEN_EXPIRED", "令牌已过期");
        }
        if (nbf > 0 && now + SKEW_SECONDS < nbf) {
            throw new AppKeyJwtException("TOKEN_NOT_YET_VALID", "令牌尚未生效");
        }
        Object tokenIssuer = claims.get("iss");
        if (issuer != null && !issuer.isBlank() && !issuer.equals(String.valueOf(tokenIssuer))) {
            throw new AppKeyJwtException("TOKEN_ISSUER_MISMATCH", "签发者不匹配: " + tokenIssuer);
        }
        Object tokenAudience = claims.get("aud");
        if (audience != null && !audience.isBlank() && !audience.equals(String.valueOf(tokenAudience))) {
            throw new AppKeyJwtException("TOKEN_AUDIENCE_MISMATCH", "受众不匹配: " + tokenAudience);
        }
        return claims;
    }

    /**
     * 读取令牌载荷（<b>不验签</b>）。
     *
     * <p>只用于「按 sub 找对应 AppKey 的签名密钥」，找到后必须调用
     * {@link #decode(String, byte[], String, String)} 完成验签；禁止把本方法的返回值当身份依据。</p>
     *
     * @param token 紧凑 JWT
     * @return 声明
     * @throws AppKeyJwtException 结构不合法
     */
    public static Map<String, Object> peek(String token) {
        if (token == null || token.isBlank()) {
            throw new AppKeyJwtException("TOKEN_MISSING", "令牌为空");
        }
        String[] parts = token.trim().split("\\.", -1);
        if (parts.length != 3) {
            throw new AppKeyJwtException("TOKEN_MALFORMED", "令牌结构不合法");
        }
        Map<String, Object> claims = parseJson(base64UrlDecodeToString(parts[1]));
        if (claims == null) {
            throw new AppKeyJwtException("TOKEN_MALFORMED", "令牌载荷无法解析");
        }
        return claims;
    }

    /**
     * 随机会话标识（jti）。
     *
     * @return 24 字节随机串（Base64URL）
     */
    public static String newTokenId() {
        byte[] bytes = new byte[24];
        new java.security.SecureRandom().nextBytes(bytes);
        return base64Url(bytes);
    }

    private static byte[] sign(String signingInput, byte[] secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签名失败: " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseJson(String text) {
        try {
            Object parsed = Json.fromJson(text);
            return parsed instanceof Map<?, ?> map ? (Map<String, Object>) map : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static long number(Object value, long defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String base64UrlDecodeToString(String value) {
        return new String(base64UrlDecode(value), StandardCharsets.UTF_8);
    }

    private static byte[] base64UrlDecode(String value) {
        String normalized = value.replace('-', '+').replace('_', '/');
        int remainder = normalized.length() % 4;
        if (remainder > 0) {
            normalized = normalized + "====".substring(remainder);
        }
        return Base64.getDecoder().decode(normalized);
    }
}
