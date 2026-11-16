package com.chua.starter.system.pojo.error;

/**
 * 异常来源类型统计 DTO
 *
 * <p>替代原先 {@code List<Map<String, Object>>} 中 {@code {type, count}} 的动态结构，
 * 字段名与原 Map 键保持一致。</p>
 *
 * @param type  异常来源类型，来源为空的记录统一归入 {@code unknown}
 * @param count 该来源类型的异常数量
 *
 * @since 4.0.0.43
 * @author CH
 */
public record ErrorLogTypeStatDTO(
        String type,
        long count
) {
}
