package com.chua.payment.support.configuration;

import com.chua.payment.support.exception.PaymentException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 钱包扫码一次性令牌：订单号 + 过期时间 + 随机数，HMAC 签名防篡改。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
@RequiredArgsConstructor
public class WalletQrToken {

    /**
     * 支付加解密服务（复用当前支付密钥做 HMAC）
     */
    private final PaymentCipherService paymentCipherService;

    /**
     * 令牌载荷。
     *
     * @param orderNo  订单号
     * @param expireAt 过期时间戳
     * @param nonce    一次性随机数
     * @author CH
     * @since 4.0.0.51
     */
    public record Payload(String orderNo, long expireAt, String nonce) {
    }

    /**
     * 生成令牌。
     *
     * @param orderNo     订单号
     * @param ttlMillis   有效期毫秒
     * @return 令牌字符串
     */
    public String create(String orderNo, long ttlMillis) {
        requireConfiguredKey();
        String nonce = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String payload = orderNo + "|" + (System.currentTimeMillis() + ttlMillis) + "|" + nonce;
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + paymentCipherService.hmac(payload);
    }

    /**
     * 校验并解析令牌。
     *
     * @param token 令牌字符串
     * @return 令牌载荷
     */
    public Payload verify(String token) {
        requireConfiguredKey();
        if (token == null || !token.contains(".")) {
            throw new PaymentException("扫码令牌格式错误");
        }
        String[] parts = token.split("\\.", 2);
        String payload;
        try {
            payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new PaymentException("扫码令牌解码失败");
        }
        if (!paymentCipherService.hmac(payload).equals(parts[1])) {
            throw new PaymentException("扫码令牌签名校验失败");
        }
        String[] fields = payload.split("\\|", 3);
        if (fields.length != 3) {
            throw new PaymentException("扫码令牌内容不完整");
        }
        long expireAt;
        try {
            expireAt = Long.parseLong(fields[1]);
        } catch (NumberFormatException e) {
            throw new PaymentException("扫码令牌过期时间无效");
        }
        if (System.currentTimeMillis() > expireAt) {
            throw new PaymentException("扫码令牌已过期");
        }
        return new Payload(fields[0], expireAt, fields[2]);
    }

    /**
     * 拒绝在内置兜底密钥下签发/校验令牌。
     *
     * <p>内置密钥写在源码里等同公开：未配置 {@code plugin.payment.security.key} 时，
     * 任何人都能按同样算法伪造令牌 → 匿名调用 {@code /qrcode/wallet/confirm}
     * 用订单所有者的余额把任意待支付订单置为已支付（2026-12-17 审计发现）。</p>
     */
    private void requireConfiguredKey() {
        if (paymentCipherService.usesBuiltInKey()) {
            throw new PaymentException("未配置支付安全密钥 plugin.payment.security.key，钱包扫码支付已停用");
        }
    }
}
