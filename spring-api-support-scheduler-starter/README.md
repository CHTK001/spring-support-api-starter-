# spring-api-support-scheduler-starter

数据采集与调度的一体化可部署载体：把采集系统 `spring-support-collect-starter` 与调度系统 `spring-support-job-starter` 装配成一个可直接 `java -jar` 运行的 Spring Boot 应用。本模块只含启动类 `CollectApplication` 与调度控制台出口 `CollectSchedulerConsoleController`，不含业务实现。在 `spring-support-api-starter` 体系中属于**应用层**：同级的 `spring-api-support-*-starter` 多为契约/装配层，本模块是其中的可运行交付形态，依赖方向遵循 `spring-support-api-* → spring-support-parent → utils-*`。

## 1. 架构图

```mermaid
flowchart TB
    subgraph APP["spring-api-support-scheduler-starter（本模块：装配与打包）"]
        MAIN["CollectApplication 启动类<br/>扫描 collect.scheduler / system / service<br/>业务 Mapper 由各 starter 自行注册"]
        CONSOLE["CollectSchedulerConsoleController<br/>/v2/scheduler/** 调度控制台出口"]
        CONF["application*.yml + logback-spring.xml<br/>打包时外置到 config/"]
    end
    subgraph COLLECT["spring-support-collect-starter（采集系统）"]
        ENG["CollectEngine 执行引擎 + 23 类节点执行器"]
        CTL["14 个 /v2/collect/** 控制器"]
        PORT["CollectFlowSchedulePort 流程排期契约"]
    end
    subgraph JOB["spring-support-job-starter（调度系统）"]
        GOV["JobGovernanceService + JobManageController /v2/job/**"]
        LOOP["JobLeaderLoop：SINGLE 角色自带 Leader 扫描与执行"]
    end
    OSGI["spring-support-osgi-starter<br/>/osgi/** 插件中心（Felix）"]
    BRIDGE["spring-support-collect-starter<br/>JobFlowSchedulePort / CollectFlowJobHandler"]
    CONTRACT["common 层契约<br/>CollectAiInvoker / TenantDatasourceLookup<br/>缺实现时明确降级"]
    DB[("194 本机 MySQL，默认 127.0.0.1:3306/collectdb<br/>生产与验收使用真实数据库")]
    MAIN --> CONSOLE
    CONSOLE --> GOV
    MAIN --> CTL
    CTL --> ENG
    CTL --> PORT
    PORT --> BRIDGE
    BRIDGE --> LOOP
    LOOP --> GOV
    MAIN --> OSGI
    MAIN --> BRIDGE
    ENG --> CONTRACT
    ENG --> DB
    LOOP --> DB
```

## 2. 核心流程图

定时采集的数据流（流程登记 → 调度扫描 → 引擎执行 → 结果与日志）：

```mermaid
flowchart TD
    A["流程设计器保存流程（含 cron）"] --> B["JobFlowSchedulePort.declare<br/>sys_job 登记一行：jobKey=collect-flow-流程ID，group=collect-flow<br/>并向 JobHandlerFactory 注册 CollectFlowJobHandler"]
    B --> C["JobLeaderLoop 单秒扫描 sys_job<br/>只捞 group=collect-flow 的行"]
    C -->|cron 到期| D["派发 CollectFlowJobHandler"]
    D --> E["CollectExecutionService 启动流程执行"]
    E --> F["CollectEngine 按图编排节点：<br/>request / sql / database / script / extract / output …"]
    F --> G["采集结果与节点产出落库"]
    F --> H["任务终态投递执行通知"]
    G --> I["调度控制台 /v2/scheduler/** 与 /v2/job/**<br/>查询运行态与执行日志"]
    H --> I
```

cron 为空的流程只登记不派发（`JobSpec.TYPE_NONE`），"能不能定时跑"在台账里一眼可查；旧的 `collect.scheduler.tick` 轮询心跳已由 `JobFlowSchedulePort.removeLegacyTick()` 清理。

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 启动与装配 | `CollectApplication` | `main`（可执行薄 jar） |
| 调度控制台出口 | `CollectSchedulerConsoleController` | `/v2/scheduler/**`（14 个端点：`/summary`、`/page`、`/detail/{jobKey}`、`/save`、`/schedule`、`/status`、`/trigger`、`/executors`、`/nodes`、`/log/page`、`/log/content`、`/log/cleanup`、`/glue/engines`、`DELETE /{jobKey}`） |
| 流程设计与执行 | `CollectFlowController`、`CollectDesignerController`、`CollectExecutionController`、`CollectFlowVersionController` | `/v2/collect/flow`、`/v2/collect/designer`、`/v2/collect/execution`、`/v2/collect/flow-version` |
| 任务、结果与告警 | `CollectTaskController`、`CollectRecordController`、`CollectAlertRuleController` | `/v2/collect/task`、`/v2/collect/record`、`/v2/collect/alert-rule` |
| 变量、函数、数据源 | `CollectVariableController`、`CollectFunctionController`、`CollectDatasourceController`、`CollectFieldController`、`CollectCategoryController`、`CollectSettingsController`、`CollectNoticeController` | `/v2/collect/variable`、`/v2/collect/function`、`/v2/collect/datasource` 等 |
| 流程排期登记 | collect 的 `JobFlowSchedulePort`、`CollectJobAutoConfiguration` | `sys_job` 台账（分组 `collect-flow`），由 job-starter 内置 MyBatis 台账持久化 |
| 调度治理 | `JobManageController`、`JobGovernanceService`（job-starter） | `/v2/job/**` |
| 插件中心 | `OsgiMonitorController`（osgi-starter） | `/osgi/**` |
| 认证 | common-system-starter 登录服务（static 协议） | `/v2/user/login`，令牌头 `x-oauth-token` |

采集与调度是两个平级系统：采集侧把流程登记成 `sys_job` 台账行（分组 `collect-flow`），调度侧只共用这张台账；调度侧接口走 job-starter 的 `/v2/job/**`，本模块另开 `/v2/scheduler/**` 作为控制台出口。两组接口都受统一认证过滤器保护。

## 4. Bean 能力矩阵

本模块自身不声明任何 `@Bean`；下表为它启用或装配的关键 Bean（均来自真实自动配置代码）：

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `CollectSchedulerConsoleController` | `@RestController` | 组件扫描 + `plugin.job.manage.enable=true` | 应用自身扫描类，不参与自动配置覆盖 | `/v2/scheduler/**` 调度控制台 |
| `collectFlowSchedulePort` | `CollectFlowSchedulePort` | `CollectScheduleConfiguration` 自动装配；容器有 `JobOperator` → `JobFlowSchedulePort`，否则 `LocalOnlyFlowSchedulePort` | 可（应用开启 `allow-bean-definition-overriding`） | 流程排期写入/读取 `sys_job` |
| `jobNodeId` | `String` | `@ConditionalOnMissingBean`；取 `plugin.job.node-id`，缺省按 `主机名-pid-随机` 推导 | 可覆盖 | 集群节点标识 |
| `jobTaskScheduler` | `TaskScheduler` | `@ConditionalOnMissingBean` | 可覆盖 | `@Scheduled` 调度线程池 |
| `jobOperator` | `DefaultJobOperator` | `@ConditionalOnMissingBean` | 可覆盖 | `sys_job` 台账唯一写入口（登记/启停/派发/删除） |
| `jobGovernanceService` | `JobGovernanceService` | Servlet Web + `plugin.job.manage.enable=true` + `@ConditionalOnMissingBean` | 可覆盖 | 调度治理公共实现，两套 HTTP 出口共用 |
| `jobManageController` | `JobManageController` | 同上 | 可覆盖 | `/v2/job/**` 治理端点 |
| `CollectProperties` / `ApiProperties` | `@ConfigurationProperties` | `@EnableConfigurationProperties` 显式启用 | 属性值可按配置覆盖 | `plugin.collect.*` 与 API 通用配置 |

## 5. 完整配置

基础配置（`application.yml`，默认激活 `mysql` profile）：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `spring.application.name` | String | `collect` | 应用名，也是日志目录名 |
| `spring.profiles.active` | String | `mysql` | 默认真实库；可切 `dev`/`prod` |
| `spring.main.allow-circular-references` | boolean | `true` | 兼容既有 ServiceImpl 自注入 |
| `spring.main.allow-bean-definition-overriding` | boolean | `true` | 兼容多 starter 同名 Bean |
| `server.port` | int | `18190` | 服务端口 |
| `server.servlet.context-path` | String | `/collect/api` | 上下文路径 |
| `server.http2.enabled` | boolean | `true` | 开启 HTTP/2 |
| `mybatis-plus.mapper-locations` | String | `classpath*:mapper/**/*.xml` | Mapper XML 扫描位置 |
| `plugin.cors.enable` / `plugin.log.enable` / `plugin.mybatis.enable` | boolean | `true` | 通用插件开关 |
| `plugin.oauth.enable` | boolean | `true` | 统一认证过滤器 |
| `plugin.oauth.protocol` | String | `static` | 本地校验 `sys_user`，SM4 自签令牌，不依赖外部认证服务器 |
| `plugin.oauth.address` / `auth-address` | String | `http://127.0.0.1:18190/collect/api` | 本应用接口前缀 |
| `plugin.oauth.login-address` | String | `/#/login` | 未认证回跳（前端 SPA 路由） |
| `plugin.oauth.token-name` | String | `x-oauth-token` | 令牌请求头 |
| `plugin.oauth.static-token-expire-seconds` | int | `7200` | 令牌有效期 |
| `plugin.oauth.use-default-whitelist` | boolean | `false` | 改用下面的精简白名单 |
| `plugin.oauth.whitelist` | list | `/v2/user/login`、`/v2/user/logout`、`/v2/user/refresh-token`、`/**/captcha`、`/v3/api-docs/**`、`/doc.html` 等 | 免认证路径 |
| `plugin.job.enable` | boolean | `true` | 调度系统总开关 |
| `plugin.job.role` | enum | `SINGLE` | 单机闭环；可选 `SCHEDULER`/`EXECUTOR` |
| `plugin.job.cluster.group` | String | `collect-flow` | Leader 扫描分组，必须与采集登记分组一致 |
| `plugin.job.manage.enable` | boolean | `true` | 开放 `/v2/job/**` 与 `/v2/scheduler/**` 治理接口 |
| `plugin.osgi.enabled` | boolean | `true` | Felix 插件框架 |
| `plugin.osgi.storage` | String | `./osgi-cache` | Felix 持久化目录 |
| `plugin.osgi.endpoint.enabled` / `manage-enabled` | boolean | `true` / `true` | `/osgi/**` 开放及允许变更 |
| `plugin.osgi.deploy.directory` | String | `./osgi-deploy` | 插件 jar 落盘目录 |
| `plugin.collect.enable` | boolean | `true` | 采集系统总开关 |
| `plugin.collect.script.enable` | boolean | `true` | 脚本节点 |
| `plugin.collect.notify.enable` | boolean | `true` | 执行通知 |
| `plugin.collect.function.enable` | boolean | `true` | 自定义函数库 |
| `plugin.collect.process.enable` / `max-depth` | boolean/int | `true` / `5` | 子流程节点及嵌套层数上限 |

`plugin.collect.*` 其余字段（`CollectProperties`，yml 未覆盖时按类内默认值生效）：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.collect.default-thread-count` | int | `4` | 流程默认并行线程数 |
| `plugin.collect.request-timeout-ms` | int | `30000` | 单次抓取默认超时毫秒 |
| `plugin.collect.request-retry-times` | int | `1` | 默认重试次数 |
| `plugin.collect.sql-allow-write` | boolean | `false` | SQL 节点写语句开关（默认只放行查询） |
| `plugin.collect.task-timeout-ms` | long | `1800000` | 单任务最长执行 30 分钟 |
| `plugin.collect.max-record-per-task` | int | `100000` | 单任务最多落库记录数 |
| `plugin.collect.preview-length` | int | `500` | 节点出参预览字符数 |
| `plugin.collect.node-output-limit` | int | `2000` | 节点产出留存条数上限 |
| `plugin.collect.exists-batch-size` | int | `500` | 「查已存在」IN 查询分片大小 |
| `plugin.collect.ai.base-url` | String | `http://127.0.0.1:8787` | ai-starter 地址（设计器 AI 生成流程） |
| `plugin.collect.ai.model` | String | `deepseek-v4.1-flash` | 生成用模型名 |
| `plugin.collect.ai.timeout-ms` | int | `180000` | 单次生成总超时 |

数据源与中间件按 profile 生效（端口、库名以 yml 实际值为准）：

| 配置路径 | profile | 实际值 |
|---|---|---|
| `spring.datasource.url` | mysql（默认） | `${COLLECT_DB_URL:jdbc:mysql://127.0.0.1:3306/collectdb?...&serverTimezone=Asia/Shanghai}`；宿主部署于 194 |
| `spring.datasource.username` / `password` | mysql | `${COLLECT_DB_USER:root}` / `${COLLECT_DB_PASSWORD}`，由部署环境注入 |
| `spring.datasource.url` | dev | 同上，口令取 `${COLLECT_DB_PASSWORD:}` |
| `spring.datasource.url` | prod | 同 mysql；口令 `${COLLECT_DB_PASSWORD}` 缺失即启动失败 |
| `spring.data.redis.host` / `port` | mysql / dev / prod | `${COLLECT_REDIS_HOST:127.0.0.1}` / `${COLLECT_REDIS_PORT:6379}`；宿主部署于 194，Redis 只监听同机回环地址 |
| `spring.data.redis.password` | mysql / dev / prod | `${COLLECT_REDIS_PASSWORD:}`，由部署环境注入 |
| `spring.sql.init.mode` | 全部 | `never`（建表交给 `plugin.datasource.script`，避免两套建表逻辑打架） |
| `plugin.datasource.script.scan-mode` / `data-scan-mode` | 全部 | `ONCE` / `ONCE`（空库首次建表/初始化数据后不再动结构） |
| `plugin.cache.enabled` / `levels` | mysql | `true` / `[caffeine]`（本机不跑 Redis 时必须显式声明） |
| `plugin.redis.server.enable` | dev / prod | `true` / `${COLLECT_REDIS_ENABLE:false}` |

## 6. 使用方式

Maven 坐标：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-scheduler-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

作为可部署应用使用（推荐）：在模块目录执行 `mvn package`，得到 `target/spring-api-support-scheduler-starter-4.0.0.51.jar` 与外置的 `lib/`（全部运行期依赖）、`config/`（yml 与 logback，外部配置优先级高于包内）。启动：

```bash
java -jar target/spring-api-support-scheduler-starter-4.0.0.51.jar
# 生产 profile + 换库：系统属性（或同名环境变量）替代外置 config，不必重新打包
# 注意 -D 必须写在 -jar 之前，写在后面只会被当成普通启动参数而失效
java -DCOLLECT_DB_URL=jdbc:mysql://host:3306/collect \
     -DCOLLECT_DB_USER=collect -DCOLLECT_DB_PASSWORD=*** \
     -jar app.jar --spring.profiles.active=prod
```

接入步骤：

1. 准备数据库：宿主部署于 194，默认 `mysql` profile 连同机 `127.0.0.1:3306/collectdb`，设置 `COLLECT_DB_PASSWORD`；表结构由各模块 jar 内 `db/init` 脚本首次启动时按 `scan-mode=ONCE` 创建。194 当前 root 仅允许 localhost，局域网能够连接 TCP 不代表账号允许远程登录；异机部署通过 `COLLECT_DB_URL` 与合适账号覆盖连接。Redis 仅监听 194 的 `127.0.0.1:6379`，勿修改对外监听范围。
2. 启动后访问 `http://127.0.0.1:18190/collect/api`，接口文档在 `/doc.html`；先调 `/v2/user/login` 拿令牌，后续请求带 `x-oauth-token` 头。
3. 多节点部署三条铁律（见 `application-prod.yml` 注释）：两节点必须连同一个库（`sys_job` 是采集与调度的唯一共享面）；`SCHEDULER` 角色必须配套 `EXECUTOR` 或同组 `SINGLE`；Redis 要么共用要么两边都关（`COLLECT_REDIS_ENABLE`）。

依赖的数据库/中间件：MySQL/MariaDB（必须）；Redis 可选（分布式锁与会话共享）；无消息队列等外部中间件（站内消息由 common-system-starter 消息中心提供，因此本模块不引 `spring-api-support-common-message-starter`，避免 `SysMessage*` 同名 Bean 冲突）；「AI 生成流程」需要同机部署 ai-starter（默认 `http://127.0.0.1:8787`）。

## 7. 使用场景

适用：

- 需要"可视化流程设计 + 定时采集 + 调度治理"一体化交付、希望一个 jar 直接部署的场景；
- 单机闭环（`SINGLE`，默认）或标准三节点（`SCHEDULER`+`EXECUTOR`+`SINGLE`）的采集集群；
- 需要通过 OSGi 插件在运行期增减能力的插件化场景。

不适用：

- 只想把采集能力作为库嵌入既有服务 —— 直接依赖 `spring-support-collect-starter` 即可（无 job-starter 时排期自动降级为 `LocalOnlyFlowSchedulePort`，流程照常设计与手动执行，仅无定时触发）；
- 只需要调度台账与治理 —— 用 `spring-support-job-starter`；
- 需要完整租户管理面的系统 —— 本应用仅打包 tenant 契约类（为 datapool 的 `DatasourceTenantLookupAdapter` 提供接口），不扫描 `com.chua.starter.tenant`、不启用租户服务端；
- 想用嵌入式库（H2 / SQLite）跑演示 —— 生产部署壳按 R7 不携带嵌入式数据库，演示请另起临时模块或把 `COLLECT_DB_URL` 指向真实库。

与相邻模块取舍：同仓库的 `spring-api-support-system-starter` / `spring-api-support-oauth-starter` 提供独立系统能力；本部署壳以实际 POM 为准装配 collect、datalake 与 job，不默认引入 AI 业务。需要 AI 时由 `spring-api-support-common-ai-starter` 提供，采集执行器通过契约消费，不在本模块实现 AI 业务。

## 8. 扩展点

- `CollectFlowSchedulePort`：采集排期端口。`CollectScheduleConfiguration` 按容器内有无 `JobOperator` 选择台账实现或本地兜底，可提供自定义 Bean 替换排期策略。
- `JobHandlerFactory`：运行期任务处理器注册表。采集的 `CollectFlowJobHandler` 即经 `JobFlowSchedulePort.declare` 注册；业务可注册自己的 handler 接入调度派发。
- 采集节点 SPI（`engine/spi` 包）：`CollectShapeExecutor`、`CollectShapeMeta`、`CollectFunctionProvider`、`CollectFlowProvider` 等契约，配合 `CollectExecutorRegistry` / `CollectFunctionRegistry` 扩展节点类型与函数库；内置 request、sql、database、script、extract、neo4j、influxdb、ai、agent 等 23 类执行器。
- job-starter 的 `JobRepository`、`JobLogSink`、`JobLogRepository` 均为 `@ConditionalOnMissingBean`，可替换存储实现（classpath 有 MyBatis-Plus 时日志仓库自动切到 `mybatisJobLogRepository` 并标 `@Primary`）。
- OSGi 插件：通过 `/osgi/**` 上传/安装/升级/启停/卸载 bundle，运行期扩展能力；`plugin.osgi.endpoint.manage-enabled=false` 可降级为只读浏览。

## 9. 常见问题

1. **任务一直不跑（且无报错）**：先查 `plugin.job.cluster.group` 是否为 `collect-flow`——Leader 单秒扫描只捞该分组的 `sys_job` 行；再确认采集与调度两个节点连的是同一个库，分库后调度端永远扫不到流程。
2. **`SCHEDULER` 角色抢到租约后任务静默丢弃**：`SCHEDULER` 只下发不执行，且下发命令不带脚本正文；同组内必须有 `SINGLE` 或已连上的 `EXECUTOR`，只有 `SCHEDULER` 时到期任务既不执行也不报错。
3. **启动报 `CacheManager … required a single bean, but 10 were found`**：本机不跑 Redis 时必须显式声明 `plugin.cache.levels: [caffeine]`（见 `application-mysql.yml`），否则容器里存在多个无 `@Primary` 的 CacheManager，按类型注入即失败。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无本壳总开关；聚合链路按 job/collect 各自门控装配：`plugin.collect.enable`（总开关，matchIfMissing）、`plugin.job.enable/role`（enable matchIfMissing、role SINGLE 缺省分流）、`plugin.job.manage.enable`（治理端点无 matchIfMissing），详见下开关表 |
| HTTP 端点 | 支持（聚合装配） | `/v2/collect/**`（collect-starter 控制器）与 `/v2/job/**`（job 治理面，本壳 `plugin.job.manage.enable=true` 已开） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.collect.enable` | `@ConditionalOnProperty(prefix="plugin.collect", name="enable", havingValue="true", matchIfMissing=true)`（collect 总装配 + 全部控制器，与 parent collect 模块同口径） | 开启（不配置即整套装配） |
| `plugin.job.enable` | `@ConditionalOnProperty(prefix="plugin.job", name="enable", havingValue="true", matchIfMissing=true)`（job 类级总开关） | 开启 |
| `plugin.job.role` | 按值分流：`SCHEDULER`/`EXECUTOR` 无 matchIfMissing，`SINGLE` 带 `matchIfMissing=true`（本壳 yml 显式 `SINGLE` 单机自调度+自执行） | `SINGLE` |
| `plugin.job.manage.enable` | `@ConditionalOnProperty(prefix="plugin.job", name="manage.enable", havingValue="true")`（治理服务与控制器两 Bean，无 matchIfMissing + Servlet Web 双条件；本壳 yml 已置 true） | 关闭（无 `/v2/job/**` 治理端点） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["scheduler（壳）"]
  EXT0["spring-support-collect-starter"] --> CUR
  EXT1["spring-support-datalake-starter"] --> CUR
  EXT2["spring-support-job-starter"] --> CUR
  EXT3["spring-support-osgi-starter"] --> CUR
  EXT4["spring-support-swagger-starter"] --> CUR
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：无
- **外部基础 starter（编译期）**：`spring-support-collect-starter`、`spring-support-datalake-starter`、`spring-support-job-starter`、`spring-support-osgi-starter`、`spring-support-swagger-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

