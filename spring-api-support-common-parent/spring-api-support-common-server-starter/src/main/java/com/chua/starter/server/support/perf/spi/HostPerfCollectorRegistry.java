package com.chua.starter.server.support.perf.spi;

import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.spi.definition.ServiceDefinition;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 性能扩展采集器 SPI 注册表（{@link HostPerfCollector} 的发现与排序）。
 *
 * <p>口径与 {@code SystemInfoProviderRouter} 一致：经 {@link ServiceProvider} 读取
 * {@code META-INF/extensions} 登记的实现，按 {@code @Spi(order)} 优先级降序返回。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Component
public class HostPerfCollectorRegistry {

    /**
     * 性能扩展采集器 SPI
     */
    private final ServiceProvider<HostPerfCollector> extensions = ServiceProvider.of(HostPerfCollector.class);

    /**
     * 按优先级取全部采集器（高 → 低）。
     *
     * @return 采集器列表；实现缺失时为空列表
     */
    public List<HostPerfCollector> ordered() {
        List<HostPerfCollector> collectors = new ArrayList<>();
        Set<Class<?>> seen = new HashSet<>();
        for (ServiceDefinition definition : extensions.getPriorityServiceDefinitions()) {
            HostPerfCollector collector = definition.getObj(extensions.getServiceAutowire());
            if (collector != null && seen.add(collector.getClass())) {
                collectors.add(collector);
            }
        }
        if (collectors.isEmpty()) {
            log.warn("HostPerfCollector 扩展里没有任何可用实现");
        }
        return collectors;
    }
}
