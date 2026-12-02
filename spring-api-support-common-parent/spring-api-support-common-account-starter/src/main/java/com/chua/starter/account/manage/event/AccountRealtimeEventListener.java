package com.chua.starter.account.manage.event;

import com.chua.starter.common.support.message.AccountRealtimeEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 账号实时事件桥接监听器。
 *
 * <p>消息模块（邮件/短信轮询器）发现新消息后发布
 * {@link AccountRealtimeEvent}，本监听器消费后交由账号页统一 SSE 服务
 * {@link AccountEventSseService} 广播，前端仍按
 * {@code subscribe("account", event, cb)} 分发，事件名与载荷保持不变。</p>
 *
 * @author CH
 * @since 4.0.0.63
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountRealtimeEventListener {

    private final AccountEventSseService eventSseService;

    /**
     * 消费消息模块发布的账号实时事件并走 SSE 广播。
     *
     * @param event 账号实时事件
     */
    @EventListener(AccountRealtimeEvent.class)
    public void onRealtimeEvent(AccountRealtimeEvent event) {
        try {
            eventSseService.broadcast(event.event(), event.data());
        } catch (Exception e) {
            log.warn("[account-sse] 转发账号实时事件失败: event={}, error={}", event.event(), e.getMessage());
        }
    }
}
