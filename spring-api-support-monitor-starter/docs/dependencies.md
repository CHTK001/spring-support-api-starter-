# spring-api-support-monitor-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["spring-api-support-monitor"]
  UP0["common-monitor"] --> CUR
  UP1["common-device"] --> CUR
  UP2["common-software"] --> CUR
  UP3["common-system"] --> CUR
  UP4["common-colabbook"] --> CUR
  UP5["spring-api-support-oauth"] --> CUR
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-api-support-common-monitor-starter` | compile |  |
| `com.chua:spring-api-support-common-device-starter` | compile |  |
| `com.chua:spring-api-support-common-software-starter` | compile |  |
| `com.chua:spring-support-docker-starter` | compile |  |
| `com.chua:spring-support-tshark-starter` | compile |  |
| `org.xerial:sqlite-jdbc` | runtime |  |
| `com.chua:spring-api-support-common-system-starter` | compile |  |
| `com.chua:spring-api-support-common-colabbook-starter` | compile |  |
| `com.chua:spring-support-collect-starter` | compile |  |
| `com.chua:spring-support-datalake-starter` | compile |  |
| `com.chua:spring-support-lowcode-starter` | compile |  |
| `com.chua:spring-support-tunnel-starter` | compile |  |
| `com.chua:spring-support-control-starter` | compile |  |
| `com.chua:spring-support-logger-opentelemetry-starter` | compile |  |
| `com.chua:spring-support-logger-skywalking-starter` | compile |  |
| `com.chua:spring-support-socket-io-starter` | compile |  |
| `com.chua:utils-support-mysql-starter` | compile |  |
| `org.springframework.boot:spring-boot-health` | compile |  |
| `com.chua:spring-api-support-oauth-starter` | compile |  |
| `org.springframework.boot:spring-boot-starter-web` | compile |  |
| `com.mysql:mysql-connector-j` | runtime |  |
| `org.postgresql:postgresql` | runtime |  |
| `com.chua:spring-support-swagger-starter` | compile |  |
| `com.chua:utils-support-datalake-sink-modbus-starter` | compile |  |

## 下游（同仓反向依赖本模块）

无（同仓无模块直接依赖本模块）。

## 归类

- 同仓内部：`spring-api-support-common-monitor-starter`、`spring-api-support-common-device-starter`、`spring-api-support-common-software-starter`、`spring-api-support-common-system-starter`、`spring-api-support-common-colabbook-starter`、`spring-api-support-oauth-starter`
- 外部基础 starter：`spring-support-docker-starter`、`spring-support-tshark-starter`、`spring-support-collect-starter`、`spring-support-datalake-starter`、`spring-support-lowcode-starter`、`spring-support-tunnel-starter`、`spring-support-control-starter`、`spring-support-logger-opentelemetry-starter`、`spring-support-logger-skywalking-starter`、`spring-support-socket-io-starter`、`utils-support-mysql-starter`、`spring-support-swagger-starter`、`utils-support-datalake-sink-modbus-starter`
- 第三方：`org.xerial:sqlite-jdbc`、`org.springframework.boot:spring-boot-health`、`org.springframework.boot:spring-boot-starter-web`、`com.mysql:mysql-connector-j`、`org.postgresql:postgresql`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
