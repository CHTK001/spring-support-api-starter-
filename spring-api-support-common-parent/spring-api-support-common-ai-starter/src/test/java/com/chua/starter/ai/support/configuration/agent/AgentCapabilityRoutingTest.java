package com.chua.starter.ai.support.configuration.agent;

import com.chua.common.support.ai.agent.Agent;
import com.chua.common.support.ai.agent.AgentMode;
import com.chua.starter.ai.support.configuration.runtime.AgentProviderFactory;
import com.chua.starter.ai.support.service.SysAiGlobalSettingService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 能力路由：真实 SPI 目录 + 真实 {@link AgentProviderFactory}，只桩掉全局设置。
 *
 * <p>覆盖显式选择拒绝、自动模式选兼容实现、未知能力拒绝与显式兼容保留。</p>
 *
 * @author CH
 */
class AgentCapabilityRoutingTest {

    private final AgentProviderFactory factory = new AgentProviderFactory(settingsService());

    @Test
    void catalogContainsRegisteredRuntimes() {
        List<Map<String, Object>> catalog = factory.providers();
        assertFalse(catalog.isEmpty());
        assertNotNull(row(catalog, "codex-cli"));
        assertNotNull(row(catalog, "agentscope"));
    }

    @Test
    void autoModePicksRuntimeWithMemory() {
        Map<String, Object> memoryRow = firstAvailableWith(factory.providers(), "memory");
        assumeTrue(memoryRow != null, "本机没有声明 memory 的实现");
        Agent agent = factory.createAgent(null, Set.of("memory"), false);
        try {
            assertTrue(agent.supportedFeatures().contains("memory"));
        } finally {
            agent.close();
        }
    }

    @Test
    void autoModeRejectsUnknownCapability() {
        assertThrows(IllegalArgumentException.class,
                () -> factory.createAgent(null, Set.of("no-such-feature"), false));
    }

    @Test
    void explicitRuntimeKeptWhenCapabilityMatches() {
        Map<String, Object> codex = row(factory.providers(), "codex-cli");
        assumeTrue(codex != null && Boolean.TRUE.equals(codex.get("available")), "codex-cli 本机不可用");
        Agent agent = factory.createAgent("codex-cli", Set.of("mode:SINGLE"), false);
        try {
            assertEquals("CodexCliAgent", agent.getClass().getSimpleName());
            assertTrue(agent.supportedFeatures().contains("mode:SINGLE"));
        } finally {
            agent.close();
        }
    }

    @Test
    void explicitRuntimeRejectedWhenCapabilityMissing() {
        Map<String, Object> codex = row(factory.providers(), "codex-cli");
        assumeTrue(codex != null && Boolean.TRUE.equals(codex.get("available")), "codex-cli 本机不可用");
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> factory.createAgent("codex-cli", Set.of("mode:ROUTER"), false));
        assertTrue(failure.getMessage().contains("不满足所需能力"));
    }

    @Test
    void fallbackAllowedSwitchesToCompatibleRuntime() {
        Map<String, Object> codex = row(factory.providers(), "codex-cli");
        assumeTrue(codex != null && Boolean.TRUE.equals(codex.get("available")), "codex-cli 本机不可用");
        Agent agent = factory.createAgent("codex-cli", Set.of("mode:ROUTER"), true);
        try {
            assertTrue(agent.supportedFeatures().contains("mode:ROUTER"));
        } finally {
            agent.close();
        }
    }

    @Test
    void profileRequirementsMergeRoleCapabilities() {
        AgentRuntimeProfile profile = new AgentRuntimeProfile("agent", AgentRuntimeProfile.CapabilitySwitch.ON,
                List.of("s1"), AgentRuntimeProfile.CapabilitySwitch.INHERIT, List.of("skill-a"),
                true, true, 0, 100L);
        Set<String> required = profile.requiredFeatures(AgentMode.PLAN_AND_EXECUTE, true);
        assertTrue(required.contains("mode:PLAN_AND_EXECUTE"));
        assertTrue(required.contains("mcp"));
        assertTrue(required.contains("skills"));
        assertTrue(required.contains("planning"));
        assertTrue(required.contains("budget"));
        assertFalse(required.contains("memory"));
    }

    private static Map<String, Object> row(List<Map<String, Object>> catalog, String id) {
        for (Map<String, Object> row : catalog) {
            if (id.equalsIgnoreCase(String.valueOf(row.get("id")))) {
                return row;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> firstAvailableWith(List<Map<String, Object>> catalog, String feature) {
        for (Map<String, Object> row : catalog) {
            if (Boolean.TRUE.equals(row.get("available"))
                    && row.get("features") instanceof List<?> features && features.contains(feature)) {
                return row;
            }
        }
        return null;
    }

    private static SysAiGlobalSettingService settingsService() {
        InvocationHandler handler = (proxy, method, args) -> {
            Class<?> type = method.getReturnType();
            if (Optional.class.equals(type)) {
                return Optional.empty();
            }
            if (List.class.equals(type)) {
                return new ArrayList<>();
            }
            if (Map.class.equals(type)) {
                return new LinkedHashMap<>();
            }
            if (boolean.class.equals(type)) {
                return args != null && args.length > 2 ? args[2] : Boolean.FALSE;
            }
            if (long.class.equals(type)) {
                return 0L;
            }
            if (double.class.equals(type)) {
                return 0D;
            }
            if (type.isPrimitive() && !void.class.equals(type)) {
                return 0;
            }
            return null;
        };
        return (SysAiGlobalSettingService) Proxy.newProxyInstance(
                AgentCapabilityRoutingTest.class.getClassLoader(),
                new Class<?>[]{SysAiGlobalSettingService.class}, handler);
    }
}
