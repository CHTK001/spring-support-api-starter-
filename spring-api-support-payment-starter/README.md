# spring-api-support-payment-starter

支付系统可部署宿主：启动类 + 鉴权装配 + 打包形态。商户 / 渠道 / 订单 / 钱包 / 对账等完整支付业务由 `spring-api-support-common-payment-starter` 提供，本模块只做装配与打包，不含支付业务实现。

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-payment-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

## 1. 架构与边界

- **启动类**：`PaymentServerApplication`（`@SpringBootApplication`，无业务扫描扩展）。自动装配加载 `spring-api-support-common-payment-starter` 的 `PaymentAutoConfiguration`（商户、渠道、订单、钱包、对账等完整支付业务），OAuth 运行时提供登录身份；调度与持久层由各业务模块自动装配。
- **打包形态**：薄 jar/lib/config（与 datalake 壳同款）：jar 排除 yml/logback/config 资源，清单带 `lib/` classpath 前缀与 `Class-Path: config/`；`package` 阶段把运行依赖复制到 `target/lib`、配置复制到 `target/config`。`spring-boot-maven-plugin` 默认 `skip=true`（不打 fat jar 只跑 process-aot 配置），`native` profile 解除 skip。
- **业务归属**：渠道 SPI（`PaymentChannel` 与支付宝/微信实现）、订单、钱包、优惠券、提现、对账均在 `spring-api-support-common-payment-starter`；本壳不复制任何规则（R1/R2）。通道实现源码的在途重构不影响本壳的装配口径，细节以 common-payment 的 README 与当版源码为准。

```mermaid
flowchart LR
    pay["common-payment<br/>PaymentAutoConfiguration"] --> app["PaymentServerApplication<br/>:19127"]
    sys["common-system<br/>用户/权限"] --> app
    oauth["spring-support-oauth-starter<br/>登录身份"] --> app
    job["job-starter<br/>调度/对账任务"] --> app
    db[("MySQL monitordb<br/>+ Redis")] --> app
```

## 2. 部署配置口径（`application.yml` + profile）

| 配置 | 本壳现状 | 说明 |
|---|---|---|
| `server.port` | `19127` | 支付宿主端口 |
| `spring.profiles.active/include` | `mysql` + `mybatis` | 数据源走 `application-mysql.yml`，MyBatis 装配走 `application-mybatis.yml` |
| `spring.datasource.*`（mysql profile） | 本机 MySQL 占位（口令 `${PAYMENT_DB_PASSWORD:}` 环境变量注入） | 部署形态决定；启动脚本从现有运行配置安全注入，不要把口令写回仓库 |
| `spring.sql.init.mode` | `never` | 建表/种子统一走 FlywayLike（`plugin.datasource.script`，`pay_*` 幂等创建），关 Spring 自带初始化 |
| `spring.data.redis.*` | 本机 Redis 占位（口令 `${PAYMENT_REDIS_PASSWORD:}`） | 部署覆盖 |
| `plugin.oauth.enable` | `true` | 支付壳装配 OAuth 客户端身份通道 |
| `plugin.oauth.local-admin-fallback` | `false`（必须保持） | 开启等于“无令牌即内置 admin”，历史实测可匿名读真实钱包数据；static 本地签发已够用，不要开 |
| `spring-boot-health` 依赖 | 仅 health 探活 | 与 datalake 壳同口径收窄暴露面 |

> 支付域的资金幂等、券抵扣冻结、提现限额与令牌口径全部在 common-payment 与其 `docs/MODULE.md` 定版，本壳不复述业务规则；本壳只负责把这些模块装进同一个可执行进程。

## 3. 依赖归属（部署壳五类）

按 AGENTS.md 部署壳口径，本 pom 只声明五类：① 驱动 `mysql-connector-j`（runtime）；② Web 容器 `spring-boot-starter-web` + `spring-boot-health`；③ 本壳直接引用的业务入口（`common-payment`、`common-system`、`spring-support-oauth-starter`、`spring-support-job-starter`）；④ 部署级实现选择（`spring-boot-maven-plugin` 打包、swagger 契约 `spring-support-swagger-starter`）；⑤ RPC 契约面 `spring-support-rpc-starter`。不声明业务细节三方库。

## 4. 端点来源

本壳无自有控制器（源码包仅启动类），全部端点由聚合模块注册：支付业务面（商户/渠道/订单/钱包/券/提现/对账等 `/api/**` 与用户侧自助面）归 `common-payment`，系统用户/设置面归 `common-system`，调度治理面归 job。排障 404 先核对应聚合模块是否装配，不要在本壳找控制器；端点全集与鉴权注解以 common-payment 的 README/源码为准。

## 5. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无本壳总开关；聚合链路由各业务模块门控（如 `plugin.oauth.enable`、`plugin.job.enable/role`），本壳 yml 现状见 §2 |
| HTTP 端点 | 支持（聚合装配） | 端点由 `common-payment`/`common-system` 注册（见 §4）；本壳无自有控制器 |
| SPI 提供与消费 | 不支持 | 代码扫描：本模块无 `META-INF/extensions` 索引、无 `@Spi`、无 `ServiceProvider.of` 命中（支付渠道 SPI 在 common-payment） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无本壳总开关） | `PaymentServerApplication` 无条件启动；各聚合模块按自身 `@ConditionalOnProperty` 装配 | 聚合模块按各自缺省装配；数据源与鉴权口令必须由部署参数补齐（见 §2） |

## HTTP 端点

| 控制器 | 路径 |
|---|---|
| （无自有控制器，聚合模块注册） | 支付业务面（common-payment）、系统面（common-system） |

## SPI

| SPI 接口 | 别名 | 实现类 | 状态 |
| --- | --- | --- | --- |
| 本模块无 SPI 提供与消费 | - | - | 不支持 |

模块级上下文见 [docs/MODULE.md](docs/MODULE.md)。

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["payment（壳）"]
  UP0["payment"] --> CUR
  UP1["system"] --> CUR
```

- **上游（本模块依赖）**：`spring-api-support-common-payment-starter`、`spring-api-support-common-system-starter`
- **下游（依赖本模块）**：无
- **外部基础 starter（编译期）**：`spring-support-job-starter`、`spring-support-oauth-starter`、`spring-support-rpc-starter`、`spring-support-swagger-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

