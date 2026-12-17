package com.chua.starter.account.manage.login;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 登录账号的第三方身份绑定。
 *
 * <p>绑定挂在账号（{@link SysLoginAccount}）上而不是直接挂用户：同一用户的多个登录账号
 * 可以各绑各的第三方身份，第三方登录先经本表定位账号、再由账号拿到用户。</p>
 *
 * <p>{@code provider + openId} 唯一；解绑只把状态置 0 并记录解绑时间，保留历史。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Data
@TableName("sys_login_account_third_party")
public class SysLoginAccountThirdParty implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 绑定标识（UUID）
     */
    @TableId(value = "sys_login_account_third_party_id", type = IdType.INPUT)
    private String id;

    /**
     * 登录账号标识
     */
    @TableField("sys_login_account_third_party_account_id")
    private String accountId;

    /**
     * 第三方类型：GITHUB / GITEE / WECHAT 等
     */
    @TableField("sys_login_account_third_party_provider")
    private String provider;

    /**
     * 第三方 openId
     */
    @TableField("sys_login_account_third_party_open_id")
    private String openId;

    /**
     * 第三方 unionId
     */
    @TableField("sys_login_account_third_party_union_id")
    private String unionId;

    /**
     * 第三方 uid
     */
    @TableField("sys_login_account_third_party_uid")
    private String uid;

    /**
     * 第三方昵称
     */
    @TableField("sys_login_account_third_party_nick_name")
    private String nickName;

    /**
     * 第三方头像
     */
    @TableField("sys_login_account_third_party_avatar")
    private String avatar;

    /**
     * 状态：1 已绑定 / 0 已解绑
     */
    @TableField("sys_login_account_third_party_status")
    private Integer status;

    /**
     * 绑定时间
     */
    @TableField("sys_login_account_third_party_bind_time")
    private LocalDateTime bindTime;

    /**
     * 解绑时间
     */
    @TableField("sys_login_account_third_party_unbind_time")
    private LocalDateTime unbindTime;
}
