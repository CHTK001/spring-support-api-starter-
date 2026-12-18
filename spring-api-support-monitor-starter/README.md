# spring-api-support-monitor-starter

服务器监控中心应用模块（启动类 `MonitorServerApplication`），装配服务器/组件布局。ACME 完整业务由 `spring-api-support-common-server-starter` 提供，本模块通过依赖装配，不再持有 ACME 控制器、服务、持久层、任务或建表脚本。证书页位于前端 `pages/server`，管理接口统一使用 `/v1/cert/**`。

> **APM 已移除（2026-12-11 用户决定）**：`spring-support-apm-*` 整族删除，本模块不再提供 `/api/apm/**`（系统指标代理）与 APM 操作日志；下文涉及 APM 的内容仅作历史参考。链路追踪统一走 Logger（`spring-support-logger-opentelemetry-starter` / `spring-support-logger-skywalking-starter`）。

> 历史说明：Docker 软件库（在线搜索/私有仓库同步）功能于 2026-07-28 暂时移除，相关接口（`/v1/system/soft/*`）暂不可用，后续按需恢复。

## 1. 架构图

```mermaid
flowchart TB
    subgraph app["应用层：spring-api-support-monitor-starter"]
        A1["MonitorServerApplication（@SpringBootApplication + @MapperScan + @EnableScheduling）"]
        subgraph ctl["controller 层"]
            C1["MonitorServerController /v1/gen/server"]
            C2["ServerLayoutController /v1/gen/server/layout"]
            C3["ServerComponentLayoutController /monitor/server/component/layout"]
            C6["SystemMetricController /api/apm"]
        end
        subgraph svc["service 层"]
            S1["MonitorServerService / 服务器与组件布局服务"]
            S3["SystemMetricRegistry 数据源路由与探测"]
        end
        subgraph infra["mapper / job / agent"]
            M1["MyBatis Mapper（monitor_server、monitor_sys_gen_server_*）"]
            P1["SystemMetricProvider SPI（none / skywalker）"]
        end
        A1 --> ctl --> svc --> infra
    end
    subgraph base["spring-support 依赖"]
        B1["spring-support-common-starter"]
        B2["spring-support-mybatis-starter"]
        B3["spring-support-datasource-starter"]
        B4["spring-support-job-starter"]
        B5["spring-support-socket-starter / socket-io-starter"]
        B6["spring-api-support-common-server-starter（含 ACME 完整业务）"]
        B7["spring-api-support-common-service-starter"]
        B8["spring-api-support-oauth-starter"]
        B9["spring-support-collect-starter（含 sys_job 排期与告警）"]
    end
    M1 --> B2
    M1 --> B3
    app --> B1
    app --> B9
    B9 --> B4
    app --> B5
    app --> B6
    app --> B7
    app --> B8
```

## 2. ACME 业务边界

ACME 的控制器、服务、任务与三张表均归 `spring-api-support-common-server-starter`；本模块只通过依赖装配，不定义任何 ACME 业务实现。

```mermaid
flowchart LR
    FE["pages/server 证书页"] -->|"POST /v1/cert/apply"| CTRL["server: AcmeCertificateController"]
    CTRL --> SVC["server: AcmeCertificateServiceImpl"]
    SVC --> SUP["server: AcmeCertificateSupport（acme4j 客户端）"]
    SUP --> LE["Let's Encrypt ACME 服务器"]
    SVC -->|"验证资源未就绪：返回 certId，验证指引写入 acme_authz_urls"| ODB[("monitor_acme_order")]
    LE -->|"HTTP-01：GET /.well-known/acme-challenge/{token}"| CH["server: AcmeChallengeController"]
    CH --> CHS["server: AcmeChallengeService"]
    SVC -->|"验证通过后签发：证书链 + 私钥 PEM 落库"| CDB[("monitor_acme_certificate")]
    JOB["server: AcmeCertificateRenewJob（cron: monitor.acme.renew-cron）"] -->|"checkAndRenewSoonExpired 续签到期证书"| SVC
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 服务器主机管理 | `MonitorServerController`、`MonitorServerServiceImpl` | `/v1/gen/server/page`、`/list`、`/options`、`/detail/{serverId}`、`/save`、`/update`、`/remove/{serverId}` |
| 服务器布局 | `ServerLayoutController`、`MonitorSysGenServerLayoutServiceImpl` | `/v1/gen/server/layout/**`：列表、默认布局、保存/更新/删除、从组件生成、应用、复制、按类型查询、组件图表配置 |
| 组件布局 | `ServerComponentLayoutController`、`MonitorSysGenServerComponentLayoutServiceImpl` | `/monitor/server/component/layout/**`：查询、保存/更新/删除、批量位置、启停、统计、复制、重置 |
| ACME 账户/证书/订单（server 提供） | `spring-api-support-common-server-starter` 的 ACME 服务族 | `/v1/cert/**`：账户 CRUD、申请、续签、吊销、下载、重新验证、订单、统计 |
| ACME HTTP-01 验证（server 提供） | `spring-api-support-common-server-starter` 的 challenge 服务 | `GET /.well-known/acme-challenge/{token}` |
| 证书自动续签（server 提供） | `spring-api-support-common-server-starter` 的续签任务 | `@Scheduled(cron = ${monitor.acme.renew-cron:0 0 2 * * ?})` |
| 系统指标（APM）代理 | `SystemMetricController`、`SystemMetricRegistry`、`SystemMetricProvider` SPI | `/api/apm/**`（GET/POST/PUT/DELETE/PATCH）、`/api/apm/stream`（SSE）、`/api/apm/provider` |
| APM 自动装配 | `SystemMetricAutoConfiguration`、`SystemMetricControllerRegistrar` | `META-INF/spring/...AutoConfiguration.imports` |
| ACME 自动装配（server 提供） | `com.chua.starter.server.support.acme.config.AcmeAutoConfiguration` | server 的 `AutoConfiguration.imports`；原生 `/v1/cert/**` |
| 运行时配置注册 | `RuntimeGlobalSettingProvider`（`@Spi("runtime")`） | 实现 `GlobalSettingProvider` SPI，注册 AI 运行时开关项 |
| Mock Redis（H2 模式） | `MonitorRedisConfig` | 提供 H2 本地模式下的 Redis 占位 Bean |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `systemMetricRegistry` | `SystemMetricRegistry` | Servlet Web 应用且 `system.metric.enable=true`（默认开），见 `SystemMetricAutoConfiguration` | 可（`@ConditionalOnMissingBean`） | `/api/apm/**` 数据源路由、自动探测与缓存 |
| `noneSystemMetricProvider` | `NoneSystemMetricProvider` | 同上 | 可（`@ConditionalOnMissingBean`） | 无观测后端时返回形状正确的降级空数据 |
| `skywalkingSystemMetricProvider` | `SkywalkingSystemMetricProvider` | 同上 | 可（`@ConditionalOnMissingBean`） | 对接 SkyWalking OAP GraphQL 并翻译成前端契约 |
| `com.chua.starter.monitor.controller.apm.SystemMetricController` | `SystemMetricController` | `SystemMetricControllerRegistrar` 按类型查重后注册，避免与宿主组件扫描重复 | 可（声明同类型 Bean 替换） | APM 统一入口；防止同名 Bean 导致 Ambiguous handler methods |
| `monitorAcmeAccountMapper` / `monitorAcmeCertificateMapper` / `monitorAcmeOrderMapper` | server 的 `MonitorAcme*Mapper` | `monitor.acme.enabled=true`（默认开），由 server 的 `AcmeAutoConfiguration` 扫描 | — | ACME 三表访问；宿主不补扫描 |
| `acmeCertificateServiceImpl` | server 的 `AcmeCertificateServiceImpl` | server 的 `AcmeAutoConfiguration` 组件扫描 | — | 证书申请/续签/吊销/重验证/统计核心实现 |
| `acmeCertificateRenewJob` | server 的 `AcmeCertificateRenewJob` | `monitor.acme.enabled=true`；server 自动配置启用调度 | — | 每日定时检查并自动续签临近到期证书 |
| `redisConnectionFactory` / `redisTemplate` | `LettuceConnectionFactory` / `RedisTemplate` | `MonitorRedisConfig`（H2 Mock 场景，指向 127.0.0.1:16380 但 `getConnection` 返回 null） | 可 | H2 本地模式下的 Redis 占位，避免无 Redis 时装配失败 |

## 5. 完整配置

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `server.port` | int | `19170` | 独立部署监听端口（`application.yml`） |
| `server.servlet.context-path` | String | `/` | 使用根上下文，与统一宿主及前端原生接口路径一致 |
| `spring.application.name` | String | `monitor` | 应用名 |
| `spring.profiles.active` | String | `mysql` | 默认激活 profile |
| `spring.profiles.include` | list | `mybatis` | 追加加载的 profile |
| `spring.main.allow-bean-definition-overriding` | boolean | `true` | 允许 Bean 定义覆盖，解决同名冲突 |
| `spring.autoconfigure.exclude` | list | `...EnableAuthServerConfiguration` 等 | 排除 OAuth 认证服务端等不适配本应用的自动装配 |
| `mybatis-plus.mapper-locations` | String | `classpath*:mapper/**/*.xml` | Mapper XML 位置（`application-mybatis.yml`） |
| `monitor.acme.enabled` | boolean | `true` | 是否启用 server 提供的 ACME 模块（控制器、服务、Mapper、Job） |
| `monitor.acme.renewDaysBefore` | int | `30` | 到期前多少天触发续签（relaxed binding 亦可写 `renew-days-before`） |
| `monitor.acme.renew-cron` | String | `0 0 2 * * ?` | 续签检查 cron（`@Scheduled` 占位符默认值；`AcmeProperties` 未绑定该字段，仅由 `AcmeCertificateRenewJob` 读取） |
| `system.metric.enable` | boolean | `true` | 是否启用 `/api/apm/**` 接口；`false` 整体关闭 |
| `system.metric.provider` | String | `auto` | 数据源模式：`auto` / `none` / `skywalker` |
| `system.metric.probeTimeoutMs` | int | `800` | 单个后端探测超时（毫秒） |
| `system.metric.cacheSeconds` | int | `30` | 自动探测结果缓存时长（秒） |
| `system.metric.forwardTimeoutMs` | int | `10000` | 数据转发超时（毫秒） |
| `system.metric.skywalking.oapUrl` | String | `""` | SkyWalking OAP HTTP 地址，如 `http://127.0.0.1:12800` |
| `spring.datasource.url`（mysql profile） | String | `jdbc:p6spy:mysql://172.16.0.40:3306/report?...` | P6Spy 包装的 MySQL 数据源 |
| `spring.datasource.password` | String | `${MONITOR_DB_PASSWORD:}` | 数据库密码，经环境变量注入 |
| `spring.data.redis.host` / `port` | String / int | `127.0.0.1` / `6379`（mysql）、`localhost` / `6379`（dev） | Redis 连接（mysql/dev profile） |
| `plugin.datasource.script.scan-mode` | String | `ALWAYS` | FlywayLike 建表脚本扫描模式（classpath*:db/init/*.sql） |
| `plugin.oauth.enable` | boolean | `false` | OAuth 客户端开关 |
| `plugin.socket.enable` | boolean | `true`（mysql）/ `false`（dev） | Socket.IO 开关；ACME 部分链路依赖 Socket.IO |
| `plugin.api.platform.name` | String | `MONITOR` | 平台标识 |

ACME 默认配置由 server 的 `AcmeProperties` 提供（`enabled=true`、`renewDaysBefore=30`、`applyTimeoutMinutes=15`）；dev/h2 profile 中的 `monitor.acme.enabled=false` 仅用于关闭宿主中的该能力。

## 6. 使用方式

Maven 坐标：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-monitor-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

主后端装配：

1. 本模块的 `SystemMetricAutoConfiguration` 与依赖 server 的 `AcmeAutoConfiguration` 各自通过所属模块的 `AutoConfiguration.imports` 装配；
2. `/api/apm/**` 加依赖即生效；ACME 前后端统一使用 `/v1/cert/**`，Vite 直接转发到主后端，无路径剥离或别名过滤器；
3. ACME 组件与三个 Mapper 由 server 自行扫描，宿主不补内部包名。

依赖的中间件/外部系统：MySQL 8、Redis、（可选）SkyWalking OAP 观测后端、Let's Encrypt ACME 服务、SSH（证书自动部署）。

## 7. 使用场景

**适用：**

- 需要「服务器 + 组件」监控大屏：主机台账、布局 JSON（nodes/edges/version）、组件图表配置；
- 需要自动化 SSL 证书生命周期：Let's Encrypt 申请、续签、吊销、下载、HTTP-01 本机验证；
- 需要将 SkyWalking GraphQL 翻译为统一的 `/api/apm` 契约给前端；
- 宿主 Servlet 应用希望零代码获得上述接口（自动装配 + `@ConditionalOnMissingBean` 可覆盖）。

**不适用：**

- 通用指标采集与告警平台：本模块无告警规则引擎、无指标存储，仅做代理、翻译与探测；
- 替代 SkyWalking 本体：观测后端仍需自行部署，本模块只负责接入。

**与相邻模块取舍：**

- 与 `spring-api-support-system-starter`：系统服务可共享同一套 APM 自动装配；以监控大屏、证书为主诉求时选本模块；
- 与 `spring-api-support-common-account-starter`：账号、渠道等用户体系在 account，本模块不含用户业务，仅经 `spring-api-support-oauth-starter` 做接入（且默认 `plugin.oauth.enable=false`）；
- 只需证书业务时直接引入 `spring-api-support-common-server-starter`；无需为 ACME 引入本应用模块。

## 8. 扩展点

- `SystemMetricProvider` SPI：实现类用 `@Spi("名称")` 注册，或在 `META-INF/services/com.chua.starter.apm.support.metric.SystemMetricProvider` 登记（内置 none / skywalker 两个实现）；Spring 容器中的同类型 Bean 也会被 `SystemMetricRegistry` 收集并优先使用；
- `SystemMetricAutoConfiguration` 中全部 Bean 带 `@ConditionalOnMissingBean`，宿主可整体替换 Registry 或任一数据源实现；
- `GlobalSettingProvider` SPI：`RuntimeGlobalSettingProvider`（`@Spi("runtime")`）示范如何向 `sys_ai_global_setting` 注册运行时配置项；
- `AcmeProperties`、`SystemMetricProperties` 为标准 `@ConfigurationProperties`，按 Spring Boot relaxed binding 覆盖即可；
- 监控表结构可通过新增 `src/main/resources/db/init/` 下的 SQL 脚本演进，由 datasource-starter 的 FlywayLike 机制按扫描模式执行。

## 9. 常见问题

1. **证书页接口找不到**：前端 API 与 Vite 代理均应使用 `/v1/cert/**`。确认宿主加载了 server 的 `AcmeAutoConfiguration`，且 `monitor.acme.enabled=true`。
2. **`system.metric.provider=auto` 一直降级为 none**：检查 `system.metric.skywalking.oapUrl` 是否可达；探测超时默认 800ms，网络较差时调大 `probeTimeoutMs` 或显式指定 provider。
3. **ACME 证书没有自动续签**：确认 server 的 `AcmeAutoConfiguration` 已装配且 `monitor.acme.enabled=true`；该自动配置自行启用调度，执行时间由 `monitor.acme.renew-cron` 控制，默认每天凌晨 2 点。
4. **数据库密码在哪里配置**：`application-mysql.yml` 使用 `${MONITOR_DB_PASSWORD:}`，启动前设置同名环境变量即可，避免明文写死。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关（共 2 处 ConditionalOnProperty 语义） | 支持 | `system.metric.enable`（缺省 true，`false` 整体关闭 `/api/apm/**`）、`monitor.acme.enabled`（缺省 true，见 §5 配置总表） |
| HTTP 端点 | 支持 | `/api/apm/**`（SystemMetricController）与 `/v1/cert/**`（server 的 AcmeAutoConfiguration 控制器） |
| SPI 提供（Spi 注解） | 支持 | `SystemMetricProvider` 内置 none/skywalker + `GlobalSettingProvider` 的 `runtime` 登记（见 §8） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `system.metric.enable` | `@ConditionalOnProperty`（`SystemMetricAutoConfiguration`，`havingValue="true"` + `matchIfMissing=true` 语义，缺省 true） | 开启（`/api/apm/**` 装配） |
| `monitor.acme.enabled` | `@ConditionalOnProperty(prefix="monitor.acme", name="enabled", havingValue="true", matchIfMissing=true)`（server 的 `AcmeAutoConfiguration` 类级） | 开启（ACME 组件、Mapper 与续签 Job 装配） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["monitor（壳）"]
  UP0["colabbook"] --> CUR
  UP1["device"] --> CUR
  UP2["monitor"] --> CUR
  UP3["software"] --> CUR
  UP4["system"] --> CUR
  UP5["oauth（壳）"] --> CUR
```

- **上游（本模块依赖）**：`spring-api-support-common-colabbook-starter`、`spring-api-support-common-device-starter`、`spring-api-support-common-monitor-starter`、`spring-api-support-common-software-starter`、`spring-api-support-common-system-starter`、`spring-api-support-oauth-starter`
- **下游（依赖本模块）**：无
- **外部基础 starter（编译期）**：`spring-support-collect-starter`、`spring-support-control-starter`、`spring-support-datalake-starter`、`spring-support-docker-starter`、`spring-support-logger-opentelemetry-starter`、`spring-support-logger-skywalking-starter`、`spring-support-lowcode-starter`、`spring-support-socket-io-starter`、`spring-support-swagger-starter`、`spring-support-tshark-starter`、`spring-support-tunnel-starter`、`utils-support-datalake-sink-modbus-starter`、`utils-support-mysql-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

