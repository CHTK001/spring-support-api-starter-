# spring-api-support-common-server-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-server"]
  CUR --> DOWN0["common-monitor"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-support-job-starter` | compile |  |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-mcp-starter` | compile |  |
| `com.chua:spring-support-docker-starter` | provided |  |
| `org.springframework.boot:spring-boot-autoconfigure` | compile |  |
| `org.springframework.boot:spring-boot-webmvc` | compile |  |
| `org.springframework.boot:spring-boot-websocket` | compile |  |
| `com.fazecast:jSerialComm` | compile |  |
| `io.projectreactor:reactor-core` | compile |  |
| `com.github.oshi:oshi-core` | compile |  |
| `com.chua:spring-support-filesystem-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |
| `com.chua:utils-support-guacamole-starter` | compile |  |
| `com.chua:utils-support-ssh-starter` | compile |  |
| `com.chua:utils-support-winrm-starter` | compile |  |
| `com.chua:utils-support-email-starter` | compile |  |
| `com.chua:spring-support-socket-sse-starter` | compile |  |
| `com.chua:spring-support-socket-starter` | compile |  |
| `com.chua:spring-support-socket-io-starter` | compile |  |
| `com.chua:spring-support-socket-websocket-starter` | compile |  |
| `com.chua:spring-support-discovery-starter` | compile |  |
| `com.chua:utils-support-acme-starter` | compile |  |
| `com.chua:utils-support-datasearch-starter` | compile |  |
| `com.chua:utils-support-git-starter` | compile |  |
| `com.chua:utils-support-maven-starter` | compile |  |
| `org.apache.guacamole:guacamole-common` | compile |  |
| `org.junit.jupiter:junit-jupiter` | test |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-common-monitor-starter`

## 归类

- 同仓内部：无
- 外部基础 starter：`spring-support-job-starter`、`spring-support-common-starter`、`spring-support-mcp-starter`、`spring-support-docker-starter`、`spring-support-filesystem-starter`、`spring-support-swagger-starter`、`utils-support-guacamole-starter`、`utils-support-ssh-starter`、`utils-support-winrm-starter`、`utils-support-email-starter`、`spring-support-socket-sse-starter`、`spring-support-socket-starter`、`spring-support-socket-io-starter`、`spring-support-socket-websocket-starter`、`spring-support-discovery-starter`、`utils-support-acme-starter`、`utils-support-datasearch-starter`、`utils-support-git-starter`、`utils-support-maven-starter`
- 第三方：`org.springframework.boot:spring-boot-autoconfigure`、`org.springframework.boot:spring-boot-webmvc`、`org.springframework.boot:spring-boot-websocket`、`com.fazecast:jSerialComm`、`io.projectreactor:reactor-core`、`com.github.oshi:oshi-core`、`org.apache.guacamole:guacamole-common`、`org.junit.jupiter:junit-jupiter`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
