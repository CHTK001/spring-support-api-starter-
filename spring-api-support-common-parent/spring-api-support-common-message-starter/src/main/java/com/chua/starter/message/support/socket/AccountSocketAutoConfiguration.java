package com.chua.starter.message.support.socket;

import com.chua.socket.support.configuration.SocketConfiguration;
import com.chua.socket.support.session.SocketSessionTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 账号模块内置 Socket 通知自动配置。
 *
 * <p>账号模块提供 {@code NewMailNotifier} 的 Socket 实现，自动注册
 * {@link SocketNewMailPublisher}，账号模块的新邮件轮询会经契约调用它做 Socket
 * 广播；宿主未开启 Socket 时保留原有 SSE 推送，不产生任何缺实现错误。</p>
 *
 * <p>Bean 只在 Socket 契约类存在时注册；宿主未开启
 * {@code plugin.socket.enable} 时容器里没有 {@link SocketSessionTemplate}，
 * 发布器取不到模板即静默跳过，不报错。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@AutoConfiguration(after = SocketConfiguration.class)
@ConditionalOnClass(SocketSessionTemplate.class)
public class AccountSocketAutoConfiguration {

    /**
     * 注册新邮件的 Socket 推送实现。
     *
     * @param templateProvider Socket 会话广播模板（宿主未开启 Socket 时为空）
     * @return 新邮件通知实现
     */
    @Bean
    @ConditionalOnMissingBean(SocketNewMailPublisher.class)
    public SocketNewMailPublisher socketNewMailPublisher(ObjectProvider<SocketSessionTemplate> templateProvider) {
        return new SocketNewMailPublisher(templateProvider);
    }
}
