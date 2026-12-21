package com.chua.starter.meta2d.support.datasource;

/**
 * 数据面异常：依赖未装配、凭据缺失、远端不可达或远端拒绝。
 *
 * <p>与「查到了但没有数据」严格区分——控制器把它翻成业务错误（HTTP 200 +
 * {@code success=false}，与平台其它 ReturnResult 口径一致），页面据此显示失败态
 * 而不是空态，避免把「连不上」说成「这台设备没有数据」。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
public class Meta2dDatasourceException extends RuntimeException {

    /**
     * 序列化标识。
     */
    private static final long serialVersionUID = 1L;

    /**
     * 构造数据面异常。
     *
     * @param message 可读原因
     */
    public Meta2dDatasourceException(String message) {
        super(message);
    }

    /**
     * 构造数据面异常并保留底层原因。
     *
     * @param message 可读原因
     * @param cause   底层异常
     */
    public Meta2dDatasourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
