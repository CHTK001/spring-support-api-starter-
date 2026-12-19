package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * RPC 调用审计记录。
 *
 * <p>由部署壳的鉴权网关在每次调用后异步写入，一行对应一次 JSON-RPC 调用（含被拒绝与限流的）。
 * 只记录主体、方法、结果、耗时与来源地址，<b>不记录令牌与密钥</b>。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Data
@TableName("pay_rpc_audit_log")
public class PaymentRpcAuditLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "pay_rpc_audit_log_id", type = IdType.AUTO)
    /**
     * 主键
     */
    private Long id;

    @TableField("pay_rpc_audit_log_subject")
    /**
     * 调用主体（用户名 / AppKey owner / AppKey 标识）
     */
    private String subject;

    @TableField("pay_rpc_audit_log_user_id")
    /**
     * 解析出的用户标识
     */
    private Long userId;

    @TableField("pay_rpc_audit_log_token_kind")
    /**
     * 令牌类型：oauth-token / appkey-aksk / appkey-jwt
     */
    private String tokenKind;

    @TableField("pay_rpc_audit_log_method")
    /**
     * RPC 方法名
     */
    private String method;

    @TableField("pay_rpc_audit_log_outcome")
    /**
     * 结果：OK / ERROR / NO_TOKEN / INVALID_TOKEN / INVALID_AKSK / RATE_LIMITED
     */
    private String outcome;

    @TableField("pay_rpc_audit_log_cost_ms")
    /**
     * 耗时（毫秒）
     */
    private Integer costMs;

    @TableField("pay_rpc_audit_log_remote_address")
    /**
     * 调用方地址
     */
    private String remoteAddress;

    @TableField("pay_rpc_audit_log_created_at")
    /**
     * 记录时间
     */
    private LocalDateTime createdAt;
}
