# spring-api-support-tenanted-starter

多租户 SaaS 平台的**租户端应用**（`com.chua:spring-api-support-tenanted-starter`，版本随父工程 `spring-support-api-parent` 4.0.0.51，模块描述「租户端」）。在 spring-support-api 体系中属于**应用层**（可部署宿主，与 `spring-api-support-system-starter` 等同级）：本模块只含启动类 `com.chua.starter.tenant.TenantApplication`、配置文件、`db/init` 建表/种子脚本与 `mapper/SysUserTenantMapper.xml`，多租户核心能力来自 `spring-api-support-common-tenant-starter`，系统管理能力来自 `spring-api-support-common-system-starter`。按「一个租户一个实例、一个独立数据库」的形态部署，通过长连接从平台端接收租户元数据同步。

## 1. 架构图

```mermaid
flowchart TB
    subgraph APP["spring-api-support-tenanted-starter（租户端，可部署）"]
        MAIN["TenantApplication<br/>@SpringBootApplication / @EnableAsync / @EnableScheduling / @EnableCaching<br/>@MapperScan(com.chua.starter.**.mapper)<br/>scanBasePackages: system / tenant / service"]
        CFG["application.yml + application-dev.yml / application-h2.yml<br/>config/application-tenant.yml / swagger / socket / api"]
    end
    subgraph COMMON["spring-api-support-common-tenant-starter（多租户核心能力）"]
        CLIENT["client 包：TenantClientSyncHandler、TenantSyncClientCustomizer、TenantSyncClientInfoCustomizer、TenantAutoAddColumnInitializer"]
        SPIPKG["spi 包：TenantDataSyncProvider / DefaultTenantDataSyncProvider"]
        SERVER["server 包（server 模式才装配）：SysTenantController、TenantProvisionController、TenantDataSourceFilter"]
        AUTOCONF["TenantAutoConfiguration + TenantEnvironmentPostProcessor"]
    end
    SYS["spring-api-support-common-system-starter<br/>LoginController / SysUserController / SysRoleController / SysMenuController 等"]
    DS["spring-support-datasource-starter<br/>动态数据源 + FlywayLike 建表脚本"]
    SYNC["spring-support-sync-starter<br/>SyncClient / SyncServer / SyncMessageHandler SPI"]
    SOCK["spring-support-socket-io-starter<br/>socket.io 协议 SPI 实现"]
    WEB["spring-boot-starter-web（Tomcat，HTTP/2）"]
    MYSQL[("MySQL：主库 + 各租户独立库")]
    REDIS[("Redis（dev: db 6）")]
    PLAT["平台端（system-starter 宿主，server 模式）"]

    MAIN --> CFG
    MAIN --> COMMON
    MAIN --> SYS
    MAIN --> WEB
    COMMON --> SYNC
    COMMON --> DS
    AUTOCONF --> CLIENT
    AUTOCONF --> SERVER
    CLIENT --> SPIPKG
    SOCK -.->|plugin.socket.protocol=socketio| SYNC
    APP --> MYSQL
    APP --> REDIS
    CLIENT <-->|"WebSocket 同步通道 server-host:server-port（默认 localhost:19380）"| PLAT
```

## 2. 核心流程图（启动装配 + 同步数据流）

```mermaid
flowchart TD
    A["TenantApplication.main()"] --> B["TenantEnvironmentPostProcessor（META-INF/spring.factories）<br/>把 plugin.mybatis-plus.tenant.client.* 串联为 plugin.sync.client.*"]
    B --> C["加载 application.yml + profile dev + include:<br/>mybatis,swagger,socket,control,codec,api,ip,discovery,tenant"]
    C --> D["AutoConfiguration.imports 装配 TenantAutoConfiguration"]
    D --> E{"plugin.mybatis-plus.tenant.client.enable ?"}
    E -->|"true（本应用默认）"| F["TenantClientConfiguration：<br/>@MapperScan(com.chua.starter.tenant.server.mapper)、扫 client/spi 包"]
    F --> G["注册 TenantClientSyncHandler（@Spi(tenant)）、<br/>DefaultTenantDataSyncProvider、TenantPasswordCipher"]
    E -->|"false"| H["跳过客户端装配"]
    D --> I{"plugin.mybatis-plus.tenant.server.enable ?"}
    I -->|"true"| J["TenantServerConfiguration：/v2/tenant 等 controller、<br/>TenantDataSourceFilterRegistration、TenantProvisionService"]
    I -->|"false（本应用默认）"| K["不装配平台端租户管理接口"]
    G --> L["SyncClient 连接平台端 server-host:server-port，<br/>自动订阅 tenant/update、tenant/delete、tenant/service、tenant/menu"]
    L --> M["收到推送 → TenantClientSyncHandler（去重/乱序过滤）→<br/>DefaultTenantDataSyncProvider：管理员账号 upsert、菜单 replace、服务目录写入租户独立库"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 应用入口 | `TenantApplication` | `main()`；继承 `SpringBootServletInitializer`，jar/war 均可 |
| 多租户同步（客户端） | `TenantClientSyncHandler`、`TenantSyncClientCustomizer`、`TenantSyncClientInfoCustomizer`、`TenantSyncMessageSupport` | 订阅 `tenant/update`、`tenant/delete`、`tenant/service`、`tenant/menu`；另向 `tenant/sync/request` 发全量补偿请求（含 ACK 与可选签名） |
| 同步数据落库 | `DefaultTenantDataSyncProvider`（`TenantDataSyncProvider` 默认实现） | 无 HTTP 端点，由同步消息驱动：租户管理员 upsert/delete、菜单全量 replace、服务/模块目录写入 |
| 租户行级隔离（可选） | `TenantMybatisConfiguration`、`TenantLineHandlerImpl` | MyBatis-Plus `TenantLineInnerInterceptor`，`tenant-line-enable=true` 才装配 |
| 系统管理 | `LoginController`、`SysUserController`、`SysRoleController`、`SysMenuController`、`SysDeptController` 等（common-system-starter） | `/v2/user`、`/v2/role`、`/v2/menu`、`/v2/dept`、`/v2/captcha`、`/v2/sms`、`/v2/email`、`/v2/log`、`/v2/online`、`/v2/policy`、`/v2/message/**`、`/v2/third/login/**` 等 |
| 租户/服务管理（平台端能力） | `SysTenantController`、`SysServiceController`、`SysServiceModuleController`、`SysServicePlanController`、`TenantProvisionController` | `/v2/tenant/**`、`/v2/service/**`、`/v2/service/module/**`、`/v2/service/plan/**`、`/v2/tenant/provision/**`；仅 `server.enable=true` 装配，本应用默认关闭 |
| 按租户切库（平台端能力） | `TenantDataSourceFilter`、`TenantDataSourceRegistry`、`TenantDatabaseProvisioner` | Servlet 过滤器注册 `/*`，无 HTTP 端点；仅 `server.enable=true` 装配 |
| 建表与种子数据 | `V1.0__init_all_api_tenanted.sql`、`V1.0__initdata_all_api_tenanted.sql`（本模块）+ common-tenant-starter 的 `V1.2/V1.3` 脚本 | 由 `plugin.datasource.script`（FlywayLike）扫 `classpath*:db/init/*.sql` 执行 |
| API 文档 | `TenantApplication` 上的 `@OpenAPIDefinition`；`config/application-swagger.yml` | Knife4j 分组「租户服务」，`base-package=com.chua.starter.tenant.server.controller` |

## 4. Bean 能力矩阵

本模块自身不定义业务 Bean；以下均由依赖 `spring-api-support-common-tenant-starter` 装配（`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `TenantAutoConfiguration`）。

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `plugin.mybatis-plus.tenant-...TenantProperties`（`@EnableConfigurationProperties` 注册） | `TenantProperties`（`@ConfigurationProperties("plugin.mybatis-plus.tenant")`） | 始终 | 以配置值覆盖 | 租户配置绑定入口 |
| `tenantClientSyncHandler` | `TenantClientSyncHandler`（`SyncMessageHandler`，`@Spi("tenant")`） | `client.enable=true` 且 classpath 存在 sync API（`@ConditionalOnClass`） | 否（经 `META-INF/extensions/com.chua.sync.support.spi.SyncMessageHandler` 注册） | 接收平台端 `tenant/*` 推送并分发 |
| `defaultTenantDataSyncProvider` | `DefaultTenantDataSyncProvider`（`TenantDataSyncProvider`） | client 模式组件扫描（`com.chua.starter.tenant.spi`） | 是（可注册多个实现，按 `getOrder()` 排序依次生效） | 同步数据写租户独立库 |
| `tenantPasswordCipher` | `TenantPasswordCipher` | client 模式，`@ConditionalOnMissingBean` | 是 | 租户管理员口令可逆加解密 |
| `tenantAutoAddColumnInitializer` | `TenantAutoAddColumnInitializer`（`ApplicationRunner`） | `client.auto-add-column=true` | 否（条件装配） | 启动时为业务表补 `sys_tenant_id` 列（默认关闭） |
| `tenantSyncClientCustomizer` | `TenantSyncClientCustomizer`（`SyncClientCustomizer`） | `client.enable=true` | 否 | 连接建立前预注册主题与处理器 |
| `tenantSyncClientInfoCustomizer` | `TenantSyncClientInfoCustomizer`（`SyncClientInfoCustomizer`） | `client.enable=true` | 否 | 上报租户标识与对外业务地址（`tenant-base-url`） |
| `tenantClientMybatisPlusInterceptor` | `MybatisPlusInterceptor` | `client.tenant-line-enable=true` | 否（条件装配） | 客户端行级租户隔离（本应用默认不开） |
| `tenantServerMybatisPlusInterceptor` | `MybatisPlusInterceptor` | `server.tenant-line-enable=true` | 否（条件装配） | 服务端行级租户隔离（默认不开） |
| `tenantDataSourceFilterRegistration` | `FilterRegistrationBean<TenantDataSourceFilter>` | `server.enable=true`，`@ConditionalOnMissingBean(name="tenantDataSourceFilterRegistration")` | 是 | 按租户切换动态数据源 |
| `tenantClientDirectory` | `SyncServerTenantClientDirectory`（`TenantClientDirectory`） | `server.enable=true`，`@ConditionalOnMissingBean` | 是 | 平台侧「租户端在线实例目录」 |
| `tenantEnvironmentPostProcessor` | `TenantEnvironmentPostProcessor`（`EnvironmentPostProcessor`） | 始终（`META-INF/spring.factories`） | 否 | `plugin.mybatis-plus.tenant.*` → `plugin.sync.*` 配置串联 |

本模块 `src/main/resources` 下没有 `META-INF` 装配文件；上述装配文件均在 common-tenant-starter 内。

## 5. 完整配置

配置前缀核心：`plugin.mybatis-plus.tenant`（`TenantProperties`，分 `server`/`client` 两组）。下表「默认值」列为本模块实际生效值（来源：本模块 `application*.yml` / `config/*.yml`；标注「代码默认」的为 `TenantProperties` 字段默认值，本模块 yml 未覆盖）。

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `spring.application.name` | String | `tenant` | 应用名（application.yml） |
| `spring.profiles.active` | String | `dev` | 默认激活 profile |
| `spring.profiles.include` | Set | `mybatis,swagger,socket,control,codec,api,ip,discovery,tenant` | 追加 profile，映射 `config/application-*.yml` |
| `server.port` | int | `18172` | HTTP 端口（application.yml） |
| `server.servlet.context-path` | String | `/tenant/api` | 上下文路径 |
| `server.http2.enabled` | boolean | `true` | 开启 HTTP/2 |
| `plugin.cors.enable` | boolean | `true` | 跨域开关 |
| `plugin.socket.protocol` | String | `socketio` | 长连接协议；框架默认 `sse` 在本应用无 SPI 实现会启动失败，必须保持 `socketio` |
| `plugin.socket.enable` | boolean | `true` | 长连接插件（config/application-socket.yml） |
| `management.endpoints.web.exposure.include` | String | `*` | Actuator 端点全暴露（config/application-socket.yml） |
| `plugin.log.enable` / `plugin.captcha.enable` / `plugin.optional.enable` / `plugin.mybatis.enable` | boolean | 均为 `true` | 基础插件开关 |
| `plugin.redis.server.enable` | boolean | `true`（h2 profile 为 `false`） | Redis 能力 |
| `plugin.oauth.client.enable` / `plugin.oauth.temp.open` | boolean | `true` / `true` | OAuth 客户端 |
| `plugin.oauth.address` / `plugin.oauth.protocol` | String | `http://localhost:19180/oauth` / `http-lite` | 认证中心地址（application-dev.yml） |
| `plugin.api.uniform` / `plugin.api.version.enable` / `plugin.api.spi.enable` / `plugin.api.deprecated.enable` | boolean | 均为 `true` | API 统一响应/版本/SPI/弃用标注 |
| `plugin.api.platform.name` | String | `TENANT` | 平台标识（config/application-api.yml） |
| `plugin.control.platform.name` | String | `tenant` | 控制台平台名（application-dev.yml） |
| `spring.datasource.driverClassName` | String | `com.p6spy.engine.spy.P6SpyDriver` | P6Spy 驱动（application-dev.yml） |
| `spring.datasource.url` | String | `jdbc:p6spy:mysql://127.0.0.1:3306/system?useUnicode=true&characterEncoding=UTF-8&useSSL=false&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=false&serverTimezone=Asia/Shanghai` | 主库连接 |
| `spring.datasource.username` / `spring.datasource.password` | String | `system` / `system123` | 主库账号 |
| `spring.data.redis.host` / `port` / `database` | String/int | `127.0.0.1` / `6379` / `6` | Redis 连接 |
| `spring.sql.init.mode` | String | `never` | 关闭 Spring 自带初始化，建表统一走 FlywayLike |
| `plugin.datasource.script.enable` | boolean | `true`（h2 profile 为 `false`） | FlywayLike 建表/种子脚本 |
| `plugin.datasource.script.scan-mode` / `data-scan-mode` / `continue-on-error` | - | `ALWAYS` / `ONCE` / `true` | 脚本扫描/容错策略 |
| `plugin.table.packages` / `plugin.table.enable` | String/boolean | `com.chua.starter.admin.entity` / `true` | 表插件扫描包 |
| `logging.level.com.chua.starter.tenant.server.mapper` | String | `debug` | 租户 mapper SQL 日志 |
| `plugin.swagger.knife4j[0].group-name` / `base-package` | String | `租户服务` / `com.chua.starter.tenant.server.controller` | API 文档分组（config/application-swagger.yml） |
| `plugin.mybatis-plus.tenant.enable` | boolean | `true`（application-dev.yml） | 历史遗留键：`TenantProperties` 无该字段（`ignoreInvalidFields=true` 静默忽略），实际开关是 `client.enable`/`server.enable` |
| `plugin.mybatis-plus.tenant.client.enable` | boolean | `true`（config/application-tenant.yml；代码默认 `false`） | 客户端模式总开关 |
| `plugin.mybatis-plus.tenant.client.sync-enable` | boolean | `true`（yml；代码默认 `false`） | 是否接收平台端同步 |
| `plugin.mybatis-plus.tenant.client.protocol` | String | `websocket`（yml；代码默认 `rsocket-sync`） | 同步协议，须与平台端 `server.protocol` 一致 |
| `plugin.mybatis-plus.tenant.client.server-host` / `server-port` | String/int | `localhost` / `19380` | 平台端同步地址（代码默认同为 `localhost:19380`） |
| `plugin.mybatis-plus.tenant.client.auto-add-column` | boolean | `false` | 启动时自动为业务表补租户列 |
| `plugin.mybatis-plus.tenant.client.tenant-id-column` | String | yml 写 `sys_tenant_id` | 提示性键；实际取常量 `TenantDbConstants.TENANT_ID_COLUMN=sys_tenant_id` |
| `plugin.mybatis-plus.tenant.client.tenant-id` | String | 无 | 本租户标识（代码默认空） |
| `plugin.mybatis-plus.tenant.client.tenant-base-url` | String | 空 → 按本机 IPv4 + `server.port` + context-path 推导 | 租户端对外业务地址，反代/容器环境建议显式配置 |
| `plugin.mybatis-plus.tenant.client.sync-ack-enabled` | boolean | `true`（代码默认） | 同步 ACK 回执 |
| `plugin.mybatis-plus.tenant.client.sync-deduplicate-messages` / `-window-seconds` / `-max-size` | boolean/long/int | `true` / `3600` / `4096`（代码默认） | 同步消息去重 |
| `plugin.mybatis-plus.tenant.client.sync-auto-subscribe-topics` | boolean | `true`（代码默认） | 自动订阅 `tenant/*` 主题 |
| `plugin.mybatis-plus.tenant.client.sync-request-full-push-on-connect` / `-delay-millis` | boolean/long | `false` / `3000`（代码默认） | 连接后主动全量补偿 |
| `plugin.mybatis-plus.tenant.client.sync-ignore-out-of-order-messages` | boolean | `true`（代码默认） | 丢弃乱序旧消息 |
| `plugin.mybatis-plus.tenant.client.sync-sign-secret` / `sync-sign-allowed-clock-skew-seconds` | String/long | 空 / `300`（代码默认） | 同步消息签名校验，与平台端一致才开启 |
| `plugin.mybatis-plus.tenant.ignore-table` | Set | 空 | 不追加租户条件的表（通用） |
| `plugin.mybatis-plus.tenant.server.enable` / `sync-enable` | boolean | `false` / `false`（代码默认） | 平台端模式开关；本应用默认关闭 |
| `plugin.mybatis-plus.tenant.server.host` / `port` / `protocol` | String/int | `0.0.0.0` / `19380` / `rsocket-sync`（代码默认） | 平台端同步监听（开启 server 模式时） |
| `plugin.mybatis-plus.tenant.server.sync-full-push-on-register` / `sync-full-push-interval-seconds` | boolean/long | `true` / `300`（代码默认） | 客户端注册即全量下发 / 定时校正 |
| `plugin.mybatis-plus.tenant.server.sync-ack-enabled` / `sync-ack-timeout-seconds` | boolean/long | `true` / `45`（代码默认） | 业务 ACK 跟踪 |
| `plugin.mybatis-plus.tenant.server.datasource-routing-enable` | boolean | `true`（代码默认；system-starter 平台端显式改为 `false`） | 按租户切库总开关 |
| `plugin.mybatis-plus.tenant.server.datasource-routing-prefix` | String | `tenant-`（代码默认） | 租户数据源注册前缀（勿用 `tenant_`，会被识别为负载均衡分组） |
| `plugin.mybatis-plus.tenant.server.datasource-routing-tenant-source` | String | `session`（代码默认） | 租户来源：`session`/`header`/`session-or-header` |
| `plugin.mybatis-plus.tenant.server.datasource-routing-fail-closed` | boolean | `true`（代码默认） | 租户库不可用时返回 503，不回退主库 |
| `plugin.mybatis-plus.tenant.server.datasource-routing-auto-provision` / `-auto-init-scripts` / `-init-data-enable` | boolean | `true`（代码默认；system-starter 平台端 auto-provision 显式为 `false`） | 建租户时自动建库建账号/初始化表结构/执行种子 |
| `plugin.mybatis-plus.tenant.server.datasource-routing-url-template` | String | `jdbc:mysql://{host}{port}/{dbname}?useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai`（代码默认） | 租户库 JDBC 模板，占位符 `{host}`/`{port}`/`{dbname}` |
| `plugin.mybatis-plus.tenant.server.datasource-routing-init-script-locations` | String | `classpath*:db/init/*.sql,classpath*:db/migration/*.sql`（代码默认） | 租户库初始化脚本位置 |
| h2 profile：`spring.datasource.url` / `driver-class-name` / `username` | - | `jdbc:h2:mem:TENANTED;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE` / `org.h2.Driver` / `sa` | 免外部数据库启动（application-h2.yml），并同时关闭 `plugin.datasource.script`、`plugin.redis.server`、`plugin.job`、`plugin.sync.client`、`plugin.user-agreement`、`plugin.system.feedback.menu` |

## 6. 使用方式

Maven 坐标：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-tenanted-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

它本质是**可运行应用**：`maven-jar-plugin` 设置主类 `com.chua.starter.tenant.TenantApplication`，`maven-dependency-plugin` 把依赖复制到 `target/lib`，`maven-resources-plugin` 把 yml 复制到 `target/config`，manifest 追加 `Class-Path: config/`（这也是 `config/application-*.yml` 能按 profile 生效的原因）。

启动/接入步骤：

1. 准备 MySQL 主库（dev 默认 `127.0.0.1:3306/system`，账号 `system/system123`）与 Redis（默认 `127.0.0.1:6379` db 6）。
2. 确认平台端已开启租户同步服务端（如 `spring-api-support-system-starter` 的 `config/application-common.yml` 中 `plugin.mybatis-plus.tenant.server.enable=true`、`sync-enable=true`；监听端口 `port=19380` 配在该模块 `application-dev.yml`）。
3. 启动：`java -jar spring-api-support-tenanted-starter-4.0.0.51.jar`（默认激活 `dev` 并叠加 include 的 profile）；免外部中间件验证可加 `--spring.profiles.active=h2`（内存 H2 + 关闭脚本/同步/Redis）。
4. 服务地址：`http://127.0.0.1:18172/tenant/api`；接口文档走 springdoc/Knife4j，分组「租户服务」。
5. 建表与种子由 `plugin.datasource.script` 启动时自动执行：扫所有 jar 的 `classpath*:db/init/*.sql`，含本模块的 `sys_menu`、`sys_role_menu`、`sys_user_log`、`sys_setting`、`sys_setting_group`、`sys_file_system_group`、`sys_job_cluster`，以及 common-tenant-starter 的 `sys_tenant`、`sys_service`、`sys_service_module`、`sys_service_module_item`、`sys_tenant_service`、`sys_service_plan`、`sys_service_menu`。

依赖的中间件：MySQL（必须，P6Spy 包裹驱动）、Redis（会话/缓存）、平台端 WebSocket 同步通道（默认 `localhost:19380`）。

## 7. 使用场景

- **适用**：SaaS 多租户体系的「租户侧」——每个租户独立部署一套本应用 + 独立数据库，由平台端统一下发租户管理员、菜单与服务目录；或希望开箱获得「租户同步 + 系统管理 + 独立库」完整租户应用时。
- **不适用**：无租户概念的单体系统（直接用 `spring-api-support-common-system-starter` 组装）；平台运营端（应使用开启 `plugin.mybatis-plus.tenant.server.enable=true` 的宿主，如 `spring-api-support-system-starter`，端口 18170、上下文 `/system/api`）；只想引用租户实体/Mapper 的场景（应依赖 common-tenant-starter 能力库，而不是引入整个应用）。
- **与相邻模块取舍**：`spring-api-support-common-tenant-starter` 是能力库（含 server/client 两套能力，不可独立运行），本模块是它的「客户端模式」宿主；`spring-api-support-system-starter` 面向平台运营/单体系统；`spring-api-support-oauth-starter` 专注认证中心。需要「1 个平台端 + N 个租户端」拓扑时，平台端选 system-starter 宿主，租户端选本模块。

## 8. 扩展点

- `TenantDataSyncProvider`（`com.chua.starter.tenant.spi`）：租户数据落地 SPI。实现为 Spring Bean 即被 `TenantClientSyncHandler` 注入，多个实现按 `getOrder()` 升序依次生效；默认实现 `DefaultTenantDataSyncProvider`。可自定义管理员账号、菜单、服务目录的写入逻辑。
- `SyncMessageHandler` SPI：`META-INF/extensions/com.chua.sync.support.spi.SyncMessageHandler` 已注册 `TenantClientSyncHandler`；可按同一扩展点追加自定义处理器。
- `SyncClientCustomizer` / `SyncClientInfoCustomizer`：`TenantSyncClientCustomizer`、`TenantSyncClientInfoCustomizer` 分别定制连接前主题注册与 `ClientInfo`（租户标识、`tenant-base-url`）上报。
- 可覆盖 Bean：`TenantPasswordCipher`、`TenantClientDirectory`（`@ConditionalOnMissingBean`）、`tenantDataSourceFilterRegistration`，以及 `TenantDataSyncProvider` 的多实现。
- 预留：`plugin.mybatis-plus.tenant.server.enable=true` 可把本应用切换为平台端角色（装配 `/v2/tenant/**` 管理接口与按租户切库过滤器），但平台端职责更推荐由 system-starter 宿主承担。

## 9. 常见问题

1. **启动报 `No qualifying bean of type SysServiceMapper` / `TenantPasswordCipher`**：client 模式也必须扫描 `com.chua.starter.tenant.server.mapper` 与 `server.support` 包（`TenantClientConfiguration` 已内置 `@MapperScan` 与组件扫描）；不要删减该配置类。
2. **启动失败提示缺少 sse SPI 实现**：socket 插件协议默认 `sse`，本模块只引入 socket-io 实现；保持 `application.yml` 中 `plugin.socket.protocol: socketio` 即可。
3. **租户端连不上平台端 / 收不到同步**：核对 `plugin.mybatis-plus.tenant.client.protocol/server-host/server-port`（默认 `websocket` + `localhost:19380`）与平台端 `plugin.mybatis-plus.tenant.server.host/port/protocol` 一致；开启签名时两侧 `sync-sign-secret` 必须相同。
4. **旧版配置失效**：旧 README 中的 `plugin.mybatis-plus.tenant.sync-protocol.*`（rsocket、19280 端口）已不存在，现行键为 `plugin.mybatis-plus.tenant.client.*`（websocket、19380）；`plugin.mybatis-plus.tenant.enable` 也只是历史遗留键，不参与属性绑定。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无本壳总开关；租户能力按 `plugin.mybatis-plus.tenant` 的 server/client 两面门控装配（client 缺省关、server 缺省关，见下开关表；本壳 yml 按客户端模式部署） |
| HTTP 端点 | 支持（聚合装配） | 租户端面由 common-tenant/common-system 注册（`/tenant/api` 下，见 §6） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3）；`TenantDataSyncProvider`/`SyncMessageHandler` 为 Spring Bean/SPI 契约（见 §8） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.mybatis-plus.tenant.server.enable` | `TenantProperties.ServerConfig.enable` 字段门控（缺省 false；开启才装配平台端管理接口与切库过滤器） | 关闭（非平台端角色） |
| `plugin.mybatis-plus.tenant.client.enable` | `TenantProperties.ClientConfig.enable` 字段门控（缺省 false；本壳按客户端模式开启同步） | 关闭（无租户同步客户端） |
| `plugin.socket.protocol` | 部署选择项（`socketio`/`sse` 等协议实现须与已引入实现匹配，见 FAQ 2） | 按 yml 现行 `socketio`（本壳只引 socket-io 实现） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["tenanted"]
  UP0["system"] --> CUR
  UP1["tenant"] --> CUR
```

- **上游（本模块依赖）**：`spring-api-support-common-system-starter`、`spring-api-support-common-tenant-starter`
- **下游（依赖本模块）**：无
- **外部基础 starter（编译期）**：`spring-support-socket-io-starter`、`spring-support-swagger-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名，不再展开。
<!-- api-deps-graph:end -->
