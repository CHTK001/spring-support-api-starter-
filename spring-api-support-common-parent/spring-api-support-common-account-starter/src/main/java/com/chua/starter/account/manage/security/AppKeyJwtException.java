package com.chua.starter.account.manage.security;

/**
 * AppKey JWT 校验/签发失败（带可映射为 401/403 的业务码）。
 *
 * @author CH
 * @since 4.0.0.61
 */
public class AppKeyJwtException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String code;

    /**
     * 构造。
     *
     * @param code    失败码
     * @param message 说明
     */
    public AppKeyJwtException(String code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 失败码。
     *
     * @return 失败码
     */
    public String getCode() {
        return code;
    }
}
