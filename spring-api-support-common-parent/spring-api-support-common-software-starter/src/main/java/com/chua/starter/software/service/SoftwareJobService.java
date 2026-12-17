package com.chua.starter.software.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.asynctask.TaskEngine;
import com.chua.asynctask.TaskRef;
import com.chua.asynctask.exception.TaskCancelledException;
import com.chua.asynctask.runtime.TaskContext;
import com.chua.asynctask.runtime.TaskSpec;
import com.chua.asynctask.spi.TaskHandler;
import com.chua.asynctask.spi.TaskResult;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.event.SoftwareEventService;
import com.chua.starter.software.mapper.SwJobMapper;
import jakarta.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

/**
 * 软件任务台账与执行底座的融合层。
 *
 * <p>执行统一走 asynctask 的 {@link TaskEngine}（状态机、取消、进度节流、重播）；本服务只做
 * 软件业务翻译：`sw_job` 仍是任务页唯一台账，SSE 仍推 `SwJob` 快照，业务代码仍只见
 * {@link JobContext}。处理器按名注册（{@code software-scan/check/download}），重试时按
 * 原任务的 `type + params` 重新提交一个新任务并通过 `retryOf/retryRound` 串成链。</p>
 */
@Service
public class SoftwareJobService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareJobService.class);
    public static final String STATE_QUEUED = "QUEUED";
    public static final String STATE_RUNNING = "RUNNING";
    public static final String STATE_DONE = "DONE";
    public static final String STATE_FAILED = "FAILED";
    public static final String STATE_CANCELLED = "CANCELLED";

    public static final String HANDLER_SCAN = "software-scan";
    public static final String HANDLER_CHECK = "software-check";
    public static final String HANDLER_DOWNLOAD = "software-download";

    private static final long NOTIFY_INTERVAL_MILLIS = 300L;

    private final SwJobMapper jobMapper;
    private final SoftwareEventService eventService;
    private final ObjectProvider<TaskEngine> taskEngineProvider;
    private final Map<Long, JobContext> running = new ConcurrentHashMap<Long, JobContext>();
    private final Map<Long, JobPlan> plans = new ConcurrentHashMap<Long, JobPlan>();

    @Autowired
    public SoftwareJobService(SwJobMapper jobMapper, SoftwareEventService eventService,
                              @Lazy ObjectProvider<TaskEngine> taskEngineProvider) {
        this.jobMapper = jobMapper;
        this.eventService = eventService;
        this.taskEngineProvider = taskEngineProvider;
    }

    @PostConstruct
    public void recover() {
        try {
            List<SwJob> stale = this.jobMapper.selectList(Wrappers.<SwJob>lambdaQuery().in(SwJob::getState, new Object[]{STATE_QUEUED, STATE_RUNNING}));
            for (SwJob job : stale) {
                job.setState(STATE_FAILED);
                job.setError("服务重启导致任务中断");
                job.setFinishedAt(LocalDateTime.now());
                this.jobMapper.updateById(job);
            }
            if (!stale.isEmpty()) {
                log.info("[software-job] 启动时标记 {} 个中断任务", (Object)stale.size());
            }
        }
        catch (Exception e) {
            log.warn("[software-job] 中断任务回收失败: {}", (Object)e.getMessage());
        }
        // 处理器在首次 submit 时懒注册（引擎 Bean 可能晚于本服务装配），recover 不强依赖引擎。
    }

    private TaskEngine engine() {
        TaskEngine engine = this.taskEngineProvider.getIfAvailable();
        if (engine == null) {
            throw new IllegalStateException("异步任务底座未装配，请确认宿主已引入 spring-support-asynctask-starter");
        }
        registerHandlers(engine);
        return engine;
    }

    private void registerHandlers(TaskEngine engine) {
        for (String name : new String[]{HANDLER_SCAN, HANDLER_CHECK, HANDLER_DOWNLOAD}) {
            if (!engine.handlerNames().contains(name)) {
                try {
                    engine.register(new SoftwareTaskHandler(name, this));
                } catch (IllegalStateException duplicated) {
                    // 已注册（并发首次提交）忽略
                }
            }
        }
    }

    /**
     * 兼容入口：把业务逻辑包成可重放计划后提交到底座。
     * 重试时按计划重放，不再依赖闭包对象本身（闭包随进程重启丢失）。
     */
    public SwJob submit(String type, String title, String params, JobWork work) {
        return submitPlan(new JobPlan(type, title, params, work));
    }

    public SwJob submitPlan(JobPlan plan) {
        SwJob job = new SwJob();
        job.setType(plan.type());
        job.setTitle(plan.title());
        job.setState(STATE_QUEUED);
        job.setProgress(0);
        job.setUnit("steps");
        job.setTotalSteps(-1L);
        job.setDoneSteps(0L);
        job.setMessage("等待执行");
        job.setParams(plan.params());
        job.setRetryRound(1);
        this.jobMapper.insert(job);
        this.plans.put(job.getId(), plan);
        TaskEngine engine = engine();
        TaskSpec spec = TaskSpec.builder(handlerOf(plan.type()))
                .taskId("sw-job-" + job.getId())
                .param(plan.params())
                .idempotencyKey("software:job:" + job.getId())
                .timeoutMillis(0L)
                .build();
        TaskRef ref;
        try {
            ref = engine.submit(spec);
        } catch (RuntimeException e) {
            SwJob failed = this.jobMapper.selectById(job.getId());
            if (failed != null) {
                failed.setState(STATE_FAILED);
                failed.setError("任务提交失败：" + e.getMessage());
                failed.setFinishedAt(LocalDateTime.now());
                this.jobMapper.updateById(failed);
                this.publish(failed);
            }
            this.plans.remove(job.getId());
            throw e;
        }
        SwJob saved = this.jobMapper.selectById(job.getId());
        if (saved != null) {
            saved.setAsyncTaskId(ref.taskId());
            saved.setAsyncTraceId(ref.taskTraceId());
            this.jobMapper.updateById(saved);
            job = saved;
        }
        this.publish(job);
        return job;
    }

    /**
     * 重试一个已结束（FAILED/CANCELLED）的任务：按原 type + params 新建任务并串链。
     *
     * @param jobId 原任务主键
     * @return 新任务
     */
    public SwJob retry(Long jobId) {
        SwJob source = this.jobMapper.selectById(jobId);
        if (source == null) {
            throw new IllegalArgumentException("任务不存在: " + jobId);
        }
        if (!(STATE_FAILED.equals(source.getState()) || STATE_CANCELLED.equals(source.getState()))) {
            throw new IllegalStateException("仅失败或已取消的任务可以重试");
        }
        JobPlan plan = this.plans.get(jobId);
        if (plan == null) {
            plan = this.planFromParams(source);
        }
        int round = (source.getRetryRound() == null ? 1 : source.getRetryRound()) + 1;
        SwJob retried = submitPlan(new JobPlan(plan.type(), plan.title(), plan.params(), plan.work()));
        SwJob row = this.jobMapper.selectById(retried.getId());
        if (row != null) {
            row.setRetryOf(source.getId());
            row.setRetryRound(round);
            this.jobMapper.updateById(row);
            retried = row;
        }
        this.plans.put(retried.getId(), new JobPlan(plan.type(), plan.title(), plan.params(), plan.work()));
        this.publish(retried);
        return retried;
    }

    /**
     * 按历史 params 重建可重放计划（进程重启后内存注册表为空时用）。
     * 凭 params 里的关键参数把任务还原成等价执行；还原不了时明确拒绝，不静默跑错。
     */
    private JobPlan planFromParams(SwJob source) {
        JobPlan rebuilt = rebuildFromParams(source);
        if (rebuilt != null) {
            return rebuilt;
        }
        throw new IllegalStateException("该任务无法自动重试（缺少执行计划），请重新提交");
    }

    /** 计划重建钩子：由业务服务按 type+params 重建执行体（JobService 本身不知道业务）。 */
    private volatile java.util.function.Function<SwJob, JobPlan> planRebuilder;

    public void setPlanRebuilder(java.util.function.Function<SwJob, JobPlan> rebuilder) {
        this.planRebuilder = rebuilder;
    }

    JobPlan rebuildFromParams(SwJob source) {
        java.util.function.Function<SwJob, JobPlan> rebuilder = this.planRebuilder;
        if (rebuilder == null) {
            return null;
        }
        try {
            return rebuilder.apply(source);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Long longParam(String json, String key) {
        if (json == null) {
            return null;
        }
        String needle = "\"" + key + "\"";
        int at = json.indexOf(needle);
        if (at < 0) {
            return null;
        }
        int colon = json.indexOf(':', at + needle.length());
        if (colon < 0) {
            return null;
        }
        int start = colon + 1;
        while (start < json.length() && (json.charAt(start) == ' ' || json.charAt(start) == '\t')) {
            start++;
        }
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '-')) {
            end++;
        }
        if (end <= start) {
            return null;
        }
        try {
            return Long.parseLong(json.substring(start, end));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public boolean cancel(Long jobId) {
        JobContext ctx = this.running.get(jobId);
        SwJob job = this.jobMapper.selectById(jobId);
        boolean engineCancelled = false;
        if (job != null && job.getAsyncTaskId() != null) {
            try {
                engineCancelled = engine().cancel(job.getAsyncTaskId());
            } catch (RuntimeException ignored) {
                // 引擎不可用时回落本地协作取消
            }
        }
        if (ctx != null) {
            ctx.cancelled = true;
            return true;
        }
        if (job != null && STATE_QUEUED.equals(job.getState())) {
            if (engineCancelled) {
                return true;
            }
            job.setState(STATE_CANCELLED);
            job.setError("任务在排队阶段被取消");
            job.setFinishedAt(LocalDateTime.now());
            this.jobMapper.updateById(job);
            this.publish(job);
            return true;
        }
        return engineCancelled;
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
            throw new IllegalStateException("运行中的任务不能删除，请先取消");
        }
        this.running.remove(jobId);
        this.plans.remove(jobId);
        this.jobMapper.deleteById(jobId);
        return true;
    }

    private String handlerOf(String type) {
        if ("scan".equals(type)) {
            return HANDLER_SCAN;
        }
        if ("check".equals(type)) {
            return HANDLER_CHECK;
        }
        return HANDLER_DOWNLOAD;
    }

    /** 处理器执行入口：把底座 TaskContext 桥成业务 JobContext，再回写台账终态。 */
    TaskResult execute(SwJob jobRow, TaskContext context) {
        Long jobId = jobRow.getId();
        JobPlan plan = this.plans.get(jobId);
        if (plan == null) {
            // 进程重启后内存计划丢失时按 params 重建（重试链与历史任务共用同一重建口）。
            plan = rebuildFromParams(jobRow);
            if (plan != null) {
                this.plans.put(jobId, plan);
            }
        }
        if (plan == null || plan.work() == null) {
            return TaskResult.failed("任务计划已丢失，无法执行（进程重启后未重放的任务）");
        }
        JobContext ctx = new JobContext(this, jobRow, context);
        this.running.put(jobId, ctx);
        SwJob job = this.jobMapper.selectById(jobId);
        if (job == null) {
            this.running.remove(jobId);
            return TaskResult.failed("任务记录不存在");
        }
        job.setState(STATE_RUNNING);
        job.setStartedAt(LocalDateTime.now());
        job.setMessage("开始执行");
        this.jobMapper.updateById(job);
        this.publish(job);
        context.progress(1, "开始执行");
        try {
            plan.work().run(ctx);
            if (context.isCancelled()) {
                ctx.cancelled = true;
            }
            ctx.flush(true);
            SwJob latest = this.jobMapper.selectById(jobId);
            if (latest == null) {
                return TaskResult.failed("任务记录已删除");
            }
            if (ctx.cancelled || context.isCancelled()) {
                latest.setState(STATE_CANCELLED);
                latest.setError(latest.getError() == null ? "任务已取消" : latest.getError());
                latest.setFinishedAt(LocalDateTime.now());
                this.jobMapper.updateById(latest);
                this.publish(latest);
                return TaskResult.failed("任务已取消");
            }
            latest.setState(STATE_DONE);
            latest.setProgress(100);
            latest.setFinishedAt(LocalDateTime.now());
            this.jobMapper.updateById(latest);
            this.publish(latest);
            return TaskResult.ok(latest.getResult());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            finishWithState(jobId, STATE_CANCELLED, "任务已取消");
            return TaskResult.failed("任务已取消");
        } catch (TaskCancelledException e) {
            finishWithState(jobId, STATE_CANCELLED, "任务已取消");
            return TaskResult.failed("任务已取消");
        } catch (Exception e) {
            log.warn("[software-job] 任务执行失败: id={}, error={}", (Object)jobId, (Object)e.getMessage());
            boolean cancelled = ctx.cancelled || context.isCancelled();
            finishWithState(jobId, cancelled ? STATE_CANCELLED : STATE_FAILED,
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            return TaskResult.failed(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        } finally {
            this.running.remove(jobId);
        }
    }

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

    /** 可重放任务计划：type/title/params 落台账，work 为进程内执行体（重试靠 params 重建执行体）。 */
    public record JobPlan(String type, String title, String params, JobWork work) {
    }

    @FunctionalInterface
    public static interface JobWork {
        public void run(JobContext var1) throws Exception;
    }

    /** 底座处理器适配：按 handler 名执行对应 type 的计划（按 params 匹配 sw_job 行）。 */
    static final class SoftwareTaskHandler implements TaskHandler {
        private final String name;
        private final SoftwareJobService service;

        SoftwareTaskHandler(String name, SoftwareJobService service) {
            this.name = name;
            this.service = service;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public TaskResult execute(TaskContext context) throws Exception {
            String taskId = context.taskId();
            Long jobId = parseJobId(taskId);
            if (jobId == null) {
                return TaskResult.failed("无法从底座任务标识解析软件任务: " + taskId);
            }
            SwJob row = service.jobMapper.selectById(jobId);
            if (row == null) {
                return TaskResult.failed("软件任务记录不存在: " + jobId);
            }
            return service.execute(row, context);
        }

        private static Long parseJobId(String taskId) {
            if (taskId == null || !taskId.startsWith("sw-job-")) {
                return null;
            }
            try {
                return Long.parseLong(taskId.substring("sw-job-".length()));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    public final class JobContext {
        private final SwJob job;
        private final TaskContext taskContext;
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
            this(this$0, job, null);
        }

        private JobContext(SoftwareJobService this$0, SwJob job, TaskContext taskContext) {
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
            this.taskContext = taskContext;
        }

        public Long jobId() {
            return this.job.getId();
        }

        public boolean cancelled() {
            return this.cancelled || (this.taskContext != null && this.taskContext.isCancelled());
        }

        public void checkCancelled() throws InterruptedException {
            if (this.cancelled()) {
                throw new InterruptedException("任务已取消");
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
            } else if (this.total > 0L) {
                // 总量已知时不得越过总量：扫描里「入库一步 + 识别一步」会把 done 推过 total，
                // 详情就会出现「100% · 5 / 4 步」这种自相矛盾的读数
                this.done = Math.min(this.total, this.done + 1);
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
            if (percent != this.lastPercent || now - this.lastNotifyAt.get() >= NOTIFY_INTERVAL_MILLIS) {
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
            if (!force && now - (last = this.lastNotifyAt.get()) < NOTIFY_INTERVAL_MILLIS && last != 0L) {
                return;
            }
            this.lastNotifyAt.set(now);
            int percent = this.computePercent();
            if (this.taskContext != null) {
                this.taskContext.progress(percent, this.message == null ? "" : this.message);
            }
            SwJob row = (SwJob)this.this$0.jobMapper.selectById(this.job.getId());
            if (row == null) {
                return;
            }
            row.setTotalSteps(this.total);
            row.setDoneSteps(this.done);
            row.setUnit(this.unit);
            row.setMessage(this.message);
            row.setProgress(percent);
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
