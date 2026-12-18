# spring-api-support-common-colabbook-starter

> **现状标注（2026-12-15）**：本模块当前仅有占位 POM 与模块文档，**源码尚未入库**——工作区清理事故后原 Maven 坐标与源码丢失，仅剩构建产物残留（`ColabBookAutoConfiguration`/`ColabBookController` 等 class 在 `target` 中）。本 README 只记录这一现状与既有定版口径，不描述未入库源码的端点与配置细节；恢复源码后须按当版代码重写本节。

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-colabbook-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

## 1. 既定定位（恢复源码后须复核）

- **职责**：Google Colab 运行时门户——经官方托管 MCP（`colaboratory.googleapis.com/mcp`，Streamable HTTP + JSON-RPC 2.0）做会话创建/执行，不拼 REST 路径（官方只有 MCP 面，REST 参考不存在）。
- **工具面（10 个，实拉口径，恢复时复核）**：`get_subscription` / `list_runtime_specs` / `list_runtimes` / `get_runtime` / `create_runtime` / `delete_runtime` / `list_sessions` / `create_session` / `delete_session` / `execute_code`。
- **鉴权**：只存 refresh token（OAuth 刷新令牌模式），不接收/不保存 Google 账号密码；首次授权工具 `ColabOAuthTool` 回调端口 53682。握手（`initialize`/`tools/list`）无凭据也返回 200，业务调用无凭据回 401 明确提示授权问题。
- **并发与错误**：免费档并发默认 1（`plugin.colabbook.maxRuntimes` 缺省 1，超限 409 中文提示）；错误映射 `FAILED_PRECONDITION→409`、`RESOURCE_EXHAUSTED→429`、`NOT_FOUND→404`（并清本地会话缓存）。
- **网络**：本机直连 Google 接口不通，必须走代理（`plugin.colabbook.proxy-host/proxy-port`）；自动拉起缺省关注额度保护（连续失败阈值进 BLOCKED）。

> 上述均为源码丢失前已定版的门户口径（见 AGENTS.md「ColabBook 门户」条），恢复源码时必须逐项与当版代码核对后才能当作现行文档；在此之前本模块不要被新宿主依赖。

## 2. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 模块功能 | 未实测 | 源码未入库（`src/main/java` 0 文件，仅占位 POM；编译残留 class 在 `target`），端点/SPI/配置均待源码恢复后回填（见 `docs/MODULE.md` §2） |
| 配置开关 | 未实测 | 当前无配置类与装配入口可核对 |
| SPI 提供与消费 | 不支持 | 代码扫描：无 `META-INF/extensions` 索引、无 `@Spi`、`ServiceProvider.of` 命中 0 处（见 `docs/MODULE.md` §3） |
| 模块文档 | 支持 | README.md（现状标注）+ docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （源码未入库，待恢复后回填） | 当前无法核对 | 当前无可装配行为 |

## HTTP 端点

| 控制器 | 路径 |
|---|---|
| （源码未入库） | 待源码恢复后按控制器注解回填 |

## SPI

| SPI 接口 | 别名 | 实现类 | 状态 |
| --- | --- | --- | --- |
| 本模块无 SPI 提供与消费 | - | - | 不支持 |

模块级上下文见 [docs/MODULE.md](docs/MODULE.md)。

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["colabbook"]
  CUR --> DOWN0["monitor（壳）"]
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：`spring-api-support-monitor-starter`
- **外部基础 starter（编译期）**：无
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

