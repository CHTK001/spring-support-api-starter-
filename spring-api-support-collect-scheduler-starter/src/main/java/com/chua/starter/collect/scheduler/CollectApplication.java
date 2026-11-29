package com.chua.starter.collect.scheduler;

import com.chua.starter.collect.properties.CollectProperties;
import com.chua.starter.common.support.api.properties.ApiProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 数据采集平台启动器。
 *
 * <p>平台以 SINGLE 角色运行，采集调度扩展将每个流程登记到任务台账；
 * 采集执行、结果存储和调度持久化均由各自 starter 提供，本模块只装配宿主。</p>
 *
 * <p>扫描范围只保留本应用自己的包：采集侧能力（service/mapper/controller/engine 等）
 * 已由 {@code spring-support-collect-starter} 的 CollectAutoConfiguration 自动装配，
 * 消费方加依赖即可生效，这里不再重复扫描，也就避免了两处扫描同一批类。</p>
 *
 * <p>作业与采集的 Mapper 分别由 JobMybatisAutoConfiguration、CollectAutoConfiguration
 * 注册，宿主不扫描业务模块内部持久层。</p>
 *
 * <p>数据源租户查询使用 common 层契约，本应用不装配租户管理面。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@EnableCaching
@EnableScheduling
@EnableConfigurationProperties({CollectProperties.class, ApiProperties.class})
@SpringBootApplication(scanBasePackages = {
        "com.chua.starter.collect.scheduler",
        "com.chua.starter.system",
        "com.chua.starter.service.impl",
        "com.chua.starter.service.configuration"
})
public class CollectApplication {

    /**
     * 应用启动入口。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(CollectApplication.class, args);
    }
}
