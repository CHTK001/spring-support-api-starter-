# spring-api-support-common-tenant-starter

多租户管理模块：提供租户/服务/服务模块/服务套餐的管理、MyBatis-Plus 行级租户隔离、按租户独立库路由，以及平台端与租户端之间的数据同步。本模块位于 `spring-support-api-starter/spring-api-support-common-parent` 下，是 API 体系的公共业务 starter（核心层）：向上供各 API 应用按需引入，向下依赖 `spring-support-*` 与 `utils-*` 底层模块，只做租户域的契约与装配，不侵入宿主业务。

深入文档：[租户同步接入指南](./docs/TENANT_SYNC_ACCESS_GUIDE.md)、[租户同步测试指南](./docs/TENANT_SYNC_TEST_GUIDE.md)。

## 1. 架构图

```mermaid
flowchart TB
    subgraph host[宿主应用]
        AC[TenantAutoConfiguration<br/>AutoConfiguration.imports]
        EPP[TenantEnvironmentPostProcessor<br/>spring.factories]
    end

    subgraph deps[依赖的底层模块]
        SYS[spring-api-support-common-system-starter<br/>系统用户/菜单实体与安全配置]
        MB[spring-support-mybatis-starter]
        SYNC[spring-support-sync-starter<br/>RSocket/WebSocket 同步通道]
        DS[spring-support-datasource-starter<br/>DynamicDataSource 动态数据源]
        SW[spring-support-swagger-starter]
        UDS[utils-support-datasource-starter / utils-support-mysql-starter]
    end

    subgraph inner[模块内部分层]
        CFG[configuration<br/>5 个装配配置类]
        SRV[server<br/>controller / service / mapper / sync / support / provision]
        CLI[client<br/>TenantClientSyncHandler 等]
        SPI[spi<br/>TenantDataSyncProvider]
        MISC[entity / properties / constant]
    end

    AC --> CFG
    EPP -->|"串联 plugin.sync.* 配置"| SYNC
    CFG --> SRV
    CFG --> CLI
    CLI --> SPI
    SRV --> MISC
    AC --> SYS
    AC --> MB
    AC --> SYNC
    AC --> DS
    AC --> SW
    AC --> UDS
```

## 2. 核心流程图：按租户切库的请求处理流程

```mermaid
flowchart TD
    REQ["HTTP 请求"] --> AF["AuthFilter（LOWEST_PRECEDENCE - 10）<br/>认证成功后把 tenantId 写入会话"]
    AF --> F["TenantDataSourceFilter<br/>（LOWEST_PRECEDENCE - 5，永远在认证之后）"]
    F -->|无租户身份：放行| MAIN["主库"]
    F -->|"解析租户标识<br/>datasource-routing-tenant-source"| REG{"该租户是否登记了独立库？"}
    REG -->|否（存量共享库租户）| MAIN
    REG -->|是| POOL{"TenantDataSourceRegistry<br/>连接池可用？"}
    POOL -->|是| SW["按前缀注册名切换数据源<br/>如 tenant-123456"]
    POOL -->|否且 fail-closed=true| REJ["返回 503<br/>绝不静默回退主库"]
    SW --> BIZ["业务 SQL 落租户独立库"]
    MAIN --> BIZ2["业务 SQL 落主库"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
| --- | --- | --- |
| 租户管理（增删改查/状态/绑定服务/重置口令/初始化与删库） | `SysTenantController`、`SysTenantServiceImpl` | `/v2/tenant/**` |
| 带进度的租户创建（建库、建账号、初始化脚本分步上报） | `TenantProvisionController`、`TenantProvisionService`、`TenantProvisionTaskStore` | `/v2/tenant/provision/**` |
| 服务管理 | `SysServiceController` | `/v2/service/**` |
| 服务模块管理 | `SysServiceModuleController` | `/v2/service/module/**` |
| 服务套餐管理 | `SysServicePlanController` | `/v2/service/plan/**` |
| 行级租户隔离（可选） | `TenantMybatisConfiguration`、`TenantLineHandlerImpl` | MyBatis-Plus 拦截器 |
| 按租户切换数据源 | `TenantDataSourceFilter`、`TenantDataSourceRegistry`、`TenantDataSourceResolver` | Servlet 过滤器 `/*` |
| 租户库自动开通 | `TenantDatabaseProvisioner`、`TenantDatabaseInitializer`、`TenantJdbcUrlBuilder` | 建租户/`PUT /v2/tenant/init-database` |
| 服务器地址解析 | `TenantEndpointResolver`、`TenantClientDirectory` | `GET /v2/tenant/endpoint` |
| 同步下发（平台端） | `TenantServerSyncPublisher`、`TenantSyncServerRegistrar`、`TenantSyncAckTracker` | 同步通道（RSocket/WebSocket） |
| 同步接收（租户端） | `TenantClientSyncHandler`、`DefaultTenantDataSyncProvider` | SPI `SyncMessageHandler` |
| 租户库口令加解密 | `TenantPasswordCipher` | 内部支撑 |
| 服务到期处理 | `TenantServiceExpiryJob` | `PUT /v2/tenant/services/expire` |
| 配置串联 | `TenantEnvironmentPostProcessor` | `spring.factories` |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
| --- | --- | --- | --- | --- |
| `tenantClientMybatisPlusInterceptor` | `MybatisPlusInterceptor` | `plugin.mybatis-plus.tenant.client.tenant-line-enable=true` | 否（同名冲突；可关开关不装配） | 租户端可选行级过滤 |
| `tenantServerMybatisPlusInterceptor` | `MybatisPlusInterceptor` | `plugin.mybatis-plus.tenant.server.tenant-line-enable=true` | 否（同名冲突；可关开关不装配） | 平台端可选行级过滤 |
| `tenantPasswordCipher` | `TenantPasswordCipher` | `client.enable=true` 且无同类型 Bean | 是（`@ConditionalOnMissingBean`） | 下发口令前解密 |
| `tenantDataSourceFilterRegistration` | `FilterRegistrationBean<TenantDataSourceFilter>` | `server.enable=true` 且无同名 Bean | 是（按名覆盖） | 注册 `/*` 切库过滤器 |
| `tenantClientDirectory` | `TenantClientDirectory` | `server.enable=true` 且无同类型 Bean | 是（`@ConditionalOnMissingBean`） | 在线租户端目录，默认 `SyncServerTenantClientDirectory` |
| `TenantProperties` | `TenantProperties` | 始终装配（`@EnableConfigurationProperties`） | — | 绑定 `plugin.mybatis-plus.tenant.*` |
| `TenantEnvironmentPostProcessor` | `EnvironmentPostProcessor` | `spring.factories` 注册 | — | 向 `plugin.sync.*` 补默认值 |

除上表外，`TenantServerConfiguration` 还会组件扫描 `server.controller/service/sync/support/provision` 五个包并 `@MapperScan("com.chua.starter.tenant.server.mapper")`；`TenantClientConfiguration` 扫描 `client` 与 `spi` 包。这些扫描出的 Bean 不逐个列出。

## 5. 完整配置

配置前缀：`plugin.mybatis-plus.tenant`（见 `TenantProperties.PRE`）。本模块是 starter，**不提供 application*.yml，也不定义 Web 端口**；下表 `server.port`/`client.server-port` 是同步通道监听/连接端口，Web 服务端口以宿主应用自身的 Spring 配置为准。

通用配置：

| 配置路径 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `plugin.mybatis-plus.tenant.ignore-table` | `Set<String>` | 空 | 不追加租户条件的表（各模式还会合并自己的 ignore-table） |

`plugin.mybatis-plus.tenant.server.*`：

| 配置路径 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `server.enable` | `boolean` | `false` | 启用平台端（服务端）模式，控制管理接口与切库过滤器装配 |
| `server.sync-enable` | `boolean` | `false` | 启用租户数据同步下发 |
| `server.sync-full-push-on-register` | `boolean` | `true` | 客户端注册后立即全量下发 |
| `server.sync-full-push-interval-seconds` | `long` | `300` | 定时全量校正间隔，≤0 关闭 |
| `server.sync-broadcast-fallback` | `boolean` | `false` | 定向失败时是否退化为广播 |
| `server.sync-skip-unchanged-full-push` | `boolean` | `true` | 数据未变化时跳过全量下发 |
| `server.sync-sign-secret` | `String` | 空 | 同步消息签名密钥，非空即启用签名 |
| `server.sync-sign-allowed-clock-skew-seconds` | `long` | `300` | 签名校验允许的时钟偏移 |
| `server.sync-ack-enabled` | `boolean` | `true` | 启用业务 ACK 跟踪 |
| `server.sync-ack-timeout-seconds` | `long` | `45` | ACK 等待超时 |
| `server.sync-ack-check-interval-seconds` | `long` | `15` | ACK 超时检查周期 |
| `server.sync-ack-compensation-cooldown-seconds` | `long` | `60` | ACK 超时后全量补偿冷却 |
| `server.sync-ack-max-pending` | `int` | `8192` | ACK 跟踪缓存上限 |
| `server.ignore-table` | `Set<String>` | 空 | 追加到通用 ignore-table |
| `server.protocol` | `String` | `rsocket-sync` | 同步协议（rsocket/WebSocket） |
| `server.host` | `String` | `0.0.0.0` | 同步服务端绑定地址 |
| `server.port` | `int` | `19380` | 同步服务端监听端口（非 Web 端口） |
| `server.tenant-line-enable` | `boolean` | `false` | 平台端是否启用行级租户拦截器（见 `TenantMybatisConfiguration`） |
| `server.datasource-routing-enable` | `boolean` | `true` | 按租户切库总开关（是否切库最终由租户记录决定） |
| `server.datasource-routing-prefix` | `String` | `tenant-` | 数据源注册名前缀，勿用下划线（会被识别为负载均衡分组） |
| `server.datasource-routing-max-pool-size` | `int` | `10` | 租户池最大连接数 |
| `server.datasource-routing-min-idle` | `int` | `1` | 租户池最小空闲连接 |
| `server.datasource-routing-connection-timeout-millis` | `long` | `30000` | 建池/取连接超时 |
| `server.datasource-routing-failure-cooldown-millis` | `long` | `30000` | 建池失败冷却期，期内回落主库 |
| `server.datasource-routing-driver-class-name` | `String` | 空 | 租户库驱动，留空按 URL 自动识别 |
| `server.datasource-routing-url-template` | `String` | `jdbc:mysql://{host}{port}/{dbname}?useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai` | 租户库 JDBC URL 模板 |
| `server.datasource-routing-tenant-source` | `String` | `session` | 租户标识来源：`session` / `header` / `session-or-header` |
| `server.datasource-routing-fail-closed` | `boolean` | `true` | 有租户身份但租户库不可用时返回 503，而非回退主库 |
| `server.datasource-routing-auto-provision` | `boolean` | `true` | 建租户时自动建库建账号 |
| `server.datasource-routing-admin-url` | `String` | 空 | 建库管理连接（连实例，如 `jdbc:mysql://127.0.0.1:3306/mysql`） |
| `server.datasource-routing-admin-username` | `String` | 空 | 建库管理账号 |
| `server.datasource-routing-admin-password` | `String` | 空 | 建库管理口令，支持 `ENC:` 密文 |
| `server.datasource-routing-auto-init-scripts` | `boolean` | `true` | 建库后用 `db/init` 脚本初始化表结构 |
| `server.datasource-routing-init-script-locations` | `String` | `classpath*:db/init/*.sql,classpath*:db/migration/*.sql` | 初始化脚本位置 |
| `server.datasource-routing-init-data-enable` | `boolean` | `true` | 初始化时是否执行 `__initdata_` 种子脚本 |

`plugin.mybatis-plus.tenant.client.*`：

| 配置路径 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `client.enable` | `boolean` | `false` | 启用租户端（客户端）模式 |
| `client.sync-enable` | `boolean` | `false` | 启用同步接收 |
| `client.tenant-id` | `String` | 空 | 当前租户标识 |
| `client.tenant-base-url` | `String` | 空 | 本租户端对外基地址，留空按本机 IP + `server.port` 推导 |
| `client.sync-sign-secret` | `String` | 空 | 校验平台签名密钥 |
| `client.sync-sign-allowed-clock-skew-seconds` | `long` | `300` | 签名校验时钟偏移 |
| `client.sync-ack-enabled` | `boolean` | `true` | 启用业务 ACK 回执 |
| `client.sync-deduplicate-messages` | `boolean` | `true` | 启用消息去重 |
| `client.sync-deduplicate-window-seconds` | `long` | `3600` | 去重窗口 |
| `client.sync-deduplicate-max-size` | `int` | `4096` | 去重缓存上限 |
| `client.sync-auto-subscribe-topics` | `boolean` | `true` | 自动注册同步主题 |
| `client.sync-request-full-push-on-connect` | `boolean` | `false` | 连接后是否主动请求全量补偿 |
| `client.sync-request-full-push-delay-millis` | `long` | `3000` | 主动补偿延迟 |
| `client.sync-ignore-out-of-order-messages` | `boolean` | `true` | 忽略乱序旧消息 |
| `client.ignore-table` | `Set<String>` | 空 | 追加到通用 ignore-table |
| `client.auto-add-column` | `boolean` | `false` | 是否自动为表补租户字段（`TenantAutoAddColumnInitializer`） |
| `client.protocol` | `String` | `rsocket-sync` | 同步协议 |
| `client.server-host` | `String` | `localhost` | 平台同步服务端地址 |
| `client.server-port` | `int` | `19380` | 平台同步服务端端口 |
| `client.tenant-line-enable` | `boolean` | `false` | 租户端是否启用行级租户拦截器（见 `TenantMybatisConfiguration`） |

## 6. 使用方式

Maven 坐标（随 `spring-api-support-common-parent` 版本管理，当前 `4.0.0.51`）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-tenant-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

接入步骤：

1. 引入依赖；模块经 `AutoConfiguration.imports` 自动装配 `TenantAutoConfiguration`，无需 `@ComponentScan`。
2. 平台端：`plugin.mybatis-plus.tenant.server.enable=true`。需要同步下发时再开 `server.sync-enable=true`（`TenantEnvironmentPostProcessor` 会自动把 host/port/protocol 串联到 `plugin.sync.*`，无需重复配置）。
3. 租户端：`plugin.mybatis-plus.tenant.client.enable=true`，并配置 `client.tenant-id`、`client.server-host/server-port` 指向平台。
4. 按租户切库：平台端默认开启路由，但**切库是否生效由租户记录决定**（前端配置实例来源 + 库名）。需在容器中具备 `DynamicDataSource`（已随 `spring-support-datasource-starter` 引入）。
5. 建库账号：`datasource-routing-auto-provision=true` 时按需配置 `datasource-routing-admin-url/username/password`（需 CREATE DATABASE 权限）；口令支持 `ENC:` 密文，加解密见 `TenantPasswordCipher`。

依赖的数据库与中间件：

- **MySQL 主库**：存放 `sys_tenant`、`sys_service`、`sys_service_module`、`sys_service_module_item`、`sys_tenant_service`、`sys_service_plan`、`sys_service_menu`；建表脚本在 `src/main/resources/db/init/`（`V1.0__init_all_api_common_tenant.sql`，已并入原 V1.3 的 plan 建表），种子数据 `V1.0__initdata_all_api_common_tenant.sql`。
- **租户独立库（可选）**：每个租户可登记一套独立 MySQL 库，脚本由 `TenantDatabaseInitializer` 以 Flyway 方式执行，版本记录写在租户库自己的 `sys_database_version`。
- **同步通道（可选）**：RSocket/WebSocket，由 `spring-support-sync-starter` 提供，仅同步功能需要。

## 7. 使用场景

**适用**：

- 平台需要多租户开户、套餐/服务/菜单分配、到期管理的 SaaS 管理端。
- 租户数据需要物理隔离（一租户一库）的中大型部署。
- 多个租户端应用需要从平台接收租户、服务、菜单数据的分布式部署。

**不适用**：

- 单体应用、无租户概念的业务——引入只会增加 `sys_tenant*` 表与管理接口。
- 只需要 ORM 层字段隔离、不需要租户开户与切库的场景，直接使用 MyBatis-Plus 的 `TenantLineInnerInterceptor` 更轻。

**与相邻模块取舍**：本模块在 `spring-api-support-common-parent` 内，与 `spring-api-support-common-system-starter`（用户/菜单/角色等系统基础数据）是协作关系：租户同步会写入系统模块的 `sys_user`/`sys_menu`。平台侧同步通道能力来自 `spring-support-sync-starter`，本模块只做租户语义的消息封装，不重复实现通信。

## 8. 扩展点

- **`TenantDataSyncProvider`（SPI 接口）**：自定义租户/用户/菜单/服务数据的落库逻辑；默认实现 `DefaultTenantDataSyncProvider`（JDBC 写入租户库），按 `getOrder()` 优先级择一生效。
- **`SyncMessageHandler` SPI**：`META-INF/extensions/com.chua.sync.support.spi.SyncMessageHandler` 注册了 `TenantClientSyncHandler`，接入 `spring-support-sync-starter` 的消息分发。
- **可覆盖 Bean**：`tenantPasswordCipher`、`tenantClientDirectory`、`tenantDataSourceFilterRegistration` 均带 `@ConditionalOnMissingBean`，可直接定义同类型 Bean 替换默认行为。
- **JDBC URL 模板与初始化脚本**：`datasource-routing-url-template`、`datasource-routing-init-script-locations` 均可配置，适配 PostgreSQL/H2 等其它主库或自定义脚本目录。
- **同步协议**：`server.protocol` / `client.protocol` 可在 `rsocket-sync` 与 WebSocket 之间切换，取决于 `spring-support-sync-starter` 提供的通道。

## 9. 常见问题

1. **开了切库却不生效、也无报错？** 容器里没有 `DynamicDataSource`（未装 `spring-support-datasource-starter`，或主数据源被其它 `@Primary DataSource` 覆盖）。装配时会打 WARN（见 `TenantDataSourceFilterConfiguration`），请按日志修复依赖。
2. **为什么有时切库、有时不切？** `TenantDataSourceFilter` 排在 `AuthFilter`（`LOWEST_PRECEDENCE - 10`）之后（自身 `LOWEST_PRECEDENCE - 5`）：租户标识由认证结果写入会话，过滤器排在认证前或会话尚未写入时，首个请求会回落主库。
3. **租户端启动报 `No qualifying bean of type SysServiceMapper`？** 客户端模式下 `DefaultTenantDataSyncProvider` 依赖服务端 mapper 包，`client.enable=true` 时会一并 `@MapperScan("com.chua.starter.tenant.server.mapper")`；若自行排除了 `TenantClientConfiguration` 就会缺失。
4. **切库后读到别的租户的数据？** 检查是否设置了 `datasource-routing-fail-closed=false`（迁移期开关，会静默回退主库）；以及是否有接口用 `header` 来源却未做租户归属校验——`X-Tenant-Id` 可被客户端伪造，默认只信任会话中的 `tenantId`。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关（多处 ConditionalOnProperty） | 支持 | `plugin.mybatis-plus.tenant.server.enable`（平台端同步与管理端点，`havingValue="true"` 无 matchIfMissing）、`plugin.mybatis-plus.tenant.client.enable`（客户端同步，无 matchIfMissing）、`plugin.mybatis-plus.tenant.{server,client}.tenant-line-enable`（同款无 matchIfMissing）、切库失败关闭相关键，详见下开关表 |
| HTTP 端点 | 支持 | 平台端 `/v2/tenant/**` 管理面与租户同步通道（见 §3 端点表） |
| SPI 提供与消费 | 支持 | `TenantDataSyncProvider`（默认实现 + 可自定义多实现按 order 生效）、`SyncMessageHandler` 索引登记 `TenantClientSyncHandler`（见 §8） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.mybatis-plus.tenant.server.enable` | `@ConditionalOnProperty(prefix="plugin.mybatis-plus.tenant.server", name="enable", havingValue="true")`（平台端同步注册器/处理器/发布器/端点配置多类共用，无 matchIfMissing） | 关闭（不装平台端同步与管理面） |
| `plugin.mybatis-plus.tenant.client.enable` | `@ConditionalOnProperty(prefix="plugin.mybatis-plus.tenant.client", name="enable", havingValue="true")`（客户端同步处理器与定制器多类共用，无 matchIfMissing） | 关闭（无租户同步客户端） |
| `plugin.mybatis-plus.tenant.{server,client}.tenant-line-enable` | 同前缀 `tenant-line-enable` 键（`TenantMybatisConfiguration` 两 Bean 级，无 matchIfMissing） | 关闭（不装租户行级拦截） |
| `plugin.mybatis-plus.tenant.client.auto-add-column` | `@ConditionalOnProperty(prefix="plugin.mybatis-plus.tenant.client", name="auto-add-column", havingValue="true")`（`TenantAutoAddColumnInitializer`，无 matchIfMissing） | 关闭（不自动补列） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["tenant"]
  UP0["system"] --> CUR
  CUR --> DOWN0["system（壳）"]
  CUR --> DOWN1["tenanted（壳）"]
```

- **上游（本模块依赖）**：`spring-api-support-common-system-starter`
- **下游（依赖本模块）**：`spring-api-support-system-starter`、`spring-api-support-tenanted-starter`
- **外部基础 starter（编译期）**：`spring-support-datasource-starter`、`spring-support-mybatis-starter`、`spring-support-socket-starter`、`spring-support-sync-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

