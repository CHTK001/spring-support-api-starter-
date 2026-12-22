package com.chua.starter.release.support.config;

import com.chua.starter.release.support.schedule.ReleaseScheduleAutoConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/** 发布与项目管理自动配置。主机能力通过 server-starter 契约注入。 */
@AutoConfiguration
@ComponentScan(basePackages = "com.chua.starter.release.support",
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = ReleaseScheduleAutoConfiguration.class))
@MapperScan(basePackages = "com.chua.starter.release.support.mapper")
@EnableTransactionManagement
@EnableScheduling
@EnableConfigurationProperties(ReleaseStreamParkProperties.class)
public class ReleaseAutoConfiguration {
}
