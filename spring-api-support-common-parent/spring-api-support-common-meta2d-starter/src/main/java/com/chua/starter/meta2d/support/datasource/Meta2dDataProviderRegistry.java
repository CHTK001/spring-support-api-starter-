package com.chua.starter.meta2d.support.datasource;

import com.chua.starter.meta2d.support.datasource.impl.LocalDeviceDataProvider;
import com.chua.starter.meta2d.support.datasource.impl.ThingsboardDataProvider;
import com.chua.starter.meta2d.support.entity.Meta2dDatasource;
import com.chua.starter.device.support.service.DeviceMetricService;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据面 Provider 注册表。
 *
 * <p>按 {@link Meta2dDataProvider#type()} 建索引，画布保存时校验类型可用，
 * 请求时按台账行类型取实现。新增一种数据源 = 加一个实现 + 在构造器登记一行，
 * 不改控制器与前端绑定结构。</p>
 *
 * <p>类型名未知时明确报错，不回落默认实现——回落会让「配错了类型」表现为
 * 「读到了别的设备的数据」，比直接失败危险得多。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
public class Meta2dDataProviderRegistry {

    /** 类型名 → 实现；保持登记顺序，便于错误提示里列出可选值 */
    private final Map<String, Meta2dDataProvider> providers = new LinkedHashMap<>();

    /**
     * 构造注册表并登记内置实现。
     *
     * @param deviceMetricService 设备指标服务（device-starter 的查询契约）
     */
    public Meta2dDataProviderRegistry(DeviceMetricService deviceMetricService) {
        register(new LocalDeviceDataProvider(deviceMetricService));
        register(new ThingsboardDataProvider());
    }

    /**
     * 登记一个实现；同类型重复登记时保留先登记的并告警。
     *
     * @param provider 数据面实现
     */
    public void register(Meta2dDataProvider provider) {
        Meta2dDataProvider exists = providers.putIfAbsent(provider.type(), provider);
        if (exists != null) {
            log.warn("[meta2d] 数据面类型 {} 重复登记，已忽略 {}", provider.type(), provider.getClass().getName());
        }
    }

    /**
     * 按台账行取实现。
     *
     * @param datasource 数据源台账行
     * @return 数据面实现
     * @throws Meta2dDatasourceException 类型为空或未登记
     */
    public Meta2dDataProvider require(Meta2dDatasource datasource) {
        return require(datasource == null ? null : datasource.getMeta2dDatasourceType());
    }

    /**
     * 按类型名取实现。
     *
     * @param type 类型名
     * @return 数据面实现
     * @throws Meta2dDatasourceException 类型为空或未登记
     */
    public Meta2dDataProvider require(String type) {
        if (type == null || type.isBlank()) {
            throw new Meta2dDatasourceException("数据源未指定类型，可用类型：" + String.join(" / ", providers.keySet()));
        }
        Meta2dDataProvider provider = providers.get(type.trim());
        if (provider == null) {
            throw new Meta2dDatasourceException(
                    "未知的数据源类型：" + type + "，可用类型：" + String.join(" / ", providers.keySet()));
        }
        return provider;
    }

    /**
     * 判断类型是否已登记。
     *
     * @param type 类型名
     * @return 已登记返回 true
     */
    public boolean supports(String type) {
        return type != null && providers.containsKey(type.trim());
    }

    /**
     * 列出已登记的类型名（供前端下拉与保存校验）。
     *
     * @return 类型名列表
     */
    public List<String> types() {
        return List.copyOf(providers.keySet());
    }
}
