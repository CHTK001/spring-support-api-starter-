# spring-api-support-oauth-starter

统一认证中心（OAuth/SSO 服务端），是 `spring-support-api` 体系中负责「认证、令牌、单点登录」的可独立部署 Starter。它以 `AuthApplication` 为启动入口，对外提供统一认证协议入口（`/login`、`/verify`、`/upgrade`、`/logout` 等）、OAuth2 第三方登录（基于 JustAuth，覆盖 Gitee/GitHub/微信/钉钉/QQ 等 13 个平台）与多协议接入（TCP/HTTP/RSocket/KCP，基于 `utils-support-network-starter` 的 `network.Server`），并内置安全过滤器链、管理控制台、指纹审计、认证追踪与健康检查。下游业务应用通过 `oauth-client-starter`（`AuthFilter` + `AuthService`）消费本服务签发的令牌；本模块以 `com.chua.starter.oauth.server.support.SsoServer` 标记类与客户端 `AuthFilter` 互斥，避免认证服务器的协议入口被客户端过滤器二次拦截。

## 1. 架构图

```mermaid
flowchart TB
    subgraph deps["上游依赖（pom.xml，parent: spring-support-api-parent 4.0.0.51）"]
        COMMON["spring-api-support-common-system-starter<br/>用户/菜单/设置等系统能力"]
        SERVICE["spring-api-support-common-service-starter<br/>（排除 server/ai starter）"]
        MYBATIS["spring-support-mybatis-starter<br/>spring-support-datasource-starter"]
        NET["utils-support-network-starter<br/>utils-support-kcp-starter"]
        LIB["JustAuth / jjwt / redisson / fastjson2"]
    end

    subgraph entry["认证入口层"]
        MVC["AuthProtocolController<br/>POST /login /verify /upgrade /logout /temporary-token /oauth"]
        OAUTH2["OAuth2LoginController<br/>/oauth2/authorize /callback /platforms"]
        MULTI["OauthProtocolServerManager<br/>TCP:19180 HTTP:19182 RSocket:19185 KCP:19186"]
        JWKS["JwksController /.well-known/jwks.json"]
        ADMIN["AdminController /admin<br/>FingerprintController /oauth/admin/fingerprint"]
    end

    subgraph core["认证核心层"]
        AUTHCORE["AuthCoreService<br/>login / verify / upgrade / logout"]
        CHECK["LoginCheck.doLogin<br/>LoginAttemptService 防爆破"]
        O2CORE["OAuth2CoreService"]
    end

    subgraph token["令牌与凭据层"]
        GEN["TokenGeneration<br/>Simple / Jwt"]
        RESOLVER["TokenResolver<br/>RedisTokenResolver"]
        HANDLER["AuthorizationHandler<br/>AppId/AppKey/Bearer/Jwt/OAuth2/Default"]
        SECRET["SecretKeyResolver<br/>DatabaseSecretKeyResolver"]
    end

    subgraph support["支撑层"]
        SEC["OauthSecurityConfiguration 过滤器链<br/>Headers/RateLimit/Admin/Csrf/SessionFixation"]
        TRACE["OAuthTraceFilter + sys_oauth_trace_log"]
        HEALTH["OAuthServerHealthIndicator"]
        VALIDATOR["AuthServerConfigValidator 启动校验"]
    end

    DB[("MySQL：app_id / app_key / sys_token_blacklist /<br/>sys_fingerprint / sys_oauth_trace_log …")]
    REDIS[("Redis：令牌 / 在线会话 / 限流计数")]

    entry --> core
    core --> token
    token --> support
    MULTI --> NET
    OAUTH2 --> LIB
    core --> DB
    token --> REDIS
    CHECK --> COMMON
    MYBATIS --> DB
```

## 2. 核心流程图

```mermaid
flowchart TD
    C["客户端（Web / App / TCP / RSocket / KCP）"] --> E{"接入方式"}
    E -->|HTTP| MVC["AuthProtocolController<br/>请求体 data 字段"]
    E -->|多协议| SRV["OauthProtocolServerManager<br/>OauthProtocolHandler"]
    E -->|第三方回调| O2["OAuth2LoginController"]
    MVC --> AI["AuthInformation：<br/>Login / Verify / Upgrade /<br/>Logout / TemporaryToken"]
    AI --> H["AuthorizationHandler<br/>解析凭据与签名"]
    SRV --> H
    H --> CORE["AuthCoreService"]
    O2 --> CORE
    CORE --> CHK["LoginCheck.doLogin：<br/>UserInfoService 验证用户、<br/>失败次数锁定、app_id/app_key 校验"]
    CHK --> GEN["TokenGeneration<br/>simple / jwt"]
    GEN --> ST["TokenResolver（Redis）<br/>写入令牌、在线数上限、<br/>黑名单与续期检查"]
    ST --> R["返回 LoginResult<br/>token / refreshToken / 用户信息"]
```

令牌校验（`/verify`）走 `TokenResolver` 读 Redis 并经 `AuthorizationHandler` 还原用户；登出（`/logout`）按 `LogoutType` 销毁令牌并记录黑名单；JWT 模式下资源方可经 `JwksController` 拉取公钥自行验签。

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 统一认证协议 | `AuthProtocolController`、`AuthCoreService`、`LoginCheck` | POST `/login`、`/verify`、`/upgrade`、`/logout`、`/temporary-token`、`/oauth` |
| 多协议接入 | `OauthProtocolServerManager`、`OauthProtocolHandler`（实现 `ServerHandler`）、`OauthProtocolDecoder` | tcp:19180、http:19182、rsocket:19185、kcp:19186（dev 配置） |
| OAuth2 第三方登录 | `OAuth2LoginController`、`OAuth2CoreService`、`ThirdPartyLoginProperties` | GET `/oauth2/platforms`、`/oauth2/authorize/{platform}`、`/oauth2/callback/{platform}`，POST `/oauth2/login/wechat_mini` 等 |
| 令牌管理 | `TokenGeneration`（Simple/Jwt）、`TokenResolver`（Redis）、`EnableRedisTokenManagerConfiguration` | 令牌签发/校验/续期/黑名单；GET `/.well-known/jwks.json` |
| 安全防护 | `OauthRateLimitFilter`、`OauthCsrfFilter`、`OauthSessionFixationFilter`、`OauthSecurityHeadersFilter`、`OauthAdminAuthFilter`、`LoginAttemptService` | 全请求过滤器链（顺序 +1/+5/+10/+15/+20） |
| 管理控制台 | `AdminController`、`RateLimitManager` | GET `/admin`（HTML）、`/admin/status`、`/admin/metrics`；POST `/admin/sign-verify`、`/admin/online-mode`、`/admin/rate-limit`、`/admin/renew`、`/admin/refresh-token-rotation`、`/admin/expire` |
| 指纹审计 | `FingerprintController`、`FingerprintStorageService`、表 `sys_fingerprint` | GET `/oauth/admin/fingerprint/by-fingerprint`、`/by-ip`；POST `/cache/evict` |
| 认证追踪 | `OAuthTraceConfiguration`、`OAuthTraceFilter`、`OAuthTraceLogService`、表 `sys_oauth_trace_log` | 全请求异步落库 |
| 健康检查 | `OAuthServerHealthIndicator`（Bean 名 `oauthServerHealth`） | `/actuator/health`（含 Redis/DB/配置状态） |
| API 文档 | `OpenApiConfiguration`（标题「统一认证中心API」）、`spring-support-swagger-starter` | Swagger/OpenAPI 页面 |
| 建库脚本 | `db/init/V1.0__init_all_api_oauth.sql`（13 张表）、`V1.0__initdata_all_api_oauth.sql`（种子数据） | INIT 通道幂等建表 |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `oauthProtocolServerManager` | `OauthProtocolServerManager` | `EnableAuthServerConfiguration` 自动装配 | 可（同名 Bean） | 多协议认证服务器启停（`CommandLineRunner` 调 `startAll()`） |
| `loginCheck` | `LoginCheck` | `EnableAuthServerConfiguration` 自动装配 | 可 | 登录校验核心，经容器取 `UserInfoService` |
| `authServerServiceInfoContributor` | `ServiceInfoContributor` | 同上 | 可 | 向 actuator info 注册 `oauth-server` 能力标志 |
| `ssoRedisTemplate` | `RedisTemplate`（Jackson 序列化，`@Primary`） | `SsoRedisConfiguration` | 可 | 令牌/会话对象存取 |
| `redisTemplate` / `stringRedisTemplate` | `RedisTemplate` / `StringRedisTemplate` | `EnableRedisTokenManagerConfiguration`，`@ConditionalOnMissingBean` | 可（容器已有则不装） | 令牌过期监听、限流计数 |
| `rateLimitManager` | `RateLimitManager` | `@ConditionalOnMissingBean` | 可 | 限流策略运行时管理 |
| `oauthSecurityHeadersFilterRegistration` 等 5 个 `FilterRegistrationBean` | 安全过滤器链 | `plugin.oauth.server.security.*` 对应子开关默认开启 | 可（关闭子开关） | 安全响应头/IP 限流/管理鉴权/CSRF/会话固定防护 |
| `oauthTraceFilterRegistration`（Filter 名 `oauthTraceFilter`） | `FilterRegistrationBean<OAuthTraceFilter>` | `plugin.auth.server.trace.enabled=true`（默认） | 可 | 认证链路追踪异步落库 |
| `defaultAuthService` | `DefaultAuthService` | `@ConditionalOnMissingBean(AuthService.class)` | 可（提供实现即覆盖） | 下游无实现时兜底空用户 |
| `oauthServerHealth` | `OAuthServerHealthIndicator` | `@Component`，总是装配 | 可 | Redis/DB/配置健康检查 |
| `customOpenAPI` | `OpenAPI` | `OpenApiConfiguration` | 可 | OpenAPI 元信息 |
| `authServerConfigValidator` | `AuthServerConfigValidator` | 总是装配，`@PostConstruct` 校验 | 建议保留 | 必填配置缺失时阻止启动 |

自动装配入口：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册 `EnableAuthServerConfiguration`、`EnableRedisTokenManagerConfiguration`、`OauthSecurityConfiguration`；`META-INF/spring.factories` 另注册 `EnvironmentPostProcessor`（`EnableAuthServerConfiguration`）。该文件中遗留的 `OauthProtocol`、`OAuthProtocolHandler` SPI 条目已无对应实现类（服务端 `*OauthProtocol` 系列随 Armeria 改造一并删除），属于待清理的残留声明。

## 5. 完整配置

### 5.1 核心配置 `plugin.oauth.server.*`（`AuthServerProperties`，ignoreUnknownFields=false）

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.oauth.server.enable` | boolean | `true` | 认证服务总开关 |
| `plugin.oauth.server.sign-verify` | boolean | `true` | 请求签名校验 |
| `plugin.oauth.server.token-name` | String | `x-oauth-token` | 令牌请求头名 |
| `plugin.oauth.server.cookie-name` | String | `x-oauth-cookie` | 令牌 Cookie 名 |
| `plugin.oauth.server.encryption` | String | `aes` | 凭据加密方式 |
| `plugin.oauth.server.expire` | long | `2592000`（30 天） | 令牌有效期（秒） |
| `plugin.oauth.server.refresh-expire` | long | `3456000`（40 天） | 刷新令牌有效期（秒） |
| `plugin.oauth.server.renew` | boolean | `false` | 是否自动续期 |
| `plugin.oauth.server.refresh-token-rotation` | boolean | `false` | 刷新令牌轮换 |
| `plugin.oauth.server.cookie-secure` | boolean | `false` | Cookie Secure 标记 |
| `plugin.oauth.server.service-key` | String | 无（必填） | 服务间通信密钥，建议用 `OAUTH_SERVICE_KEY` 注入 |
| `plugin.oauth.server.open-check-ak-sk` | boolean | `true` | 开放接口 app_id/app_key 校验 |
| `plugin.oauth.server.token-management` | String | `redis` | 令牌存储方式 |
| `plugin.oauth.server.token-generation` | String | `simple` | 令牌形态：`simple`/`jwt` |
| `plugin.oauth.server.online` | enum | `MULTIPLE` | 在线策略（单/多端） |
| `plugin.oauth.server.max-online-count` | int | `3` | 多端在线上限 |
| `plugin.oauth.server.protocols` | list | `[tcp]` | 默认协议集 |
| `plugin.oauth.server.http-port` | int | `8080` | 内置 HTTP 协议端口（dev 实际用 19182） |
| `plugin.oauth.server.rsocket-port` | int | `7000` | RSocket 端口（dev 实际用 19185） |
| `plugin.oauth.server.armeria-port` | int | `19180` | 已废弃（Armeria 于 2026-09-29 移除），勿再配置 |
| `plugin.oauth.server.enable-ip-whitelist` / `ip-whitelist` | boolean/list | `false`/`[]` | IP 白名单 |
| `plugin.oauth.server.trusted-proxies` | list | `[]` | 可信代理网段 |
| `plugin.oauth.server.login-ip-failure-max-per-minute` | int | `0`（不限制） | 单 IP 登录失败限速 |
| `plugin.oauth.server.jwt.enabled` | boolean | `true` | JWT 能力开关 |
| `plugin.oauth.server.jwt.algorithm` | String | `HS256` | 签名算法（支持 HS/RS/ES 家族） |
| `plugin.oauth.server.jwt.secret` | String | 无（必填） | 签名密钥，用 `OAUTH_JWT_SECRET` 注入 |
| `plugin.oauth.server.jwt.issuer` | String | `oauth-server` | 签发方 |
| `plugin.oauth.server.jwt.expire-seconds` | long | `3600` | JWT 有效期 |
| `plugin.oauth.server.jwt.refresh-expire-seconds` | long | `604800` | JWT 刷新有效期 |
| `plugin.oauth.server.jwt.jwks-enabled` | boolean | `false` | 开启后暴露 `/.well-known/jwks.json` |
| `plugin.oauth.server.jwt.store-in-redis` | boolean | `false` | JWT 会话是否入 Redis |

### 5.2 安全配置 `plugin.oauth.server.security.*`（`OauthSecurityProperties`）

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.oauth.server.security.enabled` | boolean | `true` | 安全能力总开关 |
| `...security.headers.enabled` | boolean | `true` | HSTS/X-Frame-Options/CSP 等响应头 |
| `...security.rate-limit.enabled` | boolean | `true` | IP 限流开关 |
| `...security.rate-limit.max-requests` / `window-seconds` | int | 见类默认 | 窗口内最大请求数/窗口秒数 |
| `...security.csrf.enabled` | boolean | `true` | CSRF 令牌校验 |
| `...security.session-fixation.enabled` | boolean | `true` | 会话固定防护 |
| `...security.admin.enabled` | boolean | `true` | `/admin/**` 鉴权开关 |
| `...security.admin.token` | String | 无 | 管理控制台访问令牌，未配置时 `/oauth/admin/**` 全拒 |

### 5.3 多协议与第三方配置

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.oauth.protocol-server.protocols[]` | list | dev：tcp 19180 / http(jdk) 19182 / rsocket 19185 / kcp 19186 | 每项含 `name/type/protocol/host/port/enable/context-path/auth-routes` |
| `plugin.oauth.third-party.login.*` | object | — | 13 个平台的 client-id/secret/redirect 等（`ThirdPartyLoginProperties`） |
| `plugin.oauth.third.binder.*` | object | — | 第三方账号绑定（`ThirdPartyBinderProperties`） |
| `plugin.oauth.third.url.new-login-url` / `new-index-url` | String | — | CAS 跳转地址（`CasProperties`） |
| `plugin.auth.server.context-path` | String | 空 | `OAuth2LoginController` 映射前缀 |
| `plugin.auth.server.trace.enabled` | boolean | `true` | 认证追踪过滤器开关 |
| `server.port` / `server.servlet.context-path` | int/String | `19181` / `/oauth` | Servlet 入口（`application.yml`） |

### 5.4 环境变量与运行配置

| 环境变量 | 用途 | 默认 |
|---|---|---|
| `OAUTH_DB_HOST` / `OAUTH_DB_PORT` | MySQL 地址（dev 指向 `127.0.0.1:3307`，库 `oauth`） | 有默认 |
| `OAUTH_DB_PASSWORD` | 数据库口令 | **无默认，缺失启动失败** |
| `OAUTH_SERVICE_KEY` | 服务间密钥 | **无默认** |
| `OAUTH_JWT_SECRET` | JWT 签名密钥 | **无默认** |
| `OAUTH_ENCRYPT_KEY` | 凭据加密密钥 | **无默认** |
| `SERVER_PORT` | 容器内覆盖 Servlet 端口（Dockerfile 示例 19180） | — |

Profile 差异：`dev`（MySQL/Redis 本机，四协议全开）、`local`（MySQL 3306/system、Redis 16379，并排除 ai 相关自动配置）、`prod`（172.16.0.40 中间件，P6Spy 驱动）、`h2`（内存库 `MODE=MySQL`，关闭 datasource/redis/job/sync 等插件脚本，便于演示）。`EDUAI_DB_PASSWORD` 仅在启用教育库数据源时需要。

## 6. 使用方式

**Maven 坐标**

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-oauth-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

本模块是**可运行应用**（`pom.xml` 指定 `mainClass` 为 `com.chua.starter.oauth.sso.support.AuthApplication`），通常独立部署为认证中心；业务应用一般通过 `oauth-client-starter` 接入，而非直接依赖本模块。

**部署步骤**

1. 准备 MySQL（业务库，含 `sys_user` 等系统表）与 Redis；执行 `src/main/resources/db/init/V1.0__init_all_api_oauth.sql`（幂等创建 `app_id`、`app_key`、`sys_app_key`、`sys_token_blacklist`、`sys_oauth_trace_log`、`sys_fingerprint`、`sys_menu`、`sys_role_menu`、`sys_user_log`、`sys_setting`、`sys_setting_group`、`sys_file_system_group`、`sys_job_cluster` 共 13 张表）及种子数据脚本。
2. 注入必填环境变量 `OAUTH_DB_PASSWORD`、`OAUTH_SERVICE_KEY`、`OAUTH_JWT_SECRET`、`OAUTH_ENCRYPT_KEY`（均无默认值，缺失时 `AuthServerConfigValidator`/占位符解析直接阻止启动）。
3. 选择 profile 启动：`java -jar spring-api-support-oauth-starter-4.0.0.51.jar --spring.profiles.active=dev`；生产可用 `Dockerfile`（`eclipse-temurin:25-jre`，需 `--network host` 并配 `security_opt: seccomp=unconfined`，见 `compose.yaml`）。
4. 验证：`POST http://<host>:19181/oauth/login`，请求体 `{"data": "<加密凭据>"}`，成功返回 token；再用 `POST /oauth/verify` 校验。
5. 客户端接入：业务应用引入 `oauth-client-starter`，登记 `app_id`/`app_key`（表 `app_id`/`sys_app_key`），持 token 访问，由服务端统一鉴权。

## 7. 使用场景

1. **多应用统一登录中心**：Web/管理后台/小程序共用一套账号与令牌，一次登录多端可见（`online` 策略可控单/多端）。
2. **多协议客户端接入**：Web 走 HTTP，桌面/网关走 TCP，响应式服务走 RSocket，弱网/游戏场景走 KCP，均复用同一认证核心。
3. **聚合第三方登录**：Gitee、GitHub、微信（开放平台/公众号/小程序/企业微信）、QQ、支付宝、钉钉、微博、百度、Google、Microsoft 等 13 平台扫码/授权登录与账号绑定。
4. **安全加固型认证**：需要 IP 限流、CSRF、会话固定防护、登录失败锁定、指纹/IP 反查审计与令牌黑名单的场景。
5. **JWT 对外签发**：资源服务器经 JWKS 端点取公钥本地验签，减轻认证中心查询压力。

## 8. 扩展点

| 扩展点（SPI） | 已内置实现 | 自定义方式 |
|---|---|---|
| `ServerHandler`（`com.chua.common.support.network.server.handler`） | `OauthProtocolHandler` | 新增协议载体（如 WS/gRPC）时实现 `ServerHandler`，并在 `plugin.oauth.protocol-server.protocols[]` 中按 `type`/`protocol` 选择对应 `network.Server` |
| `AuthorizationHandler` | AppId/AppKey/Bearer/Default/Jwt/OAuth2 六种 | 追加凭据解析风格 |
| `TokenGeneration` | `SimpleTokenGeneration`、`JwtTokenGeneration` | 自定义令牌形态 |
| `TokenResolver` | `RedisTokenResolver` | 替换令牌存储（如本地/分布式缓存） |
| `AppIdValidator` | `DefaultAppIdValidator`、`HmacSha256AppIdValidator` | 更换 app_id 校验算法 |
| `SecretKeyResolver` | `DatabaseSecretKeyResolver` | 密钥改从配置中心/KMS 读取 |
| `LoginCheck`（`@Bean`，可同名覆盖） | 默认实现 | 覆盖登录校验编排 |
| `UserInfoService` | 由 common-system 提供用户数据 | 业务侧提供用户来源 |
| `AuthService` | `DefaultAuthService`（兜底） | 下游应用提供真实当前用户实现 |

## 9. 常见问题

1. **启动报 `Could not resolve placeholder 'OAUTH_DB_PASSWORD'`（或 `OAUTH_JWT_SECRET`、`OAUTH_SERVICE_KEY`、`OAUTH_ENCRYPT_KEY`）**：这些变量刻意不设默认值，防止秘密入库；按第 6 节注入环境变量即可，属预期 fail-fast。
2. **端口冲突/不生效**：Servlet 固定走 `server.port=19181`；多协议端口以 `plugin.oauth.protocol-server.protocols[]` 为准（dev 为 19180/19182/19185/19186）。`plugin.oauth.server.armeria-port` 已废弃，配置它不会启动任何服务。
3. **Redis 不可用时表现**：默认 `token-management=redis`，令牌读写、在线数、限流都依赖 Redis；`oauthServerHealth` 会转 DOWN，登录/校验失败。本地可先用 `h2` profile 起服务，但令牌能力仍需 Redis。
4. **认证服务器上 `/login` 被客户端过滤器拦截**：正常情况下 `SsoServer` 标记类会让 `oauth-client-starter` 的 `AuthFilter` 在服务端自动跳过；若自行裁剪打包丢掉该类，会出现二次拦截，保留该类即可。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关（共 3 处核心 ConditionalOnProperty） | 支持 | `plugin.oauth.server.security.enabled`（安全配置类级，matchIfMissing；子项 headers/rate-limit/admin/csrf/session-fixation 同款）、`plugin.oauth.server.tokenManagement=redis`（取值门控，缺省 redis）、`plugin.oauth.server.jwt.jwks-enabled`（JWKS 端点 Bean 级，无 matchIfMissing），详见下开关表 |
| HTTP 端点 | 支持 | `/oauth/login`、`/oauth/verify` 等认证面（`AuthApplication` 扫描 `com.chua.starter.oauth.sso` 装配，见 §6） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3）；协议处理器等扩展点为 Spring Bean 契约（见 §8） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.oauth.server.security.enabled` | `@ConditionalOnProperty(prefix="plugin.oauth.server.security", name="enabled", havingValue="true", matchIfMissing=true)`（`OauthSecurityConfiguration` 类级） | 开启（安全配置缺省装配） |
| `plugin.oauth.server.security.{headers,rate-limit,admin,csrf,session-fixation}.enabled` | 同类五 Bean 级同款 matchIfMissing（与上一行同真才逐项生效） | 开启（各自缺省视为真） |
| `plugin.oauth.server.tokenManagement` | `@ConditionalOnProperty(prefix="plugin.oauth.server", name={"tokenManagement","token-management"}, havingValue="redis", matchIfMissing=true)`（`EnableRedisTokenManagerConfiguration`，取值开关非布尔） | `redis`（缺省启用 Redis 令牌管理；仍需 Redis 可用，见 FAQ 3） |
| `plugin.oauth.server.jwt.jwks-enabled` | `@ConditionalOnProperty(name="plugin.oauth.server.jwt.jwks-enabled", havingValue="true")`（`JwksController` Bean 级，无 matchIfMissing） | 关闭（不暴露 JWKS 端点） |
| `plugin.auth.server.trace.enabled` | `@ConditionalOnProperty(name="plugin.auth.server.trace.enabled", havingValue="true", matchIfMissing=true)`（`OAuthTraceConfiguration` 链路日志配置） | 开启 |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["oauth（壳）"]
  UP0["account"] --> CUR
  UP1["service"] --> CUR
  UP2["system"] --> CUR
  CUR --> DOWN0["monitor（壳）"]
  CUR --> DOWN1["system（壳）"]
```

- **上游（本模块依赖）**：`spring-api-support-common-account-starter`、`spring-api-support-common-service-starter`、`spring-api-support-common-system-starter`
- **下游（依赖本模块）**：`spring-api-support-monitor-starter`、`spring-api-support-system-starter`
- **外部基础 starter（编译期）**：`spring-support-datasource-starter`、`spring-support-mybatis-starter`、`spring-support-swagger-starter`、`utils-support-kcp-starter`、`utils-support-mysql-starter`、`utils-support-network-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

