package com.chua.starter.meta2d.support.datasource.impl;

import com.chua.starter.device.support.entity.DeviceMetricLatest;
import com.chua.starter.device.support.service.DeviceMetricService;
import com.chua.starter.meta2d.support.datasource.Meta2dDataProvider;
import com.chua.starter.meta2d.support.datasource.Meta2dDatasourceException;
import com.chua.starter.meta2d.support.datasource.Meta2dRpcResult;
import com.chua.starter.meta2d.support.datasource.Meta2dTelemetryPoint;
import com.chua.starter.meta2d.support.entity.Meta2dDatasource;
import lombok.RequiredArgsConstructor;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 本地设备台账数据面。
 *
 * <p>读 {@code device-starter} 的指标快照（{@code DeviceMetricService#listLatest}），
 * 不直接访问设备表——设备台账的读写规则归 device 模块，本模块只消费它的查询契约。</p>
 *
 * <p>设备台账是只读快照，没有下发通道：{@link #rpc} 明确拒绝并提示改用 ThingsBoard，
 * 而不是返回「成功」却什么都没做。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@RequiredArgsConstructor
public class LocalDeviceDataProvider implements Meta2dDataProvider {

    /** 数据源类型名，与 {@code meta2d_datasource_type} 对应 */
    public static final String TYPE = "local";

    /** 时间格式：与平台其它接口的可读口径一致 */
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 设备指标查询契约 */
    private final DeviceMetricService deviceMetricService;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public List<Meta2dTelemetryPoint> telemetry(Meta2dDatasource datasource) {
        String deviceId = datasource.getMeta2dDatasourceDeviceId();
        if (deviceId == null || deviceId.isBlank()) {
            throw new Meta2dDatasourceException("数据源未指定设备标识，请先在数据源台账选择设备");
        }
        List<DeviceMetricLatest> latest;
        try {
            latest = deviceMetricService.listLatest(deviceId);
        } catch (RuntimeException e) {
            throw new Meta2dDatasourceException("读取设备指标失败：" + e.getMessage(), e);
        }
        if (latest == null || latest.isEmpty()) {
            return List.of();
        }
        List<Meta2dTelemetryPoint> points = new ArrayList<>(latest.size());
        for (DeviceMetricLatest item : latest) {
            points.add(new Meta2dTelemetryPoint(
                    item.getDeviceMetricKey(),
                    item.getDeviceMetricName(),
                    item.getDeviceMetricValue(),
                    item.getDeviceMetricUnit(),
                    item.getDeviceMetricDataTime() == null
                            ? null
                            : TIME_FORMATTER.format(item.getDeviceMetricDataTime())));
        }
        points.sort(Comparator.comparing(Meta2dTelemetryPoint::key,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return points;
    }

    @Override
    public Meta2dRpcResult rpc(Meta2dDatasource datasource, String method, Object params) {
        throw new Meta2dDatasourceException("本地设备台账不支持下发控制命令，请改用 ThingsBoard 数据源");
    }
}
