package com.chua.starter.ai.support.service;

import com.chua.common.support.ai.agent.ConfirmationDecision;
import com.chua.starter.ai.support.manage.common.ApiErrorCode;
import com.chua.starter.ai.support.manage.common.ApiException;
import com.chua.starter.ai.support.manage.store.SysAiAgentRunSchemaMigrator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 真实 JDBC 验证审批归属、过期、决策冲突与并发 CAS，不替换数据库访问。
 *
 * @author CH
 */
class AgentApprovalServiceTest {

    /** 测试数据库访问。 */
    private JdbcTemplate jdbc;
    /** 被测审批服务。 */
    private AgentApprovalService service;

    /** 每例独立的 H2 数据库，使用与生产同构的审批列。 */
    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE sys_ai_agent_approval (sys_ai_approval_id VARCHAR(64) PRIMARY KEY, "
                + "sys_ai_run_id VARCHAR(64), sys_ai_step_id VARCHAR(64), sys_ai_session_id BIGINT, "
                + "session_uid VARCHAR(64), sys_user_id VARCHAR(64), reply_id VARCHAR(64), tool_call_id VARCHAR(64), "
                + "action VARCHAR(64), resources VARCHAR(500), risk_level VARCHAR(32), status VARCHAR(32), "
                + "expire_at BIGINT, decided_by VARCHAR(64), decided_at BIGINT, decision_reason VARCHAR(500), "
                + "decision_mode VARCHAR(16) DEFAULT 'once', resolved_at BIGINT, created_at BIGINT)");
        jdbc.execute("CREATE TABLE sys_ai_agent_resume_claim (sys_ai_session_id BIGINT NOT NULL, "
                + "reply_id VARCHAR(128) NOT NULL, sys_user_id VARCHAR(64) NOT NULL, decisions_hash CHAR(64) NOT NULL, "
                + "status VARCHAR(16) NOT NULL, claimed_at BIGINT NOT NULL, started_at BIGINT, ended_at BIGINT, "
                + "failure_reason VARCHAR(512), PRIMARY KEY (sys_ai_session_id, reply_id))");
        service = new AgentApprovalService(jdbc, new AiSessionEventBroadcaster(new ObjectMapper()),
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource.DataSourceTransactionManager(
                                jdbc.getDataSource())));
    }

    /** 他人不能读取或修改待审及终态单据。 */
    @Test
    void deniesOtherOwnerBeforeReturningAnyState() {
        insert("pending", "PENDING", System.currentTimeMillis() + 60_000);
        insert("done", "APPROVED", System.currentTimeMillis() + 60_000);
        for (String id : List.of("pending", "done", "missing")) {
            ApiException failure = assertThrows(ApiException.class,
                    () -> service.resolve(id, true, "other-user", null));
            assertEquals(ApiErrorCode.NOT_FOUND, failure.getErrorCode());
        }
        assertEquals("PENDING", service.find("pending").status());
    }

    /** 清扫尚未运行时，已超时单据仍不得批准。 */
    @Test
    void expiresAtDecisionTime() {
        insert("expired", "PENDING", System.currentTimeMillis() - 1);
        var result = service.resolve("expired", true, "owner", "approve");
        assertFalse(result.transitioned());
        assertEquals("EXPIRED", result.record().status());
        assertEquals(null, result.record().decidedBy());
    }

    /** 两个相反的并发决议只能有一个成功，重试保持终态。 */
    @Test
    void onlyOneConcurrentDecisionWins() throws Exception {
        insert("race", "PENDING", System.currentTimeMillis() + 60_000);
        try (var executor = new java.util.concurrent.ThreadPoolExecutor(
                2, 2, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>())) {
            List<Callable<AgentApprovalService.ApprovalResolveResult>> tasks = List.of(
                    () -> service.resolve("race", true, "owner", null),
                    () -> service.resolve("race", false, "owner", null));
            int transitions = 0;
            int conflictRejections = 0;
            int idempotentLosers = 0;
            for (var future : executor.invokeAll(tasks)) {
                try {
                    if (future.get().transitioned()) {
                        transitions++;
                    } else {
                        idempotentLosers++;
                    }
                } catch (ExecutionException failure) {
                    assertTrue(failure.getCause() instanceof ApiException);
                    assertEquals(ApiErrorCode.CONFLICT, ((ApiException) failure.getCause()).getErrorCode());
                    conflictRejections++;
                }
            }
            assertEquals(1, transitions);
            assertEquals(1, conflictRejections + idempotentLosers);
        }
        String terminal = service.find("race").status();
        assertFalse(service.resolve("race", "APPROVED".equals(terminal), "owner", null).transitioned());
        assertEquals(terminal, service.find("race").status());
    }

    /** 停止会话只关闭本人的 PENDING 单据，终态与其他用户不受影响。 */
    @Test
    void stopCancelsOwnPendingApprovalsOnly() {
        insert("pending-a", "PENDING", System.currentTimeMillis() + 60_000);
        insert("pending-b", "PENDING", System.currentTimeMillis() + 60_000);
        insert("approved", "APPROVED", System.currentTimeMillis() + 60_000);

        assertEquals(2, service.cancelPendingForSession("session", "owner", "会话已停止"));
        assertEquals("REJECTED", service.find("pending-a").status());
        assertEquals("REJECTED", service.find("pending-b").status());
        assertEquals("会话已停止", service.find("pending-a").decisionReason());
        assertEquals("APPROVED", service.find("approved").status());

        assertEquals(0, service.cancelPendingForSession("session", "other-user", "会话已停止"));
        assertEquals(0, service.cancelPendingForSession("", "owner", "会话已停止"));
    }

    /** 聊天恢复入口同样不能绕过归属与时效。 */
    @Test
    void resumeRejectsExpiredAndOtherOwner() {
        insert("reply", "PENDING", System.currentTimeMillis() - 1);
        assertThrows(ApiException.class,
                () -> service.resolveByReplyId(1L, "reply", List.of(decision(true)), "other-user"));
        assertEquals("PENDING", service.find("reply").status());
        ApiException failure = assertThrows(ApiException.class,
                () -> service.resolveByReplyId(1L, "reply", List.of(decision(true)), "owner"));
        assertEquals(ApiErrorCode.CONFLICT, failure.getErrorCode());
        assertEquals("EXPIRED", service.find("reply").status());
    }

    /** 已拒绝的单据不能被批准恢复；相同决策可幂等读取。 */
    @Test
    void resumeCannotReverseTerminalDecision() {
        insert("reply", "REJECTED", System.currentTimeMillis() + 60_000);
        assertThrows(ApiException.class,
                () -> service.resolveByReplyId(1L, "reply", List.of(decision(true)), "owner"));
        assertEquals(0, service.resolveByReplyId(1L, "reply", List.of(decision(false)), "owner"));
        assertTrue(service.find("reply").resolvedAt() == null);
    }

    /** 极大页码不会整数溢出变为负 OFFSET。 */
    @Test
    void largePageDoesNotOverflow() {
        assertEquals(List.of(), service.listForUser("owner", null, Integer.MAX_VALUE, 200).get("items"));
    }

    /** 同一决议可在 CLAIMED 阶段重试准备，RUNNING、FAILED、COMPLETED 都绝不自动重放。 */
    @Test
    void resumeClaimIsPersistentOneTimeAndRetriesOnlyBeforeStart() {
        var decisions = List.of(decision(true));
        String claimHash = service.claimResume(1L, "reply-claim", "owner", decisions);
        assertEquals(claimHash, service.claimResume(1L, "reply-claim", "owner", decisions));
        assertThrows(ApiException.class,
                () -> service.claimResume(1L, "reply-claim", "owner", List.of(decision(false))));

        assertTrue(service.startResume(1L, "reply-claim", "owner", claimHash));
        assertFalse(service.startResume(1L, "reply-claim", "owner", claimHash));
        assertThrows(ApiException.class,
                () -> service.claimResume(1L, "reply-claim", "owner", decisions));
        service.finishResume(1L, "reply-claim", "owner", claimHash, false, "upstream failed");
        assertThrows(ApiException.class,
                () -> service.claimResume(1L, "reply-claim", "owner", decisions));
    }

    /** 同一回复的多项审批必须全部终结，审批列表恢复使用完整数据库决议而非单个按钮参数。 */
    @Test
    void approvalListSnapshotWaitsForEveryDecision() {
        insert("reply-tool-1", "PENDING", System.currentTimeMillis() + 60_000);
        jdbc.update("UPDATE sys_ai_agent_approval SET sys_ai_session_id = 1 WHERE sys_ai_approval_id = 'reply-tool-1'");
        jdbc.update("UPDATE sys_ai_agent_approval SET tool_call_id = 'tool-1', reply_id = 'shared-reply' "
                + "WHERE sys_ai_approval_id = 'reply-tool-1'");
        insert("reply-tool-2", "PENDING", System.currentTimeMillis() + 60_000);
        jdbc.update("UPDATE sys_ai_agent_approval SET sys_ai_session_id = 1 WHERE sys_ai_approval_id = 'reply-tool-2'");
        jdbc.update("UPDATE sys_ai_agent_approval SET tool_call_id = 'tool-2', reply_id = 'shared-reply' "
                + "WHERE sys_ai_approval_id = 'reply-tool-2'");

        assertFalse(service.resumeDecisionSnapshot(1L, "shared-reply", "owner").ready());
        service.resolve("reply-tool-1", true, "owner", null);
        assertFalse(service.resumeDecisionSnapshot(1L, "shared-reply", "owner").ready());
        service.resolve("reply-tool-2", false, "owner", "denied");
        var snapshot = service.resumeDecisionSnapshot(1L, "shared-reply", "owner");
        assertTrue(snapshot.ready());
        assertEquals(2, snapshot.decisions().size());
        assertEquals("tool-1", snapshot.decisions().get(0).getToolCallId());
        assertTrue(snapshot.decisions().get(0).isConfirmed());
        assertEquals("tool-2", snapshot.decisions().get(1).getToolCallId());
        assertFalse(snapshot.decisions().get(1).isConfirmed());
    }

    /** 不同服务实例竞争同一个唯一键时，只有一个 RUNNING CAS 能胜出。 */
    @Test
    void separateServiceInstancesShareResumeClaim() throws Exception {
        var decisions = List.of(decision(true));
        String claimHash = service.claimResume(1L, "shared-claim", "owner", decisions);
        var secondInstance = new AgentApprovalService(jdbc,
                new AiSessionEventBroadcaster(new ObjectMapper()),
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource.DataSourceTransactionManager(
                                jdbc.getDataSource())));
        assertEquals(claimHash, secondInstance.claimResume(1L, "shared-claim", "owner", decisions));
        assertTrue(service.startResume(1L, "shared-claim", "owner", claimHash));
        assertFalse(secondInstance.startResume(1L, "shared-claim", "owner", claimHash));
    }

    /** 空输入、非布尔值、非法 mode 与缺少工具标识均在公共解析入口阻断。 */
    @Test
    void strictDecisionParserRejectsMalformedInputs() {
        for (Object invalid : List.of(List.of(), "invalid", List.of(java.util.Map.of("confirmed", true)),
                List.of("discarded-item"),
                List.of(java.util.Map.of("toolCallId", "tool", "confirmed", true), "discarded-item"),
                List.of(java.util.Map.of("toolCallId", "tool", "confirmed", "true")),
                List.of(java.util.Map.of("toolCallId", "tool", "confirmed", 1)),
                List.of(java.util.Map.of("toolCallId", "tool", "confirmed", true, "mode", " ")),
                List.of(java.util.Map.of("toolCallId", "tool", "confirmed", true, "mode", true)),
                List.of(java.util.Map.of("toolCallId", "tool", "confirmed", true, "mode", "forever")))) {
            assertThrows(ApiException.class, () -> service.parseResumeDecisions(invalid));
        }
        assertThrows(ApiException.class, () -> service.parseResumeDecisions(null));
        assertThrows(ApiException.class, () -> service.claimResume(1L, "reply", "owner", List.of()));
        assertThrows(ApiException.class, () -> service.resolveByReplyId(1L, "reply", List.of(), "owner"));
    }

    /** always 经真实 JDBC 存储及整组快照后保真，不同 mode 不得使用相同 claim。 */
    @Test
    void alwaysSurvivesPersistedSnapshotAndIsPartOfClaimHash() {
        insert("reply", "PENDING", System.currentTimeMillis() + 60_000);
        var decisions = service.parseResumeDecisions(List.of(java.util.Map.of(
                "toolCallId", "tool", "confirmed", true, "mode", "always")));
        assertEquals(1, service.resolveByReplyId(1L, "reply", decisions, "owner"));
        var snapshot = service.resumeDecisionSnapshot(1L, "reply", "owner");
        assertTrue(snapshot.ready());
        assertEquals("always", snapshot.decisions().getFirst().getMode());
        assertEquals("always", service.find("reply").decisionMode());
        var restarted = new AgentApprovalService(jdbc, new AiSessionEventBroadcaster(new ObjectMapper()),
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource.DataSourceTransactionManager(jdbc.getDataSource())));
        var restored = restarted.resumeDecisionSnapshot(1L, "reply", "owner");
        assertEquals("always", restored.decisions().getFirst().getMode());
        assertEquals("always", ((List<AgentApprovalRecord>) restarted.listForUser("owner", null, 1, 20)
                .get("items")).getFirst().decisionMode());
        String hash = service.claimResume(1L, "reply", "owner", snapshot.decisions());
        assertEquals(hash, restarted.claimResume(1L, "reply", "owner", restored.decisions()));
        assertThrows(ApiException.class,
                () -> service.claimResume(1L, "reply", "owner", List.of(decision(true))));
        assertThrows(ApiException.class,
                () -> service.resolveByReplyId(1L, "reply", List.of(decision(true)), "owner"));
    }

    /** 不合法会话、回复及匿名归属不得创建恢复声明或更新审批。 */
    @Test
    void invalidResumeIdentifiersNeverReachDatabaseWrites() {
        for (Long sessionId : new Long[]{null, 0L, -1L}) {
            assertThrows(ApiException.class,
                    () -> service.claimResume(sessionId, "reply", "owner", List.of(decision(true))));
            assertThrows(ApiException.class,
                    () -> service.resolveByReplyId(sessionId, "reply", List.of(decision(true)), "owner"));
        }
        for (String reply : new String[]{null, "", " ", "x".repeat(129)}) {
            assertThrows(ApiException.class,
                    () -> service.claimResume(1L, reply, "owner", List.of(decision(true))));
            assertThrows(ApiException.class,
                    () -> service.resolveByReplyId(1L, reply, List.of(decision(true)), "owner"));
        }
        for (String user : new String[]{null, "", " ", "0"}) {
            assertThrows(ApiException.class,
                    () -> service.claimResume(1L, "reply", user, List.of(decision(true))));
            assertThrows(ApiException.class,
                    () -> service.resolveByReplyId(1L, "reply", List.of(decision(true)), user));
        }
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM sys_ai_agent_resume_claim", Integer.class));
    }

    /** 存量表模式列升级可重入，历史决议仍按 once 回显。 */
    @Test
    void migratesExistingApprovalModeIdempotently() {
        insert("legacy", "APPROVED", System.currentTimeMillis() + 60_000);
        jdbc.execute("ALTER TABLE sys_ai_agent_approval DROP COLUMN decision_mode");
        var migrator = new SysAiAgentRunSchemaMigrator(jdbc.getDataSource());
        migrator.run(null);
        migrator.run(null);
        assertEquals("once", service.find("legacy").decisionMode());
        assertEquals("once", service.resumeDecisionSnapshot(1L, "legacy", "owner")
                .decisions().getFirst().getMode());
    }

    /** 规划修改反馈仍携带明确拒绝决议，并经过持久化的一次性声明。 */
    @Test
    void feedbackDecisionStillRequiresOneTimeClaim() {
        insert("plan", "PENDING", System.currentTimeMillis() + 60_000);
        var decisions = service.parseResumeDecisions(List.of(java.util.Map.of(
                "toolCallId", "tool", "confirmed", false)));
        service.resolveByReplyId(1L, "plan", decisions, "owner");
        var snapshot = service.resumeDecisionSnapshot(1L, "plan", "owner");
        assertFalse(snapshot.decisions().getFirst().isConfirmed());
        String hash = service.claimResume(1L, "plan", "owner", snapshot.decisions());
        assertTrue(service.startResume(1L, "plan", "owner", hash));
        assertFalse(service.startResume(1L, "plan", "owner", hash));
    }

    /** 后一条写入失败时，前一条决议及其广播均不能先行生效。 */
    @Test
    void databaseFailureRollsBackEntireBatch() {
        insert("first", "PENDING", System.currentTimeMillis() + 60_000);
        insert("second", "PENDING", System.currentTimeMillis() + 60_000);
        jdbc.update("UPDATE sys_ai_agent_approval SET reply_id='batch', tool_call_id='a' "
                + "WHERE sys_ai_approval_id='first'");
        jdbc.update("UPDATE sys_ai_agent_approval SET reply_id='batch', tool_call_id='b' "
                + "WHERE sys_ai_approval_id='second'");
        jdbc.execute("ALTER TABLE sys_ai_agent_approval ADD CONSTRAINT reject_second "
                + "CHECK (tool_call_id <> 'b' OR status <> 'APPROVED')");
        var first = decision(true);
        first.setToolCallId("a");
        var second = decision(true);
        second.setToolCallId("b");
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> service.resolveByReplyId(1L, "batch", List.of(first, second), "owner"));
        assertEquals("PENDING", service.find("first").status());
        assertEquals("PENDING", service.find("second").status());
    }

    /** 两个独立服务同时竞争数据库 claim，实际启动计数只能为一。 */
    @Test
    void concurrentInstancesStartOnlyOnce() throws Exception {
        String hash = service.claimResume(1L, "concurrent", "owner", List.of(decision(true)));
        var second = new AgentApprovalService(jdbc, new AiSessionEventBroadcaster(new ObjectMapper()),
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource.DataSourceTransactionManager(jdbc.getDataSource())));
        try (var executor = new java.util.concurrent.ThreadPoolExecutor(
                2, 2, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>())) {
            var barrier = new java.util.concurrent.CyclicBarrier(2);
            List<Callable<Boolean>> tasks = List.of(
                    () -> { barrier.await(); return service.startResume(1L, "concurrent", "owner", hash); },
                    () -> { barrier.await(); return second.startResume(1L, "concurrent", "owner", hash); });
            int started = 0;
            for (var result : executor.invokeAll(tasks)) {
                if (result.get()) {
                    started++;
                }
            }
            assertEquals(1, started);
        }
        service.finishResume(1L, "concurrent", "owner", hash, true, null);
        assertThrows(ApiException.class,
                () -> second.claimResume(1L, "concurrent", "owner", List.of(decision(true))));
    }

    /** 相反的整组决议并发提交，跨连接行锁保证最终没有混合批次。 */
    @Test
    void competingBatchesCannotLeaveMixedDecisions() throws Exception {
        insert("first", "PENDING", System.currentTimeMillis() + 60_000);
        insert("second", "PENDING", System.currentTimeMillis() + 60_000);
        jdbc.update("UPDATE sys_ai_agent_approval SET reply_id='batch', tool_call_id='a' "
                + "WHERE sys_ai_approval_id='first'");
        jdbc.update("UPDATE sys_ai_agent_approval SET reply_id='batch', tool_call_id='b' "
                + "WHERE sys_ai_approval_id='second'");
        var secondInstance = new AgentApprovalService(jdbc, new AiSessionEventBroadcaster(new ObjectMapper()),
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource.DataSourceTransactionManager(jdbc.getDataSource())));
        var approved = service.parseResumeDecisions(List.of(
                java.util.Map.of("toolCallId", "a", "confirmed", true),
                java.util.Map.of("toolCallId", "b", "confirmed", true)));
        var rejected = service.parseResumeDecisions(List.of(
                java.util.Map.of("toolCallId", "b", "confirmed", false),
                java.util.Map.of("toolCallId", "a", "confirmed", false)));
        try (var executor = new java.util.concurrent.ThreadPoolExecutor(
                2, 2, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>())) {
            var barrier = new java.util.concurrent.CyclicBarrier(2);
            List<Callable<Boolean>> tasks = List.of(
                    () -> {
                        barrier.await();
                        try { service.resolveByReplyId(1L, "batch", approved, "owner"); return true; }
                        catch (ApiException conflict) { return false; }
                    },
                    () -> {
                        barrier.await();
                        try { secondInstance.resolveByReplyId(1L, "batch", rejected, "owner"); return true; }
                        catch (ApiException conflict) { return false; }
                    });
            int winners = 0;
            for (var result : executor.invokeAll(tasks)) {
                if (result.get()) {
                    winners++;
                }
            }
            assertEquals(1, winners);
        }
        assertEquals(service.find("first").status(), service.find("second").status());
    }

    /**
     * 插入一条真实审批记录。
     * @param id 审批及回复标识
     * @param status 当前状态
     * @param expiry 过期时间
     */
    private void insert(String id, String status, long expiry) {
        jdbc.update("INSERT INTO sys_ai_agent_approval (sys_ai_approval_id, sys_ai_session_id, session_uid, "
                        + "sys_user_id, reply_id, tool_call_id, status, expire_at, created_at) VALUES (?,1,'session',"
                        + "'owner',?,'tool',?,?,?)", id, id, status, expiry, System.currentTimeMillis());
    }

    /**
     * 构造真实的确认决策值。
     * @param approved 是否批准
     * @return 决策
     */
    private ConfirmationDecision decision(boolean approved) {
        ConfirmationDecision decision = new ConfirmationDecision();
        decision.setToolCallId("tool");
        decision.setConfirmed(approved);
        return decision;
    }
}
