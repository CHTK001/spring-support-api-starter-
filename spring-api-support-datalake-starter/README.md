# spring-api-support-datalake-starter

数据湖独立部署壳：装配 `DatalakeServer`（管线编排 / Sink / 采集器 / 订阅）并暴露 `/v2/datalake/**` 管理端点。与「数据抓取」（`spring-support-collect-starter`，在 monitor 8082 进程）完全分开：抓取侧只通过 `datalake` 输出节点投递，不共享本进程状态。本模块是可执行部署壳，只做装配与打包，不放数据湖业务实现（业务在 parent 的 `spring-support-datalake-starter` 与 utils 数据湖层）。

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-datalake-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

## 1. 架构与边界

- **启动类**：`DatalakeApplication`（`@SpringBootApplication`，配置类同包扫描）。薄 jar/lib/config 形态：jar 排除 yml/logback/config 资源，`package` 阶段把运行依赖复制到 `target/lib`、配置复制到 `target/config`，清单 `Class-Path: config/` + `classpathPrefix: lib/`；`spring-boot-maven-plugin` 默认 `skip=true`（非 native 不打 fat jar），`native` profile 解除 skip 跑 `process-aot`。
- **装配口径**：`application.yml` 已开 `datalake.enabled=true`——`DatalakeManageAutoConfiguration`（parent 的 datalake-starter）据此建 `DatalakeServer` 与 `/v2/datalake/**` 管理端点；缺数据源时管线配置退化为内存模式（`JdbcPipelineManager` 自己建 `sys_datalake_pipeline`，平台脚本启动器在本壳关闭防重复 DDL）。
- **与抓取的边界**：本进程只承载数据湖业务（管线/服务/订阅/采集器/Sink 编排与入站投递），不装配采集平台的调度台账；collect 的 `datalake` 输出节点经同源 `/v2/datalake/pipelines` 选管线并投递。

```mermaid
flowchart LR
    collect["数据抓取（8082 进程）<br/>datalake 输出节点"] -->|"POST /v2/datalake/ingest/{source}"| ingest["入站采集器<br/>HttpInboundCollector"]
    ingest --> pipe["管线编排<br/>过滤→解析→清洗→标准化"]
    pipe --> sink["Sink（jdbc 落库 / webhook 等）"]
    pipe --> svc["数据湖服务（采集器实例 + 订阅）"]
    ui["前端数据湖五页"] -->|"同源 /v2/datalake/**"| mgmt["管理端点（parent datalake-starter）"]
    mgmt --> pipe
```

## 2. 部署配置（`application.yml` 既有口径）

本壳配置都在 `src/main/resources/application.yml`，部署时用启动参数覆盖数据源（文件内口令留空是刻意防误提交，勿把真实口令写回仓库）：

| 配置 | 本壳缺省 | 说明 |
|---|---|---|
| `server.port` | `18196` | 数据湖独立进程端口（≠ 8082 的 monitor/采集宿主） |
| `server.shutdown` | `graceful` | 优雅停机 |
| `datalake.enabled` | `true` | 总开关；关后 `DatalakeServer` 与管理端点整体不装配 |
| `spring.datasource.*` | 本机 MySQL `monitordb` 占位（口令空） | 部署形态决定，启动参数覆盖 `--spring.datasource.url/username/password`；驱动 `mysql-connector-j` 只在本壳以 `runtime` 声明 |
| `spring.sql.init.mode` | `never` | 建表由 `JdbcPipelineManager` 自行负责（`sys_datalake_pipeline`），不走脚本启动器 |
| `plugin.datasource.script.enable` | `false` | 防重复 DDL（与上一条配套，勿单开） |
| `plugin.api.cors.allowed-origins` | 本机与内网段 | 框架白名单制：为空不放行任何跨域来源；前端同源直连不受影响 |
| `plugin.oauth.enable` | `false` | 本壳不装平台 OAuth 客户端（管理面鉴权沿用宿主统一口径，不在此双写） |
| `plugin.socket`（`enable=true`、`protocol=sse`） | SSE 与 WebSocket 同走 `POST /sse/connect`（18196 同端口）；总览/服务管理页计数经此推送，与管理端点同源 |
| `management.endpoints.web.exposure.include` | `health,info` | 探活面收窄只留 health/info，`show-details: never` |

启动示例（部署机；口令经环境变量或启动参数注入，不要回写本文件）：

```bash
java -jar spring-api-support-datalake-starter-4.0.0.51.jar \
  --spring.datasource.url=jdbc:mysql://<db-host>:3306/monitordb \
  --spring.datasource.username=<user> --spring.datasource.password=<pass>
# 或带 lib/config 分离形态：java -cp "config;lib/*;spring-api-support-datalake-starter-4.0.0.51.jar" com.chua.starter.datalake.api.DatalakeApplication
```

## 3. 编排决策客户端供给（`DatalakeDecisionConfiguration`）

部署壳侧唯一业务接线：当宿主装了 AI 决策注册表（`DecisionClientRegistry`，反射按类名取用、编译期不硬依赖 ai 模块）时，按候选渠道建一个 `DecisionsClient` Bean 供编排决策段使用：

- 选渠道：环境键 `datalake.decision.provider-id` 非空定渠道，空则遍历注册表 `candidates()` 取首个可用；模型键 `datalake.decision.model` 可覆盖候选模型；
- 渠道可用性与协议由账号模块决策服务判定，本类只做候选选择与构建，不拼装渠道配置（R2/R3）；无可用渠道返回 `null`，编排决策段 **fail-closed**（决策动作拒绝执行，不回退假结果）；
- 无 ai 宿主类时整个配置类跳过（`@ConditionalOnClass(name=...)`），数据湖其余能力照常。

## 4. 端点（来源：parent `spring-support-datalake-starter`，本壳只装配）

管理端点统一在既有宿主上下文下注册，本壳不新增控制器。按控制器分组的完整清单以 parent 模块 README/源码为准，这里只列本壳实际对外面：

| 面 | 路径（相对 18196 根） |
|---|---|
| 管线管理 | `GET/POST /v2/datalake/pipelines`、`GET/DELETE /v2/datalake/pipelines/{id}`、`GET /v2/datalake/stats`、`GET /v2/datalake/sinks`、`GET /v2/datalake/stages` |
| 采集器与入站 | `GET /v2/datalake/collectors`、绑定/解绑与刷新、`POST /v2/datalake/ingest/{source}`（配 `datalake.inbound.token` 时要 `X-Datalake-Token`） |
| 服务与订阅 | `GET/POST/DELETE /v2/datalake/services` 及启停/状态、`GET /v2/datalake/metrics`、SSE 流 `/v2/datalake/stream`、`GET /v2/datalake/spi` 目录、订阅列表与启停/重放 |
| 探活 | `GET /actuator/health`（仅 health/info 暴露） |

## 5. 依赖归属（部署壳五类）

按 AGENTS.md 部署壳口径，本 pom 只声明五类：① 驱动 `mysql-connector-j`（runtime）；② Web 容器 `spring-boot-starter-web` + `spring-boot-health`；③ 本壳源码直接引用的业务 starter（`spring-support-datalake-starter`、`spring-support-common-starter`、`spring-support-datasource-starter`）；④ 部署级实现选择（Modbus/MQTT/KCP 协议实现、socket-sse、`utils-support-mysql-starter`）；⑤ 无额外聚合入口（数据湖业务入口即 `spring-support-datalake-starter` 本身）。不声明业务细节三方库、不靠宿主拼装必需实现。

## 6. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | `datalake.enabled`（本壳 yml 缺省 `true` 装配管理面，`DatalakeApplication` 类注释与 `application.yml` L26-28）；其余子开关见 parent datalake-starter README |
| HTTP 端点 | 支持 | `/v2/datalake/**`（parent `DatalakeManageController`/`DlServiceController`，本壳只装配，见 §4） |
| 决策客户端供给 | 支持 | `DatalakeDecisionConfiguration` 反射候选 + fail-closed（`@ConditionalOnClass` + `@ConditionalOnMissingBean(DecisionsClient)`） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3）；Sink/Stage/Collector 的 SPI 注册在 utils/parent 层，非本壳索引 |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `datalake.enabled` | 同名开关在 parent `DatalakeManageAutoConfiguration` 三 Bean 级消费（`havingValue="true"` 无 matchIfMissing）；本壳 `application.yml` 写 `true` 装配 | 本壳现状为开启（yml 已写 true）；改关则 `DatalakeServer` 与 `/v2/datalake/**` 整体不装配 |

## HTTP 端点

| 控制器 | 路径 |
|---|---|
| DatalakeManageController,DlServiceController（parent，本壳装配） | /v2/datalake/** |

## SPI

| SPI 接口 | 别名 | 实现类 | 状态 |
| --- | --- | --- | --- |
| 本模块无 SPI 提供与消费 | - | - | 未实测 |

模块级上下文见 [docs/MODULE.md](docs/MODULE.md)。

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["datalake（壳）"]
  EXT0["spring-support-common-starter"] --> CUR
  EXT1["spring-support-datalake-starter"] --> CUR
  EXT2["spring-support-datasource-starter"] --> CUR
  EXT3["spring-support-socket-sse-starter"] --> CUR
  EXT4["utils-support-datalake-sink-modbus-starter"] --> CUR
  EXT5["utils-support-kcp-starter"] --> CUR
  EXT6["utils-support-mqtt-starter"] --> CUR
  EXT7["utils-support-mysql-starter"] --> CUR
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：无
- **外部基础 starter（编译期）**：`spring-support-common-starter`、`spring-support-datalake-starter`、`spring-support-datasource-starter`、`spring-support-socket-sse-starter`、`utils-support-datalake-sink-modbus-starter`、`utils-support-kcp-starter`、`utils-support-mqtt-starter`、`utils-support-mysql-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

