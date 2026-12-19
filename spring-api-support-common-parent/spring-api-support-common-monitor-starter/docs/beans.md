# spring-api-support-common-monitor-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `monitorMetricPushClient` | `MetricPushClient` | MonitorClientAutoConfiguration | `@ConditionalOnMissingBean` | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/core/client/MonitorClientAutoConfiguration.java:39 |
| `agentTcpSyncServer` | `SyncServer` | AgentTcpServerConfiguration | — | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/AgentTcpServerConfiguration.java:39 |
| `hostRealtimePushBinder` | `ApplicationRunner` | HostRealtimePushConfiguration | — | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/HostRealtimePushConfiguration.java:92 |
| `monitorSchemaInitializer` | `ApplicationDataSourceScriptDatabaseInitializer` | MonitorAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorAutoConfiguration.java:53 |
| `monitorServiceInfoContributor` | `ServiceInfoContributor` | MonitorAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorAutoConfiguration.java:65 |
| `monitorSocketPushPayloadMode` | `SocketQueueBridge.PayloadMode` | MonitorSocketQueueConfiguration | `@ConditionalOnMissingBean(SocketQueueBridge.PayloadMode.class)` | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorSocketQueueConfiguration.java:20 |
| `sseSocketSessionTemplate` | `SseSocketSessionTemplate` | MonitorSseCompatibilityConfiguration | — | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorSseCompatibilityConfiguration.java:32 |
| `seriesEngine` | `SeriesEngine` | SeriesEngineConfiguration | — | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/SeriesEngineConfiguration.java:62 |

共 **8** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
