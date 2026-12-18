# spring-api-support-common-ai-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `channelModelCacheEvictor` | `ChannelModelCacheEvictor` | AccountChannelCacheConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/cache/AccountChannelCacheConfiguration.java:53 |
| `aiTransactionTemplate` | `TransactionTemplate` | AiTransactionConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/AiTransactionConfiguration.java:35 |
| `aiCacheManager` | `CacheManager` | AiCacheAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/cache/AiCacheAutoConfiguration.java:64 |
| `yamlChatClient` | `ChatClient` | AiConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/core/AiConfiguration.java:108 |
| `chatClientRegistry` | `ChatClientRegistry` | AiConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/core/AiConfiguration.java:155 |
| `agentRegistry` | `AgentRegistry` | AiConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/core/AiConfiguration.java:173 |
| `aiDialogRecordService` | `AIDialogRecordService` | AiConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/core/AiConfiguration.java:187 |
| `defaultChatClient` | `ChatClient` | AiConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/core/AiConfiguration.java:206 |
| `globalSettingInitializer` | `GlobalSettingInitializer` | RagAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/rag/RagAutoConfiguration.java:32 |
| `gatewayRateLimiter` | `GatewayRateLimiter` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:112 |
| `aiGatewayHealthCheckFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:135 |
| `aiGatewayIpFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:146 |
| `aiGatewayBodySizeFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:157 |
| `aiGatewayRateLimitFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:169 |
| `aiGatewayConnectionBudgetFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:181 |
| `aiGatewayRequestTimeoutFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:193 |
| `webSocketContainerFactory` | `ServletServerContainerFactoryBean` | AiTerminalWebSocketConfig | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/workspace/terminal/AiTerminalWebSocketConfig.java:57 |
| `aiConfigEndpoint` | `AiConfigEndpoint` | AiActuatorAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/aiactuator/AiActuatorAutoConfiguration.java:43 |
| `aiModelsEndpoint` | `AiModelsEndpoint` | AiActuatorAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/aiactuator/AiActuatorAutoConfiguration.java:58 |
| `aiBeansEndpoint` | `AiBeansEndpoint` | AiActuatorAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/aiactuator/AiActuatorAutoConfiguration.java:73 |
| `aiCacheEndpoint` | `AiCacheEndpoint` | AiActuatorAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/aiactuator/AiActuatorAutoConfiguration.java:87 |

共 **21** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
