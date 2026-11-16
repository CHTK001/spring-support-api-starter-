package com.chua.starter.system.pojo.admin;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 系统信息（版本/启动时间/Java 运行时）
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的系统信息，字段名与原 Map 键
 * （startTime/uptimeMs/jvmName/jvmVersion/jvmVendor/javaVersion/osName/osArch/userHome/userDir/processors）
 * 完全一致，前端 JSON 契约不变。</p>
 *
 * @param startTime   服务启动时间，ISO-8601 本地日期时间格式（yyyy-MM-ddTHH:mm:ss），不会为 null
 * @param uptimeMs    服务已运行时长的毫秒数，不会为 null
 * @param jvmName     JVM 实现名称；运行时提供方未上报时为 null
 * @param jvmVersion  JVM 实现版本；运行时提供方未上报时为 null
 * @param jvmVendor   JVM 实现供应商；运行时提供方未上报时为 null
 * @param javaVersion Java 运行时版本（{@code java.version} 系统属性）；属性缺失时为 null
 * @param osName      操作系统名称（{@code os.name} 系统属性）；属性缺失时为 null
 * @param osArch      操作系统架构（{@code os.arch} 系统属性）；属性缺失时为 null
 * @param userHome    当前用户主目录（{@code user.home} 系统属性）；属性缺失时为 null
 * @param userDir     进程工作目录（{@code user.dir} 系统属性）；属性缺失时为 null
 * @param processors  可用处理器数量，恒大于 0
 *
 * @since 4.0.0.51
 * @author CH
 */
@Schema(description = "系统信息(版本/启动时间/Java 运行时)")
public record SystemInfoVO(
        @Schema(description = "服务启动时间(ISO-8601)") String startTime,
        @Schema(description = "已运行时长(毫秒)") long uptimeMs,
        @Schema(description = "JVM 名称") String jvmName,
        @Schema(description = "JVM 版本") String jvmVersion,
        @Schema(description = "JVM 供应商") String jvmVendor,
        @Schema(description = "Java 运行时版本") String javaVersion,
        @Schema(description = "操作系统名称") String osName,
        @Schema(description = "操作系统架构") String osArch,
        @Schema(description = "当前用户主目录") String userHome,
        @Schema(description = "进程工作目录") String userDir,
        @Schema(description = "可用处理器数量") int processors
) {
}
