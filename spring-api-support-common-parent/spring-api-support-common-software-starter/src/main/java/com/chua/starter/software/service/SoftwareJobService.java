package com.chua.starter.software.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.event.SoftwareEventService;
import com.chua.starter.software.mapper.SwJobMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class SoftwareJobService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareJobService.class);
    public static final String STATE_QUEUED = "QUEUED";
    public static final String STATE_RUNNING = "RUNNING";
    public static final String STATE_DONE = "DONE";
    public static final String STATE_FAILED = "FAILED";
    public static final String STATE_CANCELLED = "CANCELLED";
    private static final int WORKER_THREADS = 2;
    private static final long NOTIFY_INTERVAL_MILLIS = 300L;
    private final SwJobMapper jobMapper;
    private final SoftwareEventService eventService;
    private final Map<Long, JobContext> running = new ConcurrentHashMap<Long, JobContext>();
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(2, 2, 60L, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(512), task -> {
        Thread thread = new Thread(task, "software-job-worker");
        thread.setDaemon(true);
        return thread;
    }, new ThreadPoolExecutor.AbortPolicy());

    @Autowired
    public SoftwareJobService(SwJobMapper jobMapper, SoftwareEventService eventService) {
        this.jobMapper = jobMapper;
        this.eventService = eventService;
    }

    @PostConstruct
    public void recover() {
        try {
            List<SwJob> stale = this.jobMapper.selectList(Wrappers.<SwJob>lambdaQuery().in(SwJob::getState, new Object[]{STATE_QUEUED, STATE_RUNNING}));
            for (SwJob job : stale) {
                job.setState(STATE_FAILED);
                job.setError("\u670d\u52a1\u91cd\u542f\u5bfc\u81f4\u4efb\u52a1\u4e2d\u65ad");
                job.setFinishedAt(LocalDateTime.now());
                this.jobMapper.updateById(job);
            }
            if (!stale.isEmpty()) {
                log.info("[software-job] \u542f\u52a8\u65f6\u6807\u8bb0 {} \u4e2a\u4e2d\u65ad\u4efb\u52a1", (Object)stale.size());
            }
        }
        catch (Exception e) {
            log.warn("[software-job] \u4e2d\u65ad\u4efb\u52a1\u56de\u6536\u5931\u8d25: {}", (Object)e.getMessage());
        }
    }

    @PreDestroy
    public void shutdown() {
        this.executor.shutdownNow();
        this.running.clear();
    }

    public SwJob submit(String type, String title, String params, JobWork work) {
        SwJob job = new SwJob();
        job.setType(type);
        job.setTitle(title);
        job.setState(STATE_QUEUED);
        job.setProgress(0);
        job.setUnit("steps");
        job.setTotalSteps(-1L);
        job.setDoneSteps(0L);
        job.setMessage("\u7b49\u5f85\u6267\u884c");
        job.setParams(params);
        this.jobMapper.insert(job);
        this.publish(job);
        try {
            this.executor.execute(() -> this.execute(job.getId(), work));
        }
        catch (RejectedExecutionException e) {
            SwJob failed = (SwJob)this.jobMapper.selectById(job.getId());
            if (failed != null) {
                failed.setState(STATE_FAILED);
                failed.setError("\u4efb\u52a1\u961f\u5217\u5df2\u6ee1\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
                failed.setFinishedAt(LocalDateTime.now());
                this.jobMapper.updateById(failed);
                this.publish(failed);
            }
            throw e;
        }
        return job;
    }

    public boolean cancel(Long jobId) {
        JobContext ctx = this.running.get(jobId);
        if (ctx != null) {
            ctx.cancelled = true;
            return true;
        }
        SwJob job = (SwJob)this.jobMapper.selectById(jobId);
        if (job != null && STATE_QUEUED.equals(job.getState())) {
            job.setState(STATE_CANCELLED);
            job.setError("\u4efb\u52a1\u5728\u6392\u961f\u9636\u6bb5\u88ab\u53d6\u6d88");
            job.setFinishedAt(LocalDateTime.now());
            this.jobMapper.updateById(job);
            this.publish(job);
            return true;
        }
        return false;
    }

    public Page<SwJob> page(int pageNum, int pageSize, String type, String state) {
        return (Page)this.jobMapper.selectPage((IPage)new Page((long)pageNum, (long)pageSize), ((Wrappers.<SwJob>lambdaQuery().eq(type != null && !type.isBlank(), SwJob::getType, (Object)type)).eq(state != null && !state.isBlank(), SwJob::getState, (Object)state)).orderByDesc(SwJob::getId));
    }

    public SwJob get(Long jobId) {
        return (SwJob)this.jobMapper.selectById(jobId);
    }

    public boolean delete(Long jobId) {
        SwJob job = (SwJob)this.jobMapper.selectById(jobId);
        if (job == null) {
            return false;
        }
        if (STATE_RUNNING.equals(job.getState()) || STATE_QUEUED.equals(job.getState())) {
            throw new IllegalStateException("\u8fd0\u884c\u4e2d\u7684\u4efb\u52a1\u4e0d\u80fd\u5220\u9664\uff0c\u8bf7\u5148\u53d6\u6d88");
        }
        this.running.remove(jobId);
        this.jobMapper.deleteById(jobId);
        return true;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void execute(Long jobId, JobWork work) {
        SwJob job = (SwJob)this.jobMapper.selectById(jobId);
        if (job == null) {
            return;
        }
        JobContext ctx = new JobContext(this, job);
        this.running.put(jobId, ctx);
        job.setState(STATE_RUNNING);
        job.setStartedAt(LocalDateTime.now());
        job.setMessage("\u5f00\u59cb\u6267\u884c");
        this.jobMapper.updateById(job);
        this.publish(job);
        try {
            work.run(ctx);
            ctx.flush(true);
            SwJob latest = (SwJob)this.jobMapper.selectById(jobId);
            if (latest == null) {
                return;
            }
            if (ctx.cancelled) {
                latest.setState(STATE_CANCELLED);
                latest.setError(latest.getError() == null ? "\u4efb\u52a1\u5df2\u53d6\u6d88" : latest.getError());
            } else {
                latest.setState(STATE_DONE);
                latest.setProgress(100);
            }
            latest.setFinishedAt(LocalDateTime.now());
            this.jobMapper.updateById(latest);
            this.publish(latest);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            // 协作取消是「按用户要求停止」，不是执行失败：必须落 CANCELLED，
            // 否则前端会把主动取消显示成红色「失败」。
            this.finishWithState(jobId, STATE_CANCELLED, "\u4efb\u52a1\u5df2\u53d6\u6d88");
        }
        catch (Exception e) {
            log.warn("[software-job] \u4efb\u52a1\u6267\u884c\u5931\u8d25: id={}, error={}", (Object)jobId, (Object)e.getMessage());
            // 取消标记已置位时，异常也可能来自取消过程中的中断点（如下载器抛出包装异常），仍按取消结算。
            this.finishWithState(jobId, ctx.cancelled ? STATE_CANCELLED : STATE_FAILED,
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
        finally {
            this.running.remove(jobId);
        }
    }

    private void finishWithError(Long jobId, String error) {
        this.finishWithState(jobId, STATE_FAILED, error);
    }

    /** 结算任务终态（取消与失败共用，避免取消被写成失败）。 */
    private void finishWithState(Long jobId, String state, String error) {
        SwJob latest = (SwJob)this.jobMapper.selectById(jobId);
        if (latest == null) {
            return;
        }
        latest.setState(state);
        latest.setError(error);
        latest.setFinishedAt(LocalDateTime.now());
        this.jobMapper.updateById(latest);
        this.publish(latest);
    }

    private void publish(SwJob job) {
        this.eventService.publishJob(job);
    }

    @FunctionalInterface
    public static interface JobWork {
        public void run(JobContext var1) throws Exception;
    }

    public final class JobContext {
        private final SwJob job;
        private volatile boolean cancelled;
        private final AtomicLong lastNotifyAt;
        private volatile int lastPercent;
        private volatile String message;
        private volatile String unit;
        private volatile long total;
        private volatile long done;
        private volatile long currentDoneBytes;
        private volatile long currentTotalBytes;
        private volatile int totalItems;
        private volatile int doneItems;
        final /* synthetic */ SoftwareJobService this$0;

        private JobContext(SoftwareJobService this$0, SwJob job) {
            SoftwareJobService softwareJobService = this$0;
            Objects.requireNonNull(softwareJobService);
            this.this$0 = softwareJobService;
            this.lastNotifyAt = new AtomicLong();
            this.lastPercent = -1;
            this.message = "";
            this.unit = "steps";
            this.total = -1L;
            this.done = 0L;
            this.currentDoneBytes = 0L;
            this.currentTotalBytes = -1L;
            this.totalItems = -1;
            this.doneItems = 0;
            this.job = job;
        }

        public Long jobId() {
            return this.job.getId();
        }

        public boolean cancelled() {
            return this.cancelled;
        }

        public void checkCancelled() throws InterruptedException {
            if (this.cancelled) {
                throw new InterruptedException("\u4efb\u52a1\u5df2\u53d6\u6d88");
            }
        }

        public void setTotal(long total) {
            this.total = total;
        }

        public void setUnit(String unit) {
            if (unit != null && !unit.isBlank()) {
                this.unit = unit;
            }
        }

        public void beginItems(int items) {
            this.unit = "items";
            this.totalItems = Math.max(0, items);
            this.doneItems = 0;
            this.total = this.totalItems;
            this.done = 0L;
            this.currentDoneBytes = 0L;
            this.currentTotalBytes = -1L;
            this.flush(false);
        }

        public void itemDone(String line) {
            this.message = line;
            if (this.totalItems > 0) {
                this.doneItems = Math.min(this.totalItems, this.doneItems + 1);
                this.done = this.doneItems;
            }
            this.currentDoneBytes = 0L;
            this.currentTotalBytes = -1L;
            this.flush(false);
        }

        public void step(String line) {
            this.message = line;
            if (this.totalItems > 0) {
                this.doneItems = Math.min(this.totalItems, this.doneItems + 1);
                this.done = this.doneItems;
            } else {
                ++this.done;
            }
            this.flush(false);
        }

        public void note(String line) {
            this.message = line;
            this.flush(false);
        }

        public void progress(long downloaded, long totalBytes) {
            if (this.totalItems > 0) {
                this.currentDoneBytes = Math.max(0L, downloaded);
                if (totalBytes > 0L) {
                    this.currentTotalBytes = totalBytes;
                }
            } else {
                this.unit = "bytes";
                this.done = Math.max(0L, downloaded);
                if (totalBytes > 0L) {
                    this.total = totalBytes;
                }
            }
            int percent = this.computePercent();
            long now = System.currentTimeMillis();
            if (percent != this.lastPercent || now - this.lastNotifyAt.get() >= 300L) {
                this.lastPercent = percent;
                this.flush(false);
            }
        }

        public void result(String result) {
            this.job.setResult(result);
        }

        void flush(boolean force) {
            long last;
            long now = System.currentTimeMillis();
            if (!force && now - (last = this.lastNotifyAt.get()) < 300L && last != 0L) {
                return;
            }
            this.lastNotifyAt.set(now);
            SwJob row = (SwJob)this.this$0.jobMapper.selectById(this.job.getId());
            if (row == null) {
                return;
            }
            row.setTotalSteps(this.total);
            row.setDoneSteps(this.done);
            row.setUnit(this.unit);
            row.setMessage(this.message);
            row.setProgress(this.computePercent());
            row.setResult(this.job.getResult());
            this.this$0.jobMapper.updateById(row);
            this.this$0.publish(row);
        }

        private int computePercent() {
            if (this.totalItems > 0) {
                double fraction = 0.0;
                if (this.currentTotalBytes > 0L && this.doneItems < this.totalItems) {
                    fraction = Math.min(1.0, (double)this.currentDoneBytes / (double)this.currentTotalBytes);
                }
                return (int)Math.min(100L, Math.round(((double)this.doneItems + fraction) * 100.0 / (double)this.totalItems));
            }
            if (this.total > 0L) {
                return (int)Math.min(100L, this.done * 100L / this.total);
            }
            return 0;
        }
    }
}

