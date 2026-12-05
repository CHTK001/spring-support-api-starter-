package com.chua.starter.ai.support.configuration.agent;

import com.chua.common.support.ai.agent.AgentDefinition;
import com.chua.common.support.ai.agent.AgentMode;
import com.chua.common.support.ai.agent.AgentResponse;
import com.chua.common.support.ai.agent.AgentStreamEvent;
import com.chua.common.support.ai.agent.RouterAgent;
import com.chua.common.support.ai.chat.ChatClient;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link RouterAgent} 的纯本地用例：用假 ChatClient 验证链式传递与快速失败，不调用模型。
 *
 * <p>{@link ChatClient} 只有 {@code chatSync} 一个抽象方法，其余均为默认实现，
 * 因此假客户端只需记录收到的 prompt 并返回固定文本。</p>
 *
 * @author CH
 */
class RouterAgentTest {

    /**
     * 链式顺序：第 1 步收到原始输入，第 2 步收到第 1 步输出，最终返回最后一步输出。
     */
    @Test
    void chainPassesPreviousOutputToNextAndReturnsLast() {
        List<String> plannerSeen = new ArrayList<>();
        List<String> coderSeen = new ArrayList<>();

        try (RouterAgent router = RouterAgent.create()
                .agent(definition("planner", "规划者", fake("PLAN", plannerSeen)))
                .agent(definition("coder", "编码者", fake("CODE", coderSeen)))) {

            AgentResponse response = router.run("TASK");

            assertEquals(List.of("TASK"), plannerSeen, "第一个子 Agent 应收到原始输入");
            assertEquals(List.of("PLAN"), coderSeen, "第二个子 Agent 应收到前一步输出");
            assertEquals("CODE", response.getOutput(), "链式结果应取最后一步输出");
        }
    }

    /**
     * 定义未绑定客户端时立即报错，不进入执行。
     */
    @Test
    void definitionWithoutClientFailsFast() {
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> RouterAgent.create().agent(AgentDefinition.builder().id("no-client").build()));

        assertTrue(failure.getMessage().contains("chatClient"), failure.getMessage());
    }

    /**
     * 空链路直接报错，不返回空成功。
     */
    @Test
    void emptyChainFailsFast() {
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> RouterAgent.create().run("TASK"));

        assertTrue(failure.getMessage().contains("至少需要一个子 Agent"), failure.getMessage());
    }

    /**
     * 只接受链式 PIPELINE，并行模式明确拒绝。
     */
    @Test
    void nonPipelineModeIsRejected() {
        assertThrows(UnsupportedOperationException.class,
                () -> RouterAgent.create().mode(AgentMode.FAN_OUT));
    }

    /**
     * 流式链式：同样按序传递前一步输出，并以最后一步输出作为 COMPLETE 正文。
     */
    @Test
    void streamChainPassesPreviousOutputToNextAndCompletesWithLast() {
        List<String> plannerSeen = new ArrayList<>();
        List<String> coderSeen = new ArrayList<>();

        try (RouterAgent router = RouterAgent.create()
                .agent(definition("planner", "规划者", fake("PLAN", plannerSeen)))
                .agent(definition("coder", "编码者", fake("CODE", coderSeen)))) {

            List<AgentStreamEvent> events = router.runStream("TASK")
                    .collectList()
                    .block(Duration.ofSeconds(10));

            assertNotNull(events, "流式事件不应为空");
            assertEquals(List.of("TASK"), plannerSeen, "流式下第一个子 Agent 应收到原始输入");
            assertEquals(List.of("PLAN"), coderSeen, "流式下第二个子 Agent 应收到前一步输出");
            assertTrue(events.stream().anyMatch(event -> event.getType() == AgentStreamEvent.Type.REASONING_DELTA
                    && "CODE".equals(event.getDelta())), "最终正文应为最后一步输出");
            AgentStreamEvent complete = events.stream()
                    .filter(event -> event.getType() == AgentStreamEvent.Type.COMPLETE)
                    .reduce((first, second) -> second)
                    .orElseThrow();
            assertEquals("CODE", complete.getToolOutput(), "COMPLETE 应携带最后一步输出");
        }
    }

    /**
     * 链式每一步把 definition.instruction 作为 system 注入，且 prompt 按序传递。
     */
    @Test
    void chainInjectsInstructionAndPassesPromptInOrder() {
        RecordingClient a = new RecordingClient("A1");
        RecordingClient b = new RecordingClient("A1 B2");

        try (RouterAgent router = RouterAgent.create()
                .agent(definition("a", "A", "系统A：只输出 A1", a))
                .agent(definition("b", "B", "系统B：回显输入并追加 B2", b))) {

            AgentResponse response = router.run("TASK");

            assertEquals(List.of("TASK"), a.prompts, "A 应收到原始输入");
            assertEquals(List.of("系统A：只输出 A1"), a.systems, "A 的 instruction 应作为 system 注入");
            assertEquals(List.of("A1"), b.prompts, "B 应收到 A 的输出");
            assertEquals(List.of("系统B：回显输入并追加 B2"), b.systems, "B 的 instruction 应作为 system 注入");
            assertEquals("A1 B2", response.getOutput(), "最终输出应为最后一步的返回");
        }
    }

    private static AgentDefinition definition(String id, String name, ChatClient client) {
        return AgentDefinition.builder()
                .id(id)
                .name(name)
                .description(name)
                .instruction(name)
                .chatClient(client)
                .build();
    }

    private static AgentDefinition definition(String id, String name, String instruction, ChatClient client) {
        return AgentDefinition.builder()
                .id(id)
                .name(name)
                .description(name)
                .instruction(instruction)
                .chatClient(client)
                .build();
    }

    /** 记录 system() 与 chatSync() 的假客户端。 */
    private static final class RecordingClient implements ChatClient {
        private final String reply;
        private final List<String> prompts = new ArrayList<>();
        private final List<String> systems = new ArrayList<>();

        private RecordingClient(String reply) {
            this.reply = reply;
        }

        @Override
        public ChatClient system(String system) {
            systems.add(system);
            return this;
        }

        @Override
        public String chatSync(String prompt) {
            prompts.add(prompt);
            return reply;
        }
    }

    private static ChatClient fake(String reply, List<String> seen) {
        return prompt -> {
            seen.add(prompt);
            return reply;
        };
    }
}
