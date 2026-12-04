package com.chua.starter.ai.support.configuration.agent.example;

import com.chua.common.support.ai.agent.Agent;
import com.chua.common.support.ai.agent.AgentDefinition;
import com.chua.common.support.ai.agent.AgentMode;
import com.chua.common.support.ai.agent.AgentResponse;
import com.chua.common.support.ai.chat.ChatClient;

/**
 * 主从模式示例一：Agent 自身的「一主多从」。
 *
 * <p>主从发生在<b>同一个 Agent 实例内部</b>：主 Agent 持有路由表（system prompt 中注入子 Agent
 * 说明），由主模型判断该把任务交给哪个子 Agent。每个子 Agent 的模型直接写在
 * {@link AgentDefinition#chatClient(ChatClient)} 上，注册时自动按 id 绑定，
 * 不再需要额外的 {@code agent.chatClient(id, client)}。</p>
 *
 * <p>前置条件：</p>
 * <ul>
 *   <li>子 Agent 定义必须通过 {@code chatClient(..)} 绑定客户端，否则路由到该子 Agent
 *       时没有可用模型；</li>
 *   <li>{@link AgentMode#ROUTER} 只由主模型选一次子 Agent；需要多步协作时改用
 *       {@link AgentMode#AUTO}，或使用链式的 {@link RouterAgent}（见
 *       {@link MultiAgentMasterSlaveExample}）。</li>
 * </ul>
 *
 * <p>本类名以 {@code Example} 结尾，不匹配 surefire 的 {@code *Test / *Tests / *Probe} 规则，
 * 因此只参与编译、不会被测试执行。</p>
 *
 * @author CH
 */
public final class SingleAgentMasterSlaveExample {

    private SingleAgentMasterSlaveExample() {
    }

    /**
     * 主 Agent 路由到两个子 Agent，返回最终输出。
     *
     * @param master 主 Agent 的对话客户端（负责选人）
     * @param dev    开发子 Agent 的对话客户端
     * @param qa     测试子 Agent 的对话客户端
     * @return 最终输出
     */
    public static String run(ChatClient master, ChatClient dev, ChatClient qa) {
        // agentscope 为全能力实现；也可换 "langchain4j"（进程内）或 "opencode-server"（HTTP + SSE）
        try (Agent agent = Agent.create("agentscope")) {
            agent.definition(AgentDefinition.builder()
                    .id("leader")
                    .name("总控")
                    .description("负责理解需求并选择执行者")
                    .leader(true)
                    .build());
            agent.chatClient(master);
            agent.mode(AgentMode.ROUTER);
            agent.subAgent(AgentDefinition.builder()
                    .id("dev-agent")
                    .name("开发助手")
                    .description("负责写实现代码")
                    .instruction("你是资深 Java 工程师，只输出代码与必要说明。")
                    .chatClient(dev)
                    .build());
            agent.subAgent(AgentDefinition.builder()
                    .id("qa-agent")
                    .name("测试助手")
                    .description("负责补单元测试")
                    .instruction("你是测试工程师，为给定代码补 JUnit 5 用例，覆盖边界条件。")
                    .chatClient(qa)
                    .build());

            AgentResponse response = agent.run("用 Java 写一个快速排序，并补一个 JUnit 5 用例。");
            return response.getOutput();
        }
    }

    /**
     * 示例入口：从环境变量读取密钥，缺省时跳过，避免示例代码硬编码凭据。
     *
     * <p>环境变量：{@code SCNET_EXAMPLE_API_KEY}（必填）、{@code SCNET_EXAMPLE_BASE_URL}
     * （可选，默认 OpenAI 官方地址）、{@code SCNET_EXAMPLE_MODEL}（可选）。</p>
     *
     * @param args 未使用
     */
    public static void main(String[] args) {
        String apiKey = System.getenv("SCNET_EXAMPLE_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.out.println("未设置 SCNET_EXAMPLE_API_KEY，跳过示例（不会发起网络请求）。");
            return;
        }
        String baseUrl = System.getenv().getOrDefault("SCNET_EXAMPLE_BASE_URL", "https://api.openai.com/v1");
        String model = System.getenv().getOrDefault("SCNET_EXAMPLE_MODEL", "gpt-4o-mini");
        ChatClient master = ChatClient.create("openai", apiKey, baseUrl).model(model);
        ChatClient dev = ChatClient.create("openai", apiKey, baseUrl).model(model);
        ChatClient qa = ChatClient.create("openai", apiKey, baseUrl).model(model);
        System.out.println(run(master, dev, qa));
    }
}
