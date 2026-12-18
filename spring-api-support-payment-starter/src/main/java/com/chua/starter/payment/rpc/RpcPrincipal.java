package com.chua.starter.payment.rpc;

/**
 * 通过 RPC 令牌解析出的调用身份。
 *
 * @param userId    用户标识（订单归属的唯一依据）
 * @param subject   令牌主体（用户名 / AppKey owner），仅用于审计
 * @param tokenKind 令牌类型（{@code appkey-jwt} / {@code oauth-token}）
 * @author CH
 * @since 4.0.0.51
 */
public record RpcPrincipal(Long userId, String subject, String tokenKind) {
}
