# spring-api-support-common-eduai-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-eduai"]
  UP0["common-ai"] --> CUR
  UP1["common-account"] --> CUR
  UP2["common-message"] --> CUR
  CUR --> DOWN0["spring-api-support-eduai"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `org.springframework.boot:spring-boot-webmvc` | provided |  |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-support-datasource-starter` | compile |  |
| `com.chua:spring-support-redis-starter` | compile |  |
| `com.chua:spring-support-dispatcher-starter` | compile |  |
| `com.google.zxing:core` | compile |  |
| `com.chua:spring-api-support-common-ai-starter` | compile |  |
| `com.chua:spring-support-oauth-starter` | compile |  |
| `com.chua:spring-api-support-common-account-starter` | compile |  |
| `com.chua:spring-api-support-common-message-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-eduai-starter`

## 归类

- 同仓内部：`spring-api-support-common-ai-starter`、`spring-api-support-common-account-starter`、`spring-api-support-common-message-starter`
- 外部基础 starter：`spring-support-common-starter`、`spring-support-mybatis-starter`、`spring-support-datasource-starter`、`spring-support-redis-starter`、`spring-support-dispatcher-starter`、`spring-support-oauth-starter`、`spring-support-swagger-starter`
- 第三方：`org.springframework.boot:spring-boot-webmvc`、`com.google.zxing:core`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
