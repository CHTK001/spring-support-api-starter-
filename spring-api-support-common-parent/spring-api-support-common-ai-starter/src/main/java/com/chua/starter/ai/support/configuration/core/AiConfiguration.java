package com.chua.starter.ai.support.configuration.core;

import com.chua.common.support.ai.agent.Agent;
import com.chua.common.support.ai.agent.AgentMode;
import com.chua.common.support.ai.chat.ChatClient;
import com.chua.common.support.ai.chat.ChatClientSetting;
import com.chua.common.support.ai.chat.MemoryChatClient;
import com.chua.common.support.ai.chat.aggregate.AggregateChatClient;
import com.chua.common.support.ai.chat.aggregate.AggregateChatClientSetting;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.ai.capability.config.AiChatProperties;
import com.chua.starter.ai.support.configuration.runtime.AgentProviderFactory;
import com.chua.starter.ai.support.manage.updater.ChatClientHotUpdater;
import com.chua.starter.ai.support.manage.api.AgentMcpRuntimeService;
import com.chua.starter.ai.support.chat.ChatSkillSupport;
import com.chua.starter.ai.support.registry.AgentRegistry;
import com.chua.starter.ai.capability.registry.ChatClientRegistry;
import com.chua.starter.ai.support.service.AIDialogRecordService;
import com.chua.starter.ai.support.service.impl.AIDialogLocalRecordService;
import com.chua.starter.common.support.serviceinfo.ServiceInfoContributor;
import com.chua.starter.common.support.serviceinfo.ServiceInfoRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.core.Ordered;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * AI 核心自动配置 — 全局 对话客户端 和 Agent 注册体系。
 *
 * <p>Spring Boot 专属层，职责：</p>
 * <ul>
 *   <li>将 {@code utils-*} 核心库的 ChatClient/Agent 桥接到 Spring 容器</li>
 *   <li>通过 SPI 发现所有 ChatClient 实现，聚合为 {@link AggregateChatClient}</li>
 *   <li>创建 {@link ChatClientRegistry} / {@link AgentRegistry} 全局单例</li>
 *   <li>在 {@code ApplicationReadyEvent} 时完成注册中心初始化</li>
 * </ul>
 *
 * <p>核心类型（ChatClient、Agent、AggregateChatClient、AgentMode 等）全部来自
 * {@code utils-support-common-starter}，不在此模块重复定义。</p>
 *
 * <h2>多模型聚合 ChatClient 启动流程</h2>
 * <pre>
 *   1. SPI 发现 ChatClient 实现
 *   2. 聚合为 AggregateChatClient
 *   3. 注册到 ChatClientRegistry 作为默认客户端
 *   4. 业务代码通过 registry.getDefault() 使用
 * </pre>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Slf4j
@AutoConfiguration
@ComponentScan(basePackages = {"com.chua.starter.ai.support", "com.chua.starter.ai.capability.runtime", "com.chua.starter.ai.capability.agent", "com.chua.starter.ai.capability.audio", "com.chua.starter.ai.capability.chat", "com.chua.starter.ai.capability.cache"})
// 渠道持久层由账号模块自足装配；此处仅扫描 AI 自有持久层。
@MapperScan({"com.chua.starter.ai.support.mapper", 
        "com.chua.starter.ai.support.manage.mapper"})
public class AiConfiguration {

    /**
     * YAML 配置的对话客户端参数。
     */
    private final AiChatProperties aiChatProperties;

    /**
     * 构造方法，创建 AiConfiguration 实例。
     *
     * @param aiChatProperties YAML 配置，不允许为 null
     */
    public AiConfiguration(AiChatProperties aiChatProperties) {
        this.aiChatProperties = aiChatProperties;
    }

    /**
     * YAML 对话客户端的 Bean 名。
     *
     * <p>容器就绪后 {@link #onApplicationReady} 收集客户端时按 Bean 名登记，
     * 该常量用于识别「这就是 YAML 装配的那个客户端」，以便再按其 provider 补登记一次。</p>
     */
    private static final String YAML_CHAT_CLIENT_BEAN = "yamlChatClient";

    /**
     * 全局 Agent 注册中心。
    /**
     * 全局 Agent 注册中心。
     * @param agentProviderFactory 参数
     * @return Agentregistry的结果
    */
    @Bean
    public AgentRegistry agentRegistry(AgentProviderFactory agentProviderFactory) {
        log.info("[AiConfiguration] 创建 AgentRegistry");
        /**
         * Agentregistry。
         * @return Agentregistry的结果
         */
        return new AgentRegistry(agentProviderFactory);
    }

    /**
     * 对话记录服务——默认使用内存实现。
     * @return AIdialogrecord服务的结果
     */
    @Bean
    @ConditionalOnMissingBean
    public AIDialogRecordService aiDialogRecordService() {
        log.info("[AiConfiguration] 创建 AIDialogRecordService（内存实现）");
        /**
         * aidialog本地record服务。
         * @return AIdialog本地record服务的结果
         */
        return new AIDialogLocalRecordService();
    }

    /**
     * 容器就绪后初始化注册中心。
     * @param event 事件
     */
    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public void onApplicationReady(ApplicationReadyEvent event) {
        ApplicationContext context = event.getApplicationContext();
        ChatClientRegistry chatClientRegistry = context.getBean(ChatClientRegistry.class);
        AgentRegistry agentRegistry = context.getBean(AgentRegistry.class);
        AgentProviderFactory agentProviderFactory = context.getBean(AgentProviderFactory.class);
        agentRegistry.setNativeCapabilityServices(
                context.getBeanProvider(AgentMcpRuntimeService.class).getIfAvailable(),
                context.getBeanProvider(ChatSkillSupport.class).getIfAvailable());

        // 开了 plugin.ai.chat.enabled 却没配密钥时，bean 会被下面的条件挡掉（不创建调用必失败的客户端），
        // 这里补一条可操作的告警 —— 否则现象只是「AI 不可用」，看不出是漏配了密钥。
        if (aiChatProperties.enabled() && !StringUtils.hasText(aiChatProperties.appKey())) {
            log.warn("[AiConfiguration] plugin.ai.chat.enabled=true 但未配置密钥，AI 对话客户端不会创建；"
                    + "请设置 plugin.ai.chat.app-key 或环境变量 AI_CHAT_APP_KEY（provider={}）",
                    aiChatProperties.provider());
        }

 // 收集所有 对话客户端 Bean
        Map<String, ChatClient> chatClients = context.getBeansOfType(ChatClient.class);
        for (Map.Entry<String, ChatClient> entry : chatClients.entrySet()) {
            ChatClient client = entry.getValue();

            if (client instanceof ChatClientRegistry || client instanceof AgentRegistry) {
                continue;
            }

            if (client instanceof AggregateChatClient aggregate) {
                chatClientRegistry.setAggregate(aggregate);
                chatClientRegistry.setDefault(aggregate);
                chatClientRegistry.register("aggregate", "aggregate", aggregate, "chat", "routing", "aggregate");
            } else {
                chatClientRegistry.register(entry.getKey(), client);
                // YAML 装配的客户端再按「配置里的 provider」补登记一次。
                // 否则它只挂在 Bean 名（yamlChatClient）下，调用方按 provider 取客户端
                // （如 ChatClientRegistry#getByProvider("agnes")）永远取不到，
                // 「按 provider 指定模型」就成了一个设了不报错、也不生效的开关。
                String configuredProvider = aiChatProperties.provider();
                if (YAML_CHAT_CLIENT_BEAN.equals(entry.getKey())
                        && StringUtils.hasText(configuredProvider)
                        && !configuredProvider.trim().equalsIgnoreCase(entry.getKey())) {
                    chatClientRegistry.register(configuredProvider.trim(), client);
                    log.info("[AiConfiguration] 额外按 provider 登记 YAML 对话客户端: provider={}",
                            configuredProvider.trim());
                }
 // 无聚合客户端时，用首个普通客户端兜底默认，保证 resolve对话客户端 永不落空
                if (chatClientRegistry.getDefault() == null) {
                    chatClientRegistry.setDefault(client);
                    log.info("[AiConfiguration] 设置默认 ChatClient: {}", entry.getKey());
                }
            }
        }

        log.info("[AiConfiguration] ChatClientRegistry 初始化完成，共 {} 个客户端", chatClientRegistry.size());

 // 初始化主 Agent
        ChatClient defaultClient = chatClientRegistry.getDefault();
        if (defaultClient != null) {
            try {
                Agent masterAgent = agentProviderFactory
                        .createAgent(null, Set.of("mode:AUTO"), false)
                        .chatClient(defaultClient)
                        .mode(AgentMode.AUTO);
                agentRegistry.setMaster(masterAgent);
                log.info("[AiConfiguration] 主 Agent 已初始化，模式: AUTO");
            } catch (Exception e) {
                log.warn("[AiConfiguration] 主 Agent 初始化失败: {}", e.getMessage());
            }
        }

        log.info("[AiConfiguration] AI 注册体系初始化完成");
    }

    /**
     * 容器就绪后，按 AI 控制台「默认模型」配置重建默认对话客户端。
     *
     * <p><b>为什么需要这一步。</b>{@code ChatClientHotUpdater} 只在「默认模型」设置变更
     * 事件（{@code SettingChangedEvent(group=models)}）里重建客户端并
     * {@code ChatClientRegistry.setDefault(...)}；启动链路里若不补做，UI 里配好的默认模型
     * 只在「保存那一刻」有效，后端一重启就退回 {@link #onApplicationReady} 登记的聚合客户端
     * —— 表现为「配置没丢、但就是不生效」，且没有任何报错可查。</p>
     *
     * <p>排序为 {@link Ordered#LOWEST_PRECEDENCE}，确保晚于 {@link #onApplicationReady}
     * 的注册中心初始化。未配置任何默认模型时，刷新内部只打印 WARN 并跳过，不影响启动。</p>
     *
     * @param event 应用就绪事件
     */
    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.LOWEST_PRECEDENCE)
    public void refreshConfiguredChatClients(ApplicationReadyEvent event) {
        ChatClientHotUpdater updater = event.getApplicationContext()
                .getBeanProvider(ChatClientHotUpdater.class).getIfAvailable();
        if (updater == null) {
            return;
        }
        try {
            updater.refreshAllDefaultChatClients();
            log.info("[AiConfiguration] 已按 AI 控制台「默认模型」配置重建默认对话客户端");
        } catch (Exception e) {
            log.warn("[AiConfiguration] 按 AI 控制台「默认模型」配置重建默认对话客户端失败: {}", e.getMessage());
        }
    }

    @Bean
    /**
     * AI服务信息contributor
     *
     * @return AI服务信息contributor的结果
     */
    public ServiceInfoContributor aiServiceInfoContributor() {
        return registry -> {
            registry.registerEndpoint("AI", "AI接口", "/ai/**", "AI接口");
            registry.registerFlag("ai", "AI", true, "AI模块");
        };
    }
}
