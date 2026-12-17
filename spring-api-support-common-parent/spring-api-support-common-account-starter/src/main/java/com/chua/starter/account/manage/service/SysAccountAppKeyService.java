package com.chua.starter.account.manage.service;

import com.chua.starter.account.manage.store.SysAccountAppKey;

import java.util.List;

/**
 * 账号模块外部访问密钥服务。
 *
 * <p>只服务于本模块的账号能力（设备 / 脚本 / 外部系统调用账号接口），
 * 与 AI 的模型计费密钥是两套独立数据，互不读写。</p>
 *
 * <p>Secret 只在创建与轮换时明文回显一次，之后一律以密文落库、接口不回显。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public interface SysAccountAppKeyService {

    /**
     * 查询当前用户可见的密钥。
     *
     * @param keyword 名称 / Key 模糊词（可空）
     * @return 密钥列表（不含 Secret）
     */
    List<SysAccountAppKey> list(String keyword);

    /**
     * 新增密钥，返回时带一次性明文 Secret。
     *
     * @param input 名称、过期时间、IP 白名单、备注
     * @return 落库后的密钥（含 {@code plainSecret}）
     */
    SysAccountAppKey create(SysAccountAppKey input);

    /**
     * 更新密钥的可变属性（名称 / 状态 / 过期时间 / 白名单 / 备注）。
     *
     * @param input 必须带 {@code appKeyId}
     * @return 更新后的密钥
     */
    SysAccountAppKey update(SysAccountAppKey input);

    /**
     * 轮换 Secret，返回时带一次性明文 Secret。
     *
     * @param appKeyId 密钥标识
     * @return 更新后的密钥（含 {@code plainSecret}）
     */
    SysAccountAppKey rotate(String appKeyId);

    /**
     * 逻辑删除密钥。
     *
     * @param appKeyId 密钥标识
     * @return 是否删除成功
     */
    boolean delete(String appKeyId);

    /**
     * 校验访问凭据并刷新最近使用时间。
     *
     * @param appKey    访问 Key
     * @param secret    明文 Secret
     * @param remoteIp  调用方 IP（可空；配置白名单时参与校验）
     * @return true 表示凭据有效
     */
    boolean authenticate(String appKey, String secret, String remoteIp);

    /**
     * 按 AppKey 查询凭据行（Secret 仍为密文，仅供认证适配器使用）。
     *
     * @param appKey 访问 Key
     * @return 凭据行；不存在返回 null
     */
    SysAccountAppKey getByAppKey(String appKey);

    /**
     * 按主键查询凭据行（Secret 仍为密文）。
     *
     * @param appKeyId 密钥标识
     * @return 凭据行；不存在返回 null
     */
    SysAccountAppKey getById(String appKeyId);

    /**
     * 纯凭据已通过校验后的一次「消费」：检查启用/过期/IP/调用上限，并累加调用次数与最近使用时间。
     *
     * <p>供 JWT 等「凭据本身已验签」的认证路径复用同一套 AppKey 规则；Secret 不参与。</p>
     *
     * @param appKey   访问 Key
     * @param remoteIp 调用方 IP（可空；配置白名单时参与校验）
     * @return true 表示本次可用（调用次数已累加）
     */
    boolean consume(String appKey, String remoteIp);

    /**
     * 判断凭据行是否可用于认证（启用、未过期、IP 白名单）。
     *
     * @param key      凭据行
     * @param remoteIp 调用方 IP（可空；配置白名单时参与校验）
     * @return true 表示可用
     */
    boolean isUsable(SysAccountAppKey key, String remoteIp);

    /**
     * 解密凭据行中的 Secret，仅供认证适配器校验签名/密码使用。
     *
     * @param key 凭据行
     * @return 明文 Secret；无法解密返回 null
     */
    String revealSecret(SysAccountAppKey key);

    /**
     * 刷新最近使用时间。
     *
     * @param appKey 访问 Key
     */
    void touch(String appKey);

    /**
     * 重置已用调用次数（额度用尽后的恢复入口）。
     *
     * <p>只清计数，不动上限与 Secret；返回重置后的密钥。</p>
     *
     * @param appKeyId 密钥标识
     * @return 重置后的密钥
     */
    SysAccountAppKey resetCallCount(String appKeyId);
}
