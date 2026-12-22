package com.chua.starter.server.support.scheduler;

import com.chua.common.support.lang.code.PageResult;
import com.chua.starter.job.support.dispatch.JobQuery;
import com.chua.starter.job.support.dispatch.JobRuntime;
import com.chua.starter.job.support.dispatch.JobSpec;
import com.chua.starter.job.support.handler.JobHandlerFactory;
import com.chua.starter.job.support.operate.JobOperator;
import com.chua.starter.server.support.config.ServerProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Portal tests for the server owned NTP job registration contract. */
class ServerNtpJobConfigurationTest {

    private final JobHandlerFactory handlers = JobHandlerFactory.getInstance();

    @AfterEach
    void clearHandler() {
        handlers.deregister(ServerNtpJobConfiguration.JOB_KEY);
    }

    @Test
    void firstRegistrationUsesSafeDisabledDefaults() {
        CapturingJobOperator operator = new CapturingJobOperator();
        ServerProperties properties = new ServerProperties();

        new ServerNtpJobConfiguration.ServerNtpJobRegistrar(operator, properties).register();

        assertTrue(handlers.contains(ServerNtpJobConfiguration.JOB_KEY));
        assertEquals(1, operator.declareCalls);
        assertNotNull(operator.declared);
        assertEquals(ServerNtpJobConfiguration.JOB_KEY, operator.declared.getJobKey());
        assertEquals("CRON", operator.declared.getScheduleType());
        assertEquals("0 0 * * * ?", operator.declared.getScheduleTime());
        assertFalse(Boolean.TRUE.equals(operator.declared.getEnabled()));
        assertEquals(JobSpec.GLUE_BEAN, operator.declared.getGlueType());
        assertNull(operator.declared.getExecuteParam());
    }

    @Test
    void existingLedgerIsOnlyMountedAndNeverOverwritten() {
        CapturingJobOperator operator = new CapturingJobOperator();
        JobRuntime existing = new JobRuntime();
        existing.setJobKey(ServerNtpJobConfiguration.JOB_KEY);
        existing.setJobName("自定义校时");
        existing.setGroup("ops");
        existing.setScheduleType("FIXED");
        existing.setScheduleTime("900000");
        existing.setEnabled(false);
        existing.setExecuteParam("ntp.example.internal:123");
        operator.runtime = existing;

        new ServerNtpJobConfiguration.ServerNtpJobRegistrar(operator, new ServerProperties()).register();

        assertTrue(handlers.contains(ServerNtpJobConfiguration.JOB_KEY));
        assertEquals(0, operator.declareCalls);
        assertEquals("FIXED", operator.runtime.getScheduleType());
        assertEquals("900000", operator.runtime.getScheduleTime());
        assertFalse(operator.runtime.isEnabled());
        assertEquals("ntp.example.internal:123", operator.runtime.getExecuteParam());
    }

    private static final class CapturingJobOperator implements JobOperator {

        private JobRuntime runtime;
        private JobSpec declared;
        private int declareCalls;

        @Override
        public boolean declare(JobSpec spec) {
            declareCalls++;
            declared = spec;
            return true;
        }

        @Override
        public boolean updateSchedule(String jobKey, String scheduleType, String scheduleTime) {
            return false;
        }

        @Override
        public boolean changeStatus(String jobKey, boolean enabled) {
            return false;
        }

        @Override
        public boolean trigger(String jobKey) {
            return false;
        }

        @Override
        public boolean remove(String jobKey) {
            return false;
        }

        @Override
        public JobRuntime runtime(String jobKey) {
            return runtime;
        }

        @Override
        public List<JobRuntime> list(String group) {
            return List.of();
        }

        @Override
        public PageResult<JobRuntime> page(JobQuery query) {
            return null;
        }
    }
}
