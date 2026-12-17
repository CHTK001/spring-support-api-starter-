package com.chua.starter.attendance.config;

import com.chua.starter.common.support.idempotent.IdempotentProperties;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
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
 * <p>幂等走 utils-common 的 {@code IdempotentFlow} 门户（无需本模块提供 Bean）：
 * 同一用户同一窗口由门户挡并发，跨实例由 {@code att_record(user_id, checkin_date, slot_no)}
 * 唯一键兜底。</p>
 *
 * @since 4.0.0.42
 */
@Slf4j
@Configuration
@ComponentScan(basePackages = {
        "com.chua.starter.attendance"
})
@MapperScan(basePackages = "com.chua.starter.attendance.mapper")
@EnableConfigurationProperties(AttendanceNotifyProperties.class)
public class AttendanceAutoConfiguration {

    public AttendanceAutoConfiguration() {
        log.info("打卡考勤模块自动配置已加载");
    }

    /**
     * 幂等配置：{@code plugin.attendance.idempotent.*}。
     *
     * <p>provider / lockType 不写死——单机 object、分布式 redis（需宿主装配 Redisson）。</p>
     *
     * <p>返回类型是本模块自己的 {@link AttendanceIdempotentProperties}，与签到模块的同名载体
     * 类型不同，避免按类型注入时出现两个候选。</p>
     *
     * @return 幂等配置
     */
    @Bean
    @ConfigurationProperties(prefix = "plugin.attendance.idempotent")
    public AttendanceIdempotentProperties attendanceIdempotentProperties() {
        return new AttendanceIdempotentProperties();
    }
}
