package com.chua.starter.software.event;

import com.chua.starter.common.support.text.json.Json;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class SoftwareEventService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareEventService.class);
    public static final String EVENT_CONNECTED = "connected";
    public static final String EVENT_JOB = "job";
    public static final String EVENT_CATALOG = "catalog";
    public static final String EVENT_DIRECTORY = "directory";
    public static final String EVENT_PROVIDER = "provider";
    private static final long HEARTBEAT_SECONDS = 25L;
    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<String, SseEmitter>();
    private final AtomicLong seq = new AtomicLong();
    private final AtomicLong revision = new AtomicLong();
    private final ScheduledExecutorService heartbeat = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "software-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    @PostConstruct
    public void start() {
        this.heartbeat.scheduleAtFixedRate(this::ping, 25L, 25L, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void stop() {
        this.heartbeat.shutdownNow();
        this.emitters.clear();
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(Long.valueOf(0L));
        String id = "sw-sse-" + this.seq.incrementAndGet();
        this.emitters.put(id, emitter);
        emitter.onCompletion(() -> this.emitters.remove(id));
        emitter.onTimeout(() -> this.emitters.remove(id));
        emitter.onError(error -> this.emitters.remove(id));
        LinkedHashMap<String, Number> data = new LinkedHashMap<String, Number>(4);
        data.put("revision", this.revision.get());
        data.put("online", this.emitters.size());
        try {
            emitter.send(SseEmitter.event().name(EVENT_CONNECTED).data((Object)Json.toJson(this.payload(EVENT_CONNECTED, data)), MediaType.APPLICATION_JSON));
        }
        catch (Exception e) {
            this.emitters.remove(id);
            log.debug("[software-sse] \u9996\u5e27\u53d1\u9001\u5931\u8d25: {}", (Object)e.getMessage());
        }
        log.info("[software-sse] \u65b0\u8ba2\u9605: id={}, online={}", (Object)id, (Object)this.emitters.size());
        return emitter;
    }

    public int onlineCount() {
        return this.emitters.size();
    }

    public long currentRevision() {
        return this.revision.get();
    }

    public void publishJob(Object job) {
        this.broadcast(EVENT_JOB, job);
    }

    public void publishCatalog(String reason) {
        LinkedHashMap<String, Object> data = new LinkedHashMap<String, Object>(4);
        data.put("revision", this.revision.incrementAndGet());
        data.put("reason", reason);
        this.broadcast(EVENT_CATALOG, data);
    }

    public void publishDirectory(Object data) {
        this.broadcast(EVENT_DIRECTORY, data);
    }

    public void publishProvider(Object data) {
        this.broadcast(EVENT_PROVIDER, data);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void broadcast(String event, Object data) {
        if (this.emitters.isEmpty()) {
            return;
        }
        String json = Json.toJson(this.payload(event, data));
        for (Map.Entry<String, SseEmitter> entry : this.emitters.entrySet()) {
            SseEmitter emitter = entry.getValue();
            try {
                SseEmitter sseEmitter = emitter;
                synchronized (sseEmitter) {
                    emitter.send(SseEmitter.event().name(event).data((Object)json, MediaType.APPLICATION_JSON));
                }
            }
            catch (Exception e) {
                this.emitters.remove(entry.getKey());
                log.debug("[software-sse] \u63a8\u9001\u5931\u8d25\uff0c\u79fb\u9664\u8ba2\u9605: id={}, error={}", (Object)entry.getKey(), (Object)e.getMessage());
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void ping() {
        if (this.emitters.isEmpty()) {
            return;
        }
        for (Map.Entry<String, SseEmitter> entry : this.emitters.entrySet()) {
            SseEmitter emitter = entry.getValue();
            try {
                SseEmitter sseEmitter = emitter;
                synchronized (sseEmitter) {
                    emitter.send(SseEmitter.event().comment("ping"));
                }
            }
            catch (Exception e) {
                this.emitters.remove(entry.getKey());
            }
        }
    }

    private Map<String, Object> payload(String event, Object data) {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<String, Object>(6);
        payload.put("module", "software");
        payload.put("event", event);
        payload.put("data", data);
        payload.put("timestamp", System.currentTimeMillis());
        return payload;
    }
}

