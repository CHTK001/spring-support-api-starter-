package com.chua.starter.oauth.sso.support.vo;

/**
 * 浏览器指纹与用户映射视图
 *
 * <p>替代 {@code FingerprintStorageService#toVO(SysFingerprint)} 原先拼装的 {@code Map}，
 * 组件顺序沿用原 {@code put} 顺序：id、fingerprint、userId、username、ip、loginType、
 * browser、os、loginTime、lastLoginTime、tokenCount、status。
 * 该视图同时作为 Redis 指纹缓存的 JSON 结构。</p>
 *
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
public record SysFingerprintVO(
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
}
