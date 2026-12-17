package com.chua.starter.account.manage.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * AppKey JWT 门户测试：入口 = {@link AppKeyJwtCodec}。
 *
 * <p>用真实 HMAC 运算，覆盖往返、错密钥、过期、受众/签发者与算法拒绝。</p>
 */
class AppKeyJwtCodecTest {

    private static final byte[] SECRET = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    private static Map<String, Object> claims(long exp) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", AppKeyJwtService.DEFAULT_ISSUER);
        claims.put("aud", AppKeyJwtService.DEFAULT_AUDIENCE);
        claims.put("sub", "ak_abcdef123456");
        claims.put("exp", exp);
        claims.put("jti", "jti-1");
        return claims;
    }

    /**
     * 签发后必须能原样解出声明。
     */
    @Test
    void roundTrip() {
        long exp = System.currentTimeMillis() / 1000L + 300;
        String token = AppKeyJwtCodec.encode(claims(exp), SECRET);
        Map<String, Object> decoded = AppKeyJwtCodec.decode(token, SECRET,
                AppKeyJwtService.DEFAULT_ISSUER, AppKeyJwtService.DEFAULT_AUDIENCE);
        assertEquals("ak_abcdef123456", decoded.get("sub"));
        assertEquals(exp, ((Number) decoded.get("exp")).longValue());
        assertEquals("jti-1", decoded.get("jti"));
    }

    /**
     * 头部必须是 HS256，防止算法混淆。
     */
    @Test
    void headerIsHs256() {
        String token = AppKeyJwtCodec.encode(claims(System.currentTimeMillis() / 1000L + 60), SECRET);
        String header = new String(java.util.Base64.getUrlDecoder().decode(token.split("\\.")[0]),
                StandardCharsets.UTF_8);
        assertEquals(true, header.contains("\"alg\":\"HS256\""));
        assertEquals(true, header.contains("\"typ\":\"JWT\""));
    }

    /**
     * 错密钥、篡改载荷、过期、受众/签发者不符都必须拒绝。
     */
    @Test
    void rejectsInvalidTokens() {
        long exp = System.currentTimeMillis() / 1000L + 300;
        String token = AppKeyJwtCodec.encode(claims(exp), SECRET);
        byte[] wrong = "ffffffffffffffffffffffffffffffff".getBytes(StandardCharsets.UTF_8);
        assertEquals("TOKEN_SIGNATURE_INVALID", assertThrows(AppKeyJwtException.class,
                () -> AppKeyJwtCodec.decode(token, wrong, null, null)).getCode());

        String tampered = token.substring(0, token.length() - 2) + "AA";
        assertEquals("TOKEN_SIGNATURE_INVALID", assertThrows(AppKeyJwtException.class,
                () -> AppKeyJwtCodec.decode(tampered, SECRET, null, null)).getCode());

        String expired = AppKeyJwtCodec.encode(claims(System.currentTimeMillis() / 1000L - 300), SECRET);
        assertEquals("TOKEN_EXPIRED", assertThrows(AppKeyJwtException.class,
                () -> AppKeyJwtCodec.decode(expired, SECRET, null, null)).getCode());

        assertEquals("TOKEN_AUDIENCE_MISMATCH", assertThrows(AppKeyJwtException.class,
                () -> AppKeyJwtCodec.decode(token, SECRET, null, "other-api")).getCode());
        assertEquals("TOKEN_ISSUER_MISMATCH", assertThrows(AppKeyJwtException.class,
                () -> AppKeyJwtCodec.decode(token, SECRET, "other-issuer", null)).getCode());
    }

    /**
     * alg=none 与结构错误显式拒绝。
     */
    @Test
    void rejectsAlgNoneAndMalformed() {
        String header = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"ak_x\"}".getBytes(StandardCharsets.UTF_8));
        assertEquals("TOKEN_ALG_UNSUPPORTED", assertThrows(AppKeyJwtException.class,
                () -> AppKeyJwtCodec.decode(header + "." + payload + ".c2ln", SECRET, null, null)).getCode());
        assertEquals("TOKEN_MALFORMED", assertThrows(AppKeyJwtException.class,
                () -> AppKeyJwtCodec.decode("abc", SECRET, null, null)).getCode());
        assertEquals("TOKEN_MISSING", assertThrows(AppKeyJwtException.class,
                () -> AppKeyJwtCodec.decode(" ", SECRET, null, null)).getCode());
    }

    /**
     * peek 只读载荷，不验签（用于按 sub 找密钥）。
     */
    @Test
    void peekReadsSubjectWithoutVerification() {
        String token = AppKeyJwtCodec.encode(claims(System.currentTimeMillis() / 1000L + 60), SECRET);
        assertEquals("ak_abcdef123456", AppKeyJwtCodec.peek(token).get("sub"));
    }
}
