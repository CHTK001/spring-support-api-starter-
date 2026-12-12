package com.chua.starter.device.support.model;

import java.time.LocalDateTime;

/**
 * 过车记录筛选统计参数。
 *
 * <p>与过车分页同一套筛选条件；统计卡片的四个数字
 * （总数 / 入场 / 出场 / 涉及车闸）都按这套条件在库内聚合，
 * 不随前端分页的页码与每页条数变化。</p>
 *
 * @param deviceId  设备标识，可空（传时按设备下所有车闸过滤）
 * @param gateId    车闸标识，可空
 * @param direction 方向（in / out），可空
 * @param plateNo   车牌号模糊匹配，可空
 * @param start     起始时间（含），可空
 * @param end       结束时间（含），可空
 */
public record VehiclePassStatsQuery(
        String deviceId,
        String gateId,
        String direction,
        String plateNo,
        LocalDateTime start,
        LocalDateTime end) {
}
