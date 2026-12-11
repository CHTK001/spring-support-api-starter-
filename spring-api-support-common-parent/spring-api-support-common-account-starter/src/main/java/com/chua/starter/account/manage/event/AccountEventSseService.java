package com.chua.starter.account.manage.event;

import com.chua.socket.support.session.SocketSessionTemplate;
import com.chua.starter.common.support.text.json.Json;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 账号页统一 SSE 事件服务。
 *
 * <p>账号页的实时推送（新邮件 {@code new-mail}、新短信 {@code new-sms}、
 * 账号变更 {@code account-changed}）统一走一条全局 SSE 连接
 * （{@code GET/POST /api/accounts/events}），替代逐功能建连。</p>
 *
 * <p><b>消息契约</b>：与 Socket 推送一致，载荷为
 * {@code {module:"account", event, data, timestamp}}，SSE {@code event:}
 * 名即 {@code event}；前端 {@code subscribe("account", event, cb)} 按
 * {@code module + event} 分发。连接保活靠约 {@value #HEARTBEAT_SECONDS}
 * 秒一次的心跳注释帧。</p>
 *
 * @author CH
 * @since 4.0.0.62
 */
@Slf4j
@Service
public class AccountEventSseService {

    /**
     * 心跳间隔（秒）：常见网关 60s 切空闲连接，取一半保活
     */
    private static final long HEARTBEAT_SECONDS = 25L;

    /**
     * 在线订阅（订阅标识 -> emitter）
     */
    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    /**
     * 订阅发号器
     */
    private final AtomicLong seq = new AtomicLong();

    /**
     * 宿主 Socket 会话模板（延迟解析）。
     *
     * <p>用 {@link ObjectProvider} 而非直接注入：宿主未启用 socket 时为 {@code null}，
     * 自动退化为仅 SSE，不会因为缺少 Bean 导致启动失败。</p>
     */
    private final ObjectProvider<SocketSessionTemplate> socketTemplateProvider;

    /**
     * 创建事件推送服务。
     *
     * @param socketTemplateProvider 会话模板提供者（required=false，兼容未装配 socket 的宿主）
     */
    public AccountEventSseService(@Autowired(required = false) ObjectProvider<SocketSessionTemplate> socketTemplateProvider) {
        this.socketTemplateProvider = socketTemplateProvider;
    }

    /**
     * 心跳线程（守护线程，随进程退出）
     */
    private final ScheduledExecutorService heartbeat = new ScheduledThreadPoolExecutor(1, task -> { // 显式线程池替代 Executors 包装
        Thread thread = new Thread(task, "account-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * 启动心跳。
     */
    @PostConstruct
    public void start() {
        heartbeat.scheduleAtFixedRate(this::ping, HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * 停止心跳并清空订阅。
     */
    @PreDestroy
    public void stop() {
        heartbeat.shutdownNow();
        emitters.clear();
    }

    /**
     * 订阅账号事件流。
     *
     * @return SSE emitter（不超时，靠心跳保活）
     */
    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        String id = "sse-" + seq.incrementAndGet();
        emitters.put(id, emitter);
        emitter.onCompletion(() -> emitters.remove(id));
        emitter.onTimeout(() -> emitters.remove(id));
        emitter.onError(error -> emitters.remove(id));
        try {
            emitter.send(SseEmitter.event().name("connected")
                    .data(Json.toJson(payload("connected", Map.of())), MediaType.APPLICATION_JSON));
        } catch (Exception e) {
            emitters.remove(id);
            log.debug("[account-sse] 首帧发送失败: {}", e.getMessage());
        }
        log.info("[account-sse] 新订阅: id={}, online={}", id, emitters.size());
        return emitter;
    }

    /**
     * 向所有在线订阅广播事件。
     *
     * <p>单点双通道：同一次广播同时投递到</p>
     * <ol>
     *   <li><b>SSE</b>：本类维护的 {@link SseEmitter} 订阅者（{@code /api/accounts/events}）</li>
     *   <li><b>Socket</b>：宿主的 {@link SocketSessionTemplate}（前端 {@code useSocketService()} 监听）</li>
     * </ol>
     * <p>任一通道为空都继续投递另一通道——不能因为 SSE 无订阅者就跳过 Socket。</p>
     *
     * @param event 事件名（{@code new-mail} / {@code new-sms} / {@code account-changed} / {@code credential-changed} 等）
     * @param data  事件数据
     */
    public void broadcast(String event, Object data) {
        String json = Json.toJson(payload(event, data));
        broadcastSse(event, json);
        broadcastSocket(json);
    }

    /**
     * 投递到 SSE 订阅者；无订阅者直接跳过。
     *
     * @param event 事件名
     * @param json  已序列化的信封
     */
    private void broadcastSse(String event, String json) {
        if (emitters.isEmpty()) {
            return;
        }
        for (Map.Entry<String, SseEmitter> entry : emitters.entrySet()) {
            SseEmitter emitter = entry.getValue();
            try {
                synchronized (emitter) {
                    emitter.send(SseEmitter.event().name(event).data(json, MediaType.APPLICATION_JSON));
                }
            } catch (Exception e) {
                emitters.remove(entry.getKey());
                log.debug("[account-sse] 推送失败，移除订阅: id={}, error={}", entry.getKey(), e.getMessage());
            }
        }
    }

    /**
     * 投递到宿主 Socket；未装配 socket 时静默跳过。
     *
     * <p>与设备 / 支付模块同一约定：传输事件名 {@code message}，体为
     * {@code {module, event, data, timestamp}}，前端统一经
     * {@code socketService.subscribe("account", event, handler)} 接收。</p>
     *
     * @param json 已序列化的信封
     */
    private void broadcastSocket(String json) {
        SocketSessionTemplate template = socketTemplateProvider == null ? null : socketTemplateProvider.getIfAvailable();
        if (template == null) {
            return;
        }
        try {
            template.broadcast("message", json);
        } catch (Exception e) {
            // 实时通道故障不能影响业务主流程
            log.debug("[account-socket] 广播失败: {}", e.getMessage());
        }
    }

    /**
     * 心跳：发注释帧保活，失败即清理失效订阅。
     */
    private void ping() {
        if (emitters.isEmpty()) {
            return;
        }
        for (Map.Entry<String, SseEmitter> entry : emitters.entrySet()) {
            SseEmitter emitter = entry.getValue();
            try {
                synchronized (emitter) {
                    emitter.send(SseEmitter.event().comment("ping"));
                }
            } catch (Exception e) {
                emitters.remove(entry.getKey());
            }
        }
    }

    /**
     * 统一载荷结构。
     *
     * @param event 事件名
     * @param data  事件数据
     * @return 载荷
     */
    private Map<String, Object> payload(String event, Object data) {
        Map<String, Object> payload = new LinkedHashMap<>(6);
        payload.put("module", "account");
        payload.put("event", event);
        payload.put("data", data);
        payload.put("timestamp", System.currentTimeMillis());
        return payload;
    }
}
