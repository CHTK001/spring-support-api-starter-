# spring-api-support-common-ai-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-ai"]
  UP0["common-account"] --> CUR
  CUR --> DOWN0["common-eduai"]
  CUR --> DOWN1["common-monitor"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `org.springframework.boot:spring-boot-starter-actuator` | provided |  |
| `org.eclipse.jgit:org.eclipse.jgit` | compile |  |
| `org.jetbrains.pty4j:pty4j` | compile |  |
| `com.chua:utils-support-openai-starter` | compile |  |
| `com.chua:utils-support-claude-starter` | compile |  |
| `com.chua:utils-support-deeplearning-starter` | compile |  |
| `com.chua:utils-support-deeplearning-jitllm-starter` | compile |  |
| `com.chua:utils-support-deeplearning-agentscope-starter` | compile |  |
| `com.chua:utils-support-deeplearning-langchain4j-starter` | compile |  |
| `com.chua:utils-support-oshi-starter` | compile |  |
| `com.chua:utils-support-ilink-starter` | compile |  |
| `com.chua:utils-support-feishu-starter` | compile |  |
| `com.chua:utils-support-qq-starter` | compile |  |
| `com.chua:utils-support-dingding-starter` | compile |  |
| `com.chua:utils-support-deeplearning-onnx-starter` | compile |  |
| `com.chua:utils-support-deeplearning-safetensors-starter` | compile |  |
| `com.chua:utils-support-jvector-starter` | compile |  |
| `com.chua:utils-support-milvus-starter` | compile |  |
| `com.chua:utils-support-pdf-starter` | compile |  |
| `com.chua:utils-support-word-starter` | compile |  |
| `com.chua:utils-support-tika-starter` | compile |  |
| `org.jsoup:jsoup` | compile |  |
| `com.chua:utils-support-datasearch-starter` | compile |  |
| `com.chua:spring-support-filesystem-starter` | compile |  |
| `com.chua:utils-support-ssh-starter` | compile |  |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-ai-starter` | compile |  |
| `com.chua:spring-api-support-common-account-starter` | compile |  |
| `com.chua:spring-support-oauth-starter` | compile |  |
| `com.chua:spring-support-rpc-starter` | compile |  |
| `com.chua:spring-support-datasearch-starter` | compile |  |
| `org.springframework.boot:spring-boot-autoconfigure` | compile |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |
| `org.springframework.boot:spring-boot-webmvc` | compile |  |
| `org.springframework.boot:spring-boot-websocket` | compile |  |
| `io.modelcontextprotocol.sdk:mcp` | compile |  |
| `io.projectreactor:reactor-core` | compile |  |
| `com.chua:spring-support-cache-starter` | compile |  |
| `com.github.ben-manes.caffeine:caffeine` | compile |  |
| `org.springframework.boot:spring-boot-starter-data-redis` | compile |  |
| `org.junit.jupiter:junit-jupiter` | test |  |
| `com.h2database:h2` | test |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-common-eduai-starter`
- `spring-api-support-common-monitor-starter`

## 归类

- 同仓内部：`spring-api-support-common-account-starter`
- 外部基础 starter：`utils-support-openai-starter`、`utils-support-claude-starter`、`utils-support-deeplearning-starter`、`utils-support-deeplearning-jitllm-starter`、`utils-support-deeplearning-agentscope-starter`、`utils-support-deeplearning-langchain4j-starter`、`utils-support-oshi-starter`、`utils-support-ilink-starter`、`utils-support-feishu-starter`、`utils-support-qq-starter`、`utils-support-dingding-starter`、`utils-support-deeplearning-onnx-starter`、`utils-support-deeplearning-safetensors-starter`、`utils-support-jvector-starter`、`utils-support-milvus-starter`、`utils-support-pdf-starter`、`utils-support-word-starter`、`utils-support-tika-starter`、`utils-support-datasearch-starter`、`spring-support-filesystem-starter`、`utils-support-ssh-starter`、`spring-support-common-starter`、`spring-support-ai-starter`、`spring-support-oauth-starter`、`spring-support-rpc-starter`、`spring-support-datasearch-starter`、`spring-support-mybatis-starter`、`spring-support-swagger-starter`、`spring-support-cache-starter`
- 第三方：`org.springframework.boot:spring-boot-starter-actuator`、`org.eclipse.jgit:org.eclipse.jgit`、`org.jetbrains.pty4j:pty4j`、`org.jsoup:jsoup`、`org.springframework.boot:spring-boot-autoconfigure`、`org.springframework.boot:spring-boot-webmvc`、`org.springframework.boot:spring-boot-websocket`、`io.modelcontextprotocol.sdk:mcp`、`io.projectreactor:reactor-core`、`com.github.ben-manes.caffeine:caffeine`、`org.springframework.boot:spring-boot-starter-data-redis`、`org.junit.jupiter:junit-jupiter`、`com.h2database:h2`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
