# spring-api-support-system-starter

平台端系统管理应用宿主：以可运行 Spring Boot 应用的形式，聚合用户/角色/菜单/部门/字典/设置/公告/消息/反馈/租户等系统管理能力，并内嵌调度工作台、AI 提供商管理、文件存储、数据源中心与系统指标。在 spring-support-api 体系中处于**应用层**：向下装配 `spring-api-support-common-*` 能力模块与 `spring-support-*` / `utils-support-*` 底座，自身只做宿主编排与少量平台端入口（pom `<description>`：平台端）。

## 1. 架构图

```mermaid
flowchart TB
    subgraph APP["spring-api-support-system-starter（平台端应用宿主，:18170 /system/api）"]
        MAIN["SystemApplication<br/>@SpringBootApplication + @MapperScan + @Import"]
        CTL["controller/<br/>SystemAdminController · WechatMiniQrLoginController"]
        CFG["configuration/ + config/<br/>EnableSystemServerConfiguration · OAuthClientFallbackConfiguration<br/>H2DataInitializer · DataSeeder · FileSystemBeanRemover"]
        FIX["fix/（H2 档位兜底）<br/>MockRedisConfiguration · MockRedisTemplateConfiguration<br/>EarlyH2DdlRunner · H2TableEnsure · CaptchaPropertiesFix"]
        JOB["job/<br/>SystemJobWebhookAlarmNotifier · SystemJobEmailAlarmNotifier"]
        HEALTH["health/<br/>SystemServerHealthIndicator"]
        PROPS["properties/<br/>SystemProperties（plugin.system.server）"]
        MAIN --> CTL
        MAIN --> CFG
        MAIN --> PROPS
        CFG --> FIX
        CFG --> JOB
        CFG --> HEALTH
    end

    subgraph COMMON["spring-api-support-common-*（系统能力装配）"]
        CS["common-system-starter<br/>用户/角色/菜单/部门/设置"]
        CSE["common-service-starter"]
        CT["common-tenant-starter<br/>租户 + 同步"]
        CA["common-achievement-starter<br/>成就系统"]
        CSI["common-signin-starter<br/>签到"]
        MON["spring-api-support-monitor-starter<br/>/api/apm/** 系统指标"]
    end

    subgraph BASE["spring-support-* / utils-support-*（底座）"]
        JOBST["job-starter（调度 /v2/job/**）"]
        AIS["ai-starter（/v2/ai/** · /v2/models）"]
        FSY["filesystem-starter（文件存储 + 文件服务器 :18080）"]
        DSH["datasource-hub-starter（/ms/monitor/db/**）"]
        DSS["datasource-starter（FlywayLike 脚本）"]
        RDS["redis-starter · socket-io-starter（:18171）"]
        UTL["email-starter · webhook-starter · aspose-starter<br/>groovy-starter（optional）· datasearch-starter"]
    end

    subgraph INFRA["外部依赖"]
        MYSQL[("MySQL / H2")]
        REDIS[("Redis / 进程内 Mock")]
    end

    APP --> COMMON
    APP --> BASE
    DSS --> MYSQL
    RDS --> REDIS
```

## 2. 核心流程图（启动装配流程）

```mermaid
flowchart TD
    A["SystemApplication.main()<br/>未设置时默认 mybatis-plus.encryptor.mode=PLAIN"] --> B["@SpringBootApplication 扫描<br/>com.chua.starter.system / service / oauth.sso.support.*"]
    B --> C["@MapperScan：system / service / achievement /<br/>job.support.store / oauth.sso.support 的 mapper 包"]
    B --> D["@Import：AuthServerConfigValidator · OAuthTraceConfiguration<br/>SsoRedisConfiguration · DefaultAuthService"]
    B --> E["@EnableConfigurationProperties(SystemProperties)<br/>FileSystemBeanRemover 移除 sysFileSystem* 循环依赖 Bean"]
    E --> F{"激活 profile"}
    F -->|"dev / dev-static"| G["MySQL(P6Spy) + Redis<br/>datasource-starter FlywayLike 扫 classpath*:db/init/*.sql"]
    F -->|"h2"| H["EarlyH2DdlRunner（BeanPostProcessor 建 AI 最小表）<br/>→ H2DataInitializer（ApplicationRunner：data-h2.sql 建表 + 种子）<br/>→ DataSeeder（ApplicationReadyEvent 补演示数据）<br/>→ H2TableEnsure（兜底执行 ddl-h2.sql）<br/>→ MockRedisConfiguration（进程内 Redis）"]
    G --> I["EnableSystemServerConfiguration.run()<br/>向 ServiceInfoRegistry 注册 system-server 服务标志"]
    H --> I
    I --> J["服务就绪：HTTP :18170 /system/api<br/>健康检查 /actuator/health · Socket.IO :18171 · 文件服务器 :18080"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 系统运维管理（调试开关/状态/JVM/日志级别/临时文件清理） | `SystemAdminController` | `GET /system/admin/status`、`/system/admin/info`、`/system/admin/metrics/jvm`、`/system/admin/properties`、`/system/admin/debug/status`；`POST /system/admin/debug/enable`、`/system/admin/debug/disable`、`/system/admin/gc`、`/system/admin/temp/clear`、`/system/admin/log/{level}` |
| 微信小程序扫码登录 | `WechatMiniQrLoginController` | `GET /v2/user/third/wechat_mini/qrcode`、`/v2/user/third/wechat_mini/qrcode/state`；`POST /v2/user/third/wechat_mini/qrcode/confirm`、`.../qrcode/exchange`、`.../login`（均 `@TokenForIgnore` 免鉴权） |
| 用户/角色/菜单/部门/字典/设置/公告/消息/反馈/租户 | `spring-api-support-common-system-starter`、`spring-api-support-common-service-starter`（scanBasePackages 装配） | `/v2/**`（完整清单见 spring-api-support-common-system-starter） |
| 调度工作台与任务告警 | `spring-support-job-starter`；`SystemJobWebhookAlarmNotifier`、`SystemJobEmailAlarmNotifier` | `/v2/job/**`（`plugin.job.manage.enable=true` 时注册） |
| AI 提供商管理 | `spring-support-ai-starter` | `/v2/ai/**`、`/v2/models`（context-path 下即 `/system/api/v2/ai/**`） |
| 文件存储/预览/Office→PDF | `spring-support-filesystem-starter`、`utils-support-aspose-starter` | `/v2/file/**`；独立文件服务器 `0.0.0.0:18080` |
| 数据源中心 | `spring-support-datasource-hub-starter`（`DbConsoleController`） | `/ms/monitor/db/**` |
| 系统指标 | `spring-api-support-monitor-starter`（`SystemMetricAutoConfiguration` 自动装配） | `/api/apm/**` |
| 成就系统（事件驱动） | `spring-api-support-common-achievement-starter` | REST + `UserActionEvent` 事件（见 docs/架构图.md） |
| 签到 | `spring-api-support-common-signin-starter` | 见 spring-api-support-common-signin-starter |
| 租户管理/同步（平台端） | `spring-api-support-common-tenant-starter` | `/v2/tenant/**`；同步通道 WebSocket `:19380`（dev） |
| OAuth SSO（登录/验证码/设置拉取） | `oauth.sso.support.*`（@Import + 扫描装配） | `/captcha`、`/v2/setting/default`、`/v2/sms/*`、`/v2/email/*` 等（见 `plugin.oauth.whitelist`） |
| 健康检查 | `SystemServerHealthIndicator`（bean 名 `systemServerHealth`） | `/actuator/health` |
| 实时推送 | `spring-support-socket-io-starter` | Socket.IO `:18171` `/socket.io` |
| API 文档 | Knife4j（分组见 config/application-swagger.yml） | `/doc.html` |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `systemProperties` | `SystemProperties` | `@EnableConfigurationProperties`（SystemApplication、EnableSystemServerConfiguration），前缀 `plugin.system.server` | 可（配置绑定覆盖） | 系统服务开关/缓存/日志参数 |
| `enableSystemServerConfiguration` | `EnableSystemServerConfiguration`（WebMvcConfigurer + CommandLineRunner） | 无条件（组件扫描） | 否 | 启动后向 `ServiceInfoRegistry` 注册 `system-server` 标志 |
| `authClientProperties` | `AuthClientProperties`（`@Bean @Primary`） | `@ConditionalOnMissingBean`：容器缺该类型时（OAuthClientFallbackConfiguration） | 可（已有同类型 Bean 时让位） | OAuth 客户端 static 协议回退配置 |
| `mockRedisConnectionFactory` | `RedisConnectionFactory`（`@Primary`，JDK 动态代理） | `@Profile("h2")`（MockRedisConfiguration） | 可 | H2 档位进程内内存 Redis（Map 存储 + 过期） |
| `mockStringRedisTemplate` / `mockRedisTemplate` | `StringRedisTemplate` / `RedisTemplate` | `@Profile("h2")` | 可 | H2 档位 Redis 模板 |
| `redisTemplate` | `RedisTemplate<String,Object>` | `@Profile("h2")`（MockRedisTemplateConfiguration） | 可 | H2 档位补齐缺失的 redisTemplate |
| `earlyH2DdlRunner` | `EarlyH2DdlRunner`（BeanPostProcessor） | `@Profile("h2")` | 否 | mapper Bean 初始化前在所有 DataSource 建 `sys_ai_*` 最小表 |
| `h2TableEnsure` | `H2TableEnsure` | `@Profile("h2")`，监听 `ApplicationReadyEvent` | 否 | 兜底幂等执行 `ddl-h2.sql` |
| `h2DataInitializer` | `H2DataInitializer`（ApplicationRunner） | `@Profile("h2")` | 否 | H2 建表 + 扩展表 + 种子数据 |
| `dataSeeder` | `DataSeeder`（ApplicationListener&lt;ApplicationReadyEvent&gt;） | `@Profile("h2")` | 否 | ApplicationReady 后补演示数据（逐条容错） |
| `fileSystemBeanRemover` | `FileSystemBeanRemover`（BeanFactoryPostProcessor） | 无条件 | 否 | 移除 `sysFileSystemController` 等 8 个循环依赖 Bean 定义 |
| `captchaPropertiesFix` | `CaptchaPropertiesFix` | 无条件 | 否 | 注册 `CaptchaProperties`（验证码配置） |
| `systemServerHealth` | `SystemServerHealthIndicator`（HealthIndicator） | 无条件 | 否 | Redis/数据源/配置健康检查 |
| `systemJobWebhookAlarmNotifier` | `SystemJobWebhookAlarmNotifier`（JobAlarmNotifier） | `@ConditionalOnClass(JobAlarmNotifier.class)` | 可（注册同 SPI 新实现） | 调度失败 WEBHOOK 告警（JSON POST，2xx 视为成功） |
| `systemJobEmailAlarmNotifier` | `SystemJobEmailAlarmNotifier`（JobAlarmNotifier） | `@ConditionalOnClass(JobAlarmNotifier.class)` | 可 | 调度失败 EMAIL 告警（经 `MailboxService`，凭据由账号管理维护） |
| `demoJobConfiguration` | `DemoJobConfiguration`（`@Job("test")`） | 无条件（demo/JobConfiguration.java） | 否 | job-starter 任务注解用法演示 |

## 5. 完整配置

> 配置前缀以 `plugin.*` 为主，本模块自身前缀为 `plugin.system.server`；端口均为各 yml 实际值。

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `server.port` | int | `18170` | HTTP 端口（application.yml；verify-h2=4333、verify-mysql=3333） |
| `server.servlet.context-path` | string | `/system/api` | 全部 REST 端点的公共前缀 |
| `spring.profiles.active` / `spring.profiles.include` | string | `dev` / `common,mybatis,swagger,api,ip,actuator,socket` | 默认激活 profile / 公共配置模块（实际运行再叠加 h2 等） |
| `plugin.system.server.enable` | boolean | `true` | 系统服务总开关（`matchIfMissing=true`，不配置也生效） |
| `plugin.system.server.cache.enable` | boolean | `false`（application-common.yml） | 系统缓存开关 |
| `plugin.system.server.cache.expire` | long | `3600`（application-common.yml，单位秒） | 系统缓存过期时间 |
| `plugin.system.server.log.enable` / `log.async` | boolean | `true` / `true`（application-common.yml） | 系统日志开关 / 日志异步化 |
| `plugin.filesystem.storage-server.port` | int | `18080` | 文件存储独立服务端口 |
| `plugin.job.manage.enable` | boolean | `true`（application.yml；h2 / verify 档 `plugin.job.enable=false` 关闭整个调度） | 调度工作台开关，`true` 时才注册 `/v2/job/**` |
| `plugin.socket.enable` / `protocol` | boolean / string | `true` / `socketio` | Socket.IO 推送开关与协议 |
| `plugin.socket.auth-factory` | string | `com.chua.starter.system.support.socket.TokenSocketAuthFactory` | 握手鉴权工厂（校验 `x-oauth-token` / Bearer / `token` 参数） |
| `plugin.socket.room[0].port` / `context-path` | int / string | `18171` / `/socket.io` | Socket.IO 监听端口与路径（HTTP 端口 +1） |
| `plugin.socket.public-url` | string | 空（回退 `http://host:18171`） | HTTPS 反向代理时必须显式配置，如 `https://example.com` |
| `plugin.sync.server.port` | int | `19380`（dev） | 租户数据同步 WebSocket 端口 |
| `plugin.datasource.script.*` | - | `scan-mode`：dev=`ALWAYS`、h2 / verify=`ONCE`；`data-scan-mode=ONCE`；`migration-scan-mode=ALWAYS`（h2 / verify） | FlywayLike 脚本扫描/迁移（`classpath*:db/init/*.sql`） |
| `plugin.oauth.protocol` | string | `static`（dev / dev-static / h2；verify-mysql=`http-lite`） | SSO 协议：`static` 本地静态登录 / `http-lite` 远程 OAuth |
| `plugin.oauth.address` | string | 见 `application-dev.yml`（verify-mysql=`http://localhost:19180/oauth`） | OAuth 服务端地址 |
| `plugin.oauth.whitelist` | list | 含 `/v2/setting/default` | 登录前可匿名访问的接口白名单 |
| `chua.ai.cache.enabled` | boolean | `false` | AI 提供商/模型缓存开关 |
| `plugin.report.client.enable` / `port` / `metrics.interval` | - | `true` / `29171` / `5` | 上报客户端（config/application-report.yml） |
| `plugin.mybatis-plus.tenant.server.datasource-routing-*` | - | 见 application-common.yml | 多租户数据源路由 |
| `plugin.nonce.sign.secret-key` | string | 见 application-common.yml | 防重放签名密钥 |

外部依赖（dev 档，见 `application-dev.yml`）：MySQL `jdbc:p6spy:mysql://172.16.3.66:3306/system`，Redis `172.16.3.66:6379`（database 6）；`h2` 档位为 `jdbc:h2:file:./data/system_h2;MODE=MySQL` + 进程内 Mock Redis，无外部中间件。

## 6. 使用方式

**Maven 坐标**（本模块是可运行应用，通常直接启动而非作为依赖引入）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-system-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

**启动步骤**：

1. 准备外部依赖：MySQL + Redis（dev 档）；或选 `h2` 档零外部依赖（自动建表 + 种子数据 + 进程内 Mock Redis）。
2. 启动主类 `com.chua.starter.system.SystemApplication`，按需选 profile：
   - 本地/演示：`--spring.profiles.active=dev,h2`；
   - 联调/生产：`--spring.profiles.active=dev`（MySQL + Redis + FlywayLike 脚本迁移）；
   - 验收：`verify-h2` / `verify-mysql`（独立端口，不复用 dev 数据源）。
3. 验证就绪：`GET http://localhost:18170/system/api/actuator/health`；API 文档 `http://localhost:18170/system/api/doc.html`。

**打包形态**：pom 启用 Spring Boot repackage，产物为含 `lib/`（依赖 jar）与 `config/`（`application-common.yml` 等外置配置）的可执行 jar，可直接 `java -jar` 运行。

## 7. 使用场景

**适用**：

- 平台端/管理端统一后端：账号、组织、权限、租户、设置、公告、消息一站式提供。
- 本地开发与演示：`h2` 档位无需 MySQL/Redis，一键拉起带种子数据的完整系统。
- 需要同时暴露调度工作台、AI 提供商管理、文件服务、数据源中心的中台型宿主。

**不适用**：

- 作为业务 starter 被其它应用依赖——它是应用（有 main 类、独立端口），不是能力库。
- 只需要单一能力（如仅文件存储、仅调度）：直接依赖对应 `spring-support-*-starter` 更轻。

**与相邻模块取舍**：采集端/边缘端宿主用 `spring-api-support-collect-starter`；只想把「系统能力」当库用时依赖 `spring-api-support-common-system-starter` 由自己的应用装配；本模块适合作为平台端的最终交付物。

## 8. 扩展点

| 扩展点 | 类型 | 本模块默认 | 说明 |
|---|---|---|---|
| `JobAlarmNotifier` | SPI 接口 | `SystemJobWebhookAlarmNotifier`、`SystemJobEmailAlarmNotifier` | 调度任务失败告警通道，可注册新实现接通钉钉/飞书等 |
| `ScriptProvider` | SPI（groovy，optional 依赖） | 由 groovy-starter 提供脚本执行 | 动态脚本任务/规则的计算引擎 |
| Office→PDF 转换 | SPI（aspose-starter） | 文件预览链路 | 文件中心预览能力扩展 |
| OAuth `AuthClientProperties` | `@Bean @ConditionalOnMissingBean @Primary` | static 协议回退配置 | 容器已有同类型 Bean 时自动让位，可整体替换 OAuth 接入方式 |
| `RedisConnectionFactory` / `RedisTemplate` | Spring Data 标准 Bean | Mock 内存实现（`@Profile("h2")`） | 可覆盖为真实 Redis 客户端做对比测试 |
| `HealthIndicator` | Spring Boot Actuator | `systemServerHealth` | 可追加自定义健康项 |

## 9. 常见问题

1. **H2 档位启动报 AI 表不存在？** `EarlyH2DdlRunner` 会在 mapper 初始化前建 `sys_ai_*` 最小表，`H2TableEnsure` 在 `ApplicationReadyEvent` 兜底执行 `ddl-h2.sql`；自定义脚本请保持 `MODE=MySQL` 并避免删除 `sys_ai_` 前缀表。
2. **`/v2/job/**` 返回 404？** 端点只在 `plugin.job.manage.enable=true` 时注册；本宿主 `application.yml` 已置 `true`，若被 profile 覆盖为 `false`，或使用会关闭整个调度模块的 h2 / verify 档（`plugin.job.enable=false`），端点就不存在。
3. **H2 URL 报 P6Spy 驱动错误？** dev 档用 P6Spy 包装 MySQL 驱动，切 H2 时必须把 `driver-class-name` 换回 `org.h2.Driver`（见 `application-verify-h2.yml` 的兼容写法）。
4. **Socket.IO 连接被拒？** `plugin.socket.auth-factory` 校验 `x-oauth-token` / Bearer / `token` 参数，无有效令牌的握手会被拒绝；HTTPS 反代场景还需设置 `plugin.socket.public-url`。
