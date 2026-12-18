# spring-api-support-common-service-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-service"]
  UP0["common-entity"] --> CUR
  UP1["common-configuration"] --> CUR
  CUR --> DOWN0["common-system"]
  CUR --> DOWN1["spring-api-support-oauth"]
  CUR --> DOWN2["spring-api-support-system"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `org.aspectj:aspectjweaver` | compile |  |
| `com.chua:spring-support-datasearch-starter` | compile |  |
| `com.chua:spring-api-support-common-entity-starter` | compile |  |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-socket-starter` | compile |  |
| `com.chua:spring-support-oauth-starter` | compile |  |
| `com.chua:spring-support-oauth-third-starter` | compile |  |
| `com.chua:spring-support-datasource-starter` | provided |  |
| `com.chua:utils-support-ip2region-starter` | compile |  |
| `com.chua:spring-api-support-common-configuration-starter` | compile |  |
| `com.chua:spring-support-redis-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-common-system-starter`
- `spring-api-support-oauth-starter`
- `spring-api-support-system-starter`

## 归类

- 同仓内部：`spring-api-support-common-entity-starter`、`spring-api-support-common-configuration-starter`
- 外部基础 starter：`spring-support-datasearch-starter`、`spring-support-common-starter`、`spring-support-socket-starter`、`spring-support-oauth-starter`、`spring-support-oauth-third-starter`、`spring-support-datasource-starter`、`utils-support-ip2region-starter`、`spring-support-redis-starter`、`spring-support-swagger-starter`
- 第三方：`org.aspectj:aspectjweaver`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
