package com.chua.starter.geo.pojo;

/**
 * 操作结果消息
 *
 * <p>替代原先各接口返回的 {@code Map<String, String>}（仅含 {@code message} 一个键）。
 * 字段名与前端约定的 {@code { message: string }} 保持一致。</p>
 *
 * @param message 操作结果提示文案，非空
 *
 * @since 1.0.0
 * @author CH
 */
public record OperationMessageVO(
        String message
) {
}
