package com.chua.starter.meta2d.support.datasource;

/**
 * RPC 下发结果。
 *
 * @param success 是否下发成功
 * @param message 结果说明（失败原因或成功回执）
 * @param body    远端原始响应体（便于排障，可为 null）
 * @since 4.0.0.51
 * @author CH
 */
public record Meta2dRpcResult(
        boolean success,
        String message,
        String body) {

    /**
     * 构造成功结果。
     *
     * @param body 远端响应体
     * @return 成功结果
     */
    public static Meta2dRpcResult ok(String body) {
        return new Meta2dRpcResult(true, "已下发", body);
    }

    /**
     * 构造失败结果。
     *
     * @param message 失败原因
     * @param body    远端响应体
     * @return 失败结果
     */
    public static Meta2dRpcResult fail(String message, String body) {
        return new Meta2dRpcResult(false, message, body);
    }
}
