package com.chua.starter.ai.support.configuration.agent.example;

import com.chua.common.support.ai.agent.Agent;
import com.chua.common.support.ai.agent.AgentDefinition;
import com.chua.common.support.ai.agent.AgentOrchestrationRequest;
import com.chua.common.support.ai.agent.AgentResponse;
import com.chua.common.support.ai.chat.ChatClient;

import java.util.List;

/**
 * 主从模式示例二：多个独立 Agent 实例之间的主从编排。
 *
 * <p>与 {@link SingleAgentMasterSlaveExample} 的区别：这里的每个 Agent 都是<b>独立实例</b>，
 * 可以各自选择运行时（agentscope / langchain4j / opencode-server）、模型、工具与记忆；
 * 主 Agent 不再靠 system prompt 路由，而是由调用方用
 * {@link AgentOrchestrationRequest} 做<b>确定性编排</b>：</p>
 *
 * <ul>
 *   <li>{@code PIPELINE}：按声明顺序串行，前一个的输出作为后一个的输入，最终取最后一个的输出；</li>
 *   <li>{@code FAN_OUT}：同一输入并行执行（最多 4 个），按声明顺序收集结果后交给聚合器。</li>
 * </ul>
 *
 * <p>任一子 Agent 失败、被取消、等待人工确认或结构化提问，编排都会停止并透出错误，
 * 不会用空结果继续下一步。</p>
 *
 * <p>本类名以 {@code Example} 结尾，不参与 surefire 执行。</p>
 *
 * @author CH
 */
public final class MultiAgentMasterSlaveExample {

    private MultiAgentMasterSlaveExample() {
    }

    /**
     * 串行主从：规划 → 编码 → 评审，前一步输出作为后一步输入。
     *
     * @param plannerClient  规划 Agent 的客户端
     * @param coderClient    编码 Agent 的客户端
     * @param reviewerClient 评审 Agent 的客户端
     * @param task           初始任务
     * @return 最后一个 Agent（评审）的输出
     */
    public static String pipeline(ChatClient plannerClient, ChatClient coderClient,
                                  ChatClient reviewerClient, String task) {
        try (Agent planner = agent("planner", "规划者", "把任务拆成可执行步骤", plannerClient);
             Agent coder = agent("coder", "编码者", "按规划写出代码", coderClient);
             Agent reviewer = agent("reviewer", "评审者", "检查正确性与边界条件", reviewerClient)) {

            AgentResponse response = planner.orchestrate(
                    AgentOrchestrationRequest.pipeline(List.of(planner, coder, reviewer), task));
            return response.getOutput();
        }
    }

    /**
     * 并行主从：两个评审 Agent 同时看同一份代码，主 Agent 汇总两份意见。
     *
     * @param leaderClient 主 Agent（汇总者）的客户端
     * @param leftClient   左评审 Agent 的客户端
     * @param rightClient  右评审 Agent 的客户端
     * @param code         待评审代码
     * @return 汇总后的评审意见
     */
    public static String fanOut(ChatClient leaderClient, ChatClient leftClient,
                                ChatClient rightClient, String code) {
        try (Agent leader = agent("leader", "主评审", "汇总多方意见并给出结论", leaderClient);
             Agent left = agent("review-left", "正确性评审", "只关注逻辑正确性与边界", leftClient);
             Agent right = agent("review-right", "可维护性评审", "只关注命名、结构与可读性", rightClient)) {

            AgentResponse response = leader.orchestrate(AgentOrchestrationRequest.fanOut(
                    List.of(left, right), code,
                    outputs -> "【正确性评审】\n" + outputs.get(0)
                            + "\n\n【可维护性评审】\n" + outputs.get(1)));
            return response.getOutput();
        }
    }

    /**
     * 构造一个独立 Agent：定义 + 自己的对话客户端。
     *
     * @param id          Agent 标识
     * @param name        展示名
     * @param description 职责描述
     * @param client      该 Agent 专属客户端
     * @return 已配置的 Agent
     */
    private static Agent agent(String id, String name, String description, ChatClient client) {
        Agent agent = Agent.create("agentscope");
        agent.definition(AgentDefinition.builder()
                .id(id)
                .name(name)
                .description(description)
                .build());
        agent.chatClient(client);
        return agent;
    }

    /**
     * 示例入口：从环境变量读取密钥，缺省时跳过。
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
        System.out.println(pipeline(
                ChatClient.create("openai", apiKey, baseUrl).model(model),
                ChatClient.create("openai", apiKey, baseUrl).model(model),
                ChatClient.create("openai", apiKey, baseUrl).model(model),
                "实现一个线程安全的 LRU 缓存"));
    }
}
