# spring-api-support-common-monitor-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-monitor"]
  UP0["common-server"] --> CUR
  UP1["common-ai"] --> CUR
  CUR --> DOWN0["spring-api-support-monitor"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-api-support-common-server-starter` | compile |  |
| `com.chua:spring-support-datapool-starter` | compile |  |
| `org.springframework.boot:spring-boot-autoconfigure` | compile |  |
| `org.springframework:spring-webmvc` | provided |  |
| `org.springframework.boot:spring-boot-starter-data-redis` | compile |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-support-sync-starter` | compile |  |
| `com.chua:spring-support-cache-starter` | compile |  |
| `com.chua:spring-api-support-common-ai-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |
| `com.chua:utils-support-metrics-starter` | compile |  |
| `com.chua:utils-support-ssh-starter` | compile |  |
| `com.chua:utils-support-prometheus-starter` | compile |  |
| `com.chua:utils-support-tshark-starter` | compile |  |
| `com.chua:spring-support-dispatcher-starter` | compile |  |
| `com.chua:spring-support-socket-sse-starter` | provided |  |
| `com.github.oshi:oshi-core` | compile |  |
| `org.junit.jupiter:junit-jupiter` | test |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-monitor-starter`

## 归类

- 同仓内部：`spring-api-support-common-server-starter`、`spring-api-support-common-ai-starter`
- 外部基础 starter：`spring-support-common-starter`、`spring-support-datapool-starter`、`spring-support-mybatis-starter`、`spring-support-sync-starter`、`spring-support-cache-starter`、`spring-support-swagger-starter`、`utils-support-metrics-starter`、`utils-support-ssh-starter`、`utils-support-prometheus-starter`、`utils-support-tshark-starter`、`spring-support-dispatcher-starter`、`spring-support-socket-sse-starter`
- 第三方：`org.springframework.boot:spring-boot-autoconfigure`、`org.springframework:spring-webmvc`、`org.springframework.boot:spring-boot-starter-data-redis`、`com.github.oshi:oshi-core`、`org.junit.jupiter:junit-jupiter`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
