# spring-api-support-common-system-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-system"]
  UP0["common-entity"] --> CUR
  UP1["common-service"] --> CUR
  UP2["common-configuration"] --> CUR
  UP3["common-account"] --> CUR
  UP4["common-message"] --> CUR
  CUR --> DOWN0["common-tenant"]
  CUR --> DOWN1["spring-api-support-eduai"]
  CUR --> DOWN2["spring-api-support-monitor"]
  CUR --> DOWN3["spring-api-support-oauth"]
  CUR --> DOWN4["spring-api-support-payment"]
  CUR --> DOWN5["spring-api-support-system"]
  CUR --> DOWN6["spring-api-support-tenanted"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-api-support-common-entity-starter` | compile |  |
| `com.chua:spring-api-support-common-service-starter` | compile |  |
| `com.chua:spring-support-oauth-third-starter` | compile |  |
| `com.chua:spring-support-oauth-starter` | compile |  |
| `com.chua:spring-support-redis-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-api-support-common-configuration-starter` | compile |  |
| `com.chua:spring-api-support-common-account-starter` | compile |  |
| `com.chua:spring-api-support-common-message-starter` | compile |  |
| `com.chua:spring-support-email-starter` | compile |  |
| `com.chua:spring-support-socket-starter` | compile |  |
| `com.chua:spring-support-captcha-starter` | compile |  |
| `com.chua:utils-support-captcha-starter` | compile |  |
| `org.springframework:spring-web` | provided |  |
| `org.springframework:spring-webmvc` | provided |  |
| `com.github.oshi:oshi-core` | compile |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-common-tenant-starter`
- `spring-api-support-eduai-starter`
- `spring-api-support-monitor-starter`
- `spring-api-support-oauth-starter`
- `spring-api-support-payment-starter`
- `spring-api-support-system-starter`
- `spring-api-support-tenanted-starter`

## 归类

- 同仓内部：`spring-api-support-common-entity-starter`、`spring-api-support-common-service-starter`、`spring-api-support-common-configuration-starter`、`spring-api-support-common-account-starter`、`spring-api-support-common-message-starter`
- 外部基础 starter：`spring-support-common-starter`、`spring-support-oauth-third-starter`、`spring-support-oauth-starter`、`spring-support-redis-starter`、`spring-support-swagger-starter`、`spring-support-mybatis-starter`、`spring-support-email-starter`、`spring-support-socket-starter`、`spring-support-captcha-starter`、`utils-support-captcha-starter`
- 第三方：`org.springframework:spring-web`、`org.springframework:spring-webmvc`、`com.github.oshi:oshi-core`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
