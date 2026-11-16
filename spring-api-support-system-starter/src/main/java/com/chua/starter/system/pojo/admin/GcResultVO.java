package com.chua.starter.system.pojo.admin;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * GC 前后堆内存变化
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的 GC 结果，字段名与原 Map 键
 * （before/after/freed）完全一致，前端 JSON 契约不变。</p>
 *
 * @param before 触发 GC 前的堆已用字节数
 * @param after  触发 GC 后的堆已用字节数
 * @param freed  本次回收释放的字节数；堆占用不降反升时可能为负值
 *
 * @since 4.0.0.51
 * @author CH
 */
@Schema(description = "GC 前后堆内存变化")
public record GcResultVO(
        @Schema(description = "GC 前堆已用内存(字节)") long before,
        @Schema(description = "GC 后堆已用内存(字节)") long after,
        @Schema(description = "释放内存(字节)") long freed
) {
}
