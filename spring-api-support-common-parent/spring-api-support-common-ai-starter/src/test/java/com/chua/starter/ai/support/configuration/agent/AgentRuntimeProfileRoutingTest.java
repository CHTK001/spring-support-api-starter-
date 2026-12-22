package com.chua.starter.ai.support.configuration.agent;

import com.chua.common.support.ai.agent.Agent;
import com.chua.common.support.ai.agent.AgentMode;
import com.chua.common.support.ai.agent.AgentRouter;
import com.chua.common.support.ai.agent.AgentRuntimeStateProvider;
import com.chua.common.support.ai.agent.CapabilityAgentRouter;
import com.chua.starter.ai.capability.agent.AgentExecutionSettings;
import com.chua.starter.ai.capability.agent.AgentRuntimeProfile;
import com.chua.starter.ai.support.manage.store.SysAiAgent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证记忆及执行上限在创建运行时前已纳入能力路由。
 *
 * @author CH
 */
class AgentRuntimeProfileRoutingTest {

    /** 会话预算在路由之前进入档案，不能选中不支持熔断的 CLI 后再忽略预算。 */
    @Test
    void effectiveSessionBudgetParticipatesInRouting() {
        AgentRuntimeProfile profile = AgentRuntimeProfile.DEFAULT.withMaxTotalTokens(500L);
        Set<String> required = profile.requiredFeatures(AgentMode.SINGLE, false);
        assertTrue(profile.requiresAgent(false));
        assertTrue(required.contains("budget"));
        List<AgentRouter.Candidate> candidates = List.of(
                new AgentRouter.Candidate("native-session", true, Set.of("mode:SINGLE", "native-session")),
                new AgentRouter.Candidate("budget-aware", true, Set.of("mode:SINGLE", "budget")));
        CapabilityAgentRouter router = new CapabilityAgentRouter();
        assertEquals("budget-aware", router.select("native-session", required, candidates, true));
        assertNull(router.select("native-session", required, candidates, false));
    }

    /** 显式不设会话预算时清除基线要求，不改变其他执行配置。 */
    @Test
    void effectiveBudgetOverridePreservesConfigurationAndRejectsNegativeValues() {
        AgentRuntimeProfile configured = new AgentRuntimeProfile("configured",
                AgentRuntimeProfile.CapabilitySwitch.ON, List.of("mcp-one"),
                AgentRuntimeProfile.CapabilitySwitch.OFF, List.of("skill-one"), false, true, 4, 100L,
                AgentExecutionSettings.from(Map.of("runtime_provider", "agentscope")));
        AgentRuntimeProfile unlimited = configured.withMaxTotalTokens(0L);
        assertEquals(0L, unlimited.maxTotalTokens());
        assertFalse(unlimited.requiredFeatures(AgentMode.SINGLE, true).contains("budget"));
        assertEquals(configured, unlimited.withMaxTotalTokens(100L));
        assertEquals(Long.MAX_VALUE, configured.withMaxTotalTokens(Long.MAX_VALUE).maxTotalTokens());
        assertThrows(IllegalArgumentException.class, () -> configured.withMaxTotalTokens(-1L));
    }

    /** 默认记忆允许 CLI 等运行时使用自己的原生会话，不额外限制实现。 */
    @Test
    void defaultMemoryDoesNotRequireHostMemoryControl() {
        assertFalse(AgentRuntimeProfile.DEFAULT.requiredFeatures(AgentMode.SINGLE, false).contains("memory"));
    }

    /** 显式关闭记忆必须在路由阶段避开无法关闭原生会话的实现。 */
    @Test
    void disabledMemoryRoutesToAnImplementationWithMemoryControl() {
        SysAiAgent record = new SysAiAgent();
        record.setStrategy(Map.of("memory", false));
        AgentRuntimeProfile profile = AgentRuntimeProfiles.fromManaged(record);
        Set<String> required = profile.requiredFeatures(AgentMode.SINGLE, false);
        assertTrue(required.contains("memory"));
        List<AgentRouter.Candidate> candidates = List.of(
                new AgentRouter.Candidate("native-session", true, Set.of("mode:SINGLE", "native-session")),
                new AgentRouter.Candidate("controlled-memory", true, Set.of("mode:SINGLE", "memory")));
        CapabilityAgentRouter router = new CapabilityAgentRouter();
        assertEquals("controlled-memory", router.select("native-session", required, candidates, true));
        assertNull(router.select("native-session", required, candidates, false));
    }

    /** 显式关闭记忆仍须与 MCP、技能、决策等已有能力要求合并。 */
    @Test
    void memoryControlKeepsOtherRequiredCapabilities() {
        AgentRuntimeProfile profile = new AgentRuntimeProfile(null,
                AgentRuntimeProfile.CapabilitySwitch.ON, List.of("mcp-one"),
                AgentRuntimeProfile.CapabilitySwitch.OFF, List.of("skill-one"), false, true, 0, 100L,
                AgentExecutionSettings.from(Map.of("decision", Map.of(
                        "enabled", true, "provider_id", "decision-channel", "decision_tool", true))));
        assertTrue(profile.requiredFeatures(AgentMode.SINGLE, true).containsAll(Set.of(
                "mode:SINGLE", "memory", "mcp", "skills", "planning", "budget", "decision-risk", "decision-tool")));
    }

    /** 工具循环上限必须避开不接受平台工具轮数的原生 CLI。 */
    @Test
    void toolIterationsRequireExplicitRuntimeSupport() {
        AgentRuntimeProfile profile = new AgentRuntimeProfile(null,
                AgentRuntimeProfile.CapabilitySwitch.OFF, List.of(),
                AgentRuntimeProfile.CapabilitySwitch.OFF, List.of(), true, false, 4, 0L);
        Set<String> required = profile.requiredFeatures(AgentMode.SINGLE, false);
        assertTrue(required.contains("tool-iterations"));
        assertFalse(AgentRuntimeProfile.DEFAULT.requiredFeatures(AgentMode.SINGLE, false).contains("tool-iterations"));
        List<AgentRouter.Candidate> candidates = List.of(
                new AgentRouter.Candidate("native-session", true, Set.of("mode:SINGLE", "native-read-only")),
                new AgentRouter.Candidate("step-control", true, Set.of("mode:SINGLE", "tool-iterations")));
        assertEquals("step-control", new CapabilityAgentRouter().select("native-session", required, candidates, true));
        assertNull(new CapabilityAgentRouter().select("native-session", required, candidates, false));
    }

    /** 支持规划不等于支持平台规划任务数上限。 */
    @Test
    void planningTaskLimitIsDistinctFromPlanningSupport() {
        AgentExecutionSettings settings = AgentExecutionSettings.from(Map.of("plan_max_task", 3));
        Set<String> required = settings.requiredFeatures(AgentMode.SINGLE).keySet();
        assertTrue(required.containsAll(Set.of("planning", "plan-task-limit")));
        List<AgentRouter.Candidate> candidates = List.of(
                new AgentRouter.Candidate("native-planning", true, Set.of("mode:SINGLE", "planning")),
                new AgentRouter.Candidate("bounded-planning", true,
                        Set.of("mode:SINGLE", "planning", "plan-task-limit")));
        assertEquals("bounded-planning", new CapabilityAgentRouter().select("native-planning", required, candidates, true));
        assertNull(new CapabilityAgentRouter().select("native-planning", required, candidates, false));
        assertFalse(AgentExecutionSettings.DEFAULT.requiredFeatures(AgentMode.SINGLE).containsKey("plan-task-limit"));
    }

    /** 检查真实 SPI 实现的声明，避免只验证候选投影而漏掉引擎目录。 */
    @Test
    void installedEnginesAdvertiseOnlyTheExecutionLimitsTheyImplement() {
        for (String provider : List.of("agentscope", "langchain4j", "opencode-server")) {
            try (Agent agent = Agent.create(provider)) {
                assertNotNull(agent, provider);
                Set<String> features = agent.supportedFeatures();
                assertTrue(features.contains("plan-task-limit"), provider);
                assertTrue(features.contains("tool-iterations"), provider);
                assertTrue(features.contains("mode:PIPELINE"), provider);
                assertTrue(features.contains("mode:FAN_OUT"), provider);
                assertTrue(features.contains("runtime-state"), provider);
                if ("opencode-server".equals(provider)) {
                    assertTrue(features.contains("memory"), "opencode-server 必须声明 memory");
                    assertTrue(features.contains("retry"), "opencode-server 必须声明 retry");
                }
                AgentExecutionSettings boundedPlan = AgentExecutionSettings.from(Map.of("plan_max_task", 3));
                assertDoesNotThrow(() -> boundedPlan.validateCapabilities(agent, AgentMode.SINGLE), provider);
            }
        }
    }

    /**
     * 行为级验证：注入 provider 后 workspace 落到租约目录，关闭时释放租约。
     *
     * <p>只走配置与状态解析，不发起模型调用；workspace 解析是私有实现细节，
     * 用反射读取以避免为测试新增生产 API。</p>
     *
     * @throws Exception 反射或临时目录操作失败
     */
    @Test
    void runtimeStateProviderScopesWorkspaceAndReleasesLeaseOnClose() throws Exception {
        Path lease = Files.createTempDirectory("lc4j-runtime-state-");
        AtomicInteger opened = new AtomicInteger();
        AtomicInteger closed = new AtomicInteger();
        AgentRuntimeStateProvider provider = namespace -> {
            opened.incrementAndGet();
            return new AgentRuntimeStateProvider.State() {
                @Override
                public Path directory() {
                    return lease;
                }

                @Override
                public String loadSessionId() {
                    return null;
                }

                @Override
                public void saveSessionId(String sessionId) {
                }

                @Override
                public void close() {
                    closed.incrementAndGet();
                }
            };
        };
        Agent agent = Agent.create("langchain4j");
        assertNotNull(agent, "langchain4j");
        try {
            agent.runtimeStateProvider(provider);
            assertEquals(lease.toString(), resolveWorkspace(agent), "workspace 应落到租约目录");
            assertEquals(lease.toString(), resolveWorkspace(agent), "重复解析应命中同一租约");
            assertEquals(1, opened.get(), "同一身份只应打开一次租约");
            agent.close();
            assertEquals(1, closed.get(), "close 应释放租约");
        } finally {
            if (closed.get() == 0) {
                agent.close();
            }
            Files.deleteIfExists(lease);
        }
    }

    /** 读取私有 workspace 解析结果。 */
    private static String resolveWorkspace(Agent agent) throws Exception {
        Method method = agent.getClass().getDeclaredMethod("resolveWorkspace");
        method.setAccessible(true);
        return (String) method.invoke(agent);
    }
}
