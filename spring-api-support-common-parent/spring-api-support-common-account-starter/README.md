# spring-api-support-common-account-starter

账号与渠道域 starter：**统一账号**（密钥 / 邮箱 / 短信 / AppKey / Cookie 池）、**渠道管理**（登录态渠道 + 免登录对话 / 文生图 / 文生视频 / 图生 3D）、**收发信箱**、**发送日志**与**上游余额查询**。它是账号与渠道能力的唯一归属模块：宿主引入即获得完整能力（Controller / Service / Mapper / 建表脚本一并带入）；同层 `spring-api-support-common-ai-starter` 只是消费方，依赖方向唯一 `account ← ai`，渠道变更通过 `ChannelCatalogChangedEvent` 单向广播，本模块不反向依赖 AI。消息模板、站内消息与发送编排完整归 `spring-api-support-common-message-starter`，本模块只通过 `MailboxService` 提供账号凭据。

> 基线：版本 `4.0.0.51`（继承父 POM `spring-api-support-common-parent`），Spring Boot 4.x，Java 25，持久层走 `mybatis-plus-spring-boot4-starter`。跨仓迁移保留原 Java 包名与 SPI FQN。

## 1. 架构图

```mermaid
flowchart TB
    HOST["宿主应用（设备 / 模板 / AI 控制台等 Spring Boot 4 服务）"]
    ACC["spring-api-support-common-account-starter（本模块）<br/>统一账号 + 渠道管理 + 收发信"]
    AI["spring-api-support-common-ai-starter<br/>FreeChatClient 消费方：路由 / 探针 / 指标"]
    COMMON["spring-support-common-starter<br/>契约：AccountChannelAuthManager / ChannelUpstream* / Keyless*Channel"]
    MB["spring-support-mybatis-starter<br/>+ mybatis-plus-spring-boot4-starter"]
    DS["spring-support-datasearch-starter<br/>CreditQueryProvider / CreditSigner"]
    EMAIL["utils-support-email-starter<br/>IMAP / POP3 收信 + EmailPush 发信"]
    DUCK["utils-support-duckduckgo-starter<br/>ChatClient 扩展 duckduckgo"]
    SOCKET["spring-support-socket-starter（核心内置通知契约）"]

    HOST --> ACC
    AI -->|"account ← ai 单向依赖"| ACC
    AI -.->|"SPI 消费：ChatChannelProvider / AccountChannelAuthManager"| ACC
    ACC -.->|"ChannelCatalogChangedEvent 单向通知"| AI
    ACC --> COMMON
    ACC --> MB
    ACC --> DS
    ACC --> EMAIL
    ACC --> DUCK
    ACC -.->|"未安装时自降级，不塞 Controller / 定时任务"| SOCKET
```

模块内部分层（自动装配 → 核心服务 → SPI / 持久层）：

```mermaid
flowchart TB
    A["自动装配层<br/>AutoConfiguration.imports 登记 3 个 @AutoConfiguration"] --> B["@ComponentScan 类白名单 + @MapperScan（4+1 个包）"]
    B --> C["核心服务层：账号 / 渠道 / 信箱 / 发送日志 Service<br/>（规则 + 约束 + 级联 + 事务 + 事件发布）"]
    B --> D["Web 层：/api/accounts、/api/channels 等 Controller"]
    C --> E["SPI 扩展层：META-INF/extensions<br/>@Spi 注册，ServiceProvider 发现"]
    C --> F["持久层：sys_account* / sys_account_channel* /<br/>sys_account_app_key / sys_account_ak_sk / sys_account_secret"]
    D --> C
```

## 2. 核心流程图

免登录对话请求流程（`POST /api/channels/{channel}/chat`，`ChatChannelController`）：

```mermaid
sequenceDiagram
    autonumber
    participant FE as 前端
    participant CC as ChatChannelController
    participant REG as ChannelRegistry
    participant CP as ChatChannelProvider 实现<br/>（DuckDuckGoChatChannel / PollinationsChatChannel）
    participant CL as ChatClient SPI<br/>（FreeChannelChatClient 等）

    FE->>CC: GET /api/channels/{channel}/chat-models
    CC->>REG: chatOf(channel)
    REG->>CP: ServiceProvider.of(ChatChannelProvider.class).list()
    CC->>CP: listModels()
    CP-->>CC: 模型清单（扩展未引入时 available=false + 原因，不抛 500）
    FE->>CC: POST /api/channels/{channel}/chat
    CC->>CP: chat(prompt, model, system)
    CP->>CL: FreeChannelChatClient.forChannel(extension()) 后 chatSync(prompt)
    CP-->>CC: 回答文本（客户端即用即关，不落凭据）
    CC-->>FE: ApiResult{ok, channel, model, answer, elapsedMs}
```

## 3. 能力清单

| 能力域 | 关键类 | 入口 / 触发方式 |
| --- | --- | --- |
| 统一账号管理 | `AccountController`、`ManageAccountServiceImpl`、`AccountKindCatalog`、`AccountSecretCodec` | `/api/accounts`：列表 / kinds / 增删改查 / verify / 批量启停·校验·删除 / secret/collect |
| 密钥库 | `AccountSecretController`、`SysAccountSecretServiceImpl` | `/api/accounts/secrets`（Secret 只进不出，读接口只回 `hasSecret`） |
| 外部访问密钥 AppKey | `AccountAppKeyController`、`SysAccountAppKeyServiceImpl` | `/api/accounts/app-keys`（含 `rotate` 轮换） |
| Cookie 池 | `AccountCookieController`、`SysAccountCookieServiceImpl` | `/api/accounts/cookies`（内容加密落库、接口不回显） |
| 登录态渠道管理 | `ApiChannelAuthController`、`AccountChannelService`、`AccountChannelModelService`、`AccountChannelConnectionService`、`AccountChannelHealthService`、`ChannelConnectionSchemaMigrator` | `/api/channels`：start-login / poll / sse-login / refresh / checkin / credit / list-models / import-models / 模型开关 / providers / quotas / signin |
| 免登录渠道 | `ChatChannelController`、`ImageChannelController`、`VideoChannelController`、`Model3DChannelController`、`ChannelRegistry`、`FreeChannelChatClient`、`FreeChannelImageClient` | `/api/channels/{channel}/chat`、`/images`、`/videos`、`/3d-models` 及各 `*-channels`、`*-models` 清单接口 |
| 渠道模型缓存 | `AccountChannelCacheConfiguration`、`AccountChannelModelCache`、`ChannelModelCacheEvictor` | Spring 缓存 `@Cacheable`；`ChannelCatalogChangedEvent`（AFTER_COMMIT）触发失效 |
| 上游余额查询 | `AccountCreditConfigController`、`SysAccountCreditConfigServiceImpl`、`MagpieCreditQueryProvider`、13 个厂商 `*CreditQueryProvider` | `/api/accounts/credit-configs`（kinds / save / test） |
| 收 / 发信箱 | `MailboxController`、`MailboxService`、`EmailInboxProvider` 等收发实现 | `/api/accounts/{accountId}/mailbox`：overview / messages / seen / send |
| 临时邮箱 / 临时手机号 | `TempMailController`、`TempMailService`、`TempPhoneController`、`TempPhoneService` | `/api/accounts/temp-mail`、`/api/accounts/temp-phone`（claim / list / destroy） |
| 账号测试草稿 | `AccountMockDraftController` | `/api/accounts/mock-draft?kind=credit-card`（随机生成可回填表单的测试画像，不落库） |
| 短信模板同步（同步到 message 模块） | `SmsTemplateSyncController`、`SmsTemplateSyncService`（业务落 message） | `/api/accounts/{accountId}/sms/templates/sync`；模板管理端点 `/api/channels/templates`、`/v2/message/template/**` 归 `common-message-starter` |
| 打印模板（hiprint） | 归 `common-message-starter`（`TemplateController`、`TemplateServiceImpl`、`SourceSyncerRegistry`，端点 `/api/template`） | account 侧不再持有打印模板实现 |
| 发送日志 | `SendLogController`、`SendLogService` | `/api/accounts/send-logs`（分页查询 / `?before=` 清理） |
| 账号事件推送 | `AccountEventController`、`AccountEventSseService` | `/api/accounts/events`（GET / POST SSE） |
| 定时任务 | `SmsDirectoryPoller`、`MailNewMessagePoller`、`ChannelHealthLogCleaner`（新邮件 Socket 通知由本模块内置） | `@Scheduled`，全部有开关门控（见第 5 节） |
| 自动装配 | `AccountAutoConfiguration`、`AccountCredentialCacheConfiguration` | `META-INF/spring/...AutoConfiguration.imports` |

建表脚本集中在 `src/main/resources/db/init/V1.0__init_all_account.sql`（25 张表，`CREATE TABLE IF NOT EXISTS` 幂等；2026-12-17 由 V8.1 + V8.2 合并而来）与 `V1.0__initdata_all_account.sql`（种子数据），由宿主的 FlywayLike 机制按版本执行；`ChannelConnectionSchemaMigrator` 启动后为 `sys_account_channel_connection` 幂等补列与联合索引。

### 3.1 凭据管理：AppKey（直接比对）、AK/SK（签名）与密钥库

本模块的 REST 信封是 `{ success, data }`（没有 `code` 字段），脚本 / 前端按 `success` 判断成败。

**对外暴露的接口一览（凭据域）**

| 方法 | 路径 | 用途 | 认证 |
|---|---|---|---|
| GET / POST | `/api/accounts/app-keys` | AppKey 列表 / 新建 | 平台登录令牌 |
| PUT / POST / DELETE | `/api/accounts/app-keys/{appKeyId}`、`.../{appKeyId}/rotate` | 更新 / 轮换 / 逻辑删除 | 平台登录令牌 |
| GET / POST | `/api/accounts/ak-sk` | AK/SK 列表 / 新建 | 平台登录令牌 |
| PUT / POST / DELETE | `/api/accounts/ak-sk/{akSkId}`、`.../{akSkId}/rotate` | 更新 / 轮换 / 删除 | 平台登录令牌 |
| GET / POST | `/api/accounts/secrets`、`/api/accounts/secrets/{secretId}` | 密钥库（Secret 只写不读） | 平台登录令牌 |
| GET | `/api/open/probe` | 凭据接入探针，回 `credentialType`（`aksk`/`appkey`）与 `owner` | `X-Ak`/`X-Time`/`X-Random`/`X-Sign` 或 `X-App-Key`/`X-App-Secret`；`@TokenForIgnore` |

> 注意：`/api/open/probe` 是**被保护示例端点**，由 `plugin.account.api-credential.prefixes` 决定哪些路径走凭据过滤器；宿主必须把该前缀从 OAuth 令牌鉴权中豁免，否则请求会先被令牌过滤器拒绝。独立 oauth 宿主的上下文是 `/oauth`，对应前缀为 `/oauth/api/open/**`。

**外部访问密钥 AppKey（`sys_account_app_key`）**

- 入口：`/api/accounts/app-keys`（`GET` 列表 / `POST` 新增 / `PUT /{appKeyId}` 更新 / `POST /{appKeyId}/rotate` 轮换 / `DELETE /{appKeyId}` 逻辑删除）。
- 新增返回 `data.appKey`（`ak_` 前缀）与一次性 `data.plainSecret`（`sk_` 前缀），`data.secret` 恒为 `null`；列表、更新、轮换响应都不回显 Secret，只有新增与轮换的 `plainSecret` 是明文。
- `PUT` 只更新名称 / 状态 / 过期时间 / IP 白名单 / 备注，不接受 Secret；轮换才会替换 Secret。
- 归属：`owner` 为空表示部署级共享（所有人可见可改），否则只对 `owner` 本人可见可改；未登录创建的密钥按部署级处理。
- 校验语义在 `SysAccountAppKeyService#authenticate(appKey, secret, remoteIp)`：状态必须为 1、未过期、IP 命中白名单（支持 `*` 与 `192.168.*` 前缀）、Secret 用常量时间比较。
- 接入入口（2026-12-01）：`authenticate()` 由 `AccountApiCredentialFilter` 消费。启用 `plugin.account.api-credential.enabled=true` 且请求命中 `plugin.account.api-credential.prefixes`（默认 `/api/open/**`）时，客户端带 `X-App-Key` / `X-App-Secret` 即可通过；未启用时过滤器整体跳过。
- 缓存（2026-12-01）：认证行按 `appKey` 缓存、管理面列表按「当前用户 + 关键词」缓存（`AccountAppKeyCache`，5 分钟 TTL）；新增 / 更新 / 轮换 / 删除成功后整体失效。
- 生产安全：`account.security.secret-key` 未配置时 Secret 明文落库（启动 WARN），配置后以 `enc:` 密文存储；该密钥一经使用不可随意更换（需重加密存量）。

**外部 API AK/SK（`sys_account_ak_sk`，独立于 AppKey）**

- 表：`sys_account_ak_sk`（V8.1 init），含 AK / SK 密文 / 归属 / 状态 / 过期 / IP 白名单 / 可访问前缀 / 最近使用；与 `sys_account_app_key` 完全分开，不复用。
- 入口：`/api/accounts/ak-sk`（列表 / 新增 / 更新 / 轮换 / 删除）；新增与轮换只回显一次性 `plainSk`（`sk_` 前缀），SK 读接口不回显。
- 客户端签名头：`X-Ak` / `X-Time`（毫秒）/ `X-Random`（nonce）/ `X-Sign`；算法为 `oauth-app-v1`（common 的 `AppRequestSignature`，与 oauth 握手同一实现），服务端校验 5 分钟时间窗 + nonce 防重放（默认进程内 `AkSkNonceStore`，多实例应替换为共享实现）。
- 校验顺序：AK 存在 → 启用 → 未过期 → IP 白名单（`*` / 精确 / 前缀 `*`）→ 可访问前缀（`scopes`，空=不限）→ 时间窗 → 签名 → nonce。
- 接入入口：`AccountApiCredentialFilter`（默认关闭，按 `plugin.account.api-credential.*` 启用）；探针 `GET /api/open/probe` 返回 `credentialType` 与 `owner`，端点用 `@TokenForIgnore` 豁免 OAuth 令牌鉴权。宿主需把保护前缀从令牌鉴权中豁免，否则会先被令牌过滤器拒绝。
- 缓存：验签行按 AK 缓存、列表按「用户 + 关键词」缓存（`AccountAkSkCache`，5 分钟 TTL）；写操作整体失效。
- oauth 客户端 SDK：`spring-support-oauth-starter` 提供 `AkSkSigner` 与 `AkSkRequestInterceptor`；配置 `plugin.oauth.ak-sk.enabled=true` + `ak` / `sk` 后，把 `AkSkRequestInterceptor` 加入 RestTemplate 即自动附加签名头，SK 不出网。

**调用方接入（SDK 契约）**

```yaml
plugin:
  oauth:
    ak-sk:
      enabled: true
      ak: "ak_..."      # 新建 AK/SK 时回显的 AK
      sk: "sk_..."      # 仅新建/轮换时回显一次，勿写入仓库
```

```java
// RestTemplate 注入拦截器后，业务代码无需自己拼签名头
restTemplate.getInterceptors().add(new AkSkRequestInterceptor(properties));
```

- 签名头契约：`X-Ak`（AK）、`X-Time`（毫秒时间戳）、`X-Random`（nonce）、`X-Sign`（HMAC，算法 `oauth-app-v1`，与 common 的 `AppRequestSignature` 同一实现）。服务端校验 5 分钟时间窗 + nonce 防重放；多实例部署需把进程内 `AkSkNonceStore` 换成共享实现。
- AppKey 走另一组头：`X-App-Key` / `X-App-Secret`，由 `AccountApiCredentialFilter` 在 `plugin.account.api-credential.prefixes` 命中的路径上校验。
- SDK 发布位置约定：通用传输客户端留在 `spring-support-oauth-starter`；若外部系统需要独立语言/独立坐标的 SDK，应放到 `sdk-parent` 下的对应模块，README 只引用该模块的坐标，不在业务 starter 内再包一层 SDK。

**密钥库（`sys_account_secret`，AccessKeyId / AccessKeySecret）**

- 入口：`/api/accounts/secrets`（`GET` / `GET /{secretId}` / `POST` / `PUT /{secretId}` / `DELETE /{secretId}`）。
- `accessKey` 是可检索标识，明文返回；`secret` 只写不读：列表与详情返回 `secret=null` + `hasSecret`。
- 更新时 `secret` 留空或含 `****` 表示保留原值，只有非空新值才覆盖（`AccountSecretCodec#isMasked`）。
- 归属规则与 AppKey 相同（`owner` 空 = 部署级共享）；账号、邮箱、短信等通过 `secretId` 引用，换密钥后引用方一起生效。
- 加密同 `account.security.secret-key`：配置后 `enc:` 密文，未配置明文。

**2026-11-30 真实验收（monitor 8082 / monitordb）**

- AppKey：创建（`ak_`/`sk_` 前缀、`secret=null`）→ 列表（不回显）→ 轮换（新 `sk_` 且与旧值不同）→ 更新（名称/状态/白名单生效）→ 删除（列表消失）全部通过。
- 密钥库：创建（`accessKey` 明文、`secret=null`、`hasSecret=true`）→ 列表 → 更新（`secret` 留空后 `hasSecret` 保持）→ 删除（列表消失）全部通过。
- 落库核对：该部署未配置 `account.security`，`sys_account_app_key_secret` 前缀为 `sk_`、`sys_account_secret_secret` 前缀为 `SK-`，均无 `enc:` —— 与启动告警一致，属部署未开加密，不是代码缺陷。
- UI（8848 账号资产 → AppKey 分段）：新增 → 一次性 Secret 弹窗（`sk_`，仅显示一次）→ 关闭后列表与详情显示 `ak_`、名称、归属，实测通过；删除确认框未单独取证（删除由接口验收覆盖）。
- 验收脚本：`temp/aksk-accept/accept.ps1`（本机临时目录，不入库）；测试行已按产品逻辑删除（逻辑删除，API 列表不再返回），临时 AppKey 已从库中彻底清理。

**边界与异常矩阵（2026-12-01，38 项 PASS + 6 项观察）**

- 已通过：匿名 / 无效令牌 403；空名 / 空白名 400；名称 128 可建；重名允许；状态 / 过期 / 白名单持久化；`owner` 隔离（他人不可见，更新 / 轮换 / 删除 403）；轮换两次 Secret 均变化；列表与更新不回显 Secret；重复删除 404、删除后轮换 404；名称 / Key 片段检索命中、无匹配 0、SQL 注入串 0 命中；密钥库空名 400、掩码保留密文、新值替换密文、类型 / 厂商过滤、详情只回 `hasSecret`。
- 2026-12-01 已整改（代码层）：名称 / AccessKey 超长改为 400；密钥库新建要求非空 Secret；写入口拒绝 `enc:` 前缀；AppKey 名称超长改为 400；AppKey `authenticate()` 已由 `AccountApiCredentialFilter` 消费；AK/SK 走独立表与验签。
- 仍待部署复验：以上改动随新 account 模块（`spring-api-support-common-account-starter`）与新 jar 生效；当前 8082 仍是旧制品，运行态验收待部署。

## 4. Bean 能力矩阵

本模块**没有类级 `@ConditionalOnProperty` 总开关**：3 个自动配置类登记在 `AutoConfiguration.imports`，引入即装配。装配手段 = `@ComponentScan` 类白名单 + `@MapperScan` + 少量 `@Bean`。

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
| --- | --- | --- | --- | --- |
| `accountChannelModelCache` | `AccountChannelModelCache`（实现 `CacheResolver`） | 配置类 `@ConditionalOnClass(CacheResolver)`；刻意不设属性开关（`@Cacheable` 按名引用，关掉即调用失败） | 可覆盖，须保留同名与 `CacheResolver` 语义 | 渠道模型清单读写缓存 |
| `channelModelCacheEvictor` | `ChannelModelCacheEvictor` | 同上 | 可覆盖 | 监听 `ChannelCatalogChangedEvent` 清缓存 |
| `templateMybatisPlusInterceptor` | `MybatisPlusInterceptor` | `@ConditionalOnMissingBean(MybatisPlusInterceptor)` | 宿主已有即自动退避 | MyBatis-Plus 分页兜底 |
| `templateServiceInfoContributor` | `ServiceInfoContributor` | 无条件 | 可覆盖 | 向 `/service-info` 注册模板端点与开关 |
| `sourceSyncRunner` | `ApplicationRunner`（`SourceSyncerRegistry`，`@Component` 扫描） | 无条件；无同步器时只打日志 | 可覆盖 | 启动时全量来源同步（message / paper） |
| `channelConnectionSchemaMigrator` | `ChannelConnectionSchemaMigrator`（`ApplicationRunner`） | 无条件；DB 不可达时后台 30s 重试 | 可覆盖 | 启动期 JDBC 幂等补列 |
| 30+ 个 Controller / Service / Codec / Advice | 见第 3 节 | `AccountAutoConfiguration` `includeFilters` 类白名单（`useDefaultFilters=false`）；轮询器另有 `@ConditionalOnProperty` / `@ConditionalOnClass` 门控 | 可用同类型 `@Primary` 覆盖 | Service 构造注入；Controller 走 HTTP |
| 5 组 Mapper | `BaseMapper` 子接口 | `@MapperScan` 四个包 + `template.support.mapper` | 不建议覆盖 | 由对应 Service 构造注入 |

> ⚠️ 白名单口径：`AccountAutoConfiguration` 用 `FilterType.ASSIGNABLE_TYPE` 点名装配，新增业务类必须同步登记进 `includeFilters`，否则宿主启动报 `Parameter 0 ... could not be found`。已知例外：`ChannelHealthLogCleaner` 未列入白名单，宿主默认不会装配它（见第 9 节）。

## 5. 完整配置

本模块**没有 `@ConfigurationProperties` 配置类**（全模块扫描为 0），所有可调项都是散装的 `@Value` / `@Scheduled(fixedDelayString)` / `@ConditionalOnProperty` 键：

| 配置路径 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `account.security.secret-key` | String | 空 | Secret / AppKey / Cookie / 余额令牌的 AES-GCM 加密密钥（密文带 `enc:` 前缀）；未配置时明文落库并打启动告警，生产务必配置。见 `AccountSecretCodec` |
| `plugin.account.api-credential.enabled` | boolean | `false` | 外部 API 凭据过滤器总开关；开启后按前缀校验 AK/SK 或 AppKey |
| `plugin.account.api-credential.prefixes` | String | `/api/open/**` | 受保护路径（逗号分隔 Ant 模式） |
| `plugin.account.sms-directory.enable` | boolean | `false` | 短信目录轮询总开关；不开则 Bean 不注册 |
| `plugin.account.sms-directory.dir` | String | `./sms-inbox` | 短信 JSON 文件目录（命中后写内存暂存库并 SSE 广播 `new-sms`，文件归档 `done/` / `error/`） |
| `plugin.account.sms-directory.interval.ms` | long | `5000` | 短信目录轮询周期（毫秒） |
| `plugin.account.mail-notify.enable` | boolean | `false` | 新邮件轮询开关；还需 classpath 上有 `spring-support-socket-starter` |
| `plugin.account.mail-notify.interval.ms` | long | `60000` | 新邮件轮询周期（毫秒），经 Socket 与 SSE 双通道广播 `new-mail` |
| `plugin.account.channel-health-log.cleaner-enable` | boolean | `true`（`matchIfMissing=true`） | 渠道健康历史每日 03:30 清理开关（属性默认开；但该类未列入 `AccountAutoConfiguration` 白名单，宿主默认不装配，见第 4 / 9 节） |
| `plugin.account.channel-health-log.retention-days` | int | `7` | 健康历史保留天数（配置非法时兜底 7） |
| `plugin.account.temp-phone-pool.numbers` | String | 空 | 号码池临时手机号清单（逗号分隔，去空格、去重、保序）；为空时领取接口报「号码池未配置」。见 `TempPhonePoolService` |

最小配置示例（`application.yml`）：

```yaml
account:
  security:
    secret-key: "change-me-to-a-long-random-key"   # 不配则凭据明文落库
plugin:
  account:
    sms-directory:
      enable: true          # 需要短信目录轮询才打开
    mail-notify:
      enable: true          # 需要新邮件推送才打开（需 socket-starter）
    channel-health-log:
      cleaner-enable: true  # 默认即开，可显式关闭
```

### 5.1 逐项配置示例（按功能分组）

**凭据加密（`AccountSecretCodec`）**

| 配置项 | 含义 | 默认值 |
| --- | --- | --- |
| `account.security.secret-key` | Secret / AppKey / Cookie / 余额令牌的 AES-GCM 加密密钥，密文带 `enc:` 前缀 | 空（明文落库 + 启动告警） |

```yaml
account:
  security:
    secret-key: "change-me-to-a-long-random-key"
```

**短信目录轮询（`SmsDirectoryPoller`，开关不开 Bean 不装配）**

| 配置项 | 含义 | 默认值 |
| --- | --- | --- |
| `plugin.account.sms-directory.enable` | 短信目录轮询总开关 | `false` |
| `plugin.account.sms-directory.dir` | 短信 JSON 文件目录（命中后写内存暂存库并 SSE 广播 `new-sms`，文件归档 `done/` / `error/`） | `./sms-inbox` |
| `plugin.account.sms-directory.interval.ms` | 轮询周期（毫秒，`fixedDelay`） | `5000` |

```yaml
plugin:
  account:
    sms-directory:
      enable: true
      dir: "./sms-inbox"
      interval:
        ms: 5000
```

**新邮件推送（`MailNewMessagePoller`，还需 classpath 有 socket-starter）**

| 配置项 | 含义 | 默认值 |
| --- | --- | --- |
| `plugin.account.mail-notify.enable` | 新邮件轮询开关（经 Socket 与 SSE 双通道广播 `new-mail`） | `false` |
| `plugin.account.mail-notify.interval.ms` | 轮询周期（毫秒，`fixedDelay`；首次轮询只记基线不推历史） | `60000` |

```yaml
plugin:
  account:
    mail-notify:
      enable: true
      interval:
        ms: 60000
```

**渠道健康日志清理（`ChannelHealthLogCleaner`，每日 03:30；属性缺省开，但该类未列入装配白名单，见第 4 / 9 节）**

| 配置项 | 含义 | 默认值 |
| --- | --- | --- |
| `plugin.account.channel-health-log.cleaner-enable` | 健康历史每日清理开关（`matchIfMissing=true`） | `true` |
| `plugin.account.channel-health-log.retention-days` | 健康历史保留天数（配置非法时兜底 7） | `7` |

```yaml
plugin:
  account:
    channel-health-log:
      cleaner-enable: true
      retention-days: 7
```

**临时手机号号码池（`TempPhonePoolService`）**

| 配置项 | 含义 | 默认值 |
| --- | --- | --- |
| `plugin.account.temp-phone-pool.numbers` | 号码池清单（逗号分隔，去空格、去重、保序）；收信走短信目录轮询，向目录投递 `to=池内号码` 的 JSON 即到账 | 空（为空时 `claim` 报「号码池未配置」） |

```yaml
plugin:
  account:
    temp-phone-pool:
      numbers: "13800000001,13800000002"
```

### 5.2 完整 YAML 使用示例

```yaml
account:
  security:
    secret-key: "${ACCOUNT_SECRET_KEY:change-me-to-a-long-random-key}"  # 生产用环境变量注入

plugin:
  account:
    sms-directory:
      enable: true
      dir: "./sms-inbox"
      interval:
        ms: 5000
    mail-notify:
      enable: true
      interval:
        ms: 60000
    channel-health-log:
      cleaner-enable: true
      retention-days: 7
    temp-phone-pool:
      numbers: "13800000001,13800000002"
```

### 5.3 生产注意事项

- **`account.security.secret-key` 生产必配**：不配则 Secret / Cookie / 令牌明文落库；应使用足够长的随机值并经环境变量 / 配置中心注入，不要把真实密钥提交进仓库。**密钥一经使用不可随意更换**——库内 `enc:` 密文由旧密钥加密，换钥前必须先完成存量数据重加密或清空重录。
- **定时任务按需开启**：`sms-directory` 与 `mail-notify` 默认关闭，显式打开才装配（R5 副作用控制）；`mail-notify` 还要求 classpath 上有 `spring-support-socket-starter`，缺失时自动只走 SSE 通道，不报错。
- **`channel-health-log.cleaner-enable` 的「默认开」只到属性层**：该清理器未列入 `AccountAutoConfiguration` 装配白名单，宿主默认不装配、不会跑；要真正启用需在宿主侧补扫 `com.chua.starter.account.schedule`（见 Q1），不需要时建议显式置 `false`，避免「看似开了其实没跑」的误解。
- **号码池与短信目录轮询配合使用**：只配 `temp-phone-pool.numbers` 而不开 `sms-directory.enable`，投递到目录的验证码 JSON 不会被消费。
- **配置键均来自源码 `@Value` / `@Scheduled` / `@ConditionalOnProperty`**：本模块无 `@ConfigurationProperties` 前缀树，键拼写错误不会启动报错，只会静默走默认值——上线前建议对照本表逐键核对。

## 6. 使用方式

Maven 坐标：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-account-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

最小启用示例——引入坐标后零配置即获得全部 REST 能力，业务代码直接注入 Service：

```java
@SpringBootApplication
public class DemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}

@Service
@RequiredArgsConstructor
public class ConsoleFacade {
    private final ManageAccountService accountService;    // 统一账号：CRUD / 校验 / 批量
    private final MailboxService mailboxService;          // 收发信箱编排
}
```

或直接调用 HTTP（免登录试对话）：

```bash
curl -X POST http://localhost:8080/api/channels/chat-duckduckgo/chat \
  -H 'Content-Type: application/json' \
  -d '{"prompt":"你好","model":"gpt-4o-mini"}'
```

可选 / 特殊依赖说明：

- 新邮件通知：SSE 由账号模块自带（`AccountEventSseService`），Socket 推送由本模块内置的 `SocketNewMailPublisher` 实现 `NewMailNotifier`。具体协议由宿主选择；未开启 Socket 或无会话模板时只走 SSE，不影响轮询。
- `utils-support-duckduckgo-starter`：免登录渠道的 ChatClient 扩展。渠道侧只按扩展名解析，缺失时优雅降级为「空模型 + 明确提示」（`available=false`），不需要可在宿主 POM 里排除。
- `lombok`、`jakarta.servlet-api` 为 `provided`，由宿主编译环境提供；其余依赖（common / mybatis / datasearch / email 等）随坐标必选带入，缺失会直接影响对应能力装配。

## 7. 使用场景

**适用**：

- 需要「统一账号中心」：密钥 / 邮箱 / 短信 / Cookie / AppKey 一处管理，设备、模板等模块按 `accountId` 引用。
- 需要渠道管理面：登录态渠道（绑定 / 轮询 / 刷新 / 签到 / 模型开关）+ 免登录渠道（对话 / 出图 / 出视频 / 3D）。
- 需要验证码 / 通知发送、临时邮箱 / 接码收信、发送日志审计。
- 需要上游余额 / 额度统一展示（网关额度卡 + 自建回落 + 页面可配的余额查询）。

**不适用 / 慎用**：

- 只想要模型路由、探针、指标、ONNX 物化——那是 `spring-api-support-common-ai-starter` 的职责，本模块不含。
- 不需要 Web / 数据库能力的纯工具库——本模块强依赖 Web 与 MyBatis-Plus，引入即带入 Controller 与建表脚本（R5：先确认宿主真的需要）。

**与相邻模块的取舍**：渠道表 / 渠道 CRUD / 模型开关用本模块（渠道管理整体归 account，仓库铁律）；按模型路由对话、探针、`sys_ai_provider_metric` 用 `ai-starter`（经 SPI 取用渠道能力）；「去哪查余额」的字段解析 / 签名在 `datasearch-starter`（本模块持有上游配置并提供统一出口）；免登录模型目录由 `common-starter` 的 `KeylessChatChannel` / `KeylessMediaChannel` 契约声明，不进 `sys_account_channel_model`。

## 8. 扩展点

本模块暴露的 SPI 统一走 utilities 的 `ServiceProvider`：实现类标 `@Spi(value="别名", order=N)`，索引写 `META-INF/extensions/<接口全限定名>`（不使用 `META-INF/services`）；需要优先级自动兜底时给最高优先级实现加 `fallback=true`。Spring 环境下实现类可正常 `@Autowired` 宿主 Bean。调用方不要直接枚举 SPI，走门面 `ChannelRegistry`（渠道）与 `AccountKindCatalog`（账号种类）：

| SPI 接口 | 登记文件 | 本模块内置实现（`@Spi` 别名） |
| --- | --- | --- |
| `AccountKindProvider` | `META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider` | `ApiKeyKindProvider`（api-key）、`EmailKindProvider`（email）、`SmsKindProvider`（sms）、`TempPhoneKindProvider`（temp-phone）、`PhoneKindProvider`（phone）、`TempCreditCardKindProvider`（credit-card） |
| `AccountInboxProvider` | `.../AccountInboxProvider` | `EmailInboxProvider`、`EmailPop3InboxProvider`、`TempMailInboxProvider`、`TempPhoneInboxProvider`、`PhoneInboxProvider` |
| `AccountVerifier` | `.../AccountVerifier` | `EmailAccountVerifier`（email-imap-verify） |
| `ChatChannelProvider` | `.../ChatChannelProvider` | `DuckDuckGoChatChannel`（chat-duckduckgo）、`PollinationsChatChannel`（chat-pollinations） |
| `ImageChannelProvider` | `.../ImageChannelProvider` | `DuckDuckGoImageChannel`、`PollinationsImageChannel` |
| `VideoChannelProvider` | `.../VideoChannelProvider` | `DoubaoVideoChannel`（video-doubao）、`QwenVideoChannel`（video-qwen） |
| `Model3DChannelProvider` | `.../Model3DChannelProvider` | `ForgeModel3DChannel`（model3d-forge）、`ThreeWsModel3DChannel` |
| `AccountChannelAuthManager` | `.../AccountChannelAuthManager` | `MagpieAccountChannelAuthManager`（magpie） |
| `ChannelUpstreamProvider` / `Codec` / `Admin`（common 契约） | `.../ChannelUpstreamProvider` 等 | `MagpieUpstreamProvider`、`MagpieProviderCodec`、`MagpieUpstreamAdmin`、`MagpieDbCreditProvider`（自建余额回落） |
| `KeylessChatChannel` / `KeylessMediaChannel`（common 契约） | `.../KeylessChatChannel` 等 | 上述免登录实现（供 ai 侧免登录目录读取） |
| `CreditQueryProvider`（datasearch SPI） | `META-INF/extensions/com.chua.starter.datasearch.credit.spi.CreditQueryProvider` | 13 个厂商实现（cline / eac / gemini / lobsterai / loomy / minimax / opencode / qoder / qoder-cn / raccoon / trae / workbuddy / zcode）+ `MagpieCreditQueryProvider` |
| `ChatClient` / `ImageClient`（utils AI SPI） | `META-INF/extensions/com.chua.common.support.ai.chat.ChatClient` 等 | `FreeChannelChatClient`、`FreeChannelImageClient`（别名 `free-channel`，免费渠道聚合路由层） |

自定义实现注册方式：实现 SPI 接口 → 类上加 `@Spi(value="唯一别名", order=N)` → 在对应 `META-INF/extensions/<接口全名>` 文件中登记一行实现类全名（`别名=实现类全名` 或裸全名）；需要自动降级时给最高优先级实现加 `fallback=true`，不要在业务代码里手写 `try-catch` 回退。示例见仓库内 `spi/impl` 包各实现；`AccountKindProvider` 的字段 / 能力位契约见 `AccountField`、`AccountCapability`。

## 9. 常见问题

**Q1：引入了 starter，但某个 Bean / 接口 404，装配不生效？**
本模块自动装配没有类级开关，入口是 `AutoConfiguration.imports` 里的 3 个类；`AccountAutoConfiguration` 的 `@ComponentScan` 是类白名单（`useDefaultFilters=false` + `ASSIGNABLE_TYPE` 点名），白名单漏登记的类不会成为 Bean，宿主典型报错是启动期 `Parameter 0 ... could not be found`。已知例外：`ChannelHealthLogCleaner`（`@ConditionalOnProperty(plugin.account.channel-health-log.cleaner-enable, matchIfMissing=true)`）当前未列入白名单，宿主默认不装配；如需启用，请在宿主侧 `@ComponentScan` 补扫 `com.chua.starter.account.schedule`。

**Q2：本模块占用端口吗？定时任务默认会跑吗？**
不占用任何端口，所有能力随宿主服务端口暴露。定时任务默认全部不跑：`SmsDirectoryPoller` 与 `MailNewMessagePoller` 都要显式打开开关（且后者需 socket-starter）；`ChannelHealthLogCleaner` 的属性开关虽然缺省为开（`matchIfMissing=true`），但它未列入 `AccountAutoConfiguration` 的 `@ComponentScan` 白名单，宿主默认不装配，所以也不会跑（要跑见 Q1 的白名单 / 补扫方式）。启动后可用 `GET /service-info` 查看模块开关与端点汇总。

**Q3：与 Spring Boot 4 的兼容性？**
本模块用 `@AutoConfiguration` + `AutoConfiguration.imports` 注册，**没有 `spring.factories`**（Boot 3 起自动配置注册方式迁移，Boot 4 沿用 imports 文件）；持久层用 `mybatis-plus-spring-boot4-starter`，API 走 `jakarta.*`。宿主若还停留在 Boot 3 之前的版本，无法使用本模块。

**Q4：凭据安全怎么保证？`account.security.secret-key` 不配会怎样？**
不配时 Secret / Cookie / 令牌明文落库并打启动告警（兼容既有部署）；配置后经 `AccountSecretCodec`（AES-GCM）加密，密文带 `enc:` 前缀，读接口只回 `hasSecret` / `hasToken` 等布尔位。账号数据按 `owner` 归属隔离，跨用户写会被拒绝；渠道连接同理（`sys_account_channel_connection_user_id` 隔离 + 索引）。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 类级无开关（`AccountAutoConfiguration` 白名单扫描无条件装配，见 Q1）；仅定时任务两键 `plugin.account.sms-directory.enable` / `plugin.account.mail-notify.enable`（`havingValue="true"` 无 matchIfMissing，缺省关、白名单外另需补扫 `ChannelHealthLogCleaner` 的 `cleaner-enable` matchIfMissing 键），详见下开关表 |
| HTTP 端点 | 支持 | 账号/AK-SK/AppKey/渠道面（见 §3 端点表） |
| SPI 提供 | 支持 | `@Spi` 注解登记（渠道别名等，见 §8），索引文件按接口全名登记 |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无类级总开关） | `AccountAutoConfiguration` 三类经 imports 无条件登记 + 白名单组件扫描（漏登记即不装配，见 Q1） | 随宿主装配生效 |
| `plugin.account.sms-directory.enable` | `@ConditionalOnProperty(prefix="plugin.account.sms-directory", name="enable", havingValue="true")`（`SmsDirectoryPoller`，无 matchIfMissing；开关在 account 前缀下而非 message 的 `plugin.message.*`） | 关闭（短信目录轮询不跑） |
| `plugin.account.mail-notify.enable` | `@ConditionalOnProperty(prefix="plugin.account.mail-notify", name="enable", havingValue="true")`（`MailNewMessagePoller`，无 matchIfMissing；另需 socket-starter 推送通道） | 关闭（邮件新消息轮询不跑） |
| `plugin.account.channel-health-log.cleaner-enable` | `@ConditionalOnProperty(prefix="plugin.account.channel-health-log", name="cleaner-enable", havingValue="true", matchIfMissing=true)`（`ChannelHealthLogCleaner`，但当前未列入白名单扫描，结果仍不装配，见 Q1） | 名义开启、实际不装配（需宿主补扫才生效） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["account"]
  CUR --> DOWN0["ai"]
  CUR --> DOWN1["eduai"]
  CUR --> DOWN2["message"]
  CUR --> DOWN3["system"]
  CUR --> DOWN4["oauth（壳）"]
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：`spring-api-support-common-ai-starter`、`spring-api-support-common-eduai-starter`、`spring-api-support-common-message-starter`、`spring-api-support-common-system-starter`、`spring-api-support-oauth-starter`
- **外部基础 starter（编译期）**：`spring-support-common-starter`、`spring-support-datasearch-starter`、`spring-support-email-starter`、`spring-support-mybatis-starter`、`spring-support-socket-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

