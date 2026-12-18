# spring-api-support-datalake-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["spring-api-support-datalake"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-support-datalake-starter` | compile |  |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-datasource-starter` | compile |  |
| `org.springframework.boot:spring-boot-starter-web` | compile |  |
| `org.springframework.boot:spring-boot-health` | compile |  |
| `com.mysql:mysql-connector-j` | runtime |  |
| `com.chua:utils-support-datalake-sink-modbus-starter` | compile |  |
| `com.chua:utils-support-mqtt-starter` | compile |  |
| `com.chua:utils-support-kcp-starter` | compile |  |
| `com.chua:spring-support-socket-sse-starter` | compile |  |
| `com.chua:utils-support-mysql-starter` | compile |  |

## 下游（同仓反向依赖本模块）

无（同仓无模块直接依赖本模块）。

## 归类

- 同仓内部：无
- 外部基础 starter：`spring-support-datalake-starter`、`spring-support-common-starter`、`spring-support-datasource-starter`、`utils-support-datalake-sink-modbus-starter`、`utils-support-mqtt-starter`、`utils-support-kcp-starter`、`spring-support-socket-sse-starter`、`utils-support-mysql-starter`
- 第三方：`org.springframework.boot:spring-boot-starter-web`、`org.springframework.boot:spring-boot-health`、`com.mysql:mysql-connector-j`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
