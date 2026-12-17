package com.chua.starter.system.support.stepup;

import com.chua.starter.system.properties.StepUpProperties;
import jakarta.annotation.Resource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 二次验证装配：注册 {@link StepUpInterceptor}，只在标注端点生效。
 *
 * @author CH
 * @since 4.0.0.53
 */
@Configuration
@EnableConfigurationProperties(StepUpProperties.class)
public class StepUpConfiguration implements WebMvcConfigurer {

    /**
     * 二次验证拦截器。
     */
    @Resource
    private StepUpInterceptor stepUpInterceptor;

    /**
     * 二次验证配置（排除签发端点）。
     */
    @Resource
    private StepUpProperties stepUpProperties;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(stepUpInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(stepUpProperties.getExcludePaths());
    }
}
