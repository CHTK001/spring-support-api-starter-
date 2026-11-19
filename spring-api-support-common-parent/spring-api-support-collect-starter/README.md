# spring-api-support-collect-starter

采集调度一体化平台在 API 反应堆侧的聚合模块：以可视化流程编排为核心，复用调度平台（`spring-support-job-starter`）的作业台账做定时触发。在 `spring-support-api` 体系中属于**应用层聚合壳**。**特别说明（归属确认）**：本目录当前**没有 Java 源码**（`src/main/java/com/chua/starter` 为空目录，亦无 `src/main/resources`），仅保留 `pom.xml`、接口文档 `docs/rest-api.md` 与空的 `config/oauth.whitelist` 样例；2026-11-13 去重后，采集能力统一由依赖项 `spring-support-collect-starter`（位于 `spring-support-parent-starter` 反应堆）提供。

> **孤儿模块**：本模块 `<parent>` 指向 `spring-api-support-common-parent`，但**未列入**该聚合器与 `spring-support-api-parent` 根 POM 的任何 `<modules>`（聚合器现仅构建 9 个 `common-*`/`monitor-agent` 模块），当前**不参与聚合构建**。`spring-support-parent-starter` 根 POM 的 `dependencyManagement` 仍声明了本坐标（`com.chua:spring-api-support-collect-starter:4.0.0.51`），引用前需先 `mvn install` 到本地仓库。对外实际使用采集能力，应直接依赖 `spring-support-collect-starter`，或使用可部署应用 `spring-api-support-collect-scheduler-starter`。

## 1. 架构图

依赖的 `spring-support-*` / `utils-*` 模块与能力归属（依赖边均来自真实 `pom.xml`）：

```mermaid
flowchart TB
    subgraph API["spring-support-api-starter 反应堆"]
        TARGET["spring-api-support-collect-starter（本模块：空壳聚合，无源码）"]
        SCHED["spring-api-support-collect-scheduler-starter（可部署应用：CollectApplication 启动类 + /v2/scheduler 调度控制台）"]
    end
    subgraph PARENT["spring-support-parent-starter 反应堆"]
        COLLECT["spring-support-collect-starter（采集能力本体：engine/service/mapper/controller/notify/store）"]
        JOB["spring-support-job-starter（sys_job 作业台账 + 调度治理）"]
        HUB["spring-support-datasource-hub-starter（数据源中心台账）"]
        DS["spring-support-datasource-starter"]
        MB["spring-support-mybatis-starter"]
    end
    subgraph APICOMMON["API 通用层"]
        SYS["spring-api-support-common-system-starter（用户/登录/消息中心）"]
    end
    subgraph UTILS["utils-support-* 底层"]
        CRAWLER["utils-support-crawler-starter（抓取内核）"]
        GROOVY["utils-support-groovy-starter（脚本引擎 ScriptFlow）"]
        COMMON["utils-support-common-starter"]
    end
    TARGET --> COLLECT
    TARGET --> SYS
    TARGET --> MB
    TARGET --> DS
    TARGET --> HUB
    TARGET -. optional .-> JOB
    TARGET --> CRAWLER
    TARGET --> GROOVY
    TARGET --> COMMON
    SCHED --> COLLECT
    SCHED --> JOB
    COLLECT --> SYS
    COLLECT --> HUB
    COLLECT -. optional .-> JOB
    COLLECT --> CRAWLER
    COLLECT --> GROOVY
    COLLECT --> COMMON
```

`spring-support-collect-starter` 内部分层：`controller`（14 个 `/v2/collect/**` 控制器）→ `service`（业务规则与编排）→ `engine`（流程执行引擎与节点执行器）+ `store`（结果落库/去重）→ `mapper`/`entity`（13 张 `collect_*` 表）；横切能力为 `notify`（执行通知）、`schedule`/`job`（排期端口）、`properties`（`CollectProperties`）。

## 2. 核心流程图

启动装配流程（本模块无代码，实际装配发生在依赖链上的 `spring-support-collect-starter`）：

```mermaid
flowchart TD
    A["Spring Boot 启动（CollectApplication 或业务宿主）"] --> B["读取 META-INF/spring/...AutoConfiguration.imports"]
    B --> C["CollectAutoConfiguration"]
    B --> D["CollectScheduleConfiguration"]
    C -->|"plugin.collect.enable=true（默认）"| E["@ComponentScan com.chua.starter.collect + @MapperScan ...collect.mapper + @EnableConfigurationProperties(CollectProperties)"]
    C -->|"plugin.collect.enable=false"| X["整组 Bean 不装配，/v2/collect/** 404"]
    E --> F["14 个 Controller + Service + CollectEngine + 通知渠道 + 建表脚本 db/init/*.sql（ONCE 语义）"]
    D --> G{"容器里能否按类名找到 JobOperator？"}
    G -->|"有（引入 job-starter）"| H["JobFlowSchedulePort：流程排期落 sys_job，分组 collect-flow"]
    G -->|"无"| I["LocalOnlyFlowSchedulePort 兜底：可设计/手动执行，无定时触发"]
```

## 3. 能力清单

能力本体均由 `spring-support-collect-starter` 提供（完整端点见本模块 `docs/rest-api.md`）：

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 流程编排（CRUD/启停/克隆/校验） | `CollectFlowController` / `CollectFlowService` | `/v2/collect/flow/**` |
| 流程执行引擎 | `CollectEngine` / `CollectExecutorRegistry` / 20 余个 `Collect*Executor` | `/v2/collect/execution/run`、`/dry-run`、`/stop`、`/running`、`/inflight` |
| 任务与节点日志 | `CollectTaskController` / `CollectTaskService` | `/v2/collect/task/**` |
| 采集结果 | `CollectRecordController` / `CollectRecordService` | `/v2/collect/record/**` |
| 结果字段定义 | `CollectFieldController` / `CollectFieldService` | `/v2/collect/field/**` |
| 全局变量（密文变量 Base64 落库 + 掩码回显） | `CollectVariableController` / `CollectSecrets` | `/v2/collect/variable/**` |
| 采集数据源 | `CollectDatasourceController` / `CollectDatasourceRegistry` | `/v2/collect/datasource/**` |
| 流程分类 | `CollectCategoryController` | `/v2/collect/category/**` |
| 设计器元数据 | `CollectDesignerController` / `CollectShapeMetas` | `/v2/collect/designer/metas`、`/runtime`、`/cron/next` |
| 自定义函数库 | `CollectFunctionController` / `CollectFunctionRegistry` | `/v2/collect/function/**` |
| 执行通知 | `CollectNoticeController` / `CollectNotifyChannel`（webhook/email/station） | `/v2/collect/notice/**` |
| 流程版本快照 | `CollectFlowVersionController` | `/v2/collect/flow-version/**` |
| 告警规则 | `CollectAlertRuleController` | `/v2/collect/alert-rule/**` |
| 运行参数（yml 可读可写可复位） | `CollectSettingsController` / `CollectSettingsService` | `/v2/collect/settings/**` |
| 调度控制台出口（复用 job 治理） | `CollectSchedulerConsoleController`（位于 scheduler 应用） | `/v2/scheduler/**`（共 14 个端点，含 `/glue/engines`、`/log/content`） |
| 建表与种子数据 | `db/init/V2.0__init_all_api_collect.sql` | 13 张 `collect_*` 表，`plugin.datasource.script` ONCE 扫描执行 |

## 4. Bean 能力矩阵

本模块自身贡献 **0 个 Bean**（无源码）。随依赖链实际装配的关键 Bean：

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `CollectAutoConfiguration` 装配的一整组组件 | `@ComponentScan("com.chua.starter.collect")` + `@MapperScan("com.chua.starter.collect.mapper")` | `plugin.collect.enable=true`（缺省即开） | 可关闭；应用开启 `allow-bean-definition-overriding: true` 后同名 Bean 可覆盖 | 采集平台全部接口与服务 |
| `collectProperties` | `@ConfigurationProperties(prefix="plugin.collect")` | 随 `CollectAutoConfiguration` 注册 | 可覆盖（yml 同名键，或 `PUT /v2/collect/settings` 在线改） | 采集运行参数 |
| `collectFlowSchedulePort` | `CollectFlowSchedulePort` | 运行期按类名探测 `JobOperator`：有 → `JobFlowSchedulePort`；无 → `LocalOnlyFlowSchedulePort` | 可自行实现该接口替换 | 流程定时排期入口 |
| `collectSchedulerConsoleController` | `CollectSchedulerConsoleController` | `plugin.job.manage.enable=true` 且仅在 scheduler 应用内 | 可关闭（置 false 后仅剩 job-starter 原生 `/v2/job/**`） | 调度工作台出口 |
| 通知渠道 Bean | `CollectWebhookNotifyChannel` / `CollectEmailNotifyChannel` / `CollectStationNotifyChannel` | 均按 `plugin.collect.notify.enable=true` 装配；站内信额外 `@ConditionalOnBean(SysMessageService)`（无消息中心自动缺席） | 渠道可按 SPI 扩展 | 任务终态异步通知 |

## 5. 完整配置

本模块无 `application*.yml`；`plugin.collect.*` 逐字段核对自 `CollectProperties`（真实读取，无摆设项）：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.collect.enable` | boolean | `true` | 平台总开关，false 时整组 Bean 不装配 |
| `plugin.collect.default-thread-count` | int | `4` | 流程默认并行线程数，可被流程定义覆盖 |
| `plugin.collect.request-timeout-ms` | int | `30000` | 单次抓取默认超时毫秒 |
| `plugin.collect.request-retry-times` | int | `1` | 默认重试次数 |
| `plugin.collect.user-agent` | String | Chrome 120 UA 常量 | 默认 User-Agent |
| `plugin.collect.sql-allow-write` | boolean | `false` | SQL 节点是否允许写语句；false 只放行查询，写库走 database 节点 |
| `plugin.collect.task-timeout-ms` | long | `1800000` | 单任务最长执行毫秒（30 分钟） |
| `plugin.collect.max-record-per-task` | int | `100000` | 单任务最多落库记录数，超出丢弃并记日志 |
| `plugin.collect.preview-length` | int | `500` | 节点出参预览保留字符数 |
| `plugin.collect.node-output-limit` | int | `2000` | 节点产出留存条数上限，0/负数不限 |
| `plugin.collect.exists-batch-size` | int | `500` | exists 节点 IN 查询分片大小 |
| `plugin.collect.script.enable` | boolean | `true` | 脚本节点开关 |
| `plugin.collect.notify.enable` | boolean | `true` | 执行通知开关 |
| `plugin.collect.function.enable` | boolean | `true` | 自定义函数库开关 |
| `plugin.collect.process.enable` | boolean | `true` | 子流程节点开关 |
| `plugin.collect.process.max-depth` | int | `5` | 子流程嵌套层数上限 |
| `plugin.collect.ai.enable` | boolean | `true` | 设计器「AI 生成流程」开关 |
| `plugin.collect.ai.base-url` | String | `http://127.0.0.1:8787` | ai-starter 服务地址 |
| `plugin.collect.ai.model` | String | `deepseek-v4.1-flash` | 生成用模型名 |
| `plugin.collect.ai.trust-header` / `trust-value` | String | `x-nomi-local-trust` / `collect-designer` | 本地信任头（仅同机部署可用） |
| `plugin.collect.ai.timeout-ms` | int | `180000` | 单次生成总超时毫秒 |

端口号等部署项来自可部署应用 `spring-api-support-collect-scheduler-starter` 的 `application*.yml`（本模块无 yml）：

| 配置路径 | 默认值 | 说明 |
|---|---|---|
| `server.port` | `18190` | 服务端口 |
| `server.servlet.context-path` | `/collect/api` | 上下文路径，真实 URL = `http://host:18190/collect/api` |
| `spring.profiles.active` | `mysql` | 默认真实库；`h2` 仅显式演示，另有 `dev`/`prod` |
| `spring.datasource.url`（mysql profile） | `jdbc:mysql://127.0.0.1:3306/collect?...` | 账号 `collect`，Hikari 池 16/2 |
| `plugin.oauth.protocol` / `token-name` | `static` / `x-oauth-token` | 本地 `sys_user` 校验 + SM4 自签令牌，有效期 7200s；白名单仅放行登录/验证码/文档等 8 条 |
| `plugin.job.role` / `cluster.group` | `SINGLE` / `collect-flow` | 单机闭环调度；分组必须与采集登记一致 |
| `plugin.job.manage.enable` | `true` | 开放 `/v2/job/**` 与 `/v2/scheduler/**` 治理接口 |
| `plugin.datasource.script.scan-mode` | `ONCE` | `classpath*:db/init/*.sql` 空库才建表 |
| `plugin.cache.levels` | `[caffeine]` | 本机不跑 Redis，仅本地缓存级 |

## 6. 使用方式

Maven 坐标：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-collect-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

接入步骤：

1. **确认归属后再引入**：本模块不在任何 `<modules>` 构建列表，需先在本目录 `mvn install` 才能被解析；新代码建议直接依赖 `com.chua:spring-support-collect-starter:4.0.0.51`（能力完全一致）。
2. **需要定时调度时**，显式再引 `spring-support-job-starter`（本模块中为 `optional`，不引则流程仅手动执行，启用排期会得到明确提示）。
3. **准备数据库**：默认 MySQL/MariaDB（库名 `collect`）；H2 文件库仅作零依赖演示（`--spring.profiles.active=h2`，多进程需 `AUTO_SERVER=TRUE`）。13 张 `collect_*` 表与种子数据由 `plugin.datasource.script` 扫描各 jar 内 `db/init/*.sql` 自动创建（ONCE 语义，已有库不动结构）。
4. **登录取令牌**：`POST /collect/api/v2/user/login`（oauth `static` 协议，种子账号 `sa`/`admin`/`ops`，默认密码 `admin123`），后续请求带 `x-oauth-token` 头。
5. **使用接口**：采集面 `/v2/collect/**`，调度面 `/v2/scheduler/**`（及 job-starter 原生 `/v2/job/**`）。

依赖的数据库/中间件：MySQL/MariaDB（默认）或 H2（演示）；缓存仅 caffeine 即可启动（部署机启用 Redis 时把 `redis` 加回 `plugin.cache.levels`）；调度为内嵌 SINGLE 角色，无需外部调度中心。

## 7. 使用场景

- **适用**：需要可视化拖拽编排采集流程（网页/接口抓取、字段抽取、SQL/整批入库）；想把采集排期并入统一 `sys_job` 作业台账；需要任务、结果、变量、函数、通知、告警的完整管理面。
- **不适用**：只要一个嵌入式 HTTP 抓取工具（直接用 `utils-support-crawler-starter`）；要做通用分布式调度平台（直接用 `spring-support-job-starter`）；采集逻辑完全固定、无需可视化编排的极简场景。
- **与相邻模块取舍**：`spring-support-collect-starter` 是能力本体，新集成首选；本模块是 API 反应堆侧的聚合壳，仅为兼容既有引用与文档留存；`spring-api-support-collect-scheduler-starter` 是开箱可部署应用（含启动类、`/v2/scheduler` 控制台、OSGi 插件中心 `/osgi/**`），要「直接跑起来」选它。

## 8. 扩展点

- `CollectShapeExecutor`（`engine/spi`）：注册自定义节点 shape，进入 `CollectExecutorRegistry` 后自动出现在 `/v2/collect/designer/metas` 与运行期分发中。
- `CollectFunctionProvider` / `CollectFunctionRegistry`：扩展自定义函数，编译通过后 `${name(...)}` 表达式与脚本 `fn.name(...)` 均可调用。
- `CollectNotifyChannel`：执行通知渠道 SPI（内置 webhook/email/站内信，站内信带 `@ConditionalOnBean`，无消息中心时自动缺席）。
- `CollectFlowSchedulePort`：排期端口，可自行实现替换默认的 `JobFlowSchedulePort` / `LocalOnlyFlowSchedulePort`。
- `CollectFlowProvider` / `CollectDedupStore` / `CollectSink`：流程来源、去重存储、结果下沉的可替换点。
- 抓取器 SPI：`request` 节点 `fetcher` 参数按名称选择（默认 `http`），由 `utils-support-crawler-starter` 提供；脚本引擎走 common-starter `ScriptProvider` SPI（groovy 实现 `ScriptFlow`）。

## 9. 常见问题

1. **目录在仓库里，为什么 `mvn` 构建不到它？** 它是孤儿模块：`<parent>` 指向 `spring-api-support-common-parent` 但未列入其 `<modules>`（聚合器 README「孤儿模块说明」同此口径）。要恢复构建需先确认业务归属并登记模块；要使用能力请依赖 `spring-support-collect-starter`。
2. **引入依赖后 `/v2/collect/**` 全部 404？** 检查 `plugin.collect.enable` 是否被置为 `false`（false 时整组 Bean 不装配）；确认自动装配 imports（`CollectAutoConfiguration`、`CollectScheduleConfiguration`）未被排除，且未手动屏蔽 `com.chua.starter.collect` 扫描。
3. **流程配了 cron 却不触发？** 两种可能：未引入 `spring-support-job-starter`（此时 `LocalOnlyFlowSchedulePort` 兜底，只有手动执行没有定时）；或 `plugin.job.cluster.group` 与采集登记分组 `collect-flow` 不一致，Leader 扫描捞不到台账行。
4. **分页接口为什么取不到列表？** 分页返回 `ReturnPageResult` 会被 `ApiUniformResponseBodyAdvice` 再包一层，取值路径是 `resp.data.data.data`（列表）与 `resp.data.data.total`（总数），外层 `code` 是字符串 `"00000"`；详见 `docs/rest-api.md` §0.2/§0.5。
