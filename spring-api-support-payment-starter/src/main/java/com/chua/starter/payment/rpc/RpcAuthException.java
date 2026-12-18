package com.chua.starter.payment.rpc;

/**
 * RPC 鉴权/限流失败。
 *
 * <p>由 {@code GuardedUserPaymentRpcServiceImpl} 抛出，JSON-RPC 服务端会把消息原样
 * 放进 {@code error.message}，调用方可据此区分「没带令牌 / 令牌无效 / 频率超限」。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class RpcAuthException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * 构造鉴权异常。
     *
     * @param message 可读原因（会透给调用方）
     */
    public RpcAuthException(String message) {
        super(message);
    }
}
