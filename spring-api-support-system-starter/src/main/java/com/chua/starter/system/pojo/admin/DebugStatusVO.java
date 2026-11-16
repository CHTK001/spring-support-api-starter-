package com.chua.starter.system.pojo.admin;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 调试模式状态
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的调试状态，字段名与原 Map 键
 * （debugMode/systemLogLevel）完全一致，前端 JSON 契约不变。</p>
 *
 * @param debugMode      调试模式是否已启用
 * @param systemLogLevel 系统日志包当前生效级别名称；日志系统不可用时为 {@code UNAVAILABLE}，
 *                       查询失败时为 {@code UNKNOWN}，不会为 null
 *
 * @since 4.0.0.51
 * @author CH
 */
@Schema(description = "调试模式状态")
public record DebugStatusVO(
        @Schema(description = "调试模式是否已启用") boolean debugMode,
        @Schema(description = "系统日志包当前生效级别名称") String systemLogLevel
) {
}
