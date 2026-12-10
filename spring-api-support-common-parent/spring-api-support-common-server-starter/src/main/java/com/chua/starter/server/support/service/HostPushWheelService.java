/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.task.timer.Timer
 *  com.chua.common.support.task.timer.TimerTask
 *  jakarta.annotation.PreDestroy
 *  lombok.Generated
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.stereotype.Service
 */
package com.chua.starter.server.support.service;

import com.chua.common.support.task.timer.Timer;
import com.chua.common.support.task.timer.TimerTask;
import jakarta.annotation.PreDestroy;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class HostPushWheelService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(HostPushWheelService.class);
    private static final int WHEEL_SLOTS = 512;
    private static final long TICK_MILLIS = 500L;
    private final Timer timer = Timer.newTimer((int)512, (long)500L, (TimeUnit)TimeUnit.MILLISECONDS);
    private final Set<TimerTask> tasks = ConcurrentHashMap.newKeySet();

    public TimerTask scheduleAtFixedRate(Runnable task, long periodSec) {
        if (task == null) {
            return null;
        }
        TimerTask handle = this.timer.scheduleAtFixedRate(task, 1L, Math.max(1L, periodSec), TimeUnit.SECONDS);
        if (handle != null) {
            this.tasks.add(handle);
        }
        return handle;
    }

    public TimerTask scheduleAtFixedRate(Runnable task, long initialDelay, long period, TimeUnit unit) {
        if (task == null) {
            return null;
        }
        TimerTask handle = this.timer.scheduleAtFixedRate(task, initialDelay, period, unit);
        if (handle != null) {
            this.tasks.add(handle);
        }
        return handle;
    }

    public TimerTask schedule(Runnable task, long delay, TimeUnit unit) {
        if (task == null) {
            return null;
        }
        TimerTask handle = this.timer.schedule(task, delay, unit);
        if (handle != null) {
            this.tasks.add(handle);
        }
        return handle;
    }

    public void cancel(TimerTask task) {
        if (task == null) {
            return;
        }
        this.tasks.remove(task);
        this.timer.cancel(task);
    }

    public int taskCount() {
        return this.timer.getTaskCount();
    }

    public boolean isRunning() {
        return this.timer.isRunning();
    }

    @PreDestroy
    public void shutdown() {
        this.tasks.clear();
        this.timer.shutdown();
    }
}

