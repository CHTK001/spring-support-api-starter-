package com.chua.starter.monitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.servlet.context.ServletComponentScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 配置中心服务（监控 模块启动入口），启用缓存与定时任务。
 *
 * <p>宿主仅扫描部署配置；监控、作业与主机台账的 Mapper 分别由各自业务模块
 * 的自动配置注册，宿主不再维护业务持久层扫描清单。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@EnableCaching
@EnableScheduling
@ServletComponentScan
@SpringBootApplication(scanBasePackages = "com.chua.starter.monitor.host")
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
