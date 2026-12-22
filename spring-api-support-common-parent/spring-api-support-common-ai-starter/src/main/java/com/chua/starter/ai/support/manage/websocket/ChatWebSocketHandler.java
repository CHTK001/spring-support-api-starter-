package com.chua.starter.ai.support.manage.websocket;

import com.chua.starter.ai.support.service.ChatStopService;
import com.chua.starter.ai.support.service.AiSessionEventBroadcaster;
import com.chua.starter.ai.support.manage.service.PlatformAccessKeyService;
import com.chua.starter.ai.support.stream.ChatStreamOrchestrator;
import com.chua.starter.ai.support.stream.ChatStreamRegistry;
import com.chua.starter.ai.capability.stream.PreparedChat;
import com.chua.starter.ai.support.util.AiUserContext;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 聊天 WebSocket 处理器（端点 {@code /ws/chat}）。
 *
 * <p>消息约定（与 @repo/core SocketTemplate 的 {@code {event,data}} 一致）：
 * <ul>
 *   <li>客户端发 {@code {event:"chat.start", data:&lt;聊天请求体&gt;}}，服务端经 {@link WsChatFrameSink}
 *       逐帧回 {@code chat.frame}；</li>
 *   <li>{@code {event:"chat.stop", data:{sessionId}}} 停止；</li>
 *   <li>{@code {event:"ping"}} 回 {@code {event:"pong"}}；</li>
 *   <li>准备阶段错误回 {@code chat.error}。</li>
 * </ul>
 * 连接关闭时取消其下所有轮次。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {

    /**
     * 编排器
     */
    private final ChatStreamOrchestrator orchestrator;

    /**
     * 注册表
     */
    private final ChatStreamRegistry registry;

    /**
     * 停止业务：结束活跃轮次并关闭待审批单
     */
    private final ChatStopService chatStopService;

    /** 会话生命周期广播器。 */
    private final AiSessionEventBroadcaster sessionEventBroadcaster;

    /** WS 消息级平台模型密钥门禁。 */
    private final PlatformAccessKeyService platformAccessKeyService;

    /**
     * JSON 工具
     */
    private final ObjectMapper objectMapper;

    /**
     * WS 会话 id -> 其下聊天 sessionId 集合
     */
    private final Map<String, Map<String, WsChatFrameSink>> wsToChats = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        log.info("[chat-ws] 连接已建立 id={} remote={}", session.getId(),
                session.getRemoteAddress());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            JsonNode root = objectMapper.readTree(message.getPayload());
            String event = root.path("event").asText("");
            JsonNode data = root.path("data");
            switch (event) {
                case "ping" -> send(session, "pong", new LinkedHashMap<>());
                case "chat.stop" -> handleStop(session, data);
                case "chat.start" -> handleStart(session, data);
                default -> log.debug("[chat-ws] 未识别事件: {}", event);
            }
        } catch (Exception e) {
            log.warn("[chat-ws] 处理消息异常: {}", e.getMessage());
        }
    }

    /**
     * 处理 chat.start。
     *
     * @param session WS 会话
     * @param data    聊天请求体
     */
    @SuppressWarnings("unchecked")
    private void handleStart(WebSocketSession session, JsonNode data) {
        Map<String, Object> body = objectMapper.convertValue(data, Map.class);
        UserResume resume = (UserResume) session.getAttributes().get(AiUserContext.RESUME_ATTRIBUTE);
        AiUserContext.runWith(resume, () -> {
            String chatRequestId = body.get("chatRequestId") != null
                    ? String.valueOf(body.get("chatRequestId")) : null;
            String source = body.get("clientId") instanceof String clientId ? clientId : null;
            try {
                assertPlatformModelAllowed(body);
                synchronized (registry.lockFor(body.get("sessionId"))) {
                PreparedChat p = orchestrator.prepare(body);
                AtomicReference<WsChatFrameSink> sinkRef = new AtomicReference<>();
                WsChatFrameSink sink = new WsChatFrameSink(session, p.chatRequestId(), objectMapper,
                        () -> onSinkClosed(session.getId(), p.sessionId(), p.memoryUser(), sinkRef.get(), source));
                sinkRef.set(sink);
                registry.register(p.sessionId(), p.memoryUser(), sink);
                wsToChats.computeIfAbsent(session.getId(), k -> new ConcurrentHashMap<>())
                        .put(p.sessionId(), sink);
                sessionEventBroadcaster.publish(AiSessionEventBroadcaster.TYPE_STREAM_STARTED,
                        p.memoryUser(), p.sessionId(), null, source);
                orchestrator.execute(p, sink);
                log.info("[chat-ws] chat.start 已受理 sessionId={} chatRequestId={}",
                        p.sessionId(), p.chatRequestId());
                }
            } catch (Exception e) {
                log.warn("[chat-ws] 准备失败: {}", e.getMessage());
                Map<String, Object> err = new LinkedHashMap<>();
                err.put("chatRequestId", chatRequestId);
                err.put("message", e.getMessage() != null ? e.getMessage() : "聊天准备失败");
                send(session, "chat.error", err);
            }
        });
    }

    /**
     * 处理 chat.stop。
     *
     * @param session WS 会话
     * @param data    {sessionId}
     */
    private void handleStop(WebSocketSession session, JsonNode data) {
        String chatSessionId = data.path("sessionId").asText("");
        UserResume resume = (UserResume) session.getAttributes().get(AiUserContext.RESUME_ATTRIBUTE);
        String actor = resume == null ? null : resume.getUserId();
        Map<String, WsChatFrameSink> owned = wsToChats.get(session.getId());
        WsChatFrameSink expected = owned == null ? null : owned.get(chatSessionId);
        if (expected != null) {
            chatStopService.stop(chatSessionId, actor, expected);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Map<String, WsChatFrameSink> chats = wsToChats.remove(session.getId());
        if (chats != null) {
            UserResume resume = (UserResume) session.getAttributes().get(AiUserContext.RESUME_ATTRIBUTE);
            String actor = resume == null ? null : resume.getUserId();
            for (Map.Entry<String, WsChatFrameSink> entry : chats.entrySet()) {
                try {
                    chatStopService.stop(entry.getKey(), actor, entry.getValue());
                } catch (Exception e) {
                    log.debug("[ai-ws] 请求停止失败，已忽略: {}", e.getMessage());
                }
            }
        }
        log.info("[chat-ws] 连接关闭: id={}, status={}", session.getId(), status);
    }

    /**
     * 帧槽结束时按实例清理连接映射，并广播流完成事件。
     *
     * @param wsId WS 连接标识
     * @param sessionId 业务会话
     * @param userId 归属用户
     * @param sink 已结束的帧槽
     * @param source 发起方标签页标识
     */
    private void onSinkClosed(String wsId, String sessionId, String userId, WsChatFrameSink sink, String source) {
        if (sink == null) {
            return;
        }
        Map<String, WsChatFrameSink> chats = wsToChats.get(wsId);
        if (chats != null) {
            chats.remove(sessionId, sink);
            if (chats.isEmpty()) {
                wsToChats.remove(wsId, chats);
            }
        }
        sessionEventBroadcaster.publish(AiSessionEventBroadcaster.TYPE_STREAM_FINISHED,
                userId, sessionId, Map.of("reason", sink.finishReason()), source);
    }

    /**
     * WS 消息级平台密钥门禁。浏览器 WebSocket 不能可靠设置自定义请求头，
     * 因此前端把已验证过的密钥放在 chat.start 数据中；其它传输仍使用请求头。
     *
     * @param body chat.start 请求体
     */
    private void assertPlatformModelAllowed(Map<String, Object> body) {
        Object model = body.get("modelId");
        if (model == null || String.valueOf(model).isBlank()) {
            model = body.get("model");
        }
        Object onnx = body.get("onnxAppKey");
        Object web = body.get("webAppKey");
        platformAccessKeyService.assertChatModelAllowed(model == null ? null : String.valueOf(model),
                onnx == null ? null : String.valueOf(onnx), web == null ? null : String.valueOf(web));
    }

    /**
     * 发送一条 {event,data} 文本消息。
     *
     * @param session WS 会话
     * @param event   事件名
     * @param data    数据
     */
    private void send(WebSocketSession session, String event, Object data) {
        if (!session.isOpen()) {
            return;
        }
        try {
            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("event", event);
            envelope.put("data", data);
            TextMessage message = new TextMessage(objectMapper.writeValueAsString(envelope));
            synchronized (session) {
                session.sendMessage(message);
            }
        } catch (Exception e) {
            log.debug("[chat-ws] 发送失败 event={}: {}", event, e.getMessage());
        }
    }
}
