# spring-api-support-eduai-starter

教育 AI 工作台部署壳：装配教育业务、系统登录、采集和数据中台，提供题库 / 组卷 / 阅卷 / 知识库 / 错题 / 考试 / 采集全模块 API。本模块是可执行部署壳，只做装配与打包，不放教育业务实现（业务在 `spring-api-support-common-eduai-starter`）。

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-eduai-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

## 1. 架构与边界

- **启动类**：`EduAiApplication`（`@SpringBootApplication` + `@EnableCaching`，显式 `@Import(EduAiAutoConfiguration)` 聚合教育自动配置；业务包由各 starter 自行注册扫描，宿主不补扫描包）。
- **聚合四模块**：教育业务唯一聚合入口 `spring-api-support-common-eduai-starter`、系统登录入口 `spring-api-support-common-system-starter`（按 OAuth 凭据契约接入教育账号）、采集运行时 `spring-support-collect-starter`、数据中台运行时 `spring-support-datalake-starter`，另加部署侧源码扩展 `spring-support-osgi-starter`。
- **打包形态**：fat jar（`spring-boot-maven-plugin` repackage）；`native` profile 内关掉 repackage 只跑 `process-aot`，同一轮仍产出 JVM fat jar 供回退并额外生成 native 二进制。
- **Redisson 排除**：`application.yml` 排除 `RedissonAutoConfigurationV2`（Boot 4 已删其引用的 `RedisProperties`），缓存/Redis 由 `spring-support-redis-starter` 自建 `RedissonClient`；保留 `DataRedisAutoConfiguration` 以注册 `DataRedisProperties`。

```mermaid
flowchart LR
    edu["common-eduai<br/>教育业务唯一聚合入口"] --> app["EduAiApplication<br/>:19095"]
    sys["common-system<br/>系统登录 / 账号"] --> app
    coll["collect-starter<br/>采集任务运行时"] --> app
    dl["datalake-starter<br/>数据中台管线运行时"] --> app
    osgi["osgi-starter<br/>源码扩展点"] --> app
    mysql[("MySQL eduai（单库）")] --> app
    redis[("Redis db0")] --> app
```

## 2. 部署配置口径（`application.yml` 既有现状）

本壳配置都在 `src/main/resources/application.yml`，部署时用启动参数覆盖数据源口令（文件内口令留空防误提交）：

| 配置 | 本壳现状 | 说明 |
|---|---|---|
| `server.port` | `19095` | 教育工作台后端端口 |
| `spring.datasource.*`（MySQL 驱动 `com.mysql.cj.jdbc.Driver`） | 本机 `eduai` 库占位（口令空） | 单库部署：系统表（`sys_user`/`sys_error_log`）与业务表同库；已彻底移除 H2（无驱动、无 `jdbc:h2`） |
| `plugin.edu-auth.datasource.*` | `${spring.datasource.*}` 占位直跟主数据源 | common-system 的第二数据源（`eduAuthDataSource`）占位跟随主库，部署只覆盖主数据源一套账号即可；不配会报 Hikari 无 jdbcUrl 每启 6 条 ERROR |
| `spring.data.redis` | `127.0.0.1:6379` db0 | 本地开发默认值，部署覆盖 |
| `plugin.oauth.protocol` | `static` | 本地签发本地校验（`StaticProtocol` + 本地 `TokenCipher`）；配 `tcp` 会把本地令牌送独立 oauth 服务端查无此 token → 403。`address/auth-address` 仍须非空（`isFailure()` 判空即鉴权失败），`login-address: /#/login`，令牌头 `x-oauth-token`，静态过期 7200 秒，`enable-encryption: false` |
| `plugin.oauth.temp.user` | `""`（刻意留空） | 临时账号必须由部署方启动参数显式传入（`--plugin.oauth.temp.user='<用户名>:<口令>'`），禁止硬编码回仓库 |
| `plugin.oauth.local-admin-fallback` | `false`（必须保持） | 开启等于“鉴权失败即内置 admin”，任意/无令牌可读写全部数据；static 本地校验已够用，不要开 |
| `plugin.oauth.whitelist` + `use-default-whitelist: false` | 本应用显式名单（含 `/v2/user/login`、验证码、文档与 `/actuator/health`、头像/知识直链等） | 不继承框架默认白名单（混有其它应用历史路径）；actuator 只放 health，其余端点仍需鉴权 |
| `plugin.api.cors.allowed-origins` | localhost/127 与 `192.168.50.*`（端口通配） | 框架白名单制：为空不放行任何跨域；本机 vite 代理只改 Host 不改 Origin，不配会登录 403。禁止通配 `*` + 凭证 |
| `plugin.osgi.source.*`（`enabled: true`、`directory: ./osgi-source`、轮询 5000ms、groovy 引擎） | 源码扩展点（学生凭据等 SPI 实现改源码即生效，不必重打 fat jar）；`plugin.osgi.server.enabled: true` 为既有部署口径 | |
| `plugin.datasource.script`（`enable: true`；结构 `ALWAYS`、数据 `ONCE`、续错、详细日志） | 建表脚本全幂等（`CREATE TABLE IF NOT EXISTS` 系列）；“每版本只跑一次”由 `sys_database_version` 的脚本名+版本执行记录决定 | |
| `plugin.queue`（`enable: true`、`type: local`）、`plugin.job`（`enable: true`、`role: SINGLE`、`manage.enable: true`） | 本地队列 + 单机调度自洽装配；多实例部署须改 role 并配选主 | |
| `plugin.eduai.marking`（`async: true`、`timeout: 1800`、`call-timeout: 90`、`layout-correction: false`） | 阅卷异步总预算/单次调用超时/ONNX 版面矫正开关（细节归 common-eduai） | |
| `management.endpoints.web.exposure.include` | `health,info` 且 `show-details: never` | 与白名单双防线防暴露面被调回 `*` 后无鉴权可读（env/beans/loggers 等） |

> AI 对话客户端不再由 YAML 声明：改由 AI 控制台 UI 配置（`sys_ai_global_setting`/`sys_ai_manufacturer`）统一提供，见 `application.yml` 注释口径；本壳不写 `plugin.ai.chat.*` 顶掉聚合客户端。

## 3. 依赖归属（部署壳五类）

按 AGENTS.md 部署壳口径，本 pom 只声明五类：① 驱动 `mysql-connector-j`（runtime）；② Web 容器 `spring-boot-starter-web` + `spring-boot-health`；③ 本壳直接引用的业务入口（`common-eduai`、`common-system`）；④ 部署级运行时（`collect`、`datalake`、`osgi` 三个 parent 运行时 starter）；⑤ 聚合入口即 `common-eduai` 本身。不声明业务细节三方库、不声明已被传递的重复依赖。

## 4. 端点来源

本壳无自有控制器（源码包 `com.chua.starter.eduai` 仅启动类），全部端点由聚合模块注册：教育业务端点归 `common-eduai`（题库/组卷/阅卷/知识库/错题/考试等 `/v2/edu/**` 面）、系统登录与用户面归 `common-system`（`/v2/user/**`、设置面）、采集运行时归 `collect`、数据中台面归 `datalake`（`/v2/datalake/**`，datalake 未开时聚合装配按其门控降级）。排障路径 404 先核对应聚合模块是否装配，不要在本壳找控制器。

## 5. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无本壳总开关；聚合链路由各业务模块门控（如 `plugin.oauth.enable`、`plugin.job.enable/role`、`datalake.enabled`），本壳 yml 现状见 §2 开关表 |
| HTTP 端点 | 支持（聚合装配） | 端点由 `common-eduai`/`common-system`/`collect`/`datalake` 注册（见 §4）；本壳无自有控制器 |
| SPI 提供与消费 | 不支持 | 扫描依据：本模块无 `META-INF/extensions` 索引、无 `@Spi`、无 `ServiceProvider.of` 命中（业务 SPI 在各聚合模块） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无本壳总开关） | `EduAiApplication` 无条件启动；各聚合模块按自身 `@ConditionalOnProperty` 装配（如 `plugin.oauth.enable` matchIfMissing、`plugin.job.role=SINGLE` 缺省、 `datalake.enabled=true` 已在 yml 开） | 聚合模块按各自缺省装配；数据源与鉴权口令必须由部署参数补齐（见 §2） |

## HTTP 端点

| 控制器 | 路径 |
|---|---|
| （无自有控制器，聚合模块注册） | /v2/edu/**（common-eduai）、/v2/user/**（common-system）、采集与数据中台运行时端点 |

## SPI

| SPI 接口 | 别名 | 实现类 | 状态 |
| --- | --- | --- | --- |
| 本模块无 SPI 提供与消费 | - | - | 不支持 |

模块级上下文见 [docs/MODULE.md](docs/MODULE.md)。

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["eduai"]
  UP0["eduai"] --> CUR
  UP1["system"] --> CUR
```

- **上游（本模块依赖）**：`spring-api-support-common-eduai-starter`、`spring-api-support-common-system-starter`
- **下游（依赖本模块）**：无
- **外部基础 starter（编译期）**：`spring-support-collect-starter`、`spring-support-datalake-starter`、`spring-support-osgi-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名，不再展开。
<!-- api-deps-graph:end -->
