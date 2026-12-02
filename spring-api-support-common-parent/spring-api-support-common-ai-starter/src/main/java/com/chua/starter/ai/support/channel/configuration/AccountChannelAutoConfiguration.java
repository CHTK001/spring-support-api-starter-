package com.chua.starter.ai.support.channel.configuration;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

/**
 * 渠道业务的自足装配入口：控制器、规则、事务、客户端及渠道持久层统一归 AI 模块。
 *
 * <p>缓存配置由自动配置索引单独登记，避免组件扫描重复装配。</p>
 *
 * @author CH
 */
@AutoConfiguration(afterName = "com.chua.starter.account.configuration.AccountAutoConfiguration")
@ComponentScan(basePackages = "com.chua.starter.ai.support.channel",
        excludeFilters = @ComponentScan.Filter(type = FilterType.ANNOTATION, classes = AutoConfiguration.class))
@MapperScan("com.chua.starter.ai.support.channel.mapper")
public class AccountChannelAutoConfiguration {
}
