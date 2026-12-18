# spring-api-support-common-configuration-starter

`spring-api-support-common-configuration-starter` 是 api 反应堆（`spring-support-api-starter`）的公共配置底座：以 Spring Boot 自动装配方式提供请求追踪策略、MyBatis-Plus 审计字段填充、MVC 响应式返回值支持与 `sys_setting` 驱动的全局设置载体。它位于 `spring-api-support-common-parent` 聚合下，属于体系中的**基础层**：只放契约、装配与基础设施，不放业务实现，被所有 api 应用模块共享。

## 1. 架构图

```mermaid
flowchart TB
    subgraph host["宿主 API 应用模块"]
        A1["业务 Controller / Service"]
    end

    subgraph mod["spring-api-support-common-configuration-starter"]
        direction TB
        subgraph auto["自动装配层"]
            C1["ConfigurationServiceConfiguration<br/>包扫描装配入口"]
            C2["ReactiveWebConfiguration<br/>MVC 响应式返回值"]
        end
        subgraph rt["运行时组件层"]
            B1["IbatisMetaObjectHandler<br/>审计字段自动填充"]
            B2["SystemVersionArgumentResolver<br/>版本参数解析"]
            B3["RequestTraceStrategyConfigService<br/>追踪策略配置服务"]
            B4["RequestTraceStorageRouter<br/>存储 SPI 路由"]
        end
        subgraph domain["请求追踪域模型层"]
            D1["RequestTraceEvent / RequestTraceBehaviorRecord"]
            D2["RequestTraceAnalyzer 及 9 个实现"]
            D3["RequestTraceSignal / RequestTraceStrategyConfig"]
        end
        subgraph spi["存储 SPI 层"]
            S1["RequestTraceConfigStorage"]
            S2["RequestTraceRawRecordStorage"]
            S3["RequestTraceBehaviorStorage"]
        end
        subgraph setting["全局设置载体层"]
            G1["GuestDefaultSetting / VersionSetting"]
            G2["SmtpSetting / SmsSetting / UserAgreementSetting"]
        end
        auto --> rt
        rt --> domain
        domain --> spi
    end

    subgraph deps["依赖模块（pom.xml）"]
        P1["spring-support-common-starter（compile）"]
        P2["spring-support-mybatis-starter（provided）"]
        P3["spring-webmvc（provided）"]
        P4["logback-classic（provided）"]
    end

    host --> mod
    mod --> deps
```

## 2. 核心流程图：请求追踪数据流

```mermaid
flowchart LR
    Req["宿主请求入口<br/>仅 @RequestTraceStrategy 标注的接口进入追踪"] --> Ev["RequestTraceEvent<br/>一次请求的完整快照"]
    CfgSvc["RequestTraceStrategyConfigService<br/>currentConfig 缓存/刷新"] -- "提供策略配置" --> Ctx
    Ev --> Ctx["RequestTraceAnalysisContext<br/>当前事件 + 历史窗口 + 配置"]
    Ctx --> Ana["9 个 RequestTraceAnalyzer<br/>burst / hotspot / spam / crawler / slow_request<br/>error_burst / token_reuse / fingerprint_drift<br/>user_preference_drift"]
    Ana --> Sig["RequestTraceSignal 命中信号集合"]
    Sig --> Rec["RequestTraceBehaviorRecord<br/>风险等级 + 摘要，落 sys_request_trace_behavior"]
    Rec --> Router["RequestTraceStorageRouter<br/>按 type 路由，未命中逐级回退"]
    Router --> Raw["RequestTraceRawRecordStorage<br/>file → logs/request-trace/*.log"]
    Router --> Beh["RequestTraceBehaviorStorage<br/>database / memory"]
    CfgSvc --> CStore["RequestTraceConfigStorage<br/>database / redis / memory"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 自动装配 | `ConfigurationServiceConfiguration`、`ReactiveWebConfiguration` | `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册；无 HTTP 端点 |
| MVC 响应式返回值 | `ReactiveWebConfiguration`、`ReactiveWebConfiguration.ReactiveProperties` | `WebMvcConfigurer.configureAsyncSupport`；无 HTTP 端点 |
| MyBatis-Plus 审计填充 | `IbatisMetaObjectHandler` | `insertFill` / `updateFill`；无 HTTP 端点 |
| 版本参数解析 | `SystemVersionArgumentResolver` | 实现 `VersionArgumentResolver#version`；无 HTTP 端点 |
| 请求追踪策略 | `@RequestTraceStrategy`、`RequestTraceStrategyConfigService`、`RequestTraceStrategyRuntimeProperties` | 注解标记接口即接入；无 HTTP 端点 |
| 行为信号分析 | `BurstRequestTraceAnalyzer` 等 9 个 `RequestTraceAnalyzer` 实现 | `RequestTraceAnalyzer#analyze`；无 HTTP 端点 |
| 追踪存储 SPI | `RequestTraceConfigStorage` / `RequestTraceRawRecordStorage` / `RequestTraceBehaviorStorage` 及 3 个内置实现 | `META-INF/extensions/*` 注册；无 HTTP 端点 |
| 全局设置载体 | `GuestDefaultSetting`、`VersionSetting`、`SmtpSetting`、`SmsSetting`、`UserAgreementSetting` | 经 `GlobalSettingFactory` 按 `@GlobalSettingGroup` 映射 `sys_setting` 表；无 HTTP 端点 |
| 日志与 SQL 工具 | `TraceMessageConverter`（Logback）、`SqlLogMessageConfiguration`（p6spy）、`SystemConstant` | Logback 转换器 / SQL 日志格式化器；无 HTTP 端点 |

> 本模块不含任何 Controller，也不对外暴露 HTTP 端点；追踪的采集入口、查询接口与展示页面均由宿主或上层模块实现，本模块不随包提供任何静态运行页面。

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `configurationServiceConfiguration` | `ConfigurationServiceConfiguration` | `AutoConfiguration.imports` 注册，始终生效 | 可用 `spring.autoconfigure.exclude` 排除 | 触发 `com.chua.starter.service.configuration` 包扫描 |
| `reactiveWebConfiguration` | `ReactiveWebConfiguration` | `@ConditionalOnClass(Mono)` 且 `@ConditionalOnWebApplication(SERVLET)` | 同上可排除 | 注册响应式 MVC 定制器 |
| `reactiveWebMvcConfigurer` | `WebMvcConfigurer` | 同上 | 是，可自定义同型 Bean | 为 `Mono`/`Flux` 返回值设置异步超时 |
| `ReactiveProperties`（`@EnableConfigurationProperties` 注册） | `ReactiveWebConfiguration.ReactiveProperties` | 同上 | 属性可覆盖，Bean 可替换 | 绑定 `spring.reactive.async-timeout` |
| `ibatisMetaObjectHandler` | `IbatisMetaObjectHandler` | `@Component` + `@ConditionalOnClass(MetaObjectHandler)` | 是，`@Primary`/同型 Bean | `createTime`/`createBy`/`tenantId` 等字段自动填充 |
| `systemVersionArgumentResolver` | `SystemVersionArgumentResolver` | `@Configuration`，随包扫描注册 | 是 | 读取 `VersionSetting.version` 供版本参数解析 |
| `requestTraceStrategyRuntimeProperties` | `RequestTraceStrategyRuntimeProperties` | `@Component` + `@ConfigurationProperties("request.trace.strategy")` | 属性可覆盖，Bean 可替换 | 承载追踪运行时默认值 |
| `requestTraceStorageRouter` | `RequestTraceStorageRouter` | `@Component`，始终注册 | 是 | 按存储类型路由 SPI 实现，含降级回退 |
| `requestTraceStrategyConfigService` | `RequestTraceStrategyConfigService` | `@Service`，始终注册 | 是 | 追踪策略配置加载/缓存/更新/校验 |

> `SmtpSetting` 等 5 个 Setting POJO 不是 Spring Bean，由 `GlobalSettingFactory` 按 `@GlobalSettingGroup` 分组注册；`TraceMessageConverter` 是 Logback 转换器，亦非 Spring Bean。`SysSettingEnvironmentPostProcessor` 虽实现 `EnvironmentPostProcessor` 且被扫描，但当前 `postProcessEnvironment` 为空实现，仅作预留。
>
> 经 `AutoConfiguration.imports` 导入的两个自动装配类，其 Bean 名称为全限定类名（`com.chua.starter.service.configuration.ConfigurationServiceConfiguration`、`com.chua.starter.service.configuration.reactive.ReactiveWebConfiguration`）；上表为便于阅读只写简名。

## 5. 完整配置

本模块 `src/main/resources` 下**没有 application*.yml**，不定义 `server.port`、数据源或中间件连接；端口、数据源等一律以宿主应用的 `application*.yml` 为准。本模块自身定义的配置键如下（与 `additional-spring-configuration-metadata.json` 及代码逐一核对）：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `request.trace.strategy.config-storage-type` | String | `database` | 追踪动态配置存储类型，可选 `database`/`redis`/`memory` |
| `request.trace.strategy.ai-summary-enabled` | Boolean | `true` | 持久化配置缺失时是否默认启用 AI 摘要 |
| `request.trace.strategy.ai-model` | String | 无（null） | 持久化配置缺失时的默认 AI 模型名 |
| `request.trace.strategy.ai-rate-limit-enabled` | Boolean | `true` | 持久化配置缺失时是否启用 AI 调用限流 |
| `request.trace.strategy.ai-rate-limit-window-seconds` | Integer | `60` | AI 限流窗口秒数 |
| `request.trace.strategy.ai-rate-limit-max-requests` | Integer | `30` | 限流窗口内最大调用次数 |
| `request.trace.strategy.ai-timeout-ms` | Long | `1500` | AI 模型调用超时（毫秒） |
| `spring.reactive.async-timeout` | long | `30000` | MVC 异步请求超时（毫秒），见 `ReactiveProperties` |

另有两类「非 YAML 配置」：

- **`sys_setting` 表分组**（经 `GlobalSettingFactory` 反射映射到 Setting Bean）：`config`（`VersionSetting.version`）、`userAgreement`（`version`/`updatedAt`）、`smtp`（`from`/`host`=smtp.qq.com/`username`/`password`/`port`=465/`auth`/`starttls`/`sslEnable`/`imapHost`/`imapPort`=993）、`sms`（`appType`/`appId`/`appSecret`/`appSign`）、`default`（`checkCodeOpen`/`slidingBlockOpen`/`systemName`/`openSmsLogin`/`brandName`/`welcome`/`description`/`logoUrl`/`imageUrl`/`avatarUrl`/`beiAnHao`/`featureTags`）。
- **追踪策略持久化配置**（存于所选 `RequestTraceConfigStorage`，分组码 `request_trace_strategy`，见 `RequestTraceStrategyConfig`）：`rawStorageType`=file、`behaviorStorageType`=database、`fileStoragePath`=logs/request-trace、`retentionMinutes`=30、`maxEvents`=3000、`burstThreshold`=25、`hotspotThreshold`=50、`spamThreshold`=12、`crawlerRequestThreshold`=30、`slowRequestThresholdMs`=1500、`errorBurstThreshold`=6、`tokenReuseMinEvents`=3 等。

## 6. 使用方式

Maven 坐标（父 POM `spring-api-support-common-parent`，版本随体系 `4.0.0.51`）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-configuration-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

接入步骤：

1. 宿主应用引入依赖；Spring Boot 经 `AutoConfiguration.imports` 装配 `ConfigurationServiceConfiguration` 与 `ReactiveWebConfiguration`，前者再扫描装配包内其余组件。
2. 按需开启能力：classpath 放入 reactor-core 即启用响应式返回值；引入 `spring-support-mybatis-starter` 后审计字段填充自动生效。
3. 启用请求追踪：在需要追踪的类/方法上加 `@RequestTraceStrategy`；按介质配置 `request.trace.strategy.config-storage-type`；数据库/Redis 存储需宿主具备相应依赖，行为记录落 `sys_request_trace_behavior` 表。
4. 全局设置：在 `sys_setting` 表维护 `config`/`smtp`/`sms`/`default`/`userAgreement` 分组键值，`GlobalSettingFactory` 自动刷新到对应 Setting Bean。

依赖的数据库/中间件（均可选，按启用能力而定）：

- 关系型数据库：追踪 `database` 存储、`sys_setting` 全局设置、`sys_request_trace_behavior` 行为记录。
- Redis：`config-storage-type=redis` 仅为登记取值之一；本模块源码未内置 Redis 存储实现，实际由 classpath 上的 `RequestTraceConfigStorage` SPI 实现提供，缺失时按 `database`→`redis`→`memory` 逐级回退。
- SMTP/IMAP 服务器：`SmtpSetting` 生效需 classpath 存在 `JavaMailSenderImpl`。

## 7. 使用场景

**适用**：

- 作为所有 spring-support-api 应用模块的公共配置底座，统一审计字段填充、版本解析、响应式 MVC 与日志追踪。
- 需要对标注 `@RequestTraceStrategy` 的接口做请求追踪、行为信号分析与多介质存储落盘。
- 需要以 `sys_setting` 数据库配置驱动登录页、邮件、短信等运营参数。

**不适用**：

- 不提供渠道管理、账号体系等业务能力——渠道管理整体属 `spring-api-support-common-account-starter`。
- 不实现 AI 模型调用、路由与指标——那属 `spring-api-support-common-ai-starter`；本模块只承载追踪策略的 AI 分析参数。
- 不是 API 网关，也不做鉴权放行逻辑；`IbatisMetaObjectHandler` 仅消费 common-starter 的 `AuthService` / `CurrentUser` 契约。
- 数据中台的服务端启停与管理端点统一由 `spring-support-datalake-starter` 提供，本模块不依赖数据湖实现。

**与相邻模块取舍**：

- `spring-api-support-common-entity-starter`：实体与表定义在此；本模块只做装配与基础设施。
- `spring-api-support-common-service-starter`：业务服务层；数据库型追踪存储等平台实现应放服务侧，本模块仅保留 SPI 与内存/文件兜底。
- `spring-support-common-starter`：跨体系共享工具与契约（如 `VersionArgumentResolver`）；本模块消费其接口而非重复实现。

## 8. 扩展点

- **存储 SPI**：`RequestTraceConfigStorage` / `RequestTraceRawRecordStorage` / `RequestTraceBehaviorStorage`，通过 `META-INF/extensions/*` 注册实现（`@Spi` 命名，`@SpiDefault` 标记默认）；`RequestTraceStorageRouter` 按 type 路由，未命中时按 FQN 反射尝试平台实现，最终回退 `file`/`memory` 兜底。
- **分析器扩展**：实现 `RequestTraceAnalyzer` 接口即可新增行为信号分析；`RequestTraceSignal` 枚举与 `RequestTraceStrategyConfig` 的窗口/阈值字段预留扩展空间。
- **注解接入**：`@RequestTraceStrategy`（类/方法级）显式标注才进入追踪链路，未标注接口零侵入。
- **全局设置分组**：新增 `@GlobalSettingGroup` POJO 并实现 `Upgrade<T>`，即可由 `GlobalSettingFactory` 自动装载 `sys_setting` 值。
- **环境后处理**：`SysSettingEnvironmentPostProcessor` 预留 `EnvironmentPostProcessor` 扩展位（当前为空实现）。

## 9. 常见问题

**Q1：引入依赖后为什么没有新增任何接口或拦截器？**
本模块只提供自动装配与请求追踪基础设施，不包含 Controller/Filter/Interceptor；请求采集入口由宿主或上层模块实现，接口标注 `@RequestTraceStrategy` 即参与追踪。

**Q2：`config-storage-type=database` 启动后为什么读到的是内存配置？**
数据库实现（`com.chua.starter.service.trace.storage.DatabaseRequestTraceConfigStorage` 等）不在本模块源码内，需由类路径上的平台构件提供；`RequestTraceStorageRouter` 未命中 SPI 且反射加载失败时按 `database`→`redis`→`memory` 逐级回退，最终使用 `InMemoryRequestTraceConfigStorage`。

**Q3：修改 application.yml 里的 smtp/sms 配置为什么不生效？**
`SmtpSetting`、`SmsSetting`、`GuestDefaultSetting`、`VersionSetting`、`UserAgreementSetting` 不是 `@ConfigurationProperties`，它们由 `GlobalSettingFactory` 按 `@GlobalSettingGroup` 从 `sys_setting` 表映射，需在系统设置管理中修改对应分组键值。

**Q4：Controller 返回 Mono/Flux 不生效或被同步执行？**
需同时满足 reactor-core 在 classpath 且当前是 Servlet Web 应用（`@ConditionalOnClass(Mono)` + `@ConditionalOnWebApplication(SERVLET)`）；异步超时由 `spring.reactive.async-timeout` 控制，默认 30000 毫秒。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无总开关门控（类级无 `@ConditionalOnProperty`）；仅响应式追踪按 `@ConditionalOnClass(Mono)` + Servlet Web 条件装配（见 §9 Q4） |
| HTTP 端点 | 不支持 | 本模块只提供自动装配与请求追踪基础设施，不包含 Controller/Filter/Interceptor（见 §9 Q1） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无总开关） | 自动配置类无条件装配（类级无 `@ConditionalOnProperty`）；响应式追踪另需 reactor 类与 Servlet Web 条件 | 随宿主装配生效；追踪存储按 `database`→`redis`→`memory` 逐级回退（见 §9 Q2） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["configuration"]
  CUR --> DOWN0["service"]
  CUR --> DOWN1["system"]
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：`spring-api-support-common-service-starter`、`spring-api-support-common-system-starter`
- **外部基础 starter（编译期）**：`spring-support-common-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

