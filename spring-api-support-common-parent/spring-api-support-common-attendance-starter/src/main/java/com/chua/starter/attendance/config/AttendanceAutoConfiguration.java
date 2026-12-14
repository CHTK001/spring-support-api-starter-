package com.chua.starter.attendance.config;

import com.chua.starter.common.support.strategy.template.IdempotentTemplate;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * 打卡考勤模块自动配置。
 *
 * <p>经 {@code META-INF/spring/*.imports} 注册，自带组件与 Mapper 扫描：
 * 宿主依赖本 starter 即可获得打卡、排班与统计端点，不需要宿主补扫描包。
 * 打卡与签到是两套独立业务（次数窗口/区域/排班/节假日），不共享签到表。</p>
 *
 * @since 4.0.0.42
 */
@Slf4j
@Configuration
@ComponentScan(basePackages = {
        "com.chua.starter.attendance"
})
@MapperScan(basePackages = "com.chua.starter.attendance.mapper")
public class AttendanceAutoConfiguration {

    public AttendanceAutoConfiguration() {
        log.info("打卡考勤模块自动配置已加载");
    }

    /**
     * 幂等模板：common-starter 的 {@code @Component} 在 strategy.template 包，
     * 其自动配置只扫 support.service 子包，宿主未必扫到；这里缺失时补建单例，
     * 已存在则复用，避免同一幂等键在两个实例间失效。
     */
    @Bean
    @ConditionalOnMissingBean(IdempotentTemplate.class)
    public IdempotentTemplate idempotentTemplate() {
        return new IdempotentTemplate();
    }
}
