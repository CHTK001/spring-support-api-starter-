package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 支付全局配置
 *
 * @author CH
 * @since 4.0.0
 */
@Data
@TableName("pay_global_config")
public class PaymentGlobalConfig {

    @TableId(value = "pay_global_config_id", type = IdType.AUTO)
    /**
     * 标识
     */
    private Long id;

    @TableField("pay_global_config_config_key")
    /**
     * 配置键
     */
    private String configKey;

    @TableField("pay_global_config_notify_base_url")
    /**
     * 支付通知基础地址
     */
    private String paymentNotifyBaseUrl;

    @TableField("pay_global_config_return_url")
    /**
     * 支付返回值URL
     */
    private String paymentReturnUrl;

    @TableField("pay_global_config_callback_path_template")
    /**
     * 支付回调路径模板
     */
    private String paymentCallbackPathTemplate;

    @TableField("pay_global_config_auto_refresh_seconds")
    /**
     * 支付自动刷新秒数
     */
    private Integer paymentAutoRefreshSeconds;

    @TableField("pay_global_config_remark")
    /**
     * 备注
     */
    private String remark;

    @TableField(value = "pay_global_config_created_at", fill = FieldFill.INSERT)
    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    @TableField(value = "pay_global_config_updated_at", fill = FieldFill.INSERT_UPDATE)
    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

    /**
     * 优惠券抵扣部分是否可提现: true-可提现 false-不可提现(默认)
     */
    @TableField("pay_global_config_coupon_deduct_withdrawable")
    /**
     * 优惠券抵扣是否可提现
     */
    private Boolean couponDeductWithdrawable;

    @TableField("pay_global_config_amount_always_visible")
    /**
     * 金额是否始终明文展示：true-明文 false-脱敏（默认）
     */
    private Boolean paymentAmountAlwaysVisible;

    @TableField("pay_global_config_alipay_app_id")
    /**
     * 支付宝应用 APPID（平台默认，渠道未填时回落）
     */
    private String alipayAppId;

    @TableField("pay_global_config_alipay_private_key")
    /**
     * 支付宝应用私钥（密文，平台默认）
     */
    private String alipayPrivateKey;

    @TableField("pay_global_config_alipay_public_key")
    /**
     * 支付宝公钥（平台默认）
     */
    private String alipayPublicKey;

    @TableField("pay_global_config_alipay_sandbox")
    /**
     * 平台默认是否走沙箱网关：true-沙箱 false-生产
     */
    private Boolean alipaySandbox;

    @TableField("pay_global_config_alipay_server_url")
    /**
     * 支付宝网关地址（留空按沙箱开关解析）
     */
    private String alipayServerUrl;

    @TableField("pay_global_config_alipay_sign_type")
    /**
     * 签名类型
     */
    private String alipaySignType;

    @TableField("pay_global_config_alipay_charset")
    /**
     * 报文字符集
     */
    private String alipayCharset;

    @TableField("pay_global_config_alipay_format")
    /**
     * 报文格式
     */
    private String alipayFormat;

    @TableField("pay_global_config_alipay_connect_timeout")
    /**
     * 连接超时（毫秒）
     */
    private Integer alipayConnectTimeout;

    @TableField("pay_global_config_alipay_read_timeout")
    /**
     * 读取超时（毫秒）
     */
    private Integer alipayReadTimeout;

    @TableField("pay_global_config_alipay_keep_alive_duration")
    /**
     * 连接保活时长（毫秒，支付宝 SDK 上限 60000）
     */
    private Long alipayKeepAliveDuration;

    @TableField("pay_global_config_prepay_enabled")
    /**
     * 预支付统一流水线开关
     */
    private Boolean prepayEnabled;

    @TableField("pay_global_config_prepay_remain_threshold")
    /**
     * 预支付剩余阈值：剩余低于预付金额的该比例时结束服务并退还剩余（默认 0.2000）
     */
    private java.math.BigDecimal prepayRemainThreshold;

    @TableField("pay_global_config_withdraw_mode")
    /**
     * 提现模式：CUSTOM-仅自定义额度 FULL-仅全额提现 BOTH-两者都可（默认）
     */
    private String withdrawMode;

    @TableField("pay_global_config_withdraw_single_limit")
    /**
     * 全局单笔提现上限（商户未配置限额时兜底）
     */
    private java.math.BigDecimal withdrawSingleLimit;

    @TableField("pay_global_config_withdraw_daily_limit")
    /**
     * 全局日累计提现上限（商户未配置限额时兜底）
     */
    private java.math.BigDecimal withdrawDailyLimit;

    /**
     * 会员是否允许重复购买：true-允许（未过期续期叠加） false-不允许（未过期不可再购，默认）
     */
    @TableField(value = "pay_global_config_member_repeat_purchase", updateStrategy = FieldStrategy.ALWAYS)
    private Boolean memberRepeatPurchase;
}
