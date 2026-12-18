# spring-api-support-common-configuration-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `spring.reactive`（ReactiveWebConfiguration，spring-api-support-common-parent/spring-api-support-common-configuration-starter/src/main/java/com/chua/starter/service/configuration/reactive/ReactiveWebConfiguration.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `asyncTimeout` | `long` | `DEFAULT_ASYNC_TIMEOUT_MILLIS` |

```yaml
spring.reactive:
  asyncTimeout: DEFAULT_ASYNC_TIMEOUT_MILLIS
```

## `request.trace.strategy`（RequestTraceStrategyRuntimeProperties，spring-api-support-common-parent/spring-api-support-common-configuration-starter/src/main/java/com/chua/starter/service/configuration/trace/RequestTraceStrategyRuntimeProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `configStorageType` | `String` | `"database"` |
| `aiSummaryEnabled` | `Boolean` | `Boolean.TRUE` |
| `aiModel` | `String` | — |
| `aiRateLimitEnabled` | `Boolean` | `Boolean.TRUE` |
| `aiRateLimitWindowSeconds` | `Integer` | `60` |
| `aiRateLimitMaxRequests` | `Integer` | `30` |
| `aiTimeoutMs` | `Long` | `1500L` |

```yaml
request.trace.strategy:
  configStorageType: "database"
  aiSummaryEnabled: Boolean.TRUE
  aiModel: <<值>>
  aiRateLimitEnabled: Boolean.TRUE
  aiRateLimitWindowSeconds: 60
  aiRateLimitMaxRequests: 30
  aiTimeoutMs: 1500L
```
