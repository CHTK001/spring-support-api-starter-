package com.chua.starter.software.schedule;

import com.chua.common.support.task.timer.Timer;
import com.chua.starter.software.service.SoftwareCatalogService;
import com.chua.starter.software.service.SoftwareSettingService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 软件版本定时检查（时间轮）。
 *
 * <p>按配置 {@code software.check.enabled} / {@code software.check.interval-minutes}
 * 定期调用 {@link SoftwareCatalogService#checkAllQuiet()} 检查全部已启用提供商。
 * 时间轮每 60 秒扫一次「是否到期」，因此改配置最迟 1 分钟内生效，不需要重新挂任务；
 * 同一时刻只允许一轮检查在跑（{@code running} 闩锁），避免慢网络下任务叠加。</p>
 *
 * @author 黄月英
 */
@Component
public class SoftwareCheckTimeWheelTask implements ApplicationRunner, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(SoftwareCheckTimeWheelTask.class);

    /** 时间轮 tick 间隔：每秒一格，够用且开销低。 */
    private static final long TICK_SECONDS = 1L;

    /** 调度扫描间隔：每分钟判定一次是否到期。 */
    private static final long SCAN_SECONDS = 60L;

    private final SoftwareCatalogService catalogService;

    private final SoftwareSettingService settingService;

    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile Timer wheel;

    /** 上一次执行时间戳（毫秒）；改小间隔后立即判定到期。 */
    private volatile long lastRunAt;

    public SoftwareCheckTimeWheelTask(SoftwareCatalogService catalogService, SoftwareSettingService settingService) {
        this.catalogService = catalogService;
        this.settingService = settingService;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean enabled = this.settingService.getBoolean(SoftwareSettingService.KEY_CHECK_ENABLED);
        this.lastRunAt = System.currentTimeMillis();
        this.wheel().schedule(this::tick, SCAN_SECONDS, TimeUnit.SECONDS);
        log.info("[software-check] 定时检查已登记：enabled={}，间隔 {} 分钟", enabled, this.intervalMinutes());
    }

    /**
     * 每分钟判定一次：开关打开且距上次执行超过间隔才真正检查。
     */
    private void tick() {
        try {
            this.wheel().schedule(this::tick, SCAN_SECONDS, TimeUnit.SECONDS);
            if (!this.settingService.getBoolean(SoftwareSettingService.KEY_CHECK_ENABLED)) {
                return;
            }
            long now = System.currentTimeMillis();
            if (now - this.lastRunAt < this.intervalMinutes() * 60_000L) {
                return;
            }
            this.lastRunAt = now;
            if (!this.running.compareAndSet(false, true)) {
                log.info("[software-check] 上一轮检查仍在进行，跳过本轮");
                return;
            }
            try {
                int found = this.catalogService.checkAllQuiet();
                log.info("[software-check] 定时检查完成：命中版本 {} 个", found);
            } finally {
                this.running.set(false);
            }
        } catch (Exception e) {
            log.warn("[software-check] 定时检查失败: {}", e.getMessage());
        }
    }

    private int intervalMinutes() {
        int minutes = this.settingService.getInt(SoftwareSettingService.KEY_CHECK_INTERVAL);
        return Math.max(5, Math.min(1440, minutes <= 0 ? 60 : minutes));
    }

    private Timer wheel() {
        Timer local = this.wheel;
        if (local == null) {
            synchronized (this) {
                local = this.wheel;
                if (local == null) {
                    local = Timer.newTimer(512, TICK_SECONDS, TimeUnit.SECONDS);
                    this.wheel = local;
                }
            }
        }
        return local;
    }

    @Override
    public void destroy() {
        Timer local = this.wheel;
        if (local != null) {
            try {
                local.shutdown();
            } catch (Exception e) {
                log.debug("[software-check] 时间轮关闭异常: {}", e.getMessage());
            }
            this.wheel = null;
        }
    }
}
