package com.chua.starter.message.support.configuration;

import com.chua.starter.common.support.serviceinfo.ServiceInfoContributor;
import com.chua.starter.message.support.push.StationMessagePush;
import com.chua.socket.support.session.SocketSessionTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

/**
 * 消息推送模块自动配置
 * <p>
 * 自动扫描消息模块的 控制器 与 服务，并注册 映射器，提供消息提供商、
 * 消息模板管理及统一消息发送能力。引入 Socket 服务时，额外注入站内消息
 * 渠道的推送执行器。
 * </p>
 *
 * @since 2026/08/03
 * @author CH
 */
@AutoConfiguration
@MapperScan(basePackages = {
        "com.chua.starter.message.support.mapper",
        // 消息模板库（原账号侧 template_info / 消息模板）
        "com.chua.starter.message.support.template.mapper",
        // 统一发送日志（邮件 / 短信发送轨迹）
        "com.chua.starter.message.support.sendlog.mapper"
}, nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
@ComponentScan({
        "com.chua.starter.message.support.controller",
        "com.chua.starter.message.support.service.impl",
        // 同步至统一模板库（message → template_info）
        "com.chua.starter.message.support.template",
        // 邮件 / 短信收发与收件箱
        "com.chua.starter.message.support.mail",
        // 统一发送日志
        "com.chua.starter.message.support.sendlog",
        // 临时手机号与短信收件箱
        "com.chua.starter.message.support.phone",
        // 新邮件 / 短信目录轮询
        "com.chua.starter.message.support.schedule",
        // 新邮件 Socket 推送
        "com.chua.starter.message.support.socket"
})
@EnableConfigurationProperties(MessageTrackProperties.class)
public class MessageAutoConfiguration {

    /**
     * 注册消息模块的服务信息贡献者
     *
     * @return 服务信息贡献者
     */
    @Bean
    public ServiceInfoContributor messageServiceInfoContributor() {
        return registry -> {
            registry.registerEndpoint("消息", "消息推送", "/v2/message/**", "消息推送模块");
            registry.registerFlag("message", "消息", true, "消息推送模块");
        };
    }

    /**
     * 注入站内消息渠道的 Socket 推送执行器
     * <p>
     * 仅在引入 Socket 服务（存在 {@link SocketSessionTemplate}）时生效，
     * 将站内消息转发到目标用户的所有在线会话。
     * </p>
     *
     * @param socketSessionTemplate Socket 会话操作模板
     * @return 站内推送执行器初始化器
     */
    @Bean
    @ConditionalOnClass(name = "com.chua.socket.support.session.SocketSessionTemplate")
    @ConditionalOnBean(SocketSessionTemplate.class)
    public ApplicationRunner stationMessagePusherInitializer(SocketSessionTemplate socketSessionTemplate) {
        return args -> StationMessagePush.setPusher((userId, payload) ->
                socketSessionTemplate.sendToUser(userId, "message", payload));
    }
}
