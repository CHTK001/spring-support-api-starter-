package com.chua.starter.account.manage.service;

import com.chua.starter.account.manage.store.SysAccountAkSk;

import java.util.List;

/**
 * 外部 API AK/SK 签发与验签服务。
 *
 * @author CH
 * @since 4.0.0.60
 */
public interface SysAccountAkSkService {

    /**
     * 列表（按当前用户归属隔离，SK 不回显）。
     *
     * @param keyword 名称 / AK 模糊词
     * @return 列表
     */
    List<SysAccountAkSk> list(String keyword);

    /**
     * 新增 AK/SK，返回一次性明文 SK。
     *
     * @param input 名称 / 归属 / 过期 / 白名单 / 前缀 / 备注
     * @return 落库行（含 plainSk）
     */
    SysAccountAkSk create(SysAccountAkSk input);

    /**
     * 更新属性（名称 / 状态 / 过期 / 白名单 / 前缀 / 备注）。
     *
     * @param input 必须带 akSkId
     * @return 更新后的行
     */
    SysAccountAkSk update(SysAccountAkSk input);

    /**
     * 轮换 SK，返回一次性明文 SK。
     *
     * @param akSkId 标识
     * @return 更新后的行（含 plainSk）
     */
    SysAccountAkSk rotate(String akSkId);

    /**
     * 逻辑删除。
     *
     * @param akSkId 标识
     * @return 是否成功
     */
    boolean delete(String akSkId);

    /**
     * 验签。
     *
     * @param ak         AccessKeyId
     * @param method     请求方法
     * @param path       请求路径
     * @param query      原始查询串
     * @param body       原始请求体
     * @param time       毫秒时间戳
     * @param nonce      一次性随机值
     * @param signature  客户端签名
     * @param remoteIp   调用方 IP
     * @return 验签结果
     */
    AkSkVerifyResult verify(String ak, String method, String path, String query, String body,
                            String time, String nonce, String signature, String remoteIp);

    /**
     * 重置已用调用次数（额度用尽后的恢复入口）。
     *
     * <p>只清计数，不动上限与 SK；返回重置后的行。</p>
     *
     * @param akSkId 标识
     * @return 重置后的行
     */
    SysAccountAkSk resetCallCount(String akSkId);
}
