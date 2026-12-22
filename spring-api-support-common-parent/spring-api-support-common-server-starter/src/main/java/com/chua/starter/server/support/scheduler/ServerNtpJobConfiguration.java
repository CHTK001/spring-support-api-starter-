package com.chua.starter.server.support.scheduler;

import com.chua.common.support.utils.TimeUtils;
import com.chua.starter.job.support.dispatch.JobRuntime;
import com.chua.starter.job.support.dispatch.JobSpec;
import com.chua.starter.job.support.handler.JobDispatchContext;
import com.chua.starter.job.support.handler.JobHandler;
import com.chua.starter.job.support.handler.JobHandlerFactory;
import com.chua.starter.job.support.log.JobLogHelper;
import com.chua.starter.job.support.operate.JobOperator;
import com.chua.starter.server.support.config.ServerProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;

import java.io.IOException;

/** Job-starter side of the optional server NTP registration. */
@AutoConfiguration(afterName = "com.chua.starter.job.support.JobAutoConfiguration")
@ConditionalOnClass(name = "com.chua.starter.job.support.operate.JobOperator")
@Slf4j
public class ServerNtpJobConfiguration {

    /** Stable job/handler key. */
    public static final String JOB_KEY = "server.ntp.sync";

    @Bean
    @ConditionalOnBean(JobOperator.class)
    public ServerNtpJobRegistrar serverNtpJobRegistrar(JobOperator jobOperator, ServerProperties properties) {
        return new ServerNtpJobRegistrar(jobOperator, properties);
    }

    /** Registers the handler and the first-use defaults in the job ledger. */
    public static final class ServerNtpJobRegistrar {

        private final JobOperator jobOperator;
        private final ServerProperties properties;

        public ServerNtpJobRegistrar(JobOperator jobOperator, ServerProperties properties) {
            this.jobOperator = jobOperator;
            this.properties = properties;
        }

        @EventListener(ApplicationReadyEvent.class)
        public synchronized void register() {
            JobHandlerFactory handlers = JobHandlerFactory.getInstance();
            if (handlers.contains(JOB_KEY)) {
                log.warn("[server] NTP job handler key is already registered; skip job={}",
                        JOB_KEY);
                return;
            }
            JobRuntime existing = jobOperator.runtime(JOB_KEY);
            handlers.register(new NtpSyncJobHandler());
            if (existing != null) {
                return;
            }

            JobSpec spec = new JobSpec();
            spec.setJobNo(JOB_KEY);
            spec.setJobKey(JOB_KEY);
            spec.setJobName("同步 NTP");
            spec.setDesc("同步当前主机系统时间与 NTP 时间源");
            spec.setScheduleType(JobSpec.TYPE_CRON);
            spec.setScheduleTime(defaultCron(properties));
            spec.setEnabled(properties.getNtp().isEnabled());
            spec.setExecuteParam(trimToNull(properties.getNtp().getAddress()));
            spec.setDispatchMode(JobSpec.DISPATCH_LOCAL);
            spec.setAuthor("server");
            spec.setFailRetry(0);
            spec.setRetryInterval(0);
            spec.setExecuteTimeout(30);
            spec.setMisfireStrategy(JobSpec.MISFIRE_DO_NOTHING);
            spec.setConcurrentPolicy(JobSpec.CONCURRENT_SKIP);
            spec.setGlueType(JobSpec.GLUE_BEAN);
            try {
                if (!jobOperator.declare(spec)) {
                    handlers.deregister(JOB_KEY);
                    log.warn("[server] NTP job was not accepted by scheduler job={}",
                            JOB_KEY);
                }
            } catch (RuntimeException ex) {
                handlers.deregister(JOB_KEY);
                log.warn("[server] NTP job registration failed job={} cause={}",
                        JOB_KEY, ex.getMessage(), ex);
            }
        }
    }

    /** Calls the shared system-clock writer and records its result in the job execution log. */
    static final class NtpSyncJobHandler implements JobHandler {

        @Override
        public String name() {
            return JOB_KEY;
        }

        @Override
        public String desc() {
            return "同步当前主机系统时间与 NTP 时间源";
        }

        @Override
        public void execute() throws IOException {
            String address = trimToNull(JobDispatchContext.param());
            long offset = address == null ? TimeUtils.syncTime() : TimeUtils.syncTime(address);
            JobLogHelper.log("NTP 校时完成，实际应用偏移=" + offset + "ms");
        }
    }

    private static String defaultCron(ServerProperties properties) {
        String cron = trimToNull(properties.getNtp().getCron());
        return cron == null ? "0 0 * * * ?" : cron;
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
