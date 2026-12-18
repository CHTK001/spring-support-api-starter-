# spring-api-support-common-server-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `serverNodeMcpTools` | `McpToolContributor` | ServerMcpAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/mcp/support/config/ServerMcpAutoConfiguration.java:44 |
| `serialMcpTools` | `McpToolContributor` | ServerMcpAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/mcp/support/config/ServerMcpAutoConfiguration.java:58 |
| `sipMcpTools` | `McpToolContributor` | ServerMcpAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/mcp/support/config/ServerMcpAutoConfiguration.java:72 |
| `releaseAiCapability` | `ReleaseAiCapability` | ReleaseAiConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/ai/ReleaseAiConfiguration.java:27 |
| `serverServiceInfoContributor` | `ServiceInfoContributor` | ServerAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/ServerAutoConfiguration.java:42 |
| `dockerHostContextIssuer` | `DockerHostContextIssuer` | DockerHostSupportConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/docker/DockerHostSupportConfiguration.java:30 |
| `dockerHostLedger` | `DockerHostLedgerImpl` | DockerHostSupportConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/docker/DockerHostSupportConfiguration.java:36 |
| `serverHostDockerController` | `ServerHostDockerController` | DockerHostSupportConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/docker/DockerHostSupportConfiguration.java:42 |
| `releaseScheduleService` | `ReleaseScheduleService` | ReleaseScheduleAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/schedule/ReleaseScheduleAutoConfiguration.java:31 |
| `releaseTaskScheduler` | `ReleaseTaskScheduler` | ServerJobAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/serverjob/ServerJobAutoConfiguration.java:28 |

共 **10** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
