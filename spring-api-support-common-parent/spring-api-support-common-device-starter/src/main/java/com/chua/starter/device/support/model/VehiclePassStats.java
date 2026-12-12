package com.chua.starter.device.support.model;

/**
 * 过车记录筛选统计结果。
 *
 * @param total     筛选总数
 * @param inCount   入场数（direction=in）
 * @param outCount  出场数（direction=out）
 * @param gateCount 涉及车闸数（gate_id 非空去重）
 */
public record VehiclePassStats(long total, long inCount, long outCount, long gateCount) {

    public static VehiclePassStats empty() {
        return new VehiclePassStats(0, 0, 0, 0);
    }
}
