package com.chua.starter.system.pojo.admin;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 服务器运行状态
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的服务器状态，字段名与原 Map 键
 * （debugMode/enable/cacheEnabled/cacheExpire/logEnabled/logAsync/serverTime）完全一致，
 * 前端 JSON 契约不变。</p>
 *
 * @param debugMode    调试模式是否已启用
 * @param enable       系统服务总开关（{@code plugin.system.server.enable}）
 * @param cacheEnabled 缓存是否启用
 * @param cacheExpire  缓存过期时间，单位秒
 * @param logEnabled   操作日志记录是否启用
 * @param logAsync     操作日志是否异步记录
 * @param serverTime   当前服务器时间，ISO-8601 本地日期时间格式（yyyy-MM-ddTHH:mm:ss），不会为 null
 *
 * @since 4.0.0.51
 * @author CH
 */
@Schema(description = "服务器运行状态")
public record ServerStatusVO(
        @Schema(description = "调试模式是否已启用") boolean debugMode,
        @Schema(description = "系统服务总开关") boolean enable,
        @Schema(description = "缓存是否启用") boolean cacheEnabled,
        @Schema(description = "缓存过期时间(秒)") long cacheExpire,
        @Schema(description = "操作日志记录是否启用") boolean logEnabled,
        @Schema(description = "操作日志是否异步记录") boolean logAsync,
        @Schema(description = "当前服务器时间(ISO-8601)") String serverTime
) {
}
