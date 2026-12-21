package com.chua.starter.release.support.push;

import com.chua.socket.support.session.SocketSessionTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/** 发布任务的实时消息适配；未装 Socket 时静默降级。 */
@Service
@RequiredArgsConstructor
public class ServerPushService {
    private final ObjectProvider<SocketSessionTemplate> socketTemplateProvider;

    public void broadcast(String event, Object data) {
        SocketSessionTemplate template = socketTemplateProvider.getIfAvailable();
        if (template == null) {
            return;
        }
        try {
            template.broadcast("release", event, data);
        } catch (Exception ignored) {
            // 推送失败不能影响发布任务主链路
        }
    }
}
