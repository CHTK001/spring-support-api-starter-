package com.chua.starter.monitor.support.model.speedtest;

import java.util.List;

/**
 * 单次测速请求（控制层入参对象）。
 *
 * @param targets      覆盖本次要测的目标列表；为空表示使用已配置的内网目标
 * @param withInternet 是否一并测互联网目标（false 时只测内网目标）
 * @param durationSeconds 单次测速时长（秒），为空用配置默认值
 * @param direction    测速方向：down / up，为空用配置默认值
 * @param mode         输出模式：per-ip / total，为空用配置默认值
 * @param parallelism  并发测速数，为空用配置默认值
 * @author CH
 * @since 4.0.0.51
 */
public record SpeedTestRunRequest(List<SpeedTestTargetVO> targets,
                                 Boolean withInternet,
                                 Integer durationSeconds,
                                 String direction,
                                 String mode,
                                 Integer parallelism) {
}