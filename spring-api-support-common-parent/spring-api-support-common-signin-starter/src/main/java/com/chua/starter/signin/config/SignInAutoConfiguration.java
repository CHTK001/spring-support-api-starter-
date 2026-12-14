package com.chua.starter.signin.config;

import com.chua.starter.common.support.strategy.template.IdempotentTemplate;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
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
