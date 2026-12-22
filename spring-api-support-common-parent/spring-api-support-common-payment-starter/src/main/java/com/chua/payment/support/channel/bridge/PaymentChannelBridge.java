package com.chua.payment.support.channel.bridge;

import com.chua.payment.spi.PaymentChannel;
import com.chua.payment.spi.PaymentChannelConfig;
import com.chua.payment.spi.PaymentChannels;
import com.chua.payment.spi.request.OrderCreateRequest;
import com.chua.payment.spi.request.PaymentRequest;
import com.chua.payment.spi.request.RefundRequest;
import com.chua.payment.spi.result.ChannelBalance;
import com.chua.payment.spi.result.OrderCreateResult;
import com.chua.payment.spi.result.PaymentResult;
import com.chua.payment.spi.result.RefundResult;
import com.chua.payment.support.configuration.PaymentQrCodeProperties;
import com.chua.payment.support.configuration.WalletQrToken;
import com.chua.payment.support.dto.WalletPayRequest;
import com.chua.payment.support.dto.WalletRefundRequest;
import com.chua.payment.support.entity.MerchantChannel;
import com.chua.payment.support.entity.WalletAccountLog;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.service.WalletAccountService;
import com.chua.payment.support.vo.QrCodeResult;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * spring 桥接层：把商户渠道台账（实体）转成 utils SPI 的通道配置。
 *
 * <p>spring 只保留订单编排与余额业务；第三方渠道执行全部委托 utils 层
 * {@link PaymentChannels} 门户（IJPay 实现）。本类不持有渠道实现、不做订单状态，
 * 只负责配置解密与字段搬运。</p>
 */
@Component
public class PaymentChannelBridge {

    private final ObjectMapper objectMapper;
    private final com.chua.payment.support.service.MerchantChannelService merchantChannelService;
    private final WalletAccountService walletAccountService;
    private final WalletQrToken walletQrToken;
    private final PaymentQrCodeProperties qrCodeProperties;

    public PaymentChannelBridge(ObjectMapper objectMapper,
                                @Lazy com.chua.payment.support.service.MerchantChannelService merchantChannelService,
                                WalletAccountService walletAccountService,
                                WalletQrToken walletQrToken,
                                PaymentQrCodeProperties qrCodeProperties) {
        this.objectMapper = objectMapper;
        this.merchantChannelService = merchantChannelService;
        this.walletAccountService = walletAccountService;
        this.walletQrToken = walletQrToken;
        this.qrCodeProperties = qrCodeProperties;
    }

    /**
     * 提供方 SPI 名解析（原 AbstractMerchantPaymentChannel 口径）：
     * extConfig.providerSpi / providerExtension / spi 优先，其次 EPAY 兜底 epay，最后缺省 default。
     */
    public String providerSpi(MerchantChannel channel, String fallback) {
        if (channel == null) {
            return fallback;
        }
        Map<String, Object> ext = parseExt(channel.getExtConfig());
        String value = firstNonBlank(
                textOf(ext.get("providerSpi")),
                textOf(ext.get("providerExtension")),
                textOf(ext.get("spi")),
                "EPAY".equalsIgnoreCase(channel.getChannelType()) ? "epay" : null,
                fallback);
        return value;
    }

    /** 解析 ext 为 Map（原基类 extConfig 口径）。 */
    public Map<String, Object> extConfig(MerchantChannel channel) {
        return channel == null ? Collections.emptyMap() : parseExt(channel.getExtConfig());
    }

    /** ext 文本取值。 */
    public String extText(MerchantChannel channel, String key) {
        Object value = extConfig(channel).get(key);
        return value == null ? null : String.valueOf(value);
    }

    /** 解密渠道密钥（失败回落原文，与原基类一致）。 */
    public String decryptValue(String encryptedValue) {
        return decrypt(encryptedValue);
    }

    /** 元转分。 */
    public long yuanToFen(java.math.BigDecimal amount) {
        if (amount == null) {
            return 0L;
        }
        return amount.multiply(java.math.BigDecimal.valueOf(100))
                .setScale(0, java.math.RoundingMode.HALF_UP).longValue();
    }

    /** 分转元。 */
    public java.math.BigDecimal fenToYuan(Number amount) {
        if (amount == null) {
            return java.math.BigDecimal.ZERO;
        }
        return java.math.BigDecimal.valueOf(amount.longValue())
                .divide(java.math.BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
    }

    /** 必填文本校验。 */
    public String requiredText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new PaymentException(message);
        }
        return value;
    }

    /** 按渠道类型/子类型取 SPI 通道实现。 */
    public PaymentChannel getChannel(String channelType, String channelSubType) {
        try {
            return PaymentChannels.channelOf(channelType, channelSubType);
        } catch (IllegalStateException e) {
            throw new PaymentException(e.getMessage());
        }
    }

    /** 是否已注册支持该渠道类型（校验台账时用）。 */
    public boolean supports(String channelType, String channelSubType) {
        return PaymentChannels.supports(channelType, channelSubType);
    }

    /** 台账实体 → SPI 配置（密钥解密、extConfig 解析为 Map）。 */
    public PaymentChannelConfig toConfig(MerchantChannel channel) {
        if (channel == null) {
            return null;
        }
        Map<String, Object> ext = parseExt(channel.getExtConfig());
        String appId = channel.getAppId();
        String merchantNo = channel.getMerchantNo();
        String apiKey = decrypt(channel.getApiKey());
        String privateKey = decrypt(channel.getPrivateKey());
        String publicKey = channel.getPublicKey();
        if (Integer.valueOf(1).equals(channel.getSandboxMode())) {
            // 沙箱卖家账号可单独配置（extConfig.sandbox*）：只在沙箱位生效，不覆盖生产凭据。
            appId = sandboxOverride(ext, "sandboxAppId", appId, false);
            merchantNo = sandboxOverride(ext, "sandboxMerchantNo", merchantNo, false);
            apiKey = sandboxOverride(ext, "sandboxApiKey", apiKey, true);
            privateKey = sandboxOverride(ext, "sandboxPrivateKey", privateKey, true);
            publicKey = sandboxOverride(ext, "sandboxPublicKey", publicKey, false);
        }
        return new PaymentChannelConfig(
                channel.getId(),
                channel.getMerchantId(),
                channel.getChannelType(),
                channel.getChannelSubType(),
                appId,
                merchantNo,
                apiKey,
                privateKey,
                publicKey,
                channel.getCertPath(),
                channel.getSandboxMode(),
                channel.getNotifyUrl(),
                channel.getReturnUrl(),
                ext);
    }

    /**
     * 沙箱凭据覆盖：ext 里有值就用它（密钥字段尝试解密，失败按原文），否则保留台账值。
     *
     * @param ext       扩展配置
     * @param key       沙箱字段名
     * @param fallback  台账值
     * @param secret    是否密钥字段
     * @return 生效值
     */
    private String sandboxOverride(Map<String, Object> ext, String key, String fallback, boolean secret) {
        String value = textOf(ext.get(key));
        if (value == null) {
            return fallback;
        }
        return secret ? decrypt(value) : value;
    }

    /** 预下单委托。钱包无第三方预下单，直接成功。 */
    public OrderCreateResult createOrder(MerchantChannel channel, OrderCreateRequest request) {
        if (isWallet(channel)) {
            return new OrderCreateResult(true, request.orderNo(), null, null);
        }
        return getChannel(channel.getChannelType(), channel.getChannelSubType())
                .createOrder(toConfig(channel), request);
    }

    /** 发起支付委托。钱包走 spring 余额业务，其余走 SPI。 */
    public PaymentResult pay(MerchantChannel channel, PaymentRequest request) {
        if (isWallet(channel)) {
            return walletPay(channel, request);
        }
        return getChannel(channel.getChannelType(), channel.getChannelSubType())
                .pay(toConfig(channel), request);
    }

    /** 查单委托。钱包查钱包流水，其余走 SPI。 */
    public PaymentResult query(MerchantChannel channel, String orderNo) {
        if (isWallet(channel)) {
            return walletQuery(channel, orderNo);
        }
        return getChannel(channel.getChannelType(), channel.getChannelSubType())
                .query(toConfig(channel), orderNo);
    }

    /** 关单委托。钱包无第三方关单，直接 false；其余走 SPI。 */
    public boolean close(MerchantChannel channel, String orderNo) {
        if (isWallet(channel)) {
            return false;
        }
        return getChannel(channel.getChannelType(), channel.getChannelSubType())
                .close(toConfig(channel), orderNo);
    }

    /** 退款委托。钱包走 spring 余额业务，其余走 SPI。 */
    public RefundResult refund(MerchantChannel channel, RefundRequest request) {
        if (isWallet(channel)) {
            return walletRefund(channel, request);
        }
        return getChannel(channel.getChannelType(), channel.getChannelSubType())
                .refund(toConfig(channel), request);
    }

    /** 退款查询委托。钱包查钱包流水，其余走 SPI。 */
    public RefundResult queryRefund(MerchantChannel channel, RefundRequest request) {
        if (isWallet(channel)) {
            return walletQueryRefund(channel, request);
        }
        return getChannel(channel.getChannelType(), channel.getChannelSubType())
                .queryRefund(toConfig(channel), request);
    }

    /**
     * 商户资金账户余额查询（第三方渠道，只读）。
     *
     * <p>这是「渠道商户账户余额」，与站内钱包余额无关：钱包/运营网关没有第三方资金账户，
     * 直接返回不支持；其余渠道委托 SPI 的 {@code queryBalance}，能力未开通时由实现给出
     * {@code supported=false}，本层不改写该语义。</p>
     *
     * @param channel 渠道台账
     * @return 余额结果（永不为 null）
     */
    public ChannelBalance queryBalance(MerchantChannel channel) {
        if (channel == null) {
            return ChannelBalance.unsupported(null, "支付方式不存在");
        }
        if (isWallet(channel)) {
            return ChannelBalance.unsupported(channel.getChannelType(),
                    "钱包与运营网关没有第三方资金账户，查看用户余额请用钱包账户页");
        }
        if (!supports(channel.getChannelType(), channel.getChannelSubType())) {
            return ChannelBalance.unsupported(channel.getChannelType(),
                    "该支付方式当前版本暂未实现，无法查询余额");
        }
        ChannelBalance balance = getChannel(channel.getChannelType(), channel.getChannelSubType())
                .queryBalance(toConfig(channel));
        return balance == null
                ? ChannelBalance.failed(channel.getChannelType(), "渠道未返回余额结果", null)
                : balance;
    }

    /** 钱包扫码：生成一次性令牌确认地址（口径同原 WalletBalancePaymentChannel）。 */
    public QrCodeResult qrcode(MerchantChannel channel, PaymentRequest request) {
        if (request.orderNo() == null) {
            throw new PaymentException("钱包扫码必须提供订单号");
        }
        long ttlMillis = qrCodeProperties.getTtlSeconds() * 1000L;
        String token = walletQrToken.create(request.orderNo(), ttlMillis);
        String baseUrl = qrCodeProperties.getBaseUrl();
        String codeUrl = (baseUrl != null && !baseUrl.isBlank() ? trimTrailingSlash(baseUrl) : "")
                + "/qrcode/wallet/confirm?token=" + token;
        return new QrCodeResult(request.orderNo(), codeUrl, "WALLET", System.currentTimeMillis() + ttlMillis);
    }

    private PaymentResult walletPay(MerchantChannel channel, PaymentRequest request) {
        if (request.userId() == null) {
            throw new PaymentException("钱包支付必须提供 userId");
        }
        walletAccountService.pay(new WalletPayRequest(
                channel.getMerchantId(),
                request.userId(),
                request.amount(),
                request.orderNo(),
                "wallet-pay",
                firstNonBlank(request.subject(), request.body(), request.orderNo())));
        return new PaymentResult(true, "WALLET_PAY_" + request.orderNo(), "钱包余额支付成功", null,
                null, null, null, null, request.amount(), "PAID", "wallet-balance-pay");
    }

    private PaymentResult walletQuery(MerchantChannel channel, String orderNo) {
        WalletAccountLog log = walletAccountService.getLog("PAY", channel.getMerchantId(), null, orderNo);
        return new PaymentResult(log != null,
                log != null ? "WALLET_PAY_" + orderNo : null,
                log != null ? "钱包余额支付成功" : "未找到钱包支付记录",
                null, null, null, null, null,
                log != null ? log.getChangeAmount() : null,
                log != null ? "PAID" : "FAILED",
                log != null ? toJson(log) : null);
    }

    private RefundResult walletRefund(MerchantChannel channel, RefundRequest request) {
        if (request.userId() == null) {
            throw new PaymentException("钱包退款缺少用户上下文");
        }
        walletAccountService.refund(new WalletRefundRequest(
                channel.getMerchantId(),
                request.userId(),
                request.refundAmount(),
                request.refundNo(),
                "wallet-refund",
                request.reason()));
        return new RefundResult(true, request.refundNo(), "WALLET_REFUND_" + request.refundNo(),
                "钱包退款成功", request.refundAmount(), "REFUNDED", "wallet-balance-refund");
    }

    private RefundResult walletQueryRefund(MerchantChannel channel, RefundRequest request) {
        WalletAccountLog log = walletAccountService.getLog("REFUND", channel.getMerchantId(), null, request.refundNo());
        return new RefundResult(log != null, request.refundNo(),
                log != null ? "WALLET_REFUND_" + request.refundNo() : null,
                log != null ? "钱包退款成功" : "未找到钱包退款记录",
                log != null ? log.getChangeAmount() : request.refundAmount(),
                log != null ? "REFUNDED" : "FAILED",
                log != null ? toJson(log) : null);
    }

    private boolean isWallet(MerchantChannel channel) {
        return channel != null && "WALLET".equalsIgnoreCase(channel.getChannelType());
    }

    private String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    /** 取第一个非空白文本（原基类口径）。 */
    public String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    /** 序列化为 JSON（失败回落 String.valueOf）。 */
    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }

    private Map<String, Object> parseExt(String extConfig) {
        if (!StringUtils.hasText(extConfig)) {
            return Collections.emptyMap();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(extConfig, new TypeReference<LinkedHashMap<String, Object>>() {
            });
            return parsed == null ? Collections.emptyMap() : parsed;
        } catch (Exception e) {
            throw new PaymentException("支付方式扩展配置格式错误", e);
        }
    }

    private String textOf(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private String decrypt(String encryptedValue) {
        if (!StringUtils.hasText(encryptedValue)) {
            return encryptedValue;
        }
        try {
            return merchantChannelService.decryptApiKey(encryptedValue);
        } catch (Exception e) {
            return encryptedValue;
        }
    }
}
