package com.chua.starter.meta2d.support.config;

import com.chua.starter.device.support.service.DeviceMetricService;
import com.chua.starter.meta2d.support.datasource.Meta2dDataProviderRegistry;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Meta2D IoT 组态装配入口。
 *
 * <p>模块自足：控制器、服务、持久层都由本类的 {@code @ComponentScan} 装配，
 * {@code @MapperScan} 绑定本模块 Mapper，宿主不需要知道内部包名。</p>
 *
 * <p>模块级总开关按平台口径缺省开启（依赖即生效）：真正不想要这块能力时
 * 显式设 {@code plugin.meta2d.enabled=false}。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@AutoConfiguration
@ComponentScan(basePackages = "com.chua.starter.meta2d.support")
@MapperScan(basePackages = "com.chua.starter.meta2d.support.mapper")
@EnableTransactionManagement
@ConditionalOnProperty(prefix = "plugin.meta2d", name = "enabled", havingValue = "true", matchIfMissing = true)
public class Meta2dAutoConfiguration {

    /**
     * 数据面 Provider 注册表。
     *
     * <p>两套链路都在这里登记：本地设备台账（读 device 模块的指标契约）与 ThingsBoard。
     * 新增数据源类型时在此追加一行，画布与前端绑定结构不变。</p>
     *
     * @param deviceMetricService 设备指标查询契约
     * @return 注册表
     */
    @Bean
    @ConditionalOnMissingBean(Meta2dDataProviderRegistry.class)
    public Meta2dDataProviderRegistry meta2dDataProviderRegistry(DeviceMetricService deviceMetricService) {
        return new Meta2dDataProviderRegistry(deviceMetricService);
    }
}
