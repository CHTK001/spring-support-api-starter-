package com.chua.starter.entity.system;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.chua.starter.mybatis.pojo.SysBase;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 用户饰品领取记录
 *
 * <p>{@code acquire=limited} 的饰品需要先领取才能佩戴；这里一行代表一次领取。
 * {@code expire_at} 为空表示永久有效，到点后佩戴接口会拒绝并清理。</p>
 *
 * <p>与 {@link SysUserOrnament} 的分工：本表是「拥有」，那张是「当前戴着」。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Schema(description = "用户饰品领取记录")
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_user_ornament_grant")
public class SysUserOrnamentGrant extends SysBase {

    @TableId(value = "sys_user_ornament_grant_id", type = IdType.AUTO)
    @Schema(description = "领取记录ID")
    private Integer sysUserOrnamentGrantId;

    @TableField(value = "sys_user_id")
    @Schema(description = "用户ID")
    private Integer sysUserId;

    @TableField(value = "sys_ornament_id")
    @Schema(description = "饰品ID")
    private Integer sysOrnamentId;

    @TableField(value = "expire_at")
    @Schema(description = "领取后的过期时间；为空表示永久")
    private LocalDateTime expireAt;
}
