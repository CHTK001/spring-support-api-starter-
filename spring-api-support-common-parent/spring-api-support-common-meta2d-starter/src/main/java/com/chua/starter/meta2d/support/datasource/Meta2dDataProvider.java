package com.chua.starter.meta2d.support.datasource;

import com.chua.starter.meta2d.support.entity.Meta2dDatasource;

import java.util.List;

/**
 * Meta2D 数据面 Provider。
 *
 * <p>画布只认「取最新遥测」与「下发控制命令」两件事，不关心背后是本地设备台账还是
 * ThingsBoard。两套链路各出一个实现，由 {@link Meta2dDatasource#getMeta2dDatasourceType()}
 * 选择，页面切换数据源不需要改画布绑定。</p>
 *
 * <p>契约约束：</p>
 * <ul>
 *   <li>实现必须可重复调用，不持有跨请求状态（凭据来自台账行入参）；</li>
 *   <li>远端不可达时抛 {@link Meta2dDatasourceException}（带可读原因），
 *       不得返回空集合冒充「没有数据」——两者在界面上含义完全不同；</li>
 *   <li>本地台账未装配（宿主没引 device-starter）时同样抛异常而不是静默空集合。</li>
 * </ul>
 *
 * @since 4.0.0.51
 * @author CH
 */
public interface Meta2dDataProvider {

    /**
     * 本实现负责的数据源类型，与 {@code meta2d_datasource_type} 取值一致。
     *
     * @return 类型名，如 {@code local} / {@code thingsboard}
     */
    String type();

    /**
     * 读取设备的最新遥测快照。
     *
     * @param datasource 数据源台账行（含设备标识与凭据）
     * @return 遥测点列表，按名称排序；设备存在但没有上报时返回空列表
     * @throws Meta2dDatasourceException 依赖未装配、凭据缺失或远端不可达
     */
    List<Meta2dTelemetryPoint> telemetry(Meta2dDatasource datasource);

    /**
     * 下发控制命令（ThingsBoard RPC / 本地台账不支持的写操作）。
     *
     * @param datasource 数据源台账行
     * @param method     方法名，如 {@code setState}
     * @param params     参数对象，序列化为 JSON 下发
     * @return 下发结果
     * @throws Meta2dDatasourceException 依赖未装配、凭据缺失、远端拒绝或该链路不支持写
     */
    Meta2dRpcResult rpc(Meta2dDatasource datasource, String method, Object params);
}
