# spring-support-api-starter

## 项目简介

**Spring Boot 企业级 API 服务反应堆** —— 公共业务与部署层，基于 **Spring Boot 4.1** 与 **Java 25**：`common-*` 承载可复用业务/契约实现，可执行 `spring-api-support-*-starter` 只做装配与打包，向下依赖 `spring-support-parent` 提供的基础能力 starter（mybatis、redis、socket、job、mcp 等）。账号、服务器与完整 AI 业务均由本仓 common 模块提供。

- 仓库坐标：`com.chua:spring-support-api-parent:4.0.0.51`（packaging=pom，反应堆根）
- 父 POM：`org.springframework.boot:spring-boot-starter-parent:4.1.2`
- Java 版本：`java.version=25`（`maven.compiler.source` / `maven.compiler.target` 均为 25）
- 本仓 common 模块承载完整公共业务；可执行部署壳只做装配与打包，不复制业务实现

### 核心特性

- ✅ **模块化反应堆** - 公共业务聚合器 + common-* 核心/基础模块 + 可部署应用，完整清单以各级 POM 为准
- ✅ **OAuth 2.0 单点登录** - spring-api-support-oauth-starter 认证服务端 + spring-support-oauth-starter 客户端过滤器链
- ✅ **系统管理** - 用户、角色、菜单、部门、字典、文件、消息、设置
- ✅ **多租户** - 租户/服务/服务模块管理与租户数据同步
- ✅ **监控运维** - 服务器监控中心、ACME 证书自动化、单文件监控 Agent
- ✅ **场景应用** - 采集调度、地理空间数据服务

### 技术栈

- **Java 25** / **Spring Boot 4.1**
- **MyBatis-Plus** - ORM（经 `spring-support-mybatis-starter` 装配）
- **Redis** - 缓存与令牌存储（经 `spring-support-redis-starter` 装配）
- **OAuth 2.0 / JWT** - JustAuth、jjwt
- **Swagger / OpenAPI** - 接口文档（`spring-support-swagger-starter`）
- **Socket / Socket.IO / RSocket** - 实时通信（`spring-support-socket-starter`、`spring-support-socket-io-starter`、`spring-boot-starter-rsocket`）

## 反应堆架构

```mermaid
graph TB
    subgraph APP["应用层 · 可部署 Spring Boot 应用"]
        OAUTH["oauth-starter<br/>OAuth 单点登录服务端"]
        SYSTEM["system-starter<br/>平台端"]
        MONITOR["monitor-starter<br/>服务器监控 / ACME"]
        TENANTED["tenanted-starter<br/>租户端"]
        CSCHED["scheduler-starter<br/>采集调度载体"]
        GEO["geo-starter<br/>地理空间数据服务 :18171"]
        DLAKE["datalake-starter<br/>数据湖 :18196"]
        EDUAPP["eduai-starter<br/>教育 AI 工作台 :19095"]
        PAYAPP["payment-starter<br/>支付宿主 :19127"]
    end

    subgraph CORE["核心层 · spring-api-support-common-parent"]
        CSYS["common-system-starter<br/>用户/角色/菜单/登录"]
        CACC["common-account-starter<br/>登录账号 / AK-SK / AppKey"]
        CSVC["common-service-starter<br/>字典/文件/消息/设置"]
        CTEN["common-tenant-starter<br/>多租户"]
        CSIG["common-signin-starter<br/>签到"]
        CATT["common-attendance-starter<br/>打卡考勤"]
        CEDU["common-eduai-starter<br/>教育 AI"]
        CDEV["common-device-starter<br/>设备接入"]
        CMSG["common-message-starter<br/>消息业务 / 模板 / 站内"]
        CPAY["common-payment-starter<br/>支付业务"]
        CMON["common-monitor-starter<br/>指标 / 告警 / 采集"]
        CSRV["common-server-starter<br/>服务器资产 / 运维 / 发布 / MCP 工具"]
        CAI["common-ai-starter<br/>对话 / Agent / 模型网关"]
        CSW["common-software-starter<br/>软件资源维护"]
        CCOL["common-colabbook-starter<br/>ColabBook 门户"]
    end

    subgraph BASE["基础层"]
        CONF["common-configuration-starter<br/>公共配置/拦截器/过滤器"]
        ENT["common-entity-starter<br/>统一实体定义"]
    end

    subgraph PARENT["spring-support-parent 反应堆 starter（部分）"]
        MYB["mybatis-starter"]
        RDS["redis-starter"]
        SOCK["socket-starter / socket-io-starter"]
        MCP["mcp-starter<br/>通用传输 / 工具契约"]
        JOB["job-starter"]
        DSC["datasource-starter"]
        OTH["swagger / filesystem / oauth / collect / osgi / sync ..."]
    end

    APP --> CORE
    CORE --> BASE
    APP --> PARENT
    CORE --> PARENT
    BASE --> PARENT
```

> 依赖方向自上而下：应用层 → 核心层 → 基础层；三层都可通过 parent 反应堆 starter 获得持久化、缓存、通信、认证等能力。具体依赖以各模块 `pom.xml` 为准。

## 启动 / 装配流程

```mermaid
flowchart TD
    A["Application#main<br/>（AuthApplication / SystemApplication / MonitorServerApplication ...）"] --> B["@SpringBootApplication 按 scanBasePackages 扫描<br/>注册本模块与 common 模块的 Bean"]
    B --> C["加载 application.yml<br/>+ application-{profile}.yml + config/*.yml"]
    C --> D["classpath 依赖的 spring-support-* starter<br/>自动配置进入容器"]
    D --> E{"plugin.* 功能开关裁决<br/>plugin.oauth / plugin.redis.server / plugin.job ..."}
    E -->|"enable: true"| F["装配该能力的 Bean、过滤器链与定时任务"]
    E -->|"enable: false"| G["跳过装配，仅保留基础 Web 能力"]
    F --> H["数据源初始化 + db/init 建表脚本<br/>（运行期由 FlywayLike 读取 classpath 下的 db/init 脚本）"]
    G --> H
    H --> I["Web 容器监听模块端口<br/>geo 18171，其余见模块 application.yml"]
    I --> J["Actuator / Swagger / 认证过滤器链就绪，对外提供服务"]
```

## 项目结构

```text
spring-support-api-starter/                            # 反应堆根（spring-support-api-parent，pom）
├── spring-api-support-common-parent/                  # 核心层聚合器（pom）
│   ├── spring-api-support-common-configuration-starter  # 基础层：公共配置/拦截器/过滤器
│   ├── spring-api-support-common-entity-starter         # 基础层：统一实体定义
│   ├── spring-api-support-common-service-starter        # 核心层：通用服务
│   ├── spring-api-support-common-tenant-starter         # 核心层：多租户
│   ├── spring-api-support-common-system-starter         # 核心层：系统服务与登录
│   ├── spring-api-support-common-signin-starter         # 核心层：签到
│   ├── spring-api-support-common-eduai-starter          # 核心层：教育 AI
│   ├── spring-api-support-common-device-starter         # 核心层：设备接入
│   ├── spring-api-support-common-message-starter        # 核心层：消息业务（模板、发送编排、站内消息、日志）
│   ├── spring-api-support-common-payment-starter        # 核心层：支付业务
│   ├── spring-api-support-common-monitor-starter        # 核心层：监控、告警与指标采集
│   ├── spring-api-support-common-account-starter        # 核心层：账号、渠道与凭据（AppKey / AK-SK）
│   ├── spring-api-support-common-server-starter         # 核心层：服务器资产、运维与发布（含 MCP 工具适配）
│   ├── spring-api-support-common-ai-starter             # 核心层：完整 AI 业务与诊断端点
│   ├── spring-api-support-common-attendance-starter     # 核心层：通用打卡考勤（打卡/补卡、规则、排班、统计）
│   ├── spring-api-support-common-software-starter       # 核心层：软件资源维护（目录扫描、提供商 SPI、版本与更新事件）
│   └── spring-api-support-common-colabbook-starter      # 核心层：ColabBook 门户（仅占位 POM，源码未入库）
├── spring-api-support-oauth-starter/                  # 应用层：OAuth 单点登录服务端
├── spring-api-support-system-starter/                 # 应用层：平台端
├── spring-api-support-monitor-starter/                # 应用层：服务器监控 / ACME 证书
├── spring-api-support-tenanted-starter/               # 应用层：租户端
├── spring-api-support-scheduler-starter/      # 应用层：采集调度载体
└── spring-api-support-geo-starter/                    # 应用层：地理空间数据服务（:18171）
```

应用层另有三个可部署壳：`spring-api-support-datalake-starter`（数据湖，:18196）、`spring-api-support-eduai-starter`（教育 AI 工作台，:19095）、`spring-api-support-payment-starter`（支付宿主，:19127），均只做装配与打包。

## 模块速查表

| 模块 | 层级 | 职责 | 端口 | 文档 |
| --- | --- | --- | --- | --- |
| `spring-support-api-starter`（根） | 反应堆根 | 聚合应用层与核心层模块；继承 `spring-boot-starter-parent:4.1.2`，统一依赖管理与插件 | — | 本文档 |
| `spring-api-support-common-parent` | 核心层聚合器 | 聚合 common-* 系列模块，继承根 POM 的依赖管理与插件配置 | — | [📖 文档](./spring-api-support-common-parent/README.md) |
| `spring-api-support-oauth-starter` | 应用层 | OAuth 单点登录服务端（`AuthApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-oauth-starter/README.md) |
| `spring-api-support-system-starter` | 应用层 | 平台端：RBAC、用户/角色/菜单/部门、文件服务、调度工作台（`SystemApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-system-starter/README.md) |
| `spring-api-support-monitor-starter` | 应用层 | 服务器监控中心：主机管理、服务器/组件布局、ACME 证书自动化（`MonitorServerApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-monitor-starter/README.md) |
| `spring-api-support-tenanted-starter` | 应用层 | 租户端（`TenantApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-tenanted-starter/README.md) |
| `spring-api-support-scheduler-starter` | 应用层 | 采集调度可部署载体：复用 `spring-support-collect-starter` 与 `spring-support-job-starter`（`CollectApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-scheduler-starter/README.md) |
| `spring-api-support-geo-starter` | 应用层 | Geo 地理空间数据下载服务（`GeoApplication`） | 18171 | [📖 文档](./spring-api-support-geo-starter/README.md) |
| `spring-api-support-common-configuration-starter` | 基础层 | 全局配置、拦截器、过滤器等公共基础设施 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-configuration-starter/README.md) |
| `spring-api-support-common-entity-starter` | 基础层 | 统一实体定义，按业务域分包 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-entity-starter/README.md) |
| `spring-api-support-common-service-starter` | 核心层 | 通用服务：字典、文件、设置、OAuth 认证支撑等 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-service-starter/README.md) |
| `spring-api-support-common-system-starter` | 核心层 | 系统服务：用户、角色、菜单、部门与 `/v2/user/**` 登录体系 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-system-starter/README.md) |
| `spring-api-support-common-tenant-starter` | 核心层 | 多租户：租户/服务/服务模块管理与租户数据同步 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-tenant-starter/README.md) |
| `spring-api-support-common-signin-starter` | 核心层 | 通用签到：每日签到 + 连续天数 + 积分 + 签到成功事件（推送协议可配） | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-signin-starter/README.md) |
| `spring-api-support-common-eduai-starter` | 核心层 | 教育 AI：题库、组卷、阅卷、知识库、错题与考试 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-eduai-starter/README.md) |
| `spring-api-support-common-device-starter` | 核心层 | 设备接入：多厂商设备、通道、视频、云台、门禁、事件与能力矩阵 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-device-starter/README.md) |
| `spring-api-support-common-message-starter` | 核心层 | 消息业务：模板（唯一实现）、邮件/短信发送编排、站内消息与收件箱、推送日志、模板管理 API | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-message-starter/README.md) |
| `spring-api-support-common-payment-starter` | 核心层 | 支付业务：商户、渠道、订单、退款、钱包与对账 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-payment-starter/README.md) |
| `spring-api-support-common-monitor-starter` | 核心层 | 监控业务：指标历史、告警、采集调度与 Agent 心跳 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-monitor-starter/README.md) |
| `spring-api-support-common-account-starter` | 核心层 | 账号与渠道：服务凭据（AppKey / AK-SK / 密钥库）、模型目录、信箱与发送日志 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-account-starter/README.md) |
| `spring-api-support-common-server-starter` | 核心层 | 服务器资产与运维：主机、远程终端、ACME、发布与排期 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-server-starter/README.md) |
| `spring-api-support-common-ai-starter` | 核心层 | 完整 AI 业务：对话、Agent、RAG、生成、模型网关与只读诊断 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-ai-starter/README.md) |
| `spring-api-support-common-attendance-starter` | 核心层 | 通用打卡考勤：打卡/补卡、考勤规则、排班生成与统计（与签到分表分业务） | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-attendance-starter/README.md) |
| `spring-api-support-common-software-starter` | 核心层 | 软件资源维护：目录扫描、提供商 SPI、版本检查与下载任务、运行事件 SSE（UpdateProvider 服务端面） | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-software-starter/README.md) |
| `spring-api-support-common-colabbook-starter` | 核心层 | ColabBook 门户（**仅占位 POM，源码未入库**） | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-colabbook-starter/README.md) |
| `spring-api-support-datalake-starter` | 应用层 | 数据湖部署壳：装配 `DatalakeServer` 与 `/v2/datalake/**`（`DatalakeApplication`） | 18196 | [📖 文档](./spring-api-support-datalake-starter/README.md) |
| `spring-api-support-eduai-starter` | 应用层 | 教育 AI 工作台部署壳：题库/组卷/阅卷/知识库/错题/考试/采集（`EduAiApplication`） | 19095 | [📖 文档](./spring-api-support-eduai-starter/README.md) |
| `spring-api-support-payment-starter` | 应用层 | 支付系统部署壳：启动类 + 鉴权装配 + 打包（`PaymentServerApplication`） | 19127 | [📖 文档](./spring-api-support-payment-starter/README.md) |

> 第三方登录（SSO）的 `spring-support-oauth-third-starter` 位于 **parent 仓**，不属本仓 reactor；本表只列本仓模块。

## 依赖关系

分层依赖方向见上方架构图：应用层 → 核心层 → 基础层，三层均按需依赖 parent 反应堆 starter（mybatis / redis / socket / socket-io / job / datasource / filesystem / swagger / oauth / mcp 等）。common-ai 随 account 同层迁入本仓，parent 不反向依赖 API 业务。

已核实的关键依赖（以各模块 `pom.xml` 为准，详见上方两张图与各模块 README 的「依赖关系」节）：

- `oauth-starter`（API 仓部署壳）→ `common-system-starter`、`common-account-starter`、`common-service-starter`、`spring-support-oauth-starter`、`spring-support-mybatis-starter`
- `system-starter` → `common-system-starter`、`common-service-starter`、`common-tenant-starter`、`common-signin-starter`、`common-attendance-starter`、`common-message-starter`、`spring-support-job-starter`、`spring-support-filesystem-starter`、`spring-support-socket-io-starter`、`spring-support-oauth-starter`、`spring-support-geoip2-starter`
- `tenanted-starter` → `common-system-starter`、`common-tenant-starter`、`spring-support-socket-io-starter`
- `monitor-starter` → `common-monitor-starter`、`common-system-starter`、`common-device-starter`、`common-software-starter`、`common-colabbook-starter`、`spring-support-oauth-starter`、`spring-support-collect-starter`、`spring-support-datalake-starter`
- `scheduler-starter` → `spring-support-collect-starter`、`spring-support-job-starter`、`spring-support-datalake-starter`、`spring-support-osgi-starter`；采集、排期与告警由 collect 模块自带，job 只提供调度治理入口
- `geo-starter` → `spring-support-common-starter`、`spring-support-swagger-starter`、`utils-support-image-starter`
- `payment-starter` → `common-payment-starter`、`common-system-starter`、`spring-support-oauth-starter`、`spring-support-job-starter`、`spring-support-rpc-starter`；`common-payment-starter` 自身只依赖 `spring-support-common-starter`（契约）、mybatis、redis、socket-sse、job 与 `utils-support-pay-*` 渠道实现，**不依赖 datasource 或 system**
- `common-system-starter` → `common-account-starter`（登录账号）、`common-message-starter`、`common-service-starter`、`common-entity-starter`、`common-configuration-starter`、`spring-support-oauth-starter`、`spring-support-oauth-third-starter`（三方登录，宿主实现 `SsoLoginBridge`）、redis / mybatis / socket / email
- `common-account-starter` → `spring-support-common-starter`、mybatis-starter、socket-starter、email-starter、datasearch-starter（**零内向上游**，system / message / ai / eduai 反过来依赖它）
- `common-eduai-starter` → `common-ai-starter`、`common-account-starter`、`common-message-starter`、collect / datalake / osgi / mybatis
- `common-device-starter` → `spring-support-common-starter`、`spring-support-mybatis-starter`、`spring-support-socket-starter`
- `common-message-starter` → `common-account-starter`（`MailboxService` 凭据）、`common-entity-starter`、socket-starter、dispatcher-starter、email-starter；模板、发送编排、站内消息与日志全部在本模块，system 只提供 `UserQuery` 用户/角色数据
- `common-ai-starter` → `common-account-starter`（渠道能力经契约消费）、cache / mybatis / filesystem / oauth / datasearch 与一组 `utils-support-deeplearning-*` / provider 客户端；AI 诊断端点内置于本模块
- `common-monitor-starter` → `common-server-starter`、`common-ai-starter`、`spring-support-datapool-starter`、`spring-support-sync-starter`、prometheus / metrics / tshark / ssh 等
- `common-server-starter` → `spring-support-job-starter`、`spring-support-mcp-starter`、`spring-support-discovery-starter`、socket / filesystem / acme / ssh / winrm / guacamole / git / maven 等；MCP 工具适配（`com.chua.starter.server.mcp.*`）在本模块，通用传输由 parent 的 `spring-support-mcp-starter` 提供
- `common-payment-starter` 的渠道实现全部在 `utils-support-pay-*`（微信/支付宝/银联/京东/PayPal/QQ/钱包），本模块只保留 `PaymentChannelBridge` 桥接与订单编排
- `spring-support-docker-starter`（位于 parent）**不依赖本层任何模块**；本层以 **`provided`** 引用它（工作台 Docker 页签 + 上下文签发是必要功能）：主机地址/端口/凭据由本层主机台账签发短时加密上下文（`POST /ms/server/host/{id}/docker-context`），Docker 接口经 `X-Docker-Host-Token` 携带；签发器与命令面在 `DockerHostSupportConfiguration` 里按 `@ConditionalOnClass` 注册，宿主未装配 Docker 时整体跳过
- `spring-support-oauth-third-starter`（parent 仓）→ `spring-support-oauth-starter`、`spring-support-mybatis-starter`、`spring-support-swagger-starter`、Nimbus/JustAuth（不反向依赖 API 业务）

### 模块依赖图（pom 编译期，2026-12-18）

边全部来自各模块 `pom.xml` 的 `<dependencies>`（compile/runtime）。每个模块自己的上游/下游与外部 starter 清单见其 README 末尾「依赖关系（pom 编译期）」一节。

**common 内部依赖（只画 `spring-api-support-*` 之间的真实边）**

```mermaid
graph TB
    SYSTEM["common-system"] --> ACCOUNT["common-account"]
    SYSTEM --> SERVICE["common-service"]
    SYSTEM --> MESSAGE["common-message"]
    SYSTEM --> ENTITY["common-entity"]
    SYSTEM --> CONFIG["common-configuration"]
    SERVICE --> ENTITY
    SERVICE --> CONFIG
    TENANT["common-tenant"] --> SYSTEM
    MESSAGE --> ACCOUNT
    MESSAGE --> ENTITY
    AI["common-ai"] --> ACCOUNT
    EDUAI["common-eduai"] --> AI
    EDUAI --> ACCOUNT
    EDUAI --> MESSAGE
    MONITOR["common-monitor"] --> SERVER["common-server"]
    MONITOR --> AI
```

> `signin` / `attendance` / `software` / `device` / `payment` / `server` / `colabbook` 之间没有内部依赖边；它们只依赖外部基础 starter。

**部署壳装配（应用层 → 核心层）**

```mermaid
graph LR
    SYSTEMAPP["system-starter"] --> SYSTEM
    SYSTEMAPP --> ACCOUNT
    SYSTEMAPP --> SERVICE
    SYSTEMAPP --> TENANT
    SYSTEMAPP --> SIGNIN["common-signin"]
    SYSTEMAPP --> ATTENDANCE["common-attendance"]
    SYSTEMAPP --> MESSAGE
    OAUTHAPP["oauth-starter"] --> SYSTEM
    OAUTHAPP --> ACCOUNT
    OAUTHAPP --> SERVICE
    TENANTED["tenanted-starter"] --> SYSTEM
    TENANTED --> TENANT
    MONITORAPP["monitor-starter"] --> MONITOR
    MONITORAPP --> SYSTEM
    MONITORAPP --> DEVICE["common-device"]
    MONITORAPP --> SOFTWARE["common-software"]
    MONITORAPP --> COLAP["common-colabbook"]
    EDUAIAPP["eduai-starter"] --> EDUAI
    EDUAIAPP --> SYSTEM
    PAYAPP["payment-starter"] --> PAYMENT["common-payment"]
    PAYAPP --> SYSTEM
```

> `scheduler-starter`（采集调度）与 `geo-starter`（地理服务）不装配任何 `common-*`，只依赖 parent 仓的 collect / job / datalake / swagger 等 starter；`datalake-starter` 同理（`spring-support-datalake-starter` 部署壳）。

## 快速开始

### 1. 环境要求

- JDK 25+
- Maven 3.8+
- 数据库 / Redis：生产 profile 使用 MySQL 8.0+ 与 Redis 6.0+；多数模块提供 `application-h2.yml`（H2 内置库），可零外部依赖启动

### 2. 构建与数据库初始化

```bash
mvn -o -q compile -DskipTests     # 离线增量编译
mvn clean package -DskipTests     # 全量打包
```

- 各模块建表/初始数据脚本位于 `src/main/resources/db/init/`；oauth、system、monitor、tenanted 已提供 `V1.0__init_all_api_*.sql` 与 `V1.0__initdata_all_api_*.sql`
- 构建期不再合并 `db/init`：脚本随模块资源打包，运行期由 `utils-support-flyway-starter` 的 FlywayLike 按文件名顺序执行（`CREATE TABLE IF NOT EXISTS` 幂等）

### 3. 功能开关（plugin.*）

system-starter 的调度工作台开关：

```yaml
plugin:
  job:
    enable: true
    manage:
      enable: true         # 打开 /v2/job/** 管理接口
```

> 完整键位见各模块 `application.yml` 与对应 starter 文档。

### 4. 启动服务

#### 方式一：IDE 启动

| 应用 | 主类 |
| --- | --- |
| OAuth 服务端 | `com.chua.starter.oauth.sso.support.AuthApplication` |
| 平台端 | `com.chua.starter.system.SystemApplication` |
| 监控中心 | `com.chua.starter.monitor.MonitorServerApplication` |
| 租户端 | `com.chua.starter.tenant.TenantApplication` |
| 采集调度 | `com.chua.starter.collect.scheduler.CollectApplication` |
| 地理空间服务 | `com.chua.starter.geo.GeoApplication` |

#### 方式二：命令行启动

```bash
cd spring-api-support-oauth-starter && mvn spring-boot:run
cd spring-api-support-system-starter && mvn spring-boot:run
```

## 统一登录接口

登录体系由 `common-system-starter` 的 `com.chua.starter.system.controller.LoginController` 提供，所有引入该模块的应用共享：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/v2/user/login` | 账号密码登录 |
| POST | `/v2/user/refresh-token` | 刷新令牌 |
| DELETE | `/v2/user/logout` | 注销登录 |
| GET | `/v2/user/me` | 获取当前登录用户信息 |
| GET | `/v2/user/menu` | 获取当前用户菜单 |
| GET | `/v2/user/mini-menu` | 获取当前用户小程序菜单 |
| POST | `/v2/user/temporary-token` | 创建临时令牌 |
| POST | `/v2/user/upgrade` | Token 升级（VERSION 刷新用户信息 / TIMESTAMP 续期） |

## OAuth 客户端接入

应用作为 OAuth 客户端时，经 parent 反应堆的 `spring-support-oauth-starter` 装配统一认证过滤器，配置键位前缀为 `plugin.oauth.*`。示例取自 scheduler-starter 的 `application.yml`：

```yaml
plugin:
  oauth:
    enable: true
    protocol: static                 # static 协议：本地校验 sys_user 并自签令牌，不依赖外部认证服务器
    address: http://127.0.0.1:18190/collect/api
    auth-address: http://127.0.0.1:18190/collect/api
    login-address: /#/login          # 未认证请求走 HTML 分支时的回跳目标
    token-name: x-oauth-token
    static-token-expire-seconds: 7200
    use-default-whitelist: false
    whitelist:
      - /v2/user/login
      - /v2/user/logout
      - /v2/user/refresh-token
```

## 开发规范

### 版本管理

所有内部模块使用统一版本管理：父 POM `dependencyManagement` 中以 `${project.version}` 声明，子模块引用时不写版本号。

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-system-starter</artifactId>
</dependency>
```

### 代码规范

- 遵循阿里巴巴 Java 开发规范
- 使用 Lombok 简化代码
- 所有公共 API 编写 JavaDoc
- 重要逻辑添加注释

### 提交规范

```text
feat: 新功能
fix: 修复bug
refactor: 重构
docs: 文档更新
style: 代码格式调整
test: 测试相关
chore: 构建/工具链相关
```

## 相关文档

- [OAuth 服务端部署文档](./spring-api-support-oauth-starter/README.md)
- [平台端（system）文档](./spring-api-support-system-starter/README.md)
- [监控中心（monitor）文档](./spring-api-support-monitor-starter/README.md)
- [租户端（tenanted）文档](./spring-api-support-tenanted-starter/README.md)
- [地理空间服务（geo）文档](./spring-api-support-geo-starter/README.md)
- [公共配置模块文档](./spring-api-support-common-parent/spring-api-support-common-configuration-starter/README.md)
- [统一实体模块文档](./spring-api-support-common-parent/spring-api-support-common-entity-starter/README.md)
- [通用服务模块文档](./spring-api-support-common-parent/spring-api-support-common-service-starter/README.md)
- [系统服务模块文档](./spring-api-support-common-parent/spring-api-support-common-system-starter/README.md)
- [第三方登录（SSO）模块文档](../spring-support-parent-starter/spring-support-oauth-third-starter/README.md)
- [多租户模块文档](./spring-api-support-common-parent/spring-api-support-common-tenant-starter/README.md)
- [签到模块文档](./spring-api-support-common-parent/spring-api-support-common-signin-starter/README.md)
- [教育 AI 模块文档](./spring-api-support-common-parent/spring-api-support-common-eduai-starter/README.md)
- [设备接入模块文档](./spring-api-support-common-parent/spring-api-support-common-device-starter/README.md)
- [消息推送模块文档](./spring-api-support-common-parent/spring-api-support-common-message-starter/README.md)
- [支付业务模块文档](./spring-api-support-common-parent/spring-api-support-common-payment-starter/README.md)
- [Docker 管理模块文档](../spring-support-parent-starter/spring-support-docker-starter/README.md)
- [核心层聚合器文档](./spring-api-support-common-parent/README.md)
- [采集调度载体文档](./spring-api-support-scheduler-starter/README.md)

## 许可证

未在本仓库单独声明。

## 联系方式

- 作者：CH
