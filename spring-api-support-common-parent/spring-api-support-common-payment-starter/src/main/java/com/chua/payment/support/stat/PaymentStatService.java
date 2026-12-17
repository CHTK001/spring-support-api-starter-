package com.chua.payment.support.stat;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.common.support.task.timer.HashedWheelTimer;
import com.chua.common.support.task.timer.TimerTask;
import com.chua.payment.support.entity.PayStatConfig;
import com.chua.payment.support.mapper.PayStatConfigMapper;
import com.chua.payment.support.stat.PaymentStatConfigCommand;
import com.chua.payment.support.stat.PaymentStatConfigView;
import com.chua.payment.support.stat.PaymentStatMetric;
import com.chua.payment.support.stat.PaymentStatMetricCatalog;
import com.chua.payment.support.stat.PaymentStatQuery;
import com.chua.payment.support.stat.PaymentStatSnapshot;
import com.chua.payment.support.stat.PaymentStatWindow;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentStatService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(PaymentStatService.class);
    private static final int WHEEL_SLOTS = 512;
    private static final long WHEEL_TICK_MILLIS = 100L;
    private static final int DEFAULT_INTERVAL_SECONDS = 60;
    private static final int MIN_INTERVAL_SECONDS = 5;
    private static final int MAX_INTERVAL_SECONDS = 3600;
    private static final String DEFAULT_WINDOW_TYPE = PaymentStatWindow.TODAY.name();
    private static final String METRIC_SEPARATOR = ",";
    private final PayStatConfigMapper statConfigMapper;
    private final PaymentStatMetricCatalog metricCatalog;
    private final Map<String, PaymentStatSnapshot> snapshots = new ConcurrentHashMap<String, PaymentStatSnapshot>();
    private final Map<String, TimerTask> scheduledTasks = new ConcurrentHashMap<String, TimerTask>();
    private final Object reloadLock = new Object();
    private volatile HashedWheelTimer timer;
    private volatile Map<String, PaymentStatConfigView> configCache = Map.of();

    public PaymentStatService(PayStatConfigMapper statConfigMapper, PaymentStatMetricCatalog metricCatalog) {
        this.statConfigMapper = statConfigMapper;
        this.metricCatalog = metricCatalog;
    }

    @PostConstruct
    public void initialize() {
        this.timer = new HashedWheelTimer(512, 100L, TimeUnit.MILLISECONDS);
        this.reload();
    }

    @PreDestroy
    public void destroy() {
        HashedWheelTimer current = this.timer;
        if (current != null) {
            current.shutdown();
        }
        this.scheduledTasks.clear();
    }

    public boolean supports(String menuKey) {
        return this.metricCatalog.supports(menuKey);
    }

    public PaymentStatSnapshot summary(String menuKey) {
        String key = this.requireSupported(menuKey);
        PaymentStatSnapshot cached = this.snapshots.get(key);
        if (cached != null) {
            return cached;
        }
        PaymentStatConfigView view = this.configCache.get(key);
        PaymentStatSnapshot snapshot = this.compute(view == null ? this.defaultView(key) : view);
        this.snapshots.put(key, snapshot);
        return snapshot;
    }

    public List<PaymentStatConfigView> listConfigs() {
        try {
            return this.statConfigMapper.selectList(new LambdaQueryWrapper<PayStatConfig>().orderByAsc(PayStatConfig::getMenuKey)).stream().map(this::toView).toList();
        }
        catch (Exception ex) {
            log.warn("\u8bfb\u53d6\u652f\u4ed8\u7edf\u8ba1\u914d\u7f6e\u5931\u8d25", (Throwable)ex);
            return List.of();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public PaymentStatConfigView saveConfig(PaymentStatConfigCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("\u7edf\u8ba1\u914d\u7f6e\u4e0d\u80fd\u4e3a\u7a7a");
        }
        String menuKey = this.requireSupported(command.menuKey());
        String windowType = this.resolveWindowType(command.windowType());
        int intervalSeconds = this.normalizeInterval(command.intervalSeconds());
        boolean enabled = command.enabled() == null || command.enabled() != false;
        List<String> metricKeys = this.resolveMetricKeys(menuKey, command.metricKeys());
        Object object = this.reloadLock;
        synchronized (object) {
            PayStatConfig entity = this.statConfigMapper.selectOne(new LambdaQueryWrapper<PayStatConfig>().eq(PayStatConfig::getMenuKey, menuKey));
            if (entity == null) {
                entity = new PayStatConfig();
                entity.setMenuKey(menuKey);
                entity.setCreatedAt(LocalDateTime.now());
            }
            entity.setMetricKeys(String.join((CharSequence)METRIC_SEPARATOR, metricKeys));
            entity.setWindowType(windowType);
            entity.setIntervalSeconds(intervalSeconds);
            entity.setEnabled(enabled);
            if (entity.getId() == null) {
                this.statConfigMapper.insert(entity);
            } else {
                this.statConfigMapper.updateById(entity);
            }
            this.reload();
            PaymentStatConfigView saved = this.configCache.get(menuKey);
            if (saved != null && Boolean.TRUE.equals(saved.enabled())) {
                this.computeAndStore(saved);
            }
            return saved == null ? this.toView(entity) : saved;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void reload() {
        Object object = this.reloadLock;
        synchronized (object) {
            List<PayStatConfig> entities;
            try {
                entities = this.statConfigMapper.selectList(new LambdaQueryWrapper<PayStatConfig>().orderByAsc(PayStatConfig::getMenuKey));
            }
            catch (Exception ex) {
                log.warn("\u52a0\u8f7d\u652f\u4ed8\u7edf\u8ba1\u914d\u7f6e\u5931\u8d25\uff0c\u6cbf\u7528\u73b0\u6709\u8ba1\u5212", (Throwable)ex);
                return;
            }
            HashedWheelTimer current = this.timer;
            if (current == null || !current.isRunning()) {
                log.warn("\u652f\u4ed8\u7edf\u8ba1\u65f6\u95f4\u8f6e\u672a\u5c31\u7eea\uff0c\u8df3\u8fc7\u91cd\u65b0\u6392\u7a0b");
                return;
            }
            this.scheduledTasks.values().forEach(arg_0 -> ((HashedWheelTimer)current).cancel(arg_0));
            this.scheduledTasks.clear();
            LinkedHashMap<String, PaymentStatConfigView> views = new LinkedHashMap<String, PaymentStatConfigView>();
            for (PayStatConfig entity : entities) {
                PaymentStatConfigView view2 = this.toView(entity);
                if (!this.metricCatalog.supports(view2.menuKey())) {
                    log.warn("\u652f\u4ed8\u7edf\u8ba1\u914d\u7f6e\u7684\u83dc\u5355\u672a\u5b9a\u4e49\uff0c\u5df2\u5ffd\u7565: menu={}", (Object)view2.menuKey());
                    continue;
                }
                views.put(view2.menuKey(), view2);
            }
            this.configCache = Map.copyOf(views);
            this.snapshots.keySet().removeIf(menuKey -> !views.containsKey(menuKey));
            views.values().stream().filter(view -> Boolean.TRUE.equals(view.enabled())).forEach(this::schedule);
        }
    }

    public List<PaymentStatSnapshot> refresh(String menuKey) {
        if (menuKey == null || menuKey.isBlank()) {
            ArrayList<PaymentStatSnapshot> refreshed = new ArrayList<PaymentStatSnapshot>();
            for (PaymentStatConfigView view : this.configCache.values()) {
                PaymentStatSnapshot snapshot = this.compute(view);
                this.snapshots.put(view.menuKey(), snapshot);
                refreshed.add(snapshot);
            }
            return List.copyOf(refreshed);
        }
        String key = this.requireSupported(menuKey);
        PaymentStatConfigView view = this.configCache.get(key);
        PaymentStatSnapshot snapshot = this.compute(view == null ? this.defaultView(key) : view);
        this.snapshots.put(key, snapshot);
        return List.of(snapshot);
    }

    private void schedule(PaymentStatConfigView view) {
        HashedWheelTimer current = this.timer;
        if (current == null) {
            return;
        }
        long interval = this.normalizeInterval(view.intervalSeconds());
        TimerTask task = current.scheduleAtFixedRate(() -> this.computeAndStore(view), interval, interval, TimeUnit.SECONDS);
        if (task != null) {
            this.scheduledTasks.put(view.menuKey(), task);
        }
    }

    private void computeAndStore(PaymentStatConfigView view) {
        try {
            this.snapshots.put(view.menuKey(), this.compute(view));
        }
        catch (Exception ex) {
            log.warn("\u652f\u4ed8\u7edf\u8ba1\u91cd\u7b97\u5931\u8d25\uff0c\u4fdd\u7559\u4e0a\u6b21\u5feb\u7167: menu={}", (Object)view.menuKey(), (Object)ex);
        }
    }

    private PaymentStatSnapshot compute(PaymentStatConfigView view) {
        return this.metricCatalog.compute(new PaymentStatQuery(view.menuKey(), view.metricKeys(), PaymentStatWindow.from(view.windowType())));
    }

    private PaymentStatConfigView defaultView(String menuKey) {
        List<String> metricKeys = this.metricCatalog.metrics(menuKey).stream().map(PaymentStatMetric::key).toList();
        return new PaymentStatConfigView(null, menuKey, metricKeys, DEFAULT_WINDOW_TYPE, 60, Boolean.TRUE, null);
    }

    private PaymentStatConfigView toView(PayStatConfig entity) {
        return new PaymentStatConfigView(entity.getId(), entity.getMenuKey(), this.parseMetricKeys(entity.getMetricKeys()), this.resolveWindowType(entity.getWindowType()), this.normalizeInterval(entity.getIntervalSeconds()), entity.getEnabled() == null || entity.getEnabled() != false, entity.getRemark());
    }

    private String requireSupported(String menuKey) {
        String key;
        String string = key = menuKey == null ? "" : menuKey.trim();
        if (!this.metricCatalog.supports(key)) {
            throw new IllegalArgumentException("\u672a\u5b9a\u4e49\u7684\u7edf\u8ba1\u83dc\u5355: " + menuKey);
        }
        return key;
    }

    private String resolveWindowType(String windowType) {
        if (windowType == null || windowType.isBlank()) {
            return DEFAULT_WINDOW_TYPE;
        }
        String normalized = windowType.trim().toUpperCase(Locale.ROOT);
        if (!PaymentStatWindow.supports(normalized)) {
            throw new IllegalArgumentException("\u4e0d\u652f\u6301\u7684\u7edf\u8ba1\u7a97\u53e3: " + windowType);
        }
        return normalized;
    }

    private int normalizeInterval(Integer intervalSeconds) {
        int value = intervalSeconds == null ? 60 : intervalSeconds;
        return Math.max(5, Math.min(3600, value));
    }

    private List<String> parseMetricKeys(String metricKeys) {
        if (metricKeys == null || metricKeys.isBlank()) {
            return List.of();
        }
        ArrayList<String> keys = new ArrayList<String>();
        for (String key : metricKeys.split(METRIC_SEPARATOR)) {
            String trimmed = key.trim();
            if (trimmed.isEmpty() || keys.contains(trimmed)) {
                continue;
            }
            keys.add(trimmed);
        }
        return List.copyOf(keys);
    }

    private List<String> resolveMetricKeys(String menuKey, List<String> required) {
        List<String> supported = this.metricCatalog.metrics(menuKey).stream().map(PaymentStatMetric::key).toList();
        if (required == null || required.isEmpty()) {
            return supported;
        }
        List<String> normalized = required.stream().filter(Objects::nonNull).map(String::trim).filter(key -> !key.isEmpty()).distinct().toList();
        List<String> unknown = normalized.stream().filter(key -> !supported.contains(key)).toList();
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("\u4e0d\u652f\u6301\u7684\u7edf\u8ba1\u6307\u6807: " + String.join((CharSequence)METRIC_SEPARATOR, unknown));
        }
        return normalized.isEmpty() ? supported : normalized;
    }
}

