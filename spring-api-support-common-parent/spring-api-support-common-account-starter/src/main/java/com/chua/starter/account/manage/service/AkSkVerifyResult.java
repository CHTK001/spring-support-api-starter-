package com.chua.starter.account.manage.service;

/**
 * AK/SK 验签结果。
 *
 * @param success 是否通过
 * @param code    失败码（成功为 null）
 * @param message 失败说明（成功为 null）
 * @param owner   通过时的归属用户（部署级为 null）
 * @author CH
 * @since 4.0.0.60
 */
public record AkSkVerifyResult(boolean success, String code, String message, String owner) {

    /**
     * 成功结果。
     *
     * @param owner 归属用户
     * @return 结果
     */
    public static AkSkVerifyResult ok(String owner) {
        return new AkSkVerifyResult(true, null, null, owner);
    }

    /**
     * 失败结果。
     *
     * @param code    失败码
     * @param message 失败说明
     * @return 结果
     */
    public static AkSkVerifyResult fail(String code, String message) {
        return new AkSkVerifyResult(false, code, message, null);
    }
}
