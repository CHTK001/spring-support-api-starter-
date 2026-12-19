# spring-api-support-common-system-starter

系统通用能力底座：提供用户、角色、菜单、部门、登录认证、安全策略（限流/黑白名单/消息头拦截/接口停用转发）、消息公告、缓存与运行监控等系统管理域的完整实现。三方登录（SSO）业务已拆分至 `spring-support-oauth-third-starter`，本模块只实现其 `SsoLoginBridge` 宿主桥（账密校验、令牌签发、自动注册）。在 spring-support-api 体系中属于**基础层（Common 层）**——被 `spring-api-support-system-starter`、monitor 等应用模块依赖；自身不含启动类，不可独立运行。

## 1. 架构图

```mermaid
flowchart TB
    MOD["spring-api-support-common-system-starter"]
    subgraph LAYERS["模块内部分层"]
        direction TB
        CFG["configuration：SystemAutoConfiguration、AsyncConfiguration、DefaultCacheManagerConfiguration、EduAuthDataSourceConfiguration、RestfulStatsWebMvcConfiguration 等"]
        FILTER["filter / interceptor：ApiRouteFilter、HeaderPolicyFilter、PolicyRateLimitFilter、UserStateGuardInterceptor、RestfulStatsInterceptor"]
        CTRL["controller：40 个 @RequestMapping 端点前缀"]
        SVC["service / service.impl：SysUserService、SysLoginService、SysMenuService 等 36 个服务接口"]
        SUPPORT["support：PolicyCacheService、ApiRouteExecutor、UserStateCache、OnlineStatusManager、TokenSocketAuthFactory"]
        LOGIN["login / handler：LoginHandler、AbstractUserLoginService 登录 SPI"]
        MAPPER["mapper：MyBatis-Plus，16 个 XML"]
        CFG --> FILTER --> CTRL --> SVC
        SVC --> SUPPORT
        SVC --> LOGIN
        SVC --> MAPPER
    end
    ENT["spring-api-support-common-entity-starter"]
    CSVC["spring-api-support-common-service-starter"]
    CCFG["spring-api-support-common-configuration-starter"]
    OAUTH["spring-support-oauth-starter"]
    MB["spring-support-mybatis-starter"]
    REDIS["spring-support-redis-starter"]
    DS["spring-support-datasource-starter（optional）"]
    SW["spring-support-swagger-starter"]
    ACC["spring-api-support-common-account-starter"]
    SOCK["spring-support-socket-starter"]
    UTL["utils-support-email-starter"]
    MOD --> ENT
    MOD --> CSVC
    MOD --> CCFG
    MOD --> OAUTH
    MOD --> MB
    MOD --> REDIS
    MOD -.-> DS
    MOD --> SW
    MOD --> ACC
    MOD --> SOCK
    MOD --> UTL
```

## 2. 核心流程图

以「一次 /v2/** 请求」为主线：三个 Servlet Filter 组成策略前置链，登录请求经 LoginHandler SPI 分发到具体登录方式。

```mermaid
flowchart TD
    A["客户端请求 /v2/**"] --> B["ApiRouteFilter（HIGHEST+20）<br/>接口停用 / 转发改写"]
    B --> C["HeaderPolicyFilter（HIGHEST+30）<br/>消息头规则校验"]
    C --> D["AuthFilter（oauth-client 提供，认证鉴权）"]
    D --> E["PolicyRateLimitFilter（LOWEST-1）<br/>IP/账号黑白名单 → 403 / 限流 → 429"]
    E --> F["UserStateGuardInterceptor<br/>账号禁用状态校验"]
    F --> G["Controller /v2/**"]
    G --> H{"登录类请求？"}
    H -- "是" --> I["SysLoginServiceImpl<br/>→ LoginHandler SPI 分发<br/>→ AbstractUserLoginService 认证"]
    I --> J["签发 LoginResult（token/refresh-token）"]
    H -- "否" --> K["Service 业务层"]
    K --> L["Mapper（MyBatis-Plus）<br/>PrivilegedVisibilityInterceptor 数据权限"]
    L --> M[("MySQL sys_* 表")]
    K --> N[("Redis：缓存 / 会话 / 限流 / 在线状态")]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 登录认证 | LoginController、SysLoginServiceImpl、LoginHandler | POST /v2/user/login、/v2/user/refresh-token |
| 用户管理 | SysUserController、SysUserServiceImpl、UserVerifyService | /v2/user/page 等用户 CRUD、导入导出、密码管理 |
| 角色与岗位 | SysRoleController、SysPostController | /v2/role、/v2/post |
| 菜单权限 | SysMenuController、SysMiniMenuController、MenuVisibilityEvaluator | /v2/menu、/v2/mini-menu |
| 部门与数据权限 | SysDeptController、PrivilegedVisibilityInterceptor | /v2/dept；MyBatis-Plus InnerInterceptor |
| 三方登录（委托） | 已拆分至 `spring-support-oauth-third-starter`（`ThirdLoginController`、6 个 `*CallbackController`、`ThirdPartyLoginOrchestrator`）；本模块只实现 `SsoLoginBridge` 宿主桥 | `/v2/third/login/{gitee,github,google,oidc,wechat,{platform}}`、`/v2/user/third/**`（由 sso 模块注册） |
| 验证码 | CaptchaController、SmsLoginController、VerifyCodeServiceImpl、EmailCodeService、SmsCodeService | /v2/captcha、/v2/sms |
| 消息中心 | SysMessageController、SysMessagePushController、SysMessageTemplateController、SysMessageLogController | /v2/message、/v2/message/admin、/v2/message/template、/v2/message/log |
| 公告与动态调度 | SysAnnouncementController、SysAnnouncementScheduleTask、DynamicScheduleRegistry | /v2/announcement、/v2/schedule |
| 安全策略 | SysPolicyController、PolicyCacheService、PolicyRateLimitFilter、HeaderPolicyFilter | /v2/policy |
| IP 黑白名单 | SysIpController、IpCidrMatcher、ClientIpResolver | /v2/ip |
| 缓存管理 | CacheController、SysCacheController、SysRedisController | /v2/cache、/v2/redis |
| 运行监控 | SysServerController、SysJvmController、SysOnlineController、RestfulStatsInterceptor | /v2/server、/v2/jvm、/v2/online |
| 日志审计 | SysUserLogController、SysErrorLogController、SysLoginLogListener | /v2/user/log、/v2/log |
| 个人装扮 | SysOrnamentController、SysWallpaperController、SysAvatarFrameController | /v2/ornament、/v2/wallpaper、/v2/avatar-frame |
| 邮件与 TOTP | SysEmailController、TotpController、AccountMailDeliveryCapability | /v2/email、/v2/user/totp |
| 反馈与协议 | SysFeedbackController、UserAgreementController | /v2/feedback、/v2/user |
| Socket 鉴权 | TokenSocketAuthFactory | 供 spring-support-socket-starter 握手鉴权调用 |

## 4. Bean 能力矩阵

装配方式：`SystemAutoConfiguration`（经 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册）+ `@ComponentScan("com.chua.starter.system")` + `@MapperScan("com.chua.starter.system.mapper")`；显式 `@Bean` 11 个，另有 34 个 `@RestController`（另有 6 个回调 `@Controller`，合计 40 个端点前缀）与 60+ 个 `@Service`/`@Component`。关键 Bean：

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| privilegedVisibilityInnerInterceptor | InnerInterceptor | 无条件 | 可（同类型替换） | 特权可见性数据权限（MyBatis-Plus） |
| authClientPropertiesBridge | ApplicationRunner | 无条件 | 不建议 | 启动后把 plugin.oauth.* 桥接进 AuthClientProperties |
| systemServiceInfoContributor | ServiceInfoContributor | 无条件 | 可 | 登记「认证授权 /v2/user/**」端点信息 |
| taskExecutor | Executor | @EnableAsync | 可 | 异步线程池：core=4、max=16、queue=500、CallerRunsPolicy |
| aiCacheManager | CacheManager | @ConditionalOnMissingBean(name="aiCacheManager") | 可（条件即让位） | AI 缓存兜底，避免 ai-starter 关闭缓存后启动失败 |
| primaryCacheManager | CacheManager | @Profile("h2") | 可 | h2 档 NoOpCacheManager，避免无 Redis 启动失败 |
| defaultCacheManager / cacheWithRedis | CacheManager | @Profile("!h2") | 可 | redis-cache-3600 的别称 Bean |
| eduAuthDataSource / eduAuthJdbcTemplate | DataSource / JdbcTemplate | @ConditionalOnProperty plugin.edu-auth.datasource.url | 可 | 学生档案库（eduai）只读通道 |
| SystemSecurityProperties / HeaderPolicyProperties | @ConfigurationProperties | @EnableConfigurationProperties | 配置可覆盖 | 登录安全与消息头策略参数 |
| ApiRouteFilter / HeaderPolicyFilter / PolicyRateLimitFilter | Filter | @Component | 不建议 | 策略执行链（停用转发 / 消息头 / 限流黑白名单） |
| UserStateGuardInterceptor | HandlerInterceptor | @Component，由 UserStateGuardConfiguration 注册到 /** | 不建议 | 账号禁用状态守卫（L1 本地 + L2 Redis 缓存） |

## 5. 完整配置

本模块是库模块，`src/main/resources` 下**没有 application*.yml**：端口、主数据源、Redis 连接等运行参数由宿主应用的 application.yml 决定（本模块不含 `server.port`、`spring.datasource.*` 配置）。模块自身声明以下属性（Kebab-Case 松散绑定）：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| plugin.system.security.max-login-attempts | int | 6 | 登录失败最大尝试次数，超过即锁定 |
| plugin.system.security.lockout-duration-minutes | int | 5 | 账户锁定时长（分钟） |
| plugin.system.security.login-error-expire-hours | int | 24 | 登录错误计数过期时间（小时） |
| plugin.system.security.salt-length | int | 14 | 密码盐值长度 |
| plugin.system.security.default-import-password | String | ""（空） | 用户导入默认密码，建议部署时显式配置 |
| plugin.system.security.max-export-count | int | 10000 | 用户导出最大数量限制 |
| plugin.system.security.third-party-callback-key | String | 1234567890Oil#@1 | 三方登录回调加密密钥，长度必须 16 位（绑定类 `SsoProperties` 在 sso 模块，本模块随依赖引入） |
| plugin.system.security.allowed-system-callback-hosts | List&lt;String&gt; | []（fail-closed） | 系统回调地址白名单（scheme://host[:port] 前缀）；同属 sso 模块 `SsoProperties` |
| plugin.system.security.tenant-password-cipher-key | String | ChuaTenantPwdCipherKey2026AbCdEf | 租户口令 AES 密钥，长度必须 16/24/32 字节 |
| plugin.system.security.user-state-local-ttl-seconds | int | 5 | 账号状态 L1 本地缓存 TTL（秒），0=关闭 L1 |
| plugin.system.security.user-state-redis-ttl-seconds | int | 30 | 账号状态 Redis 缓存 TTL（秒） |
| plugin.system.header-policy.first-party-enabled | boolean | true | 第一方豁免硬闸，与热重载开关取「与」 |
| plugin.system.header-policy.first-party-header-a | String | X-Trace-Id | 第一方判定请求头一 |
| plugin.system.header-policy.first-party-header-b | String | X-Requested-With | 第一方判定请求头二 |
| plugin.system.header-policy.first-party-marker | String | -7f3a | 第一方标记，两个头的取值都得以它结尾 |
| plugin.edu-auth.datasource.url / username / password / driver-class-name | String | 未配置 | 学生档案库连接；配置后才装配 StudentLoginService |
| plugin.system.feedback.menu.enabled | boolean | true | 是否初始化反馈菜单（matchIfMissing=true） |
| plugin.user-agreement.enable | boolean | true | 是否初始化用户协议设置（matchIfMissing=true） |
| plugin.oauth.address / login-address / auth-address | String | 未配置 | 由 authClientPropertiesBridge 桥接给 AuthClientProperties |
| policy.header.first-party-enabled | boolean | — | 热重载运行期开关（策略管理页面），与硬闸取「与」 |
| plugin.security.step-up.enabled | boolean | false | 高危操作二次验证总开关；默认关闭，开启后 `@RequireStepUp` 端点要求 `X-Step-Up-Token` |
| plugin.security.step-up.ttl-seconds | long | 300 | step-up 令牌有效期（秒） |
| plugin.security.step-up.secret | String | ""（启动随机） | 令牌 HMAC 密钥；多实例必须显式配置同一值 |
| plugin.security.step-up.header | String | X-Step-Up-Token | 携带令牌的请求头 |
| plugin.security.step-up.exclude-paths | List | /v2/security/step-up | 不参与拦截的路径 |

## 6. 使用方式

Maven 坐标（版本随父 POM `spring-api-support-common-parent` 管理）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-system-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

接入步骤：

1. 宿主须为 Servlet Web 应用：本模块的 `spring-web`/`spring-webmvc` 是 provided，运行时由宿主提供 MVC 环境。
2. 准备 MySQL（InnoDB / utf8mb4），执行 `src/main/resources/db/init/` 下脚本：`V1.5__init_all_api_common_system.sql`（幂等 DDL，含 sys_user、sys_role、sys_menu、sys_dept、sys_error_log、sys_user_tripartite_bind 等表；原 `V1.1__initdata_monitor_endpoint_condition.sql` 对 sys_menu 的补列已内联进建表）、`V1.0__initdata_all_api_common_system.sql`（种子数据，已并入原 V1.0 initdata 与 V1.1 的端点条件种子）。
3. 准备 Redis（jedis 客户端）：缓存、会话、限流、在线状态均依赖。
4. 按需配置第 5 节 `plugin.*` 属性；生产环境必须显式设置 `allowed-system-callback-hosts`、`third-party-callback-key`、`tenant-password-cipher-key`（前两项由 sso 模块的 `SsoProperties` 绑定，本模块随传递依赖带入）。
5. 启动即自动装配，无需额外注解：AutoConfiguration.imports 指向 SystemAutoConfiguration，自动完成组件扫描、Mapper 扫描与属性绑定。

依赖的数据库/中间件：MySQL（必须）、Redis（必须）、SMTP/IMAP 邮件与短信通道（经 `spring-api-support-common-account-starter`，由 AccountMailDeliveryCapability / AccountSmsDeliveryCapability 桥接）、可选第二个 MySQL 库 eduai（学生登录，见 `plugin.edu-auth.datasource.url`）。

### 手机号登录与验证码策略

短信与邮件验证码共用 `VerifyCodeService`。部署配置示例：

```yaml
plugin:
  system:
    verify-code:
      kv-engine: kvEngine
      ttl: 5m
      send-interval: 60s
      length: 6
      max-attempts: 5
```

`kv-engine` 是 Spring `KvEngine` Bean 名，Redis starter 的默认名称为 `kvEngine`。留空时按类型选择（存在多个候选时需有唯一默认 Bean，或明确指定名称）。引擎必须同时支持 TTL 与原子比较更新；缺失能力直接报配置错误，不回落进程内存储。多实例须连接同一共享存储。

`ttl` 与 `send-interval` 支持 Duration 格式，范围均为 1 秒至 1 天；`length` 支持 4–6 位，`max-attempts` 支持 1–100 次。上述配置在应用启动时绑定。有效期从投递成功、验证码发布到存储后开始计算；错误次数更新保留原有效期，达到上限即失效，正确码只能成功消费一次。重发间隔按渠道与目标共享，不能通过切换业务场景绕过；验证码按渠道、目标与业务场景隔离。发送成功响应包含 `maskedTarget`、`expireSeconds` 和 `intervalSeconds`，前端按服务端重发间隔倒计时。

手机号登录使用 `SysUser.sysUserPhone` 关联本地账号：已关联且启用的账号直接登录；历史重复号码拒绝登录。未关联时读取参数配置 `sso / PhoneAutoRegister`：`true` 创建账号并授予普通用户角色，`false` 或配置缺失时返回一次性 `bindToken`，进入已有账号密码绑定流程。绑定凭证先消费再校验账密，账密错误须重新获取短信验证码。当前账号已有其它手机号时拒绝覆盖，号码被其它账号占用时拒绝绑定。

`PhoneAutoRegister` 的初始值为 `false`，种子归 common-service 的独立增量 `V1.3__initdata_phone_auto_register.sql`；已执行 V1.2 的存量库也能补齐，已有配置不被覆盖。开关通过参数配置接口修改。手机号注册和绑定使用独立串行化事务与手机号范围锁；部署后的实际并发、短信投递和登录链路仍需真实环境验收。

## 6.1 高危操作二次验证（@RequireStepUp）

`@RequireStepUp` 是本模块的自定义注解（`com.chua.starter.system.support.stepup.RequireStepUp`），标记「即便已登录、也必须现场再验证一次身份」的写端点。它与 `@Permission` 叠加而不是替代：`@Permission` 管「有没有权限」，`@RequireStepUp` 管「现在是不是本人操作」。

生效方式：`StepUpConfiguration` 把 `StepUpInterceptor` 注册到 `/**`（排除签发端点），只拦截标注了 `@RequireStepUp` 的方法或控制器类。

令牌：`POST /v2/security/step-up` 校验通过后签发 5 分钟 HMAC 令牌（`v1.<会话主体摘要>.<过期秒>.<nonce>.<hmac>`），无状态、不落库。主体取当前请求的访问令牌（`x-oauth-token` / `Authorization: Bearer` / `x-oauth-cookie`）的 SHA-256，因此 A 用户/会话的令牌不能通过 B 的请求；同一会话在有效期内可复用（提权窗口）。

验证方式支持 **TOTP / SMS / EMAIL**，复用登录二次认证的 `SecondFactorChannel` SPI 三实现：

- `GET /v2/security/step-up/status`：返回开关、TTL、当前用户三种方式是否 `ready`、偏好方式。
- `POST /v2/security/step-up/send`：向 SMS/EMAIL 下发验证码（TOTP 返回 `sent=false`）；业务场景按会话隔离（`stepup:<sessionSha>`），不会与登录二次认证的码混用。
- `POST /v2/security/step-up`：请求体 `{method?, code}`，未传 `method` 时取用户偏好（`sys_user_second_factor_method`），偏好不可用按 TOTP → SMS → EMAIL 回落。

验证码必须走模板（不再硬编码正文）：启动时会自动补齐——同渠道存在启用中的 provider 且模板缺失时，创建 `VERIFY_CODE_SMS` / `VERIFY_CODE_EMAIL`（类型「验证码」，正文含 `{{code}}` 与 `{{validity}}`）；「参数配置」也自动补 `verify-code-delivery.sms-template-code` / `email-template-code` 两条，默认值即这两个编码。管理员可随时在「模板管理」改模板、在「参数配置」换编码；运行时按编码解析可用模板 ID，未配置时回落 `plugin.system.verify-code.delivery.sms-template-id` / `email-template-id`（yml，兼容旧部署）。两处都为空时，该渠道不宣称可用，step-up 会自动改用其它就绪方式。模板类型常量 `VERIFY_CODE` 与默认编码定义在 account-starter 的 `com.chua.starter.account.template.TemplateTypes`。

失败语义：缺少或无效令牌返回 **403** + `X-Step-Up-Required: 1`（不用 401，避免前端当成会话失效踢回登录页）；前端完成验证后带 `X-Step-Up-Token` 重放原请求。

开关与部署：运行时开关是「参数配置」里的 `security.step-up.enabled`（启动时自动补，默认 `false`）；未配置时回落 yml `plugin.security.step-up.enabled`（同为 `false`）。关闭时拦截器整体放行、注解保持惰性（`@Permission` 仍照常鉴权）；开启后标注端点必须携带 `X-Step-Up-Token`，普通请求不额外查配置。`plugin.security.step-up.ttl-seconds` 默认 300。令牌签名密钥取 `plugin.security.step-up.secret`，**多实例必须显式配置同一个值**，留空时各节点启动随机生成、互不认对方的令牌。

已标注端点：错误日志清理、用户删除/批删/重置密码、角色数据权限保存/删除、角色菜单授权、菜单删除、限流规则增删改、全局限流应用、账号黑白名单新增/更新/删除。注解清单与源码位置见 `docs/annotations.md`。

## 7. 使用场景

**适用**：

- 平台端 / 租户端等需要完整系统管理域（用户-角色-菜单-部门-岗位）能力的服务端应用；
- 需要登录认证、三方登录（经 `spring-support-oauth-third-starter` 传递引入，GitHub / Gitee 已真实链路验收）、验证码、限流黑白名单、消息头拦截、接口停用转发等安全治理能力的中台应用；
- 作为 system-starter、monitor-starter 等应用模块的公共底座（Common 层被非 Common 模块依赖）。

**不适用**：

- 非 Web 的纯后台任务进程（MVC 相关能力不可用）；
- 只需契约、不需实现的 pure API 上层模块（那是 spring-support-api 上层模块的职责，本模块向下提供实现）。

**与相邻模块取舍**：

- 认证协议、token、AuthClient 细节归 `spring-support-oauth-starter`；本模块只做系统侧登录编排与账号数据落地；
- 三方登录（授权码、绑定、解绑、换票、待绑定身份）归 `spring-support-oauth-third-starter`；本模块只实现其 `SsoLoginBridge`，提供账密校验、本地令牌签发与 GitHub 首次登录自动注册；
- 邮件 / 短信发送通道归 `spring-api-support-common-account-starter`；本模块经 Account*Capability 调用，不再自研 MessagePush 发送实现；
- 实体与跨模块契约在 `spring-api-support-common-entity-starter` / `spring-api-support-common-service-starter`；本模块专注系统业务规则与编排。

## 8. 扩展点

| 扩展点 | 机制 | 说明 |
|---|---|---|
| LoginHandler | META-INF/extensions SPI | 自定义登录方式；已有 DefaultLoginHandler、WeixinMiniLoginHandler、TenantLoginHandler |
| AbstractUserLoginService | META-INF/extensions SPI | 登录身份实现；已有 UserLoginService、TenantUserLoginService（StudentLoginService 属 UserInfoService SPI） |
| UserInfoService | META-INF/extensions SPI（oauth-client 契约） | 10 个实现，按登录类型加载用户信息（含 Dingtalk/Gitee/Github/Google/企业微信/微信小程序/临时令牌） |
| VerifyCodeChannel | META-INF/extensions SPI | 验证码通道；默认 EmailVerifyCodeChannel，可扩展短信等 |
| MessagePush | META-INF/extensions SPI | 推送通道；`sms`（`utils-support-sms-starter`，厂商由 `sms.supplier` 决定）、`LogMessagePush` |
| HotReloadRuntimeConsumer | Spring 事件 | 订阅 HotReloadChangedEvent 实现配置热更新（分发见 HotReloadChangedListener） |
| ServiceInfoContributor | Spring Bean | 向服务信息面板登记端点与标志位 |
| InnerInterceptor | MyBatis-Plus | 数据权限拦截器可按宿主替换 |

## 9. 常见问题

1. **启动报 more than one 'primary' CacheManager / expected single matching bean but found 8**：redis-starter 注册了多个无 @Primary 的 CacheManager，本模块 DefaultCacheManagerConfiguration 已做兜底；若再引入 AI 模块自带 @Primary 的 Caffeine 管理器会二次冲突——h2 本地档不要同时启用 AI 缓存。
2. **学生登录不可用，或 /actuator/health 报 HikariPool jdbcUrl is required**：学生库走条件装配，未配 `plugin.edu-auth.datasource.url` 时不创建 eduAuthDataSource；本模块已显式 setJdbcUrl 规避 Spring Boot 4.1 的 setUrl 缺失问题，出现报错先检查该前缀拼写。
3. **三方登录回跳被拒**：`allowed-system-callback-hosts` 默认为空即 fail-closed，绝对地址一律拒绝；生产与开发都必须把前端 origin（如 http://localhost:8096）显式加入白名单。该属性由 sso 模块的 `SsoProperties` 绑定，排障细节见 [sso 模块 README](../../../spring-support-parent-starter/spring-support-oauth-third-starter/README.md)。
4. **租户写接口 500：Invalid AES key length**：`tenant-password-cipher-key` 长度不是 16/24/32 字节；注意换密钥后旧密文不可解，需同步重置租户口令。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关（共 3 处 ConditionalOnProperty） | 支持 | `plugin.user-agreement.enable`（种子初始化器类级，matchIfMissing）、`plugin.system.feedback.menu.enabled`（菜单种子类级，matchIfMissing）、`plugin.edu-auth.datasource.url`（学生库数据源与学生登录服务，键存在才装配、无 havingValue），详见下开关表 |
| HTTP 端点 | 支持 | 系统管理面（用户/角色/菜单/设置/公告/文件等，见 §3 端点表） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.user-agreement.enable` | `@ConditionalOnProperty(prefix="plugin.user-agreement", name="enable", havingValue="true", matchIfMissing=true)`（`UserAgreementSettingInitializer` 类级） | 开启（未配置此键视为真，种子初始化装配） |
| `plugin.system.feedback.menu.enabled` | `@ConditionalOnProperty(prefix="plugin.system.feedback.menu", name="enabled", havingValue="true", matchIfMissing=true)`（`FeedbackMenuInitializer` 类级） | 开启 |
| `plugin.edu-auth.datasource.url` | `@ConditionalOnProperty(prefix="plugin.edu-auth", name="datasource.url", matchIfMissing=false)`（`EduAuthDataSourceConfiguration` + `StudentLoginService` 两处，键存在才装配，空值也算存在） | 关闭（未配 url 时不建学生库数据源、不装学生登录服务） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["system"]
  UP0["account"] --> CUR
  UP1["configuration"] --> CUR
  UP2["entity"] --> CUR
  UP3["message"] --> CUR
  UP4["service"] --> CUR
  CUR --> DOWN0["tenant"]
  CUR --> DOWN1["eduai（壳）"]
  CUR --> DOWN2["monitor（壳）"]
  CUR --> DOWN3["oauth（壳）"]
  CUR --> DOWN4["payment（壳）"]
  CUR --> DOWN5["system（壳）"]
  CUR --> DOWN6["tenanted（壳）"]
```

- **上游（本模块依赖）**：`spring-api-support-common-account-starter`、`spring-api-support-common-configuration-starter`、`spring-api-support-common-entity-starter`、`spring-api-support-common-message-starter`、`spring-api-support-common-service-starter`
- **下游（依赖本模块）**：`spring-api-support-common-tenant-starter`、`spring-api-support-eduai-starter`、`spring-api-support-monitor-starter`、`spring-api-support-oauth-starter`、`spring-api-support-payment-starter`、`spring-api-support-system-starter`、`spring-api-support-tenanted-starter`
- **外部基础 starter（编译期）**：`spring-support-common-starter`、`spring-support-email-starter`、`spring-support-mybatis-starter`、`spring-support-oauth-starter`、`spring-support-oauth-third-starter`、`spring-support-redis-starter`、`spring-support-socket-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

