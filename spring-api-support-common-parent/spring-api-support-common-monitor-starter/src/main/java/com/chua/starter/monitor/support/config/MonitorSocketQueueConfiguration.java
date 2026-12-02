package com.chua.starter.monitor.support.config;

import com.chua.starter.queue.socket.SocketQueueBridge;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 监控推送已由生产者封装 JSON，本模块只声明原文转发协议。
 * 消息订阅、广播和确认由 Socket 队列扩展统一实现。
 */
@Configuration(proxyBeanMethods = false)
public class MonitorSocketQueueConfiguration {

    /**
     * 保持既有监控推送载荷，不补字段或重新序列化。
     *
     * @return 原文转发协议
     */
    @Bean
    @ConditionalOnMissingBean(SocketQueueBridge.PayloadMode.class)
    public SocketQueueBridge.PayloadMode monitorSocketPushPayloadMode() {
        return SocketQueueBridge.PayloadMode.PASSTHROUGH;
    }
}
