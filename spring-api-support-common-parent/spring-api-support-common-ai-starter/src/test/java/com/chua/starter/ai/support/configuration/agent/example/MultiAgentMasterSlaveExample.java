package com.chua.starter.ai.support.configuration.agent.example;

import com.chua.common.support.ai.agent.AgentDefinition;
import com.chua.common.support.ai.agent.RouterAgent;
import com.chua.common.support.ai.chat.ChatClient;

/**
 * 主从模式示例二：多个独立 Agent 之间用 {@link RouterAgent} 做链式主从。
 *
 * <p>每个子 Agent 都是一个独立定义，模型直接写在
 * {@link AgentDefinition#chatClient(ChatClient)} 上；{@link RouterAgent} 按注册顺序串行执行，
 * 前一步输出作为后一步输入，最终返回最后一步的输出——这就是「多 Agent 的链式主从」。</p>
 *
 * <p>与 {@link SingleAgentMasterSlaveExample} 的区别：示例一是单实例内由主模型临时选人
 * （{@code ROUTER}），示例二是调用方显式定义固定链路（确定性、可复现）。
 * {@code RouterAgent} 只接受 {@code PIPELINE}；需要并行扇出时改用
 * {@code AgentOrchestrationRequest.fanOut(..)}。</p>
 *
 * <p>本类名以 {@code Example} 结尾，不参与 surefire 执行。</p>
 *
 * @author CH
 */
public final class MultiAgentMasterSlaveExample {

    private MultiAgentMasterSlaveExample() {
    }

    /**
     * 链式主从：规划 → 编码 → 评审。
     *
     * @param plannerClient  规划 Agent 的客户端
     * @param coderClient    编码 Agent 的客户端
     * @param reviewerClient 评审 Agent 的客户端
     * @param task           初始任务
     * @return 最后一个 Agent（评审）的输出
     */
    public static String chain(ChatClient plannerClient, ChatClient coderClient,
                               ChatClient reviewerClient, String task) {
        try (RouterAgent router = RouterAgent.create()
                .agent(definition("planner", "规划者", "把任务拆成可执行步骤", plannerClient))
                .agent(definition("coder", "编码者", "按规划写出代码", coderClient))
                .agent(definition("reviewer", "评审者", "检查正确性与边界条件", reviewerClient))) {
            return router.run(task).getOutput();
        }
    }

    /**
     * 构造一个带专属客户端的子 Agent 定义。
     *
     * @param id          Agent 标识
     * @param name        展示名
     * @param description 职责描述
     * @param client      该 Agent 专属客户端
     * @return 子 Agent 定义
     */
    private static AgentDefinition definition(String id, String name, String description, ChatClient client) {
        return AgentDefinition.builder()
                .id(id)
                .name(name)
                .description(description)
                .instruction(description)
                .chatClient(client)
                .build();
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
        System.out.println(chain(
                ChatClient.create("openai", apiKey, baseUrl).model(model),
                ChatClient.create("openai", apiKey, baseUrl).model(model),
                ChatClient.create("openai", apiKey, baseUrl).model(model),
                "实现一个线程安全的 LRU 缓存"));
    }
}
