package com.chua.starter.attendance.service;

import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.task.message.MessagePush;
import com.chua.common.support.task.message.MessageRequest;
import com.chua.common.support.task.message.MessageResponse;
import com.chua.starter.attendance.config.AttendanceNotifyProperties;
import com.chua.starter.attendance.event.AttCheckinSuccessEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * 打卡成功通知（走 message-starter 的 {@link MessagePush}，默认 station 事件通知）。
 *
 * <p>只有真实写入的新记录才发通知；幂等重放不会触发本监听。
 * 发送失败只记日志，不影响打卡结果；宿主未装配 message-starter 时
 * 取不到实现，记 debug 后跳过。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AttNotifyService {

    /**
     * 通知配置（默认 enabled=true / provider=station）
     */
    private final AttendanceNotifyProperties properties;

    /**
     * 打卡成功后发送通知。
     *
     * @param event 打卡成功事件（事务提交后发布）
     */
    @EventListener
    public void onCheckinSuccess(AttCheckinSuccessEvent event) {
        if (!properties.enabled()) {
            return;
        }
        try {
            MessagePush push = ServiceProvider.of(MessagePush.class)
                    .getExtension(properties.provider());
            if (push == null) {
                log.debug("未找到消息渠道 {}（宿主未装配 message-starter？），跳过打卡通知",
                        properties.provider());
                return;
            }
            String content = String.format("打卡成功：第 %d 次（%s）",
                    event.slotNo() == null ? 0 : event.slotNo(),
                    event.checkinDate() == null ? "" : event.checkinDate());
            MessageResponse response = push.send(MessageRequest.builder()
                    .to(String.valueOf(event.userId()))
                    .subject(properties.subject())
                    .content(content)
                    .build());
            if (response != null && !response.isSuccess()) {
                log.warn("打卡通知发送失败（渠道={}）：{}", properties.provider(), response.getErrorMessage());
            }
        } catch (Exception e) {
            log.warn("打卡通知发送异常（渠道={}），不影响打卡结果: {}",
                    properties.provider(), e.getMessage());
        }
    }
}
