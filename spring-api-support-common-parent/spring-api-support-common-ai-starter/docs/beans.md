# spring-api-support-common-parent · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `accountChannelModelCache` | `AccountChannelModelCache` | AccountChannelCacheConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/cache/AccountChannelCacheConfiguration.java:41 |
| `channelModelCacheEvictor` | `ChannelModelCacheEvictor` | AccountChannelCacheConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/cache/AccountChannelCacheConfiguration.java:52 |
| `aiTransactionTemplate` | `TransactionTemplate` | AiTransactionConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/AiTransactionConfiguration.java:34 |
| `aiCacheManager` | `CacheManager` | AiCacheAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/cache/AiCacheAutoConfiguration.java:63 |
| `aiCacheKeyGenerator` | `KeyGenerator` | AiCacheKeyGeneratorAliasConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/cache/AiCacheKeyGeneratorAliasConfiguration.java:27 |
| `taskExecutor` | `Executor` | AiAsyncConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/core/AiAsyncConfiguration.java:43 |
| `agentRegistry` | `AgentRegistry` | AiConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/core/AiConfiguration.java:172 |
| `aiProtocolServerFilters` | `List<AiProtocolServerFilter>` | AiProtocolServerConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/protocol/AiProtocolServerConfiguration.java:38 |
| `aiGatewayHealthCheckFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:134 |
| `aiGatewayIpFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:145 |
| `aiGatewayBodySizeFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:156 |
| `aiGatewayRateLimitFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:168 |
| `aiGatewayConnectionBudgetFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:180 |
| `aiGatewayRequestTimeoutFilter` | `FilterRegistrationBean<Filter>` | AiGatewaySecurityAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/security/AiGatewaySecurityAutoConfiguration.java:192 |
| `webSocketContainerFactory` | `ServletServerContainerFactoryBean` | AiTerminalWebSocketConfig | — | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/workspace/terminal/AiTerminalWebSocketConfig.java:56 |

共 **15** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
