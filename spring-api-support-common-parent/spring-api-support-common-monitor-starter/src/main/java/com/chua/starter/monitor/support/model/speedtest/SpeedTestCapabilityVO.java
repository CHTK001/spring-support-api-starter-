package com.chua.starter.monitor.support.model.speedtest;

import java.util.List;

/**
 * 测速能力摘要（对外视图）。
 *
 * @param supported      是否可用的 native 测速实现（libiperf 已装配）
 * @param version        实现版本字符串；不可用为 null
 * @param lanTargets     已配置的内网目标（只读回显）
 * @param internetEnabled 是否启用互联网目标自动解析
 * @param internetCount  互联网目标数量（未启用或拉取失败为 0）
 * @param durationSeconds 单次测速时长（秒）
 * @param direction      测速方向：down / up
 * @param mode           输出模式：per-ip / total
 * @param parallelism    并发测速数
 * @author CH
 * @since 4.0.0.51
 */
public record SpeedTestCapabilityVO(boolean supported,
                                   String version,
                                   List<SpeedTestTargetVO> lanTargets,
                                   boolean internetEnabled,
                                   int internetCount,
                                   int durationSeconds,
                                   String direction,
                                   String mode,
                                   int parallelism) {
}