package com.chua.starter.signin.config;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * 签到模块自动配置
 *
 * <p>签到模块的自动配置入口，通过 {@code META-INF/spring/*.imports} 机制注册。
 * 本模块自带 {@code @ComponentScan} / {@code @MapperScan}：只要宿主依赖本 starter，
 * 控制器、签到服务与映射器即被完整装配，不需要宿主再补扫描包。</p>
 *
 * <p>签到成功一律发布事件；是否额外推送到前端由 {@code plugin.signin.push.protocol}
 * 指定（{@code none} / {@code socket}），见 {@link SignInPushProperties}。</p>
 *
 * <p>幂等走 utils-common 的 {@code IdempotentFlow} 门户（无需本模块提供 Bean）：
 * 同一用户同一天由门户挡并发，跨实例由 {@code sign_in_record(user_id, sign_date)} 唯一键兜底。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Slf4j
@Configuration
@ComponentScan(basePackages = {
        "com.chua.starter.signin"
})
@MapperScan(basePackages = "com.chua.starter.signin.mapper")
@EnableConfigurationProperties(SignInPushProperties.class)
public class SignInAutoConfiguration {

    /**
     * 无参构造，日志记录模块初始化。
     */
    public SignInAutoConfiguration() {
        log.info("签到模块自动配置已加载");
    }
}
