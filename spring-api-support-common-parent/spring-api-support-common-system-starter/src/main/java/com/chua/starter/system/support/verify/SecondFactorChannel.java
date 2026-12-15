package com.chua.starter.system.support.verify;

import com.chua.starter.entity.system.SysUser;

/**
 * 二次验证方式扩展点（三选一统一接口）。
 *
 * <p>SMS / EMAIL / TOTP 三种方式都必须实现本接口：渠道可用性、目标解析、
 * 发码与校验口径全部收口在这里，登录签发链路只按用户所选方式取一个实现，
 * 不再存在全局渠道与 TOTP 两条并行路径。</p>
 *
 * <p>实现类必须有公共无参构造（SPI 以无参构造实例化），注册键即方式标识
 * 且会被统一转为大写。</p>
 *
 * @author CH
 */
public interface SecondFactorChannel {

    /**
     * 方式标识：{@code SMS} / {@code EMAIL} / {@code TOTP}（与 SPI 注册键一致）。
     *
     * @return 方式标识
     */
    String method();

    /**
     * 渠道是否可用（发信通道或本地校验能力就绪）。
     *
     * @return true 表示可下发/可校验
     */
    boolean configured();

    /**
     * 该用户是否已就绪（目标已绑且合法；邮箱还要求已验证结论）。
     *
     * @param user 账号
     * @return true 表示可作为二次方式
     */
    boolean readyFor(SysUser user);

    /**
     * 解析投递目标并脱敏展示。
     *
     * @param user 账号
     * @return 脱敏串；不可用时返回 {@code ****}
     */
    String maskedTarget(SysUser user);

    /**
     * 向挑战绑定的目标下发验证码（码型由实现决定，如邮箱字母混排）。
     *
     * @param user 账号
     * @param bizType 业务场景（挑战隔离键）
     * @return 下发结果的码长等策略信息由调用方回填
     * @throws Exception 下发失败
     */
    void send(SysUser user, String bizType) throws Exception;

    /**
     * 校验提交的验证码（TOTP 不走下发存储，直接算法校验）。
     *
     * @param user 账号
     * @param bizType 业务场景（TOTP 忽略）
     * @param code 提交码
     * @return true 表示通过
     */
    boolean verify(SysUser user, String bizType, String code);
}
