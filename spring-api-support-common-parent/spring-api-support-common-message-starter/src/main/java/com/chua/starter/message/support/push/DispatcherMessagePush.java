package com.chua.starter.message.support.push;

import com.chua.common.support.concurrent.dispatcher.message.MessageQueueTemplate;
import com.chua.common.support.concurrent.dispatcher.message.SendResult;
import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.spi.annotations.SpiDescribe;
import com.chua.common.support.task.message.MessagePush;
import com.chua.common.support.task.message.MessageRequest;
import com.chua.common.support.task.message.MessageResponse;
import com.chua.common.support.task.message.TemplateInfo;
import com.chua.spring.support.configuration.SpringBeanUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 分发器推送实现（SPI 标识 {@code dispatcher}）。
 * <p>
 * 业务发送仍由 message-starter 统一编排：本实现不直接连前端，而是把消息投递到
 * 分发器（utils {@code DispatcherProvider} 的 {@code memory} / {@code redis-bean} /
 * {@code kafka} 等实现），再由消费端送达——内置的 {@code socket:push} 桥接会把它广播到
 * 前端会话。没有装配 {@code MessageQueueTemplate} 时返回失败，不影响其它渠道。
 * </p>
 *
 * <h3>载荷协议</h3>
 * <pre>
 *   topic: socket:push
 *   payload: { module: "message", event: "push", data: { to, subject, content }, dataId, timestamp }
 * </pre>
 *
 * @since 2026/12/02
 */
@Spi("dispatcher")
@SpiDescribe(
        value = "分发器推送",
        type = "DISPATCHER",
        desc = "经 DispatcherProvider 异步投递，由消费端（socket:push 桥接等）送达前端或下游"
)
@Slf4j
public class DispatcherMessagePush implements MessagePush {

    /**
     * 内置桥接使用的主题。
     */
    public static final String TOPIC = "socket:push";

    /**
     * 渠道标识。
     */
    public static final String PROVIDER = "dispatcher";

    @Override
    public String getProvider() {
        return PROVIDER;
    }

    @Override
    public MessageResponse send(MessageRequest request) throws Exception {
        MessageQueueTemplate template = messageTemplate();
        if (template == null) {
            return MessageResponse.failure("分发器未启用：缺少 MessageQueueTemplate");
        }
        String messageId = UUID.randomUUID().toString();
        Map<String, Object> data = new LinkedHashMap<>(4);
        data.put("to", request.getTo());
        data.put("subject", request.getSubject());
        data.put("content", request.getContent());

        Map<String, Object> payload = new LinkedHashMap<>(5);
        payload.put("module", "message");
        payload.put("event", "push");
        payload.put("data", data);
        payload.put("dataId", messageId);
        payload.put("timestamp", System.currentTimeMillis());

        SendResult result = template.send(TOPIC, payload);
        if (result.isSuccess()) {
            return MessageResponse.success(messageId);
        }
        String error = result.getError() == null ? "分发失败" : result.getError().getMessage();
        log.warn("[message] dispatcher 推送失败: {}", error);
        return MessageResponse.failure(error);
    }

    @Override
    public List<TemplateInfo> listTemplates() {
        return List.of();
    }

    @Override
    public TemplateInfo getTemplate(String templateId) {
        return null;
    }

    /**
     * 从宿主上下文取队列模板（由 dispatcher-starter 的 QueueAutoConfiguration 提供）。
     *
     * @return 模板，未启用返回 null
     */
    private MessageQueueTemplate messageTemplate() {
        ApplicationContext context = SpringBeanUtils.getApplicationContext();
        if (context == null) {
            return null;
        }
        return context.getBeanProvider(MessageQueueTemplate.class).getIfAvailable();
    }
}
