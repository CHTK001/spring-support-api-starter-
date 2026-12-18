# spring-api-support-system-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["spring-api-support-system"]
  UP0["common-system"] --> CUR
  UP1["common-signin"] --> CUR
  UP2["common-attendance"] --> CUR
  UP3["common-message"] --> CUR
  UP4["common-service"] --> CUR
  UP5["spring-api-support-oauth"] --> CUR
  UP6["common-tenant"] --> CUR
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.mysql:mysql-connector-j` | runtime |  |
| `com.chua:spring-support-job-starter` | compile |  |
| `com.chua:spring-api-support-common-system-starter` | compile |  |
| `com.chua:spring-api-support-common-signin-starter` | compile |  |
| `com.chua:spring-api-support-common-attendance-starter` | compile |  |
| `com.chua:spring-api-support-common-message-starter` | compile |  |
| `com.chua:spring-api-support-common-service-starter` | compile |  |
| `com.chua:utils-support-geoip2-starter` | compile |  |
| `com.chua:utils-support-resource-geolite2` | compile |  |
| `com.chua:spring-api-support-oauth-starter` | compile |  |
| `com.chua:spring-support-filesystem-starter` | compile |  |
| `com.chua:spring-api-support-common-tenant-starter` | compile |  |
| `com.chua:spring-support-socket-io-starter` | compile |  |
| `org.springframework.boot:spring-boot-starter-web` | compile |  |
| `com.chua:spring-support-swagger-starter` | compile |  |
| `org.springframework.boot:spring-boot-health` | compile |  |

## 下游（同仓反向依赖本模块）

无（同仓无模块直接依赖本模块）。

## 归类

- 同仓内部：`spring-api-support-common-system-starter`、`spring-api-support-common-signin-starter`、`spring-api-support-common-attendance-starter`、`spring-api-support-common-message-starter`、`spring-api-support-common-service-starter`、`spring-api-support-oauth-starter`、`spring-api-support-common-tenant-starter`
- 外部基础 starter：`spring-support-job-starter`、`utils-support-geoip2-starter`、`utils-support-resource-geolite2`、`spring-support-filesystem-starter`、`spring-support-socket-io-starter`、`spring-support-swagger-starter`
- 第三方：`com.mysql:mysql-connector-j`、`org.springframework.boot:spring-boot-starter-web`、`org.springframework.boot:spring-boot-health`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
