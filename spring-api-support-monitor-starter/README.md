# spring-api-support-monitor-starter

服务器监控中心后端模块：一站式提供被监控服务器主机管理、服务器/组件布局、ACME 证书自动化（Let's Encrypt）与系统指标（APM）代理接口。在 `spring-support-api` 体系中属于**应用层**——它是 api 反应堆中可独立打包运行的业务应用之一（启动类 `MonitorServerApplication`），向下复用 `spring-support-common/mybatis/datasource/job/socket` 等基础与核心层 starter，自身只做监控域的规则、编排与接口暴露。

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
            C4["AcmeCertificateController /v1/cert"]
            C5["AcmeChallengeController /.well-known/acme-challenge"]
            C6["SystemMetricController /api/apm"]
        end
        subgraph svc["service 层"]
            S1["MonitorServerService / 服务器与组件布局服务"]
            S2["AcmeCertificateService 等 ACME 服务族"]
            S3["SystemMetricRegistry 数据源路由与探测"]
        end
        subgraph infra["mapper / job / agent"]
            M1["MyBatis Mapper（monitor_acme_*、monitor_server、monitor_sys_gen_server_*）"]
            J1["AcmeCertificateRenewJob 定时续签"]
            P1["SystemMetricProvider SPI（none / hotsport / skywalker）"]
        end
        A1 --> ctl --> svc --> infra
    end
    subgraph base["spring-support 依赖"]
        B1["spring-support-common-starter"]
        B2["spring-support-mybatis-starter"]
        B3["spring-support-datasource-starter"]
        B4["spring-support-job-starter"]
        B5["spring-support-socket-starter / socket-io-starter"]
        B6["spring-support-server-starter"]
        B7["spring-api-support-common-service-starter"]
        B8["spring-api-support-oauth-starter"]
        B9["utils-support-acme-starter"]
        B10["utils-support-ssh-starter"]
    end
    M1 --> B2
    M1 --> B3
    S2 --> B9
    S2 --> B10
    app --> B1
    app --> B4
    app --> B5
    app --> B6
    app --> B7
    app --> B8
```

## 2. 核心流程图：ACME 证书申请与验证数据流

```mermaid
flowchart LR
    FE["证书页前端"] -->|"POST /v1/cert/apply"| CTRL["AcmeCertificateController"]
    CTRL --> SVC["AcmeCertificateServiceImpl"]
    SVC --> SUP["AcmeCertificateSupport（acme4j 客户端）"]
    SUP --> LE["Let's Encrypt ACME 服务器"]
    SVC -->|"验证资源未就绪：返回 certId，验证指引写入 acme_authz_urls"| ODB[("monitor_acme_order")]
    LE -->|"HTTP-01：GET /.well-known/acme-challenge/{token}"| CH["AcmeChallengeController"]
    CH --> CHS["AcmeChallengeService"]
    SVC -->|"验证通过后签发：证书链 + 私钥 PEM 落库"| CDB[("monitor_acme_certificate")]
    JOB["AcmeCertificateRenewJob（cron: monitor.acme.renew-cron）"] -->|"checkAndRenewSoonExpired 续签到期证书"| SVC
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 服务器主机管理 | `MonitorServerController`、`MonitorServerServiceImpl` | `/v1/gen/server/page`、`/list`、`/options`、`/detail/{serverId}`、`/save`、`/update`、`/remove/{serverId}` |
| 服务器布局 | `ServerLayoutController`、`MonitorSysGenServerLayoutServiceImpl` | `/v1/gen/server/layout/**`：列表、默认布局、保存/更新/删除、从组件生成、应用、复制、按类型查询、组件图表配置 |
| 组件布局 | `ServerComponentLayoutController`、`MonitorSysGenServerComponentLayoutServiceImpl` | `/monitor/server/component/layout/**`：查询、保存/更新/删除、批量位置、启停、统计、复制、重置 |
| ACME 账户/证书/订单 | `AcmeCertificateController`、`AcmeCertificateServiceImpl`、`MonitorAcmeAccountServiceImpl`、`MonitorAcmeCertificateServiceImpl`、`MonitorAcmeOrderServiceImpl` | `/v1/cert/**`：账户 CRUD、申请、续签、吊销、下载、重新验证、订单、统计 |
| ACME HTTP-01 验证 | `AcmeChallengeController`、`AcmeChallengeService` | `GET /.well-known/acme-challenge/{token}` |
| 证书自动续签 | `AcmeCertificateRenewJob` | `@Scheduled(cron = ${monitor.acme.renew-cron:0 0 2 * * ?})` |
| 系统指标（APM）代理 | `SystemMetricController`、`SystemMetricRegistry`、`SystemMetricProvider` SPI | `/api/apm/**`（GET/POST/PUT/DELETE/PATCH）、`/api/apm/stream`（SSE）、`/api/apm/provider` |
| 嵌入式自动装配 | `SystemMetricAutoConfiguration`、`AcmeEmbeddedConfiguration`、`SystemMetricControllerRegistrar`、`AcmePathAliasFilter` | `META-INF/spring/...AutoConfiguration.imports` |
| 运行时配置注册 | `RuntimeGlobalSettingProvider`（`@Spi("runtime")`） | 实现 `GlobalSettingProvider` SPI，注册 AI 运行时开关项 |
| Mock Redis（H2 模式） | `MonitorRedisConfig` | 提供 H2 本地模式下的 Redis 占位 Bean |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `systemMetricRegistry` | `SystemMetricRegistry` | Servlet Web 应用且 `system.metric.enable=true`（默认开），见 `SystemMetricAutoConfiguration` | 可（`@ConditionalOnMissingBean`） | `/api/apm/**` 数据源路由、自动探测与缓存 |
| `noneSystemMetricProvider` | `NoneSystemMetricProvider` | 同上 | 可（`@ConditionalOnMissingBean`） | 无观测后端时返回形状正确的降级空数据 |
| `hotsportSystemMetricProvider` | `HotsportSystemMetricProvider` | 同上 | 可（`@ConditionalOnMissingBean`） | 直连 hotsport 后端，整体透传 `/api/apm/*` 契约（含 SSE） |
| `skywalkingSystemMetricProvider` | `SkywalkingSystemMetricProvider` | 同上 | 可（`@ConditionalOnMissingBean`） | 对接 SkyWalking OAP GraphQL 并翻译成前端契约 |
| `com.chua.starter.monitor.controller.apm.SystemMetricController` | `SystemMetricController` | `SystemMetricControllerRegistrar` 按类型查重后注册，避免与宿主组件扫描重复 | 可（声明同类型 Bean 替换） | APM 统一入口；防止同名 Bean 导致 Ambiguous handler methods |
| `monitorAcmeAccountMapper` / `monitorAcmeCertificateMapper` / `monitorAcmeOrderMapper` | `MonitorAcme*Mapper` | `monitor.acme.enabled=true`（默认开），由 `AcmeEmbeddedConfiguration` 经 `SqlSessionTemplate` 注册 | 可（同类型 Bean） | ACME 三表访问；刻意不做整包 `@MapperScan` 以避免与主后端同名 Mapper 冲突 |
| `acmePathAliasFilterRegistration` | `FilterRegistrationBean<AcmePathAliasFilter>` | `monitor.acme.enabled=true`；order=`HIGHEST_PRECEDENCE+20` | 可 | 剥离 `/monitor/api` 前缀，兼容独立 ACME 应用的 URL 口径 |
| `acmeCertificateServiceImpl` | `AcmeCertificateServiceImpl` | `AcmeEmbeddedConfiguration` 的 `@Import` 引入 | 可 | 证书申请/续签/吊销/重验证/统计核心实现 |
| `monitorServiceInfoContributor` | `ServiceInfoContributor` | `monitor.acme.enabled=true`，由独立部署装配类 `AcmeConfiguration` 注册 | 可 | 向服务信息注册表登记 `monitor` 模块标识 |
| `acmeCertificateRenewJob` | `AcmeCertificateRenewJob` | `monitor.acme.enabled=true` 且宿主 `@EnableScheduling` | 可 | 每日定时检查并自动续签临近到期证书 |
| `redisConnectionFactory` / `redisTemplate` | `LettuceConnectionFactory` / `RedisTemplate` | `MonitorRedisConfig`（H2 Mock 场景，指向 127.0.0.1:16380 但 `getConnection` 返回 null） | 可 | H2 本地模式下的 Redis 占位，避免无 Redis 时装配失败 |

## 5. 完整配置

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `server.port` | int | `19170` | 独立部署监听端口（`application.yml`） |
| `server.servlet.context-path` | String | `/monitor/api` | 独立部署上下文前缀；嵌入式部署下由 `AcmePathAliasFilter` 兼容 |
| `spring.application.name` | String | `monitor` | 应用名 |
| `spring.profiles.active` | String | `mysql` | 默认激活 profile |
| `spring.profiles.include` | list | `mybatis,acme` | 追加加载的 profile |
| `spring.main.allow-bean-definition-overriding` | boolean | `true` | 允许 Bean 定义覆盖，解决同名冲突 |
| `spring.autoconfigure.exclude` | list | `...EnableAuthServerConfiguration` 等 | 排除 OAuth 认证服务端等不适配本应用的自动装配 |
| `mybatis-plus.mapper-locations` | String | `classpath*:mapper/**/*.xml` | Mapper XML 位置（`application-mybatis.yml`） |
| `monitor.acme.enabled` | boolean | `true` | 是否启用 ACME 模块（控制器、Job、路径别名过滤器均受控） |
| `monitor.acme.renewDaysBefore` | int | `30` | 到期前多少天触发续签（relaxed binding 亦可写 `renew-days-before`） |
| `monitor.acme.renew-cron` | String | `0 0 2 * * ?` | 续签检查 cron（`@Scheduled` 占位符默认值；`AcmeProperties` 未绑定该字段，仅由 `AcmeCertificateRenewJob` 读取） |
| `system.metric.enable` | boolean | `true` | 是否启用 `/api/apm/**` 接口；`false` 整体关闭 |
| `system.metric.provider` | String | `auto` | 数据源模式：`auto` / `none` / `hotsport` / `skywalker` |
| `system.metric.probeTimeoutMs` | int | `800` | 单个后端探测超时（毫秒） |
| `system.metric.cacheSeconds` | int | `30` | 自动探测结果缓存时长（秒） |
| `system.metric.forwardTimeoutMs` | int | `10000` | 数据转发超时（毫秒） |
| `system.metric.hotsport.baseUrl` | String | `""` | hotsport 后端地址，如 `http://127.0.0.1:8582` |
| `system.metric.skywalking.oapUrl` | String | `""` | SkyWalking OAP HTTP 地址，如 `http://127.0.0.1:12800` |
| `spring.datasource.url`（mysql profile） | String | `jdbc:p6spy:mysql://172.16.0.40:3306/report?...` | P6Spy 包装的 MySQL 数据源 |
| `spring.datasource.password` | String | `${MONITOR_DB_PASSWORD:}` | 数据库密码，经环境变量注入 |
| `spring.data.redis.host` / `port` | String / int | `127.0.0.1` / `6379`（mysql）、`localhost` / `6379`（dev） | Redis 连接（mysql/dev profile） |
| `plugin.datasource.script.scan-mode` | String | `ALWAYS` | FlywayLike 建表脚本扫描模式（classpath*:db/init/*.sql） |
| `plugin.oauth.enable` | boolean | `false` | OAuth 客户端开关 |
| `plugin.socket.enable` | boolean | `true`（mysql）/ `false`（dev） | Socket.IO 开关；ACME 部分链路依赖 Socket.IO |
| `plugin.api.platform.name` | String | `MONITOR` | 平台标识 |

`src/main/resources/config/application-acme.yml` 为随包分发的外置配置样例：`monitor.acme.enabled=true`、`monitor.acme.renewDaysBefore=30`；dev/h2 profile 中默认将 `monitor.acme.enabled` 关为 `false`。

## 6. 使用方式

Maven 坐标：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-monitor-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

独立部署（可执行薄 jar，与 collect-scheduler 同一套部署形态）：

1. `mvn package` 产出 `target/spring-api-support-monitor-starter-4.0.0.51.jar`，依赖位于 `target/lib/`，配置外置于 `target/config/`；
2. 启动类 `com.chua.starter.monitor.MonitorServerApplication`，监听 `19170`，上下文前缀 `/monitor/api`；
3. 准备 MySQL（P6Spy 驱动，密码走 `MONITOR_DB_PASSWORD`）与 Redis；建表与种子数据由 datasource-starter 的 FlywayLike 机制执行 `classpath*:db/init/*.sql`（含 `V1.0__init_all_api_monitor.sql`，覆盖 `monitor_acme_account`、`monitor_acme_certificate`、`monitor_acme_order`、`monitor_server`、`monitor_sys_gen_server_layout`、`monitor_sys_gen_server_component_layout` 等 14 张表）；
4. 需要证书自动化时保证出网可达 Let's Encrypt，且 HTTP-01 验证路径能被公网访问。

嵌入主后端（推荐）：

1. 引入依赖后，`SystemMetricAutoConfiguration` 与 `AcmeEmbeddedConfiguration` 随 `AutoConfiguration.imports` 自动装配，无需补扫 `controller.apm` / `configuration.apm`；
2. `/api/apm/**` 加依赖即生效；ACME 控制器实际挂在 `/v1/cert/**`，前端沿用 `/monitor/api/v1/cert/**` 由 `AcmePathAliasFilter` 剥前缀兼容；
3. ACME 三个 Mapper 已由配置类显式注册，宿主不要再对 `com.chua.starter.monitor.mapper` 做整包 `@MapperScan`。

依赖的中间件/外部系统：MySQL 8、Redis、（可选）hotsport 或 SkyWalking OAP 观测后端、Let's Encrypt ACME 服务、SSH（证书自动部署）。

## 7. 使用场景

**适用：**

- 需要「服务器 + 组件」监控大屏：主机台账、布局 JSON（nodes/edges/version）、组件图表配置；
- 需要自动化 SSL 证书生命周期：Let's Encrypt 申请、续签、吊销、下载、HTTP-01 本机验证；
- 需要屏蔽 hotsport / SkyWalking 差异，统一成一套 `/api/apm` 契约给前端；
- 宿主 Servlet 应用希望零代码获得上述接口（自动装配 + `@ConditionalOnMissingBean` 可覆盖）。

**不适用：**

- 通用指标采集与告警平台：本模块无告警规则引擎、无指标存储，仅做代理、翻译与探测；
- 替代 SkyWalking / hotsport 本体：观测后端仍需自行部署，本模块只负责接入。

**与相邻模块取舍：**

- 与 `spring-api-support-system-starter`：系统服务可共享同一套 APM 自动装配；以监控大屏、证书为主诉求时选本模块；
- 与 `spring-support-account-starter`：账号、渠道等用户体系在 account，本模块不含用户业务，仅经 `spring-api-support-oauth-starter` 做接入（且默认 `plugin.oauth.enable=false`）；
- 独立 19170 部署 vs 嵌入主后端：证书页已支持嵌入（`AcmeEmbeddedConfiguration`）；需要故障隔离或单独扩缩容时保留独立部署。

## 8. 扩展点

- `SystemMetricProvider` SPI：实现类用 `@Spi("名称")` 注册，或在 `META-INF/services/com.chua.starter.monitor.agent.SystemMetricProvider` 登记（内置 none / hotsport / skywalker 三个实现）；Spring 容器中的同类型 Bean 也会被 `SystemMetricRegistry` 收集并优先使用；
- `SystemMetricAutoConfiguration` 中全部 Bean 带 `@ConditionalOnMissingBean`，宿主可整体替换 Registry 或任一数据源实现；
- `GlobalSettingProvider` SPI：`RuntimeGlobalSettingProvider`（`@Spi("runtime")`）示范如何向 `sys_ai_global_setting` 注册运行时配置项；
- `AcmeProperties`、`SystemMetricProperties` 为标准 `@ConfigurationProperties`，按 Spring Boot relaxed binding 覆盖即可；
- 监控表结构可通过新增 `src/main/resources/db/init/` 下的 SQL 脚本演进，由 datasource-starter 的 FlywayLike 机制按扫描模式执行。

## 9. 常见问题

1. **证书页报 `No static resource monitor/api/v1/cert/page`**：嵌入式部署后主后端 context-path 为空，控制器实际在 `/v1/cert/**`；模块已注册 `AcmePathAliasFilter`（order=`HIGHEST_PRECEDENCE+20`）剥离 `/monitor/api` 前缀。若自定义了更早执行的过滤器，注意不要吞掉该前缀改写。
2. **`system.metric.provider=auto` 一直降级为 none**：检查 `system.metric.hotsport.baseUrl` / `skywalking.oapUrl` 是否可达；探测超时默认 800ms，网络较差时调大 `probeTimeoutMs` 或显式指定 provider。
3. **ACME 证书没有自动续签**：确认 `monitor.acme.enabled=true` 且宿主启用了调度（本模块启动类与 `AcmeConfiguration` 均带 `@EnableScheduling`）；执行时间由 `monitor.acme.renew-cron` 控制，默认每天凌晨 2 点。
4. **数据库密码在哪里配置**：`application-mysql.yml` 使用 `${MONITOR_DB_PASSWORD:}`，启动前设置同名环境变量即可，避免明文写死。
