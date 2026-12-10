package com.chua.starter.monitor.support.model.speedtest;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 测速门户配置（可读可写，替代只读的 capability 回显）。
 *
 * <p>设计口径：门户的所有可调项集中在这一个数据载体里，前端「设置」抽屉一次读、
 * 一次写，后端 {@link com.chua.starter.monitor.support.service.SpeedTestService#saveSettings}
 * 统一校验与落库，避免散落成多个零散端点。</p>
 *
 * @param direction       默认方向 down/up
 * @param mode            默认输出模式 per-ip/total
 * @param durationSeconds 默认时长（1~300）
 * @param parallelism     默认并发（1~64）
 * @param lanTargets      内网目标（{@code ip:port#label} 用逗号或换行分隔）
 * @param internetEnabled 是否启用互联网目标
 * @param internetSource  互联网目标来源：builtin / url / file
 * @param internetUrl     自定义 CSV 地址（source=url 时生效）
 * @param internetFile    本地 CSV 路径（source=file 时生效）
 * @param internetLimit   最多使用多少条互联网目标（0 表示全部）
 * @author CH
 * @since 4.0.0.51
 */
@Schema(description = "测速门户配置")
public record SpeedTestSettingsVO(
        @Schema(description = "默认方向：down/up") String direction,
        @Schema(description = "默认输出模式：per-ip/total") String mode,
        @Schema(description = "默认时长（秒）") Integer durationSeconds,
        @Schema(description = "默认并发") Integer parallelism,
        @Schema(description = "内网目标，ip:port#label，逗号或换行分隔") String lanTargets,
        @Schema(description = "是否启用互联网目标") Boolean internetEnabled,
        @Schema(description = "互联网目标来源：builtin/url/file") String internetSource,
        @Schema(description = "自定义 CSV 地址") String internetUrl,
        @Schema(description = "本地 CSV 路径") String internetFile,
        @Schema(description = "最多使用条数，0=全部") Integer internetLimit
) {
}
