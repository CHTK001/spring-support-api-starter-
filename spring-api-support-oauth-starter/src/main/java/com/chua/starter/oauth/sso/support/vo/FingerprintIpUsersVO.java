package com.chua.starter.oauth.sso.support.vo;

import java.util.List;

/**
 * 按 IP 查询登录用户列表的响应
 *
 * <p>替代 {@code FingerprintController#findByIp} 原先返回的 {@code {count, users}} 两键 {@code Map}。</p>
 *
 * @param count 用户数
 * @param users 指纹与用户映射列表，按最近登录时间倒序
 *
 * @since 4.0.0.51
 * @author CH
 */
public record FingerprintIpUsersVO(
        int count,
        List<SysFingerprintVO> users
) {
}
