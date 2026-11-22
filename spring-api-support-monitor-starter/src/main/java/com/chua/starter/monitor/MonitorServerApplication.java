package com.chua.starter.monitor;

import com.chua.starter.monitor.properties.AcmeProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.server.servlet.context.ServletComponentScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 配置中心服务（监控 模块启动入口），启用缓存、定时任务与 ACME 配置。
 *
 * <p>MyBatis 映射器不做整包扫描：本应用自己的 Mapper 由 {@code MonitorApiMapperConfiguration}
 * 与 {@code AcmeEmbeddedConfiguration} 逐个显式注册；monitor 后端的 {@code support.mapper}
 * 与 {@code job.support.store} 由 {@code MonitorApplication} 的 {@code @MapperScan} 注册。
 * 整包扫描 {@code com.chua.starter.monitor.mapper} 会与后端同名 Mapper 冲突
 * （MsMonitorConfigMapper 双重注册事故）。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@EnableCaching
@EnableScheduling
@EnableConfigurationProperties({AcmeProperties.class})
@ServletComponentScan
@SpringBootApplication(scanBasePackages = "com.chua.starter.monitor")
public class MonitorServerApplication {

    /**
     * 应用启动入口。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(MonitorServerApplication.class, args);
    }

}
