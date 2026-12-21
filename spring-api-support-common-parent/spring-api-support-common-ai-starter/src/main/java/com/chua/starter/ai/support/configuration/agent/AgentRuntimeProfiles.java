package com.chua.starter.ai.support.configuration.agent;

import com.chua.starter.ai.capability.agent.AgentExecutionSettings;
import com.chua.starter.ai.capability.agent.AgentRuntimeProfile;
import com.chua.starter.ai.capability.setting.provider.AgentGlobalSettingProvider;
import com.chua.starter.ai.support.manage.store.SysAiAgent;
import com.chua.starter.ai.support.service.SysAiGlobalSettingService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * API 侧对 {@link AgentRuntimeProfile} 的适配工厂：把托管实体与全局设置转换为能力侧档案快照。
 *
 * @author CH
 * @since 4.0.0.71
 */
public final class AgentRuntimeProfiles {

    private AgentRuntimeProfiles() {
    }

    public static AgentRuntimeProfile fromManaged(SysAiAgent agent) {
        if (agent == null) {
            return AgentRuntimeProfile.DEFAULT;
        }
        Map<String, Object> strategy = agent.getStrategy() == null ? Map.of() : agent.getStrategy();
        Object mcpMode = strategy.containsKey("mcp_mode") ? strategy.get("mcp_mode") : strategy.get("mcp");
        return new AgentRuntimeProfile(agent.getName(),
                managedSwitch(mcpMode, "mcp_mode"), agent.getMcpIds(),
                managedSwitch(strategy.get("sub_agent_mode"), "sub_agent_mode"), agent.getSkillIds(),
                managedBoolean(strategy.get("memory"), "memory", true),
                managedBoolean(strategy.get("planning"), "planning", false),
                iterations(strategy),
                strategy.get("max_total_tokens") != null ? number(strategy, "max_total_tokens", 0L)
                        : number(strategy, "max_tokens", 0L), AgentExecutionSettings.from(strategy));
    }

    public static AgentRuntimeProfile resolve(SysAiGlobalSettingService settings) {
        if (settings == null) {
            return AgentRuntimeProfile.DEFAULT;
        }
        return new AgentRuntimeProfile(
                text(settings, AgentGlobalSettingProvider.FIELD_AGENT_NAME),
                AgentRuntimeProfile.CapabilitySwitch.parse(text(settings, AgentGlobalSettingProvider.FIELD_MCP_MODE)),
                list(settings, AgentGlobalSettingProvider.FIELD_MCP_SERVERS),
                AgentRuntimeProfile.CapabilitySwitch.parse(text(settings, AgentGlobalSettingProvider.FIELD_SUB_AGENT_MODE)),
                list(settings, AgentGlobalSettingProvider.FIELD_DEFAULT_SKILLS),
                bool(settings, AgentGlobalSettingProvider.FIELD_MEMORY, true),
                bool(settings, AgentGlobalSettingProvider.FIELD_PLANNING, false),
                integer(settings, AgentGlobalSettingProvider.FIELD_MAX_TOOL_ITERATIONS, 0),
                longInteger(settings, AgentGlobalSettingProvider.FIELD_MAX_TOTAL_TOKENS, 0L));
    }

    private static int iterations(Map<String, Object> strategy) {
        long value = number(strategy, "max_tool_iterations", 0L);
        if (value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("max_tool_iterations 超出 int 范围");
        }
        return (int) value;
    }

    private static AgentRuntimeProfile.CapabilitySwitch managedSwitch(Object raw, String key) {
        if (raw == null) {
            return AgentRuntimeProfile.CapabilitySwitch.INHERIT;
        }
        if (!(raw instanceof String) && !(raw instanceof Boolean)) {
            throw new IllegalArgumentException(key + " 必须为 on / off / inherit");
        }
        String text = raw.toString().trim().toLowerCase(Locale.ROOT);
        if ("inherit".equals(text)) {
            return AgentRuntimeProfile.CapabilitySwitch.INHERIT;
        }
        if ("on".equals(text) || "true".equals(text)) {
            return AgentRuntimeProfile.CapabilitySwitch.ON;
        }
        if ("off".equals(text) || "false".equals(text)) {
            return AgentRuntimeProfile.CapabilitySwitch.OFF;
        }
        throw new IllegalArgumentException(key + " 必须为 on / off / inherit");
    }

    private static boolean managedBoolean(Object raw, String key, boolean fallback) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Boolean value) {
            return value;
        }
        if (raw instanceof String text) {
            if ("true".equalsIgnoreCase(text.trim())) {
                return true;
            }
            if ("false".equalsIgnoreCase(text.trim())) {
                return false;
            }
        }
        throw new IllegalArgumentException(key + " 必须为布尔值");
    }

    private static long number(Map<String, Object> strategy, String key, long fallback) {
        Object raw = strategy.get(key);
        if (raw == null) {
            return fallback;
        }
        try {
            if (!(raw instanceof Number) && !(raw instanceof String)) {
                throw new NumberFormatException();
            }
            long result = new java.math.BigDecimal(raw.toString()).longValueExact();
            if (result < 0) {
                throw new NumberFormatException();
            }
            return result;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(key + " 必须为 Long 范围内的非负整数", e);
        }
    }

    private static String text(SysAiGlobalSettingService settings, String field) {
        try {
            String value = settings.getValue(AgentGlobalSettingProvider.GROUP, field).orElse(null);
            return value == null || value.isBlank() ? null : value.trim();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static List<String> list(SysAiGlobalSettingService settings, String field) {
        String raw = text(settings, field);
        if (raw == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String part : raw.split(",")) {
            String value = part.trim();
            if (!value.isEmpty() && !result.contains(value)) {
                result.add(value);
            }
        }
        return result;
    }

    private static boolean bool(SysAiGlobalSettingService settings, String field, boolean defaultValue) {
        String raw = text(settings, field);
        if (raw == null) {
            return defaultValue;
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        if ("true".equals(lower) || "1".equals(lower) || "yes".equals(lower)) {
            return true;
        }
        if ("false".equals(lower) || "0".equals(lower) || "no".equals(lower)) {
            return false;
        }
        return defaultValue;
    }

    private static int integer(SysAiGlobalSettingService settings, String field, int defaultValue) {
        String raw = text(settings, field);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static long longInteger(SysAiGlobalSettingService settings, String field, long defaultValue) {
        String raw = text(settings, field);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
