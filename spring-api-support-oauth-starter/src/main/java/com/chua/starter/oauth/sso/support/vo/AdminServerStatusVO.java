package com.chua.starter.oauth.sso.support.vo;

import java.util.List;

/**
 * OAuth 服务端运行配置状态
 *
 * <p>替代 {@code AdminController#getStatus()} 原先返回的九键 {@code Map}，
 * 组件顺序沿用原 {@code put} 顺序：signVerify、online、maxOnlineCount、expire、
 * refreshExpire、renew、refreshTokenRotation、protocols、rateLimit。</p>
 *
 * @param signVerify           是否开启签名校验
 * @param online               在线模式枚举名：SINGLE / MULTIPLE / LIMIT
 * @param maxOnlineCount       单用户最大同时在线设备数，仅 LIMIT 模式生效
 * @param expire               访问令牌有效期（秒）
 * @param refreshExpire        刷新令牌有效期（秒）
 * @param renew                是否允许续期
 * @param refreshTokenRotation 是否开启刷新令牌轮换
 * @param protocols            已启用的协议名称列表
 * @param rateLimit            全局限流运行状态
 *
 * @since 4.0.0.51
 * @author CH
 */
public record AdminServerStatusVO(
        boolean signVerify,
        String online,
        int maxOnlineCount,
        long expire,
        long refreshExpire,
        boolean renew,
        boolean refreshTokenRotation,
        List<String> protocols,
        RateLimitStatusVO rateLimit
) {
}
