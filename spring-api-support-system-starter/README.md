# spring-api-support-system-starter

平台端系统管理应用宿主：以可运行 Spring Boot 应用的形式，聚合用户/角色/菜单/部门/字典/设置/公告/消息/反馈/租户等系统管理能力，并内嵌调度工作台与文件存储。在 spring-support-api 体系中处于**应用层**：向下装配 `spring-api-support-common-*` 能力模块与 `spring-support-*` / `utils-support-*` 底座，自身只做宿主编排与少量平台端入口（pom `<description>`：平台端）。

## 1. 架构图

```mermaid
flowchart TB
    subgraph APP["spring-api-support-system-starter（平台端应用宿主，:18170 /system/api）"]
        MAIN["SystemApplication<br/>@SpringBootApplication + @MapperScan + @Import"]
        CTL["web/<br/>SystemAdminController · WechatMiniQrLoginController"]
        CFG["config/<br/>EnableSystemServerConfiguration · OAuthClientFallbackConfiguration<br/>SystemProperties（plugin.system.server）<br/>FileSystemBeanRemover"]
        FIX["fix/<br/>CaptchaPropertiesFix"]
        JOB["job/<br/>SystemJobWebhookAlarmNotifier · SystemJobEmailAlarmNotifier"]
        HEALTH["health/<br/>SystemServerHealthIndicator"]
        POJO["pojo/admin/ + pojo/wechat/<br/>SystemAdminController 状态 VO · WechatMiniQrCodeVO"]
        MAIN --> CTL
        MAIN --> CFG
        MAIN --> POJO
        CFG --> FIX
        CFG --> JOB
        CFG --> HEALTH
    end

    subgraph COMMON["spring-api-support-common-*（系统能力装配）"]
        CS["common-system-starter<br/>用户/角色/菜单/部门/设置"]
        CSE["common-service-starter"]
        CT["common-tenant-starter<br/>租户 + 同步"]
    end

    subgraph BASE["spring-support-* / utils-support-*（底座）"]
        JOBST["spring-support-job-starter<br/>持久化台账 / 日志 / 选主与调度 /v2/job/**"]
        FSY["filesystem-starter（文件存储 + 文件服务器 :18080）"]
        DSS["datasource-starter（FlywayLike 脚本）"]
        RDS["redis-starter · socket-io-starter（:18171）"]
    end

    subgraph INFRA["外部依赖"]
        MYSQL[("MySQL")]
        REDIS[("Redis")]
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
    B --> C["@MapperScan：system / service / oauth.sso.support<br/>任务 Mapper 由 JobMybatisAutoConfiguration 自行注册"]
    B --> D["@Import：AuthServerConfigValidator · OAuthTraceConfiguration<br/>SsoRedisConfiguration · DefaultAuthService"]
    B --> E["@EnableConfigurationProperties(SystemProperties)<br/>FileSystemBeanRemover 移除 sysFileSystem* 循环依赖 Bean"]
    E --> F{"激活 profile"}
    F -->|"dev / dev-static"| G["MySQL(P6Spy) + Redis<br/>datasource-starter FlywayLike 扫 classpath*:db/init/*.sql"]
    G --> I["EnableSystemServerConfiguration.run()<br/>向 ServiceInfoRegistry 注册 system-server 服务标志"]
    I --> J["服务就绪：HTTP :18170 /system/api<br/>健康检查 /actuator/health · Socket.IO :18171 · 文件服务器 :18080"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 系统运维管理（调试开关/状态/JVM/日志级别/临时文件清理） | `SystemAdminController` | `GET /system/admin/status`、`/system/admin/info`、`/system/admin/metrics/jvm`、`/system/admin/properties`、`/system/admin/debug/status`；`POST /system/admin/debug/enable`、`/system/admin/debug/disable`、`/system/admin/gc`、`/system/admin/temp/clear`、`/system/admin/log/{level}` |
| 微信小程序扫码登录 | `WechatMiniQrLoginController` | `GET /v2/user/third/wechat_mini/qrcode`、`/v2/user/third/wechat_mini/qrcode/state`；`POST /v2/user/third/wechat_mini/qrcode/confirm`、`.../qrcode/exchange`、`.../login`（均 `@TokenForIgnore` 免鉴权） |
| 用户/角色/菜单/部门/字典/设置/公告/消息/反馈/租户 | `spring-api-support-common-system-starter`、`spring-api-support-common-service-starter`（scanBasePackages 装配） | `/v2/**`（完整清单见 spring-api-support-common-system-starter） |
| 调度工作台与任务告警 | `spring-support-job-starter`；`SystemJobWebhookAlarmNotifier`、`SystemJobEmailAlarmNotifier` | `/v2/job/**`（`plugin.job.manage.enable=true` 时注册） |
| 文件存储/预览 | `spring-support-filesystem-starter` | `/v2/file/**`；独立文件服务器 `0.0.0.0:18080` |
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
| `server.port` | int | `18170` | HTTP 端口（application.yml；verify-mysql=3333） |
| `server.servlet.context-path` | string | `/system/api` | 全部 REST 端点的公共前缀 |
| `spring.profiles.active` / `spring.profiles.include` | string | `dev` / `common,mybatis,swagger,api,ip,actuator,socket` | 默认激活 profile / 公共配置模块 |
| `plugin.system.server.enable` | boolean | `true` | 系统服务总开关（`matchIfMissing=true`，不配置也生效） |
| `plugin.system.server.cache.enable` | boolean | `false`（application-common.yml） | 系统缓存开关 |
| `plugin.system.server.cache.expire` | long | `3600`（application-common.yml，单位秒） | 系统缓存过期时间 |
| `plugin.system.server.log.enable` / `log.async` | boolean | `true` / `true`（application-common.yml） | 系统日志开关 / 日志异步化 |
| `plugin.filesystem.storage-server.port` | int | `18080` | 文件存储独立服务端口 |
| `plugin.job.manage.enable` | boolean | `true`（application.yml） | 调度工作台开关，`true` 时才注册 `/v2/job/**` |
| `plugin.socket.enable` / `protocol` | boolean / string | `true` / `socketio` | Socket.IO 推送开关与协议 |
| `plugin.socket.auth-factory` | string | `com.chua.starter.system.support.socket.TokenSocketAuthFactory` | 握手鉴权工厂（校验 `x-oauth-token` / Bearer / `token` 参数） |
| `plugin.socket.room[0].port` / `context-path` | int / string | `18171` / `/socket.io` | Socket.IO 监听端口与路径（HTTP 端口 +1） |
| `plugin.socket.public-url` | string | 空（回退 `http://host:18171`） | HTTPS 反向代理时必须显式配置，如 `https://example.com` |
| `plugin.sync.server.port` | int | `19380`（dev） | 租户数据同步 WebSocket 端口 |
| `plugin.datasource.script.*` | - | `scan-mode`：dev=`ALWAYS`、verify=`ONCE`；`data-scan-mode=ONCE`；`migration-scan-mode=ALWAYS`（verify） | FlywayLike 脚本扫描/迁移（`classpath*:db/init/*.sql`） |
| `plugin.oauth.protocol` | string | `static`（dev / dev-static；verify-mysql=`http-lite`） | SSO 协议：`static` 本地静态登录 / `http-lite` 远程 OAuth |
| `plugin.oauth.address` | string | 见 `application-dev.yml`（verify-mysql=`http://localhost:19180/oauth`） | OAuth 服务端地址 |
| `plugin.oauth.whitelist` | list | 含 `/v2/setting/default` | 登录前可匿名访问的接口白名单 |
| `plugin.mybatis-plus.tenant.server.datasource-routing-*` | - | 见 application-common.yml | 多租户数据源路由 |
| `plugin.nonce.sign.secret-key` | string | 见 application-common.yml | 防重放签名密钥 |

外部依赖（dev 档，见 `application-dev.yml`）：MySQL 与 Redis；生产模块不携带 H2、SQLite 或 embedded-redis。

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

1. 准备外部依赖：MySQL + Redis。
2. 启动主类 `com.chua.starter.system.SystemApplication`：
   - 联调/生产：`--spring.profiles.active=dev`（MySQL + Redis + FlywayLike 脚本迁移）；
   - 验收：`verify-mysql`（独立端口，不复用 dev 数据源）。
3. 验证就绪：`GET http://localhost:18170/system/api/actuator/health`；API 文档 `http://localhost:18170/system/api/doc.html`。

**打包形态**：pom 启用 Spring Boot repackage，产物为含 `lib/`（依赖 jar）与 `config/`（`application-common.yml` 等外置配置）的可执行 jar，可直接 `java -jar` 运行。

## 7. 使用场景

**适用**：

- 平台端/管理端统一后端：账号、组织、权限、租户、设置、公告、消息一站式提供。
- 需要暴露账号、组织、权限、租户、设置、文件服务与调度工作台的基础系统宿主。

**不适用**：

- 作为业务 starter 被其它应用依赖——它是应用（有 main 类、独立端口），不是能力库。
- 只需要单一能力（如仅文件存储、仅调度）：直接依赖对应 `spring-support-*-starter` 更轻。

**与相邻模块取舍**：只想把「系统能力」当库用时依赖 `spring-api-support-common-system-starter` 由自己的应用装配；本模块适合作为平台端的最终交付物。

## 8. 扩展点

| 扩展点 | 类型 | 本模块默认 | 说明 |
|---|---|---|---|
| `JobAlarmNotifier` | SPI 接口 | `SystemJobWebhookAlarmNotifier`、`SystemJobEmailAlarmNotifier` | 调度任务失败告警通道，可注册新实现接通钉钉/飞书等 |
| OAuth `AuthClientProperties` | `@Bean @ConditionalOnMissingBean @Primary` | static 协议回退配置 | 容器已有同类型 Bean 时自动让位，可整体替换 OAuth 接入方式 |
| `HealthIndicator` | Spring Boot Actuator | `systemServerHealth` | 可追加自定义健康项 |

## 9. 常见问题

1. **`/v2/job/**` 返回 404？** 端点只在 `plugin.job.manage.enable=true` 时注册；本宿主 `application.yml` 已置 `true`，若被 profile 覆盖为 `false`，端点就不存在。
2. **Socket.IO 连接被拒？** `plugin.socket.auth-factory` 校验 `x-oauth-token` / Bearer / `token` 参数，无有效令牌的握手会被拒绝；HTTPS 反代场景还需设置 `plugin.socket.public-url`。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关（共 1 处 ConditionalOnProperty） | 支持 | `plugin.system.server.enable`（`SystemApplication` 类级，`havingValue="true"` + `matchIfMissing=true`，字段缺省 true，详见下开关表） |
| HTTP 端点 | 支持（聚合装配） | 系统管理面由 `common-system` 等聚合模块注册（见 §4 Bean 矩阵）；`plugin.job.manage.enable=true` 时另有 `/v2/job/**` 治理端点 |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3）；`JobAlarmNotifier` 等扩展点为 Spring Bean/SPI 契约（见 §8） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.system.server.enable` | `@ConditionalOnProperty(prefix="plugin.system.server", name="enable", havingValue="true", matchIfMissing=true)`（`SystemApplication` 类级总开关；`SystemProperties.enable` 字段缺省 true） | 开启（不配置即装配平台端宿主） |
| `plugin.job.manage.enable` | `@ConditionalOnProperty(prefix="plugin.job", name="manage.enable", havingValue="true")`（job 治理 Bean 级，无 matchIfMissing + Servlet Web 双条件；本宿主 yml 已置 true） | 关闭（无 `/v2/job/**` 治理端点） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["system（壳）"]
  UP0["attendance"] --> CUR
  UP1["message"] --> CUR
  UP2["service"] --> CUR
  UP3["signin"] --> CUR
  UP4["system"] --> CUR
  UP5["tenant"] --> CUR
  UP6["oauth（壳）"] --> CUR
```

- **上游（本模块依赖）**：`spring-api-support-common-attendance-starter`、`spring-api-support-common-message-starter`、`spring-api-support-common-service-starter`、`spring-api-support-common-signin-starter`、`spring-api-support-common-system-starter`、`spring-api-support-common-tenant-starter`、`spring-api-support-oauth-starter`
- **下游（依赖本模块）**：无
- **外部基础 starter（编译期）**：`spring-support-filesystem-starter`、`spring-support-job-starter`、`spring-support-socket-io-starter`、`spring-support-swagger-starter`、`utils-support-geoip2-starter`、`utils-support-resource-geolite2`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

