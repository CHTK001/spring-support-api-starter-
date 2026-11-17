package com.chua.starter.oauth.sso.support.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 按指纹查询用户的响应
 *
 * <p>替代 {@code FingerprintController#findByFingerprint} 原先「{@code found} + 展开全部字段」
 * 的 {@code Map}。未命中时只保留 {@code found=false}，其余字段为 null 并由
 * {@link JsonInclude.Include#NON_NULL} 剔除，保持与原 JSON 形状一致。</p>
 *
 * @param found         是否命中
 * @param id            主键
 * @param fingerprint   浏览器指纹
 * @param userId        用户标识
 * @param username      用户名
 * @param ip            最近登录 IP
 * @param loginType     登录方式
 * @param browser       浏览器名称
 * @param os            操作系统
 * @param loginTime     首次登录时间（毫秒时间戳）
 * @param lastLoginTime 最近登录时间（毫秒时间戳）
 * @param tokenCount    该指纹下有效令牌数
 * @param status        状态：1 有效，0 失效
 *
 * @since 4.0.0.51
 * @author CH
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FingerprintLookupVO(
        boolean found,
        Long id,
        String fingerprint,
        String userId,
        String username,
        String ip,
        String loginType,
        String browser,
        String os,
        Long loginTime,
        Long lastLoginTime,
        Integer tokenCount,
        Integer status
) {

    /**
     * 未命中时的响应。
     *
     * @return 仅含 {@code found=false} 的响应
     */
    public static FingerprintLookupVO notFound() {
        return new FingerprintLookupVO(false, null, null, null, null, null,
                null, null, null, null, null, null, null);
    }

    /**
     * 由指纹视图构造命中响应。
     *
     * @param vo 指纹视图
     * @return 命中响应
     */
    public static FingerprintLookupVO of(SysFingerprintVO vo) {
        return new FingerprintLookupVO(true, vo.id(), vo.fingerprint(), vo.userId(), vo.username(),
                vo.ip(), vo.loginType(), vo.browser(), vo.os(), vo.loginTime(),
                vo.lastLoginTime(), vo.tokenCount(), vo.status());
    }
}
