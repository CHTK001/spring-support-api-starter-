package com.chua.starter.account.manage.store;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 外部 API AK/SK 签发台账。
 *
 * <p>与 {@code sys_account_app_key}（直接比对）分离：AK/SK 走客户端 HMAC 签名、
 * 服务端验签，SK 只落密文且不回显；支持启停、过期、IP 白名单和可访问前缀。</p>
 *
 * @author CH
 * @since 4.0.0.60
 */
@Data
@TableName("sys_account_ak_sk")
public class SysAccountAkSk implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 密钥标识（UUID）
     */
    @TableId(value = "sys_account_ak_sk_id", type = IdType.INPUT)
    private String akSkId;

    /**
     * 名称
     */
    @TableField("sys_account_ak_sk_name")
    private String name;

    /**
     * AccessKeyId（标识，可明文查询）
     */
    @TableField("sys_account_ak_sk_ak")
    private String ak;

    /**
     * SecretAccessKey（落库密文；接口不回显）
     */
    @TableField("sys_account_ak_sk_sk")
    private String sk;

    /**
     * 归属用户（空表示部署级共享）
     */
    @TableField("sys_account_ak_sk_owner")
    private String owner;

    /**
     * 状态（1 启用 / 0 停用）
     */
    @TableField("sys_account_ak_sk_status")
    private Integer status;

    /**
     * 过期时间（毫秒，空表示永不过期）
     */
    @TableField("sys_account_ak_sk_expire_at")
    private Long expireAt;

    /**
     * IP 白名单（逗号分隔，支持 * 与前缀 *）
     */
    @TableField("sys_account_ak_sk_ip_whitelist")
    private String ipWhitelist;

    /**
     * IP 黑名单（逗号分隔；命中即拒绝，优先于白名单）
     */
    @TableField("sys_account_ak_sk_ip_blacklist")
    private String ipBlacklist;

    /**
     * 每秒允许调用次数（0 表示不限速）
     */
    @TableField("sys_account_ak_sk_rate_limit")
    private Integer rateLimit;

    /**
     * 允许的 API 前缀（逗号分隔，空表示不限制）
     */
    @TableField("sys_account_ak_sk_scopes")
    private String scopes;

    /**
     * 备注
     */
    @TableField("sys_account_ak_sk_remark")
    private String remark;

    /**
     * 最近使用时间（毫秒）
     */
    @TableField("sys_account_ak_sk_last_used_at")
    private Long lastUsedAt;

    /**
     * 调用上限次数（0 表示不限制）。
     *
     * <p>按累计成功签名调用计数，达到上限后拒绝继续使用。</p>
     */
    @TableField("sys_account_ak_sk_call_limit")
    private Long callLimit;

    /**
     * 已用调用次数（只统计成功验签）
     */
    @TableField("sys_account_ak_sk_call_count")
    private Long callCount;

    /**
     * 逻辑删除（0 正常 / 1 已删除）
     */
    @TableField("sys_account_ak_sk_deleted")
    @TableLogic
    private Integer deleted;

    /**
     * 创建时间（毫秒）
     */
    @TableField("sys_account_ak_sk_created_at")
    private Long createdAt;

    /**
     * 更新时间（毫秒）
     */
    @TableField("sys_account_ak_sk_updated_at")
    private Long updatedAt;

    /**
     * 创建 / 轮换时回显一次的明文 SK（非持久化字段）
     */
    @TableField(exist = false)
    private String plainSk;
}
