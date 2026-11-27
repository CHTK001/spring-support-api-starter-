# spring-support-api-starter

## 项目简介

**Spring Boot 企业级 API 服务反应堆** —— 对外 API / 契约层，基于 **Spring Boot 4.1** 与 **Java 25**，按「应用层 → 核心层 → 基础层」三层组织，向下依赖 `spring-support-parent` 反应堆提供的各类能力 starter（mybatis、redis、socket、account、ai 等）。

- 仓库坐标：`com.chua:spring-support-api-parent:4.0.0.51`（packaging=pom，反应堆根）
- 父 POM：`org.springframework.boot:spring-boot-starter-parent:4.1.2`
- Java 版本：`java.version=25`（`maven.compiler.source` / `maven.compiler.target` 均为 25）
- 本仓库只放契约与装配，不放业务实现；业务能力由核心层 common 模块与 parent 反应堆 starter 提供

### 核心特性

- ✅ **模块化反应堆** - 1 个核心层聚合器 + 9 个核心/基础模块 + 7 个可部署应用
- ✅ **OAuth 2.0 单点登录** - oauth-starter 认证服务端 + oauth-client-starter 客户端过滤器链
- ✅ **系统管理** - 用户、角色、菜单、部门、字典、文件、消息、设置
- ✅ **多租户** - 租户/服务/服务模块管理与租户数据同步
- ✅ **监控运维** - 服务器监控中心、ACME 证书自动化、单文件监控 Agent
- ✅ **场景应用** - 视频平台、采集调度、地理空间数据服务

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
        VIDEO["video-starter<br/>视频平台 :18172"]
        CSCHED["collect-scheduler-starter<br/>采集调度载体"]
        GEO["geo-starter<br/>地理空间数据服务 :18171"]
    end

    subgraph CORE["核心层 · spring-api-support-common-parent"]
        CSYS["common-system-starter<br/>用户/角色/菜单/登录"]
        CSVC["common-service-starter<br/>字典/文件/消息/设置"]
        CTEN["common-tenant-starter<br/>多租户"]
        CVID["common-video-starter<br/>视频公共服务"]
        CACH["common-achievement-starter<br/>成就系统"]
        CSIG["common-signin-starter<br/>签到"]
        CCOL["collect-starter<br/>采集编排（未登记 modules）"]
    end

    subgraph BASE["基础层"]
        CONF["common-configuration-starter<br/>公共配置/拦截器/过滤器"]
        ENT["common-entity-starter<br/>统一实体定义"]
    end

    subgraph PARENT["spring-support-parent 反应堆 starter（部分）"]
        MYB["mybatis-starter"]
        RDS["redis-starter"]
        SOCK["socket-starter / socket-io-starter"]
        ACC["account-starter"]
        AIC["ai-starter"]
        JOB["job-starter"]
        DSC["datasource-starter"]
        OTH["swagger / filesystem / oauth-client / collect / osgi / sync ..."]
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
    A["Application#main<br/>（AuthApplication / SystemApplication / VideoApplication ...）"] --> B["@SpringBootApplication 按 scanBasePackages 扫描<br/>注册本模块与 common 模块的 Bean"]
    B --> C["加载 application.yml<br/>+ application-{profile}.yml + config/*.yml"]
    C --> D["classpath 依赖的 spring-support-* starter<br/>自动配置进入容器"]
    D --> E{"plugin.* 功能开关裁决<br/>plugin.oauth / plugin.redis.server / plugin.job ..."}
    E -->|"enable: true"| F["装配该能力的 Bean、过滤器链与定时任务"]
    E -->|"enable: false"| G["跳过装配，仅保留基础 Web 能力"]
    F --> H["数据源初始化 + db/init 建表脚本<br/>（构建期由 utils-support-flyway-maven-plugin 合并到 target/db）"]
    G --> H
    H --> I["Web 容器监听模块端口<br/>video 18172 / geo 18171，其余见模块 application.yml"]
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
│   ├── spring-api-support-common-achievement-starter    # 核心层：成就系统
│   ├── spring-api-support-common-signin-starter         # 核心层：签到
│   ├── spring-api-support-common-video-starter          # 核心层：视频公共服务
│   └── spring-api-support-collect-starter               # 采集编排（目录存在，未登记 <modules>，不参与构建）
├── spring-api-support-oauth-starter/                  # 应用层：OAuth 单点登录服务端
├── spring-api-support-system-starter/                 # 应用层：平台端
├── spring-api-support-monitor-starter/                # 应用层：服务器监控 / ACME 证书
├── spring-api-support-tenanted-starter/               # 应用层：租户端
├── spring-api-support-video-starter/                  # 应用层：视频平台（:18172）
├── spring-api-support-collect-scheduler-starter/      # 应用层：采集调度载体
└── spring-api-support-geo-starter/                    # 应用层：地理空间数据服务（:18171）
```

## 模块速查表

| 模块 | 层级 | 职责 | 端口 | 文档 |
| --- | --- | --- | --- | --- |
| `spring-support-api-starter`（根） | 反应堆根 | 聚合应用层与核心层模块；继承 `spring-boot-starter-parent:4.1.2`，统一依赖管理与插件 | — | 本文档 |
| `spring-api-support-common-parent` | 核心层聚合器 | 聚合 common-* 系列模块，继承根 POM 的依赖管理与插件配置 | — | [📖 文档](./spring-api-support-common-parent/README.md) |
| `spring-api-support-oauth-starter` | 应用层 | OAuth 单点登录服务端（`AuthApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-oauth-starter/README.md) |
| `spring-api-support-system-starter` | 应用层 | 平台端：RBAC、用户/角色/菜单/部门、文件服务、调度工作台（`SystemApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-system-starter/README.md) |
| `spring-api-support-monitor-starter` | 应用层 | 服务器监控中心：主机管理、服务器/组件布局、ACME 证书自动化（`MonitorServerApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-monitor-starter/README.md) |
| `spring-api-support-tenanted-starter` | 应用层 | 租户端（`TenantApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-tenanted-starter/README.md) |
| `spring-api-support-video-starter` | 应用层 | 视频平台：多源检索、电视直播、配置库，对接 vue-support-video-starter（`VideoApplication`） | 18172 | [📖 文档](./spring-api-support-video-starter/README.md) |
| `spring-api-support-collect-scheduler-starter` | 应用层 | 采集调度可部署载体：复用 `spring-support-collect-starter` 与 `spring-support-job-starter`（`CollectApplication`） | 见模块 application.yml | [📖 文档](./spring-api-support-collect-scheduler-starter/README.md) |
| `spring-api-support-geo-starter` | 应用层 | Geo 地理空间数据下载服务（`GeoApplication`） | 18171 | [📖 文档](./spring-api-support-geo-starter/README.md) |
| `spring-api-support-common-configuration-starter` | 基础层 | 全局配置、拦截器、过滤器等公共基础设施 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-configuration-starter/README.md) |
| `spring-api-support-common-entity-starter` | 基础层 | 统一实体定义，按业务域分包 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-entity-starter/README.md) |
| `spring-api-support-common-service-starter` | 核心层 | 通用服务：OAuth 认证支撑、字典、文件、消息、设置等 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-service-starter/README.md) |
| `spring-api-support-common-system-starter` | 核心层 | 系统服务：用户、角色、菜单、部门与 `/v2/user/**` 登录体系 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-system-starter/README.md) |
| `spring-api-support-common-sso-starter` | 核心层 | 第三方登录（SSO）：Gitee / GitHub / Google / OIDC / 微信 / 11 个通用平台，绑定、解绑、已绑定登录、首次登录换票；本地账密与令牌经 `SsoLoginBridge` 委托宿主 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-sso-starter/README.md) |
| `spring-api-support-common-tenant-starter` | 核心层 | 多租户：租户/服务/服务模块管理与租户数据同步 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-tenant-starter/README.md) |
| `spring-api-support-common-video-starter` | 核心层 | 通用视频服务：多源聚合检索、分类浏览、在线播放 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-video-starter/README.md) |
| `spring-api-support-common-achievement-starter` | 核心层 | 通用成就系统：KvEngine 统计 + 熔断判定 + WebSocket 推送 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-achievement-starter/README.md) |
| `spring-api-support-common-signin-starter` | 核心层 | 通用签到：每日签到 + 连续天数 + 积分 + 成就联动 | — | [📖 文档](./spring-api-support-common-parent/spring-api-support-common-signin-starter/README.md) |
| `spring-api-support-collect-starter` | 核心层（孤儿模块） | 采集调度一体化平台（可视化流程编排 + 复用调度平台作业台账）；目录存在但未登记进 common-parent 的 `<modules>`，不参与构建 | — | — |

## 依赖关系

分层依赖方向见上方架构图：应用层 → 核心层 → 基础层，三层均按需依赖 parent 反应堆 starter（mybatis / redis / socket / socket-io / account / ai / job / datasource / filesystem / swagger / oauth-client 等）。

已核实的关键依赖（以各模块 `pom.xml` 为准）：

- `oauth-starter` → `common-system-starter`、`common-service-starter`（并对 common-service-starter 排除 `spring-support-server-starter` 与 `spring-support-ai-starter`）
- `system-starter` → `common-system-starter`、`common-service-starter`、`common-tenant-starter`、`common-achievement-starter`、`common-signin-starter`、`monitor-starter`
- `tenanted-starter` → `common-system-starter`、`common-tenant-starter`
- `video-starter` → `common-video-starter`、`common-service-starter`
- `collect-scheduler-starter` → `spring-support-collect-starter`、`common-tenant-starter`、`spring-support-job-starter`、`spring-support-ai-starter`、`spring-support-osgi-starter`
- `geo-starter` → `spring-support-common-starter`、`spring-support-swagger-starter`
- `common-system-starter` → `spring-support-account-starter`（邮件/短信发送能力）、`spring-support-oauth-client-starter`、`spring-support-redis-starter`、`spring-support-mybatis-starter`、`common-sso-starter`（三方登录业务，宿主实现 `SsoLoginBridge`）
- `common-sso-starter` → `common-entity-starter`、`common-service-starter`、`spring-support-oauth-client-starter`、`spring-support-mybatis-starter`、`spring-support-swagger-starter`（不反向依赖 system）
- `common-tenant-starter` → `spring-support-mybatis-starter`、`spring-support-sync-starter`、`spring-support-datasource-starter`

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
- 构建期由 `utils-support-flyway-maven-plugin` 将本模块 `db/init` 脚本合并输出到 `target/db/V{版本}__init_all.sql` 与 `V{版本}__initdata_all.sql`（仅输出到 target，不自动入库）

### 3. 功能开关（plugin.*）

每个应用模块在 `application.yml` 中通过 `plugin.*` 键控制能力装配。以 video-starter 为例：

```yaml
plugin:
  oauth:
    enable: false          # 单机演示：关闭 oauth 客户端认证过滤（开放 /video/api）
  redis:
    server:
      enable: false
  job:
    enable: true
    role: SINGLE           # 单机自闭环（内置 Leader + 执行器）
```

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
| 视频平台 | `com.chua.starter.video.app.VideoApplication` |
| 采集调度 | `com.chua.starter.collect.scheduler.CollectApplication` |
| 地理空间服务 | `com.chua.starter.geo.GeoApplication` |

#### 方式二：命令行启动

```bash
cd spring-api-support-oauth-starter && mvn spring-boot:run
cd spring-api-support-video-starter && mvn spring-boot:run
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

应用作为 OAuth 客户端时，经 parent 反应堆的 `spring-support-oauth-client-starter` 装配统一认证过滤器，配置键位前缀为 `plugin.oauth.*`。示例取自 collect-scheduler-starter 的 `application.yml`：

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
- [视频平台（video）文档](./spring-api-support-video-starter/README.md)
- [地理空间服务（geo）文档](./spring-api-support-geo-starter/README.md)
- [公共配置模块文档](./spring-api-support-common-parent/spring-api-support-common-configuration-starter/README.md)
- [统一实体模块文档](./spring-api-support-common-parent/spring-api-support-common-entity-starter/README.md)
- [通用服务模块文档](./spring-api-support-common-parent/spring-api-support-common-service-starter/README.md)
- [系统服务模块文档](./spring-api-support-common-parent/spring-api-support-common-system-starter/README.md)
- [第三方登录（SSO）模块文档](./spring-api-support-common-parent/spring-api-support-common-sso-starter/README.md)
- [多租户模块文档](./spring-api-support-common-parent/spring-api-support-common-tenant-starter/README.md)
- [视频公共模块文档](./spring-api-support-common-parent/spring-api-support-common-video-starter/README.md)
- [成就系统模块文档](./spring-api-support-common-parent/spring-api-support-common-achievement-starter/README.md)
- [签到模块文档](./spring-api-support-common-parent/spring-api-support-common-signin-starter/README.md)
- [核心层聚合器文档](./spring-api-support-common-parent/README.md)
- [采集调度载体文档](./spring-api-support-collect-scheduler-starter/README.md)

## 许可证

未在本仓库单独声明。

## 联系方式

- 作者：CH
