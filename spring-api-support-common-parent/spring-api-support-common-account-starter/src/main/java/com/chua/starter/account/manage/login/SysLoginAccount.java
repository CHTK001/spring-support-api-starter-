package com.chua.starter.account.manage.login;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 登录账号持久化实体。
 *
 * <p>「人使用的登录身份」与外部服务凭据（{@code sys_account}）分开：一个用户在
 * `sys_user` 上只有一行，但可以有多条登录账号（口令 / 手机号 / 邮箱 / 第三方）。</p>
 *
 * <p>第三方登录绑定不直接挂用户，而是挂在账号上（{@link SysLoginAccountThirdParty}）。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Data
@TableName("sys_login_account")
public class SysLoginAccount implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 账号类型：用户名 + 口令
     */
    public static final String TYPE_PASSWORD = "PASSWORD";

    /**
     * 账号类型：手机号
     */
    public static final String TYPE_PHONE = "PHONE";

    /**
     * 账号类型：邮箱
     */
    public static final String TYPE_EMAIL = "EMAIL";

    /**
     * 账号类型：第三方身份（{@code provider:openId} 作标识）
     */
    public static final String TYPE_THIRD_PARTY = "THIRD_PARTY";

    /**
     * 登录账号标识（UUID）
     */
    @TableId(value = "sys_login_account_id", type = IdType.INPUT)
    private String accountId;

    /**
     * 所属用户 ID（sys_user.sys_user_id）
     */
    @TableField("sys_login_account_user_id")
    private Integer sysUserId;

    /**
     * 账号类型：PASSWORD / PHONE / EMAIL / THIRD_PARTY
     */
    @TableField("sys_login_account_type")
    private String accountType;

    /**
     * 登录标识：用户名 / 手机号 / 邮箱 / {@code provider:openId}
     */
    @TableField("sys_login_account_identifier")
    private String identifier;

    /**
     * 口令摘要（{@code md5Hex(口令 + 盐)}），第三方 / 免密账号为空
     */
    @TableField("sys_login_account_secret")
    private String secret;

    /**
     * 口令盐
     */
    @TableField("sys_login_account_salt")
    private String salt;

    /**
     * 状态：1 启用 / 0 停用
     */
    @TableField("sys_login_account_status")
    private Integer status;

    /**
     * 是否已验证：1 是 / 0 否
     */
    @TableField("sys_login_account_verified")
    private Integer verified;

    /**
     * 最近登录时间（毫秒）
     */
    @TableField("sys_login_account_last_login_at")
    private Long lastLoginAt;

    /**
     * 逻辑删除：0 未删除 / 1 已删除
     */
    @TableLogic(value = "0", delval = "1")
    @TableField("sys_login_account_deleted")
    private Integer deleted;

    /**
     * 创建时间（毫秒）
     */
    @TableField("sys_login_account_created_at")
    private Long createdAt;

    /**
     * 更新时间（毫秒）
     */
    @TableField("sys_login_account_updated_at")
    private Long updatedAt;
}
