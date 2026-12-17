package com.chua.starter.signin.service;

import com.chua.common.support.lang.json.Json;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.task.message.MessagePush;
import com.chua.common.support.task.message.MessageRequest;
import com.chua.common.support.task.message.MessageResponse;
import com.chua.socket.support.session.SocketSessionTemplate;
import com.chua.starter.signin.config.SignInNotifyProperties;
import com.chua.starter.signin.config.SignInPushProperties;
import com.chua.starter.signin.dto.SignInResultDTO;
import com.chua.starter.signin.event.SignInSuccessEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 签到推送服务
 *
 * <p>订阅 {@link SignInSuccessEvent}，按 {@link SignInPushProperties#protocol()} 决定是否推送：</p>
 * <ul>
 *   <li>{@code none}：不推送（默认）；</li>
 *   <li>{@code socket}：经宿主提供的 {@link SocketSessionTemplate} 推送到前端，
 *       具体使用 WebSocket / Socket.IO / SSE 由部署壳选择的实现决定。</li>
 * </ul>
 *
 * <p>推送消息格式：</p>
 * <pre>{@code
 * {
 *   "module": "signin",
 *   "event": "done",
 *   "data": { "event": "signin_done", "result": { ... } }
 * }
 * }</pre>
 * <p>前端通过 {@code subscribe("signin", "done", handler)} 监听。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignInPushService {

    /**
     * 推送消息使用的协议事件名称（前端 subscribe 监听 "message" 事件）
     */
    private static final String PROTOCOL_EVENT = "message";

    /**
     * 签到推送配置（协议开关与订阅名）
     */
    private final SignInPushProperties properties;

    /**
     * 签到成功通知配置（message-starter 渠道，默认 station 事件通知）
     */
    private final SignInNotifyProperties notifyProperties;

    /**
     * 统一 Socket 会话操作模板；宿主未选择推送实现时为空
     */
    private final ObjectProvider<SocketSessionTemplate> socketSessionTemplateProvider;

    /**
     * 处理签到成功事件：按配置协议决定是否推送。
     *
     * <p>推送失败只记录日志，不影响已提交的签到业务。</p>
     *
     * @param event 签到成功事件
     */
    @EventListener
    public void onSignInSuccess(SignInSuccessEvent event) {
        if (properties.protocol() != SignInPushProperties.Protocol.SOCKET) {
            return;
        }
        SocketSessionTemplate template = socketSessionTemplateProvider.getIfAvailable();
        if (template == null) {
            log.debug("签到推送协议为 socket，但宿主未装配 SocketSessionTemplate，跳过推送");
            return;
        }
        try {
            String body = Json.toJson(Map.of(
                    "module", properties.module(),
                    "event", properties.event(),
                    "data", Map.of("event", "signin_done", "result", event.result())
            ));
            template.sendToUser(String.valueOf(event.userId()), PROTOCOL_EVENT, body);
        } catch (Exception e) {
            log.warn("推送签到消息失败，不影响签到流程: {}", e.getMessage());
        }
    }

    /**
     * 通过 message-starter 发送签到成功通知（默认 station 事件通知）。
     *
     * <p>与 socket 协议开关相互独立：{@code plugin.signin.push.protocol=none}
     * 不影响本通知；宿主未装配 message-starter 时取不到 {@link MessagePush} 实现，
     * 只记 debug 日志，不阻断签到。</p>
     *
     * @param event 签到成功事件
     */
    @EventListener
    public void onSignInSuccessNotify(SignInSuccessEvent event) {
        if (!notifyProperties.enabled()) {
            return;
        }
        SignInResultDTO result = event.result();
        if (result == null || result.alreadySigned()) {
            return;
        }
        try {
            MessagePush push = ServiceProvider.of(MessagePush.class)
                    .getExtension(notifyProperties.provider());
            if (push == null) {
                log.debug("未找到消息渠道 {}（宿主未装配 message-starter？），跳过签到通知",
                        notifyProperties.provider());
                return;
            }
            String content = String.format("签到成功：+%d 积分，连续 %d 天，累计 %d 积分",
                    valueOrZero(result.todayPoints()),
                    valueOrZero(result.streak()),
                    valueOrZero(result.totalPoints()));
            MessageResponse response = push.send(MessageRequest.builder()
                    .to(String.valueOf(event.userId()))
                    .subject(notifyProperties.subject())
                    .content(content)
                    .build());
            if (response != null && !response.isSuccess()) {
                log.warn("签到通知发送失败（渠道={}）：{}", notifyProperties.provider(), response.getErrorMessage());
            }
        } catch (Exception e) {
            log.warn("签到通知发送异常（渠道={}），不影响签到结果: {}",
                    notifyProperties.provider(), e.getMessage());
        }
    }

    private static int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }
}
