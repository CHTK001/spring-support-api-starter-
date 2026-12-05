package com.chua.starter.ai.support.configuration.agent;

import com.chua.common.support.ai.agent.AgentRoutingTrace;
import com.chua.common.support.ai.agent.AgentStreamEvent;
import com.chua.common.support.ai.agent.AgentTrace;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link AgentRoutingTrace} 的纯本地用例：从 {@code agent_spawn} 的参数 trace 片段解析 agent_id。
 *
 * @author CH
 */
class AgentRoutingTraceTest {

    /**
     * 参数分片下发时仍能拼出完整 agent_id。
     */
    @Test
    void extractsAgentIdFromSpawnArgumentFragments() {
        List<AgentStreamEvent> events = List.of(
                AgentStreamEvent.trace(AgentTrace.of(
                        AgentTrace.KIND_TOOL_ARGS, "leader", AgentRoutingTrace.SPAWN_TOOL,
                        "{\"agent_id\":\"qa-")),
                AgentStreamEvent.trace(AgentTrace.of(
                        AgentTrace.KIND_TOOL_ARGS, "leader", AgentRoutingTrace.SPAWN_TOOL,
                        "agent\",\"task\":\"1+1\"}")));

        assertEquals("qa-agent", AgentRoutingTrace.selectedAgent(events));
    }

    /**
     * 非 agent_spawn 工具、空事件与 null 输入都返回 null。
     */
    @Test
    void ignoresOtherToolsAndEmptyEvents() {
        List<AgentStreamEvent> events = List.of(
                AgentStreamEvent.trace(AgentTrace.of(
                        AgentTrace.KIND_TOOL_ARGS, "leader", "web_search", "{\"agent_id\":\"x\"}")));

        assertNull(AgentRoutingTrace.selectedAgent(events));
        assertNull(AgentRoutingTrace.selectedAgent(List.of()));
        assertNull(AgentRoutingTrace.selectedAgent(null));
    }
}
