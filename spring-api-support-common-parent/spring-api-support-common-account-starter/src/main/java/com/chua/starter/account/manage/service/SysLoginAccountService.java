package com.chua.starter.account.manage.service;

import com.chua.starter.account.manage.login.SysLoginAccount;
import com.chua.starter.account.manage.login.SysLoginAccountThirdParty;

import java.util.Set;

/**
 * 登录账号读写门户。
 *
 * <p>system 的登录链路（{@code LoginAccountBridge} / {@code LoginAccountThirdPartyBridge}）
 * 只经本接口读写登录账号，不直接碰 Mapper：账号停用、口令摘要、绑定唯一性等规则都在实现里。</p>
 *
 * <p>账号不存在或参数不全时按「查不到」返回 {@code null}，不抛异常，调用方据此回落旧
 * {@code sys_user} 登录路径。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public interface SysLoginAccountService {

    /**
     * 已有账号的「类型 + 标识」键集合，供启动回填判重
     *
     * @return 键集合，元素形如 {@code PASSWORD} 与标识用分隔符拼接
     */
    Set<String> existingKeys();

    /**
     * 按账号标识查询
     *
     * @param accountId 账号标识
     * @return 账号；不存在或参数为空时返回 {@code null}
     */
    SysLoginAccount findById(String accountId);

    /**
     * 按登录标识查询可口令登录的账号（PASSWORD / PHONE / EMAIL）
     *
     * @param principal 用户名 / 手机号 / 邮箱
     * @return 账号；查不到返回 {@code null}
     */
    SysLoginAccount findByPrincipal(String principal);

    /**
     * 确保账号存在：已存在直接返回，缺失则按参数新建
     *
     * @param sysUserId  所属用户 ID
     * @param type       账号类型
     * @param identifier 登录标识
     * @param secret     口令摘要，可为空
     * @param salt       口令盐，可为空
     * @param status     状态，为空按启用
     * @param verified   是否已验证，为空按未验证
     * @return 账号；参数不全时返回 {@code null}
     */
    SysLoginAccount ensureAccount(Integer sysUserId, String type, String identifier,
                                  String secret, String salt, Integer status, Integer verified);

    /**
     * 校验口令是否匹配账号上存的口令摘要
     *
     * @param account    账号
     * @param credential 待校验口令
     * @return 匹配返回 true
     */
    boolean matches(SysLoginAccount account, String credential);

    /**
     * 记录一次登录时间
     *
     * @param accountId 账号标识
     */
    void touchLastLogin(String accountId);

    /**
     * 按第三方提供方与 openId 查绑定
     *
     * @param provider 提供方（大写，如 GITHUB）
     * @param openId   第三方用户标识
     * @return 绑定；查不到返回 {@code null}
     */
    SysLoginAccountThirdParty findThirdParty(String provider, String openId);

    /**
     * 绑定第三方身份：已存在则刷新绑定信息，缺失则新建（保留历史的解绑记录）
     *
     * @param binding 绑定
     * @return 落库后的绑定；参数不全时返回 {@code null}
     */
    SysLoginAccountThirdParty bindThirdParty(SysLoginAccountThirdParty binding);
}
