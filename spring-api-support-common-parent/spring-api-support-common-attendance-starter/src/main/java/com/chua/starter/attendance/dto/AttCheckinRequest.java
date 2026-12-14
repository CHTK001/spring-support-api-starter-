package com.chua.starter.attendance.dto;

import java.math.BigDecimal;

/**
 * 打卡请求入参。
 *
 * <p>幂等键由服务端按「用户+日期+窗口序号」生成，客户端重复提交
 * （网络重试/连点）只会命中同一窗口的已打卡结果，不重复写记录。
 * 区域开启时 {@code lat/lng} 必填。</p>
 *
 * @since 4.0.0.42
 */
public record AttCheckinRequest(
        BigDecimal lat,
        BigDecimal lng,
        String deviceInfo
) {
}
