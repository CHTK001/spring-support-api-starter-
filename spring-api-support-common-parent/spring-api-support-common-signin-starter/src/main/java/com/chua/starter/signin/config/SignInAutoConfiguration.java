package com.chua.starter.signin.config;

import com.chua.starter.common.support.idempotent.IdempotentProperties;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.properties.ConfigurationProperties;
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
@EnableConfigurationProperties({SignInPushProperties.class, SignInNotifyProperties.class})
public class SignInAutoConfiguration {

    /**
     * 无参构造，日志记录模块初始化。
     */
    public SignInAutoConfiguration() {
        log.info("签到模块自动配置已加载");
    }

    /**
     * 幂等配置：{@code plugin.signin.idempotent.*}。
     *
     * <p>provider / lockType 不写死——单机可用 object，分布式改 redis（需宿主装配 Redisson）；
     * 配了未注册的名称会在装配期报错并列出已注册名单。</p>
     *
     * <p>返回类型是本模块自己的 {@link SignInIdempotentProperties}（父类是共享的配置载体），
     * 避免与打卡模块的同类 Bean 在按类型注入时冲突。</p>
     *
     * @return 幂等配置
     */
    @Bean
    @ConfigurationProperties(prefix = "plugin.signin.idempotent")
    public SignInIdempotentProperties signinIdempotentProperties() {
        return new SignInIdempotentProperties();
    }
}
