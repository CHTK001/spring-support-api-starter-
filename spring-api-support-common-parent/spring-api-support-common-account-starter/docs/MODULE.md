模块：spring-api-support-common-account-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter｜构建：pom.xml｜最后更新：2026-12-23

## 1. 模块说明

- 一句话定位：Spring Support框架账号凭据模块，提供账号密码、AK/SK、AppKey与Cookie管理（spring-api-support-common-account-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 2 条（com.chua.starter.account.configuration.AccountAutoConfiguration、com.chua.starter.account.configuration.AccountCredentialCacheConfiguration）；SPI 索引 META-INF/extensions 提供 3 个接口、5 条实现登记（其余渠道类主索引在 ai/email 两模块，见 §3 行注）
- 协作契约：提供 SPI：AccountInboxProvider（手机两实现）、AccountKindProvider（两实现）、AccountVerifier（一实现）；渠道类 SPI 主索引在 ai 模块、邮箱类在 email 模块（§3 逐行标注所在模块）；消费 SPI：com.chua.common.support.mock.MockString、com.chua.starter.account.spi.AccountKindProvider、com.chua.starter.account.spi.AccountVerifier
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 AccountAkSkController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountAkSkController.java；端点 /{akSkId}、/{akSkId}/reset-call-count、/{akSkId}/rotate 等 4 项 |
| 控制器 AccountAppKeyController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountAppKeyController.java；端点 /{appKeyId}、/{appKeyId}/reset-call-count、/{appKeyId}/rotate 等 4 项 |
| 控制器 AccountController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountController.java；端点 /{accountId}、/{accountId}/secret/collect、/{accountId}/verify 等 8 项 |
| 控制器 AccountCookieController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountCookieController.java；端点 /{cookieId}、/api/accounts/cookies |
| 控制器 AccountCreditConfigController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountCreditConfigController.java；端点 /{providerId}、/api/accounts/credit-configs、/kinds 等 4 项 |
| 控制器 AccountEventController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/event/AccountEventController.java；端点 /api/accounts/events |
| 控制器 AccountMockDraftController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountMockDraftController.java；端点 /api/accounts/mock-draft |
| 控制器 AccountOpenApiProbeController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountOpenApiProbeController.java；端点 /api/open、/probe |
| 控制器 AccountSecretController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountSecretController.java；端点 /{secretId}、/api/accounts/secrets |
| AppKey 凭据类型（项目 key / AI key）与 AI baseUrl | 支持 | `SysAccountAppKey` 新增 `purpose`（`sys_account_app_key_purpose`，PROJECT/AI，默认 PROJECT）与 `baseUrl`（`sys_account_app_key_base_url`）；`SysAccountAppKeyServiceImpl` 的 `normalizePurpose`/`normalizeBaseUrl` 在 create/update 校验：AI 必填 http(s) baseUrl、PROJECT 恒 null、update 时 null=不改；只保存凭据字段，不探测模型/余额/价格；DDL 在 `V1.0__init_all_account.sql` 两处建表 + 存量 ALTER；API e2e 10/10（`temp/mailbox-accept/apikey-purpose-e2e.mjs`），194 部署后回读通过 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.common.support.ai.chat.ChatClient | free-channel | com.chua.starter.ai.support.channel.free.FreeChannelChatClient | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（同别名登记）；account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215 |
| com.chua.common.support.ai.image.ImageClient | free-channel | com.chua.starter.ai.support.channel.free.FreeChannelImageClient | spring-api-support-common-ai-starter | 未实测 | 同上（ai 主索引） |
| com.chua.common.support.ai.video.VideoClient | free-channel | com.chua.starter.ai.support.channel.free.FreeChannelVideoClient | spring-api-support-common-ai-starter | 未实测 | 同上（ai 主索引） |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.email.support.mail.impl.EmailInboxProvider | spring-support-email-starter | 未实测 | 主索引在 email 模块（接口 FQN com.chua.starter.email.support.mail.AccountInboxProvider）；account 索引已收窄为手机两条（见下） |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.email.support.mail.impl.EmailPop3InboxProvider | spring-support-email-starter | 未实测 | 同上（email 主索引） |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.email.support.mail.impl.GuerrillaMailInboxProvider | spring-support-email-starter | 未实测 | 同上（email 主索引） |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.email.support.mail.impl.TempMailInboxProvider | spring-support-email-starter | 未实测 | 同上（email 主索引） |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.email.support.mail.impl.TempMailIoInboxProvider | spring-support-email-starter | 未实测 | 同上（email 主索引） |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.message.support.phone.PhoneInboxProvider | spring-api-support-common-message-starter | 支持 | 本模块索引登记（2026-12-15 已修正 FQN）；message 模块源码含实现类 |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.message.support.phone.TempPhoneInboxProvider | spring-api-support-common-message-starter | 支持 | 本模块索引登记（2026-12-15 已修正 FQN）；message 模块源码含实现类 |
| com.chua.starter.account.spi.AccountKindProvider | credit-card | com.chua.starter.account.creditcard.TempCreditCardKindProvider | spring-api-support-common-account-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountKindProvider | api-key | com.chua.starter.ai.support.channel.spi.impl.ApiKeyKindProvider | spring-api-support-common-ai-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountVerifier | - | com.chua.starter.message.support.mail.impl.EmailAccountVerifier | spring-api-support-common-message-starter | 支持 | 本模块索引登记（2026-12-15 已修正 FQN）；message 模块源码含实现类 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.ai.support.channel.spi.impl.CcSwitchConfigImportParser | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215） |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.ai.support.channel.spi.impl.ClaudeSettingsConfigImportParser | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215） |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.ai.support.channel.spi.impl.CodexCliConfigImportParser | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215） |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.ai.support.channel.spi.impl.CursorConfigImportParser | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215） |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.ai.support.channel.spi.impl.EnvConfigImportParser | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215） |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.ai.support.channel.spi.impl.GeminiCliConfigImportParser | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215） |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.ai.support.channel.spi.impl.MagpieConfigImportParser | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215） |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.ai.support.channel.spi.impl.OpencodeConfigImportParser | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删，备份 temp/account-spi-dup-backup-20261215） |
| com.chua.starter.account.spi.ChatChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.CustomChatChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.ChatChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.DuckDuckGoChatChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.ChatChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.PollinationsChatChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.ImageChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.DuckDuckGoImageChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.ImageChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.PollinationsImageChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.Model3DChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.ForgeModel3DChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.Model3DChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.ThreeWsModel3DChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.VideoChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.DoubaoVideoChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.VideoChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.QwenVideoChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.account.spi.VideoChannelProvider | - | com.chua.starter.ai.support.channel.spi.impl.ViduVideoChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.AccountChannelAuthManager | - | com.chua.starter.ai.support.channel.magpie.MagpieAccountChannelAuthManager | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.ChannelUpstreamAdmin | - | com.chua.starter.ai.support.channel.magpie.MagpieUpstreamAdmin | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.ChannelUpstreamCodec | - | com.chua.starter.ai.support.channel.magpie.MagpieProviderCodec | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.ChannelUpstreamProvider | - | com.chua.starter.ai.support.channel.magpie.MagpieDbCreditProvider | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.ChannelUpstreamProvider | - | com.chua.starter.ai.support.channel.magpie.MagpieUpstreamProvider | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.KeylessChatChannel | - | com.chua.starter.ai.support.channel.spi.impl.CustomChatChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.KeylessChatChannel | - | com.chua.starter.ai.support.channel.spi.impl.DuckDuckGoChatChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.KeylessChatChannel | - | com.chua.starter.ai.support.channel.spi.impl.PollinationsChatChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.KeylessMediaChannel | - | com.chua.starter.ai.support.channel.spi.impl.DoubaoVideoChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.KeylessMediaChannel | - | com.chua.starter.ai.support.channel.spi.impl.DuckDuckGoImageChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.KeylessMediaChannel | - | com.chua.starter.ai.support.channel.spi.impl.PollinationsImageChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.starter.common.support.channel.KeylessMediaChannel | - | com.chua.starter.ai.support.channel.spi.impl.QwenVideoChannel | spring-api-support-common-ai-starter | 未实测 | 主索引在 ai 模块（account 旧重复登记 2026-12-15 已删） |
| com.chua.common.support.mock.MockString | - | -（消费） | spring-api-support-common-account-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountMockDraftController.java |
| com.chua.starter.account.spi.AccountKindProvider | - | -（消费） | spring-api-support-common-account-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/AccountKindCatalog.java |
| com.chua.starter.account.spi.AccountVerifier | - | -（消费） | spring-api-support-common-account-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/service/impl/ManageAccountServiceImpl.java |

## 4. 任务：已完成

- ~~全仓 `Class.forName` 收口到 `ReflectUtils`~~（2026-12-17，证据：本模块 4 处改为 `ReflectUtils.loadClass(...)`（`AccountUserContext` 的 `sessionRoles` / `sessionUserId` 各 2 处），保留 `ClassNotFoundException` 语义；`mvn -o -q compile -Dmaven.test.skip=true` EXIT=0；BOM=0/严格 UTF-8/U+FFFD=0）

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（无类级总开关 + 定时任务两键无 matchIfMissing、cleaner 名义开启但白名单外不装配）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）
- ~~SPI 悬空索引对账：删 account 14 份旧包名重复登记、收窄手机/校验两索引到 message 真实 FQN~~（2026-12-15，证据：ai/email/message 三处主索引逐行核对；备份 temp/account-spi-dup-backup-20261215；残留旧 FQN 行数 STALE=0）

- ~~纯凭据接入方身份域（TEAM）写入~~（2026-12-17，证据：`AccountApiCredentialFilter` 在 AK/SK 验签与 AppKey 校验通过后写 `PrincipalContext(TEAM, owner, "aksk"|"appkey")`，供 `@Permission(scope = TEAM)` 判定；无登录态、不建会话/不签发令牌；`mvn -o -q compile -pl …common-account-starter` EXIT=0；194 注入 account jar（135→135 条目、SHA_BAD=0、备份 `.bak-scope-20261217-101402`））
- ~~补齐丢失的登录账号源码~~（2026-12-17，证据：`spring-support-api-starter` 全仓 `clean install` 28 模块 BUILD SUCCESS。补回 `SysLoginAccount` / `SysLoginAccountThirdParty` / 两个 Mapper / `SysLoginAccountService(Impl)`，列名对齐 `V1.0__init_all_account.sql`；`matches()` 用 `DigestUtils.md5Hex(口令 + 盐)`，因 `com.chua.starter.common.support.security.PasswordUtils` 已迁出为 system 的 `com.chua.starter.system.util.PasswordUtils`，account 不得反向依赖 system）

- ~~AppKey JWT 鉴权（签名密钥存 KvEngine，不建表）~~（2026-12-17，证据：`AppKeyJwtCodec`（HS256、拒绝 alg=none、exp/nbf/iss/aud）+ `AppKeyJwtService`（密钥键 `account:appkey:jwt:secret:<appKey>`；`POST /api/accounts/app-keys/{id}/jwt` 签发；`AccountApiCredentialFilter` 支持 `Authorization: Bearer <jwt>` 并按 AppKey 追停用/过期/IP/调用上限）；`AppKeyJwtCodecTest` 5/5，`mvn -o test -pl …common-account-starter` BUILD SUCCESS；无新增表/列）
- ~~AppKey 凭据类型（项目 key / AI key）与 AI baseUrl~~（2026-12-23，证据：`SysAccountAppKey` 加 `purpose`/`baseUrl` 映射；`SysAccountAppKeyServiceImpl.create/update` 加归一与校验（AI 必填 http(s) baseUrl、PROJECT 恒 null、update null=不改）；`V1.0__init_all_account.sql` 两处建表与存量 ALTER 同步加列；提交 `dcf66b53d`；`mvn -o compile` EXIT=0；API e2e 10/10（`temp/mailbox-accept/apikey-purpose-e2e.json`）；194 部署后 `GET /api/accounts/app-keys` 回读 `purpose/baseUrl` 通过；未做上游模型/余额/价格探测）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：AccountAkSkController、AccountAppKeyController、AccountController、AccountCookieController、AccountCreditConfigController、AccountMockDraftController、EmailInboxProvider、EmailPop3InboxProvider、FreeChannelChatClient、FreeChannelImageClient 等 12 项
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 5 个内部模块
- 易踩坑：索引文件名必须等于接口当前 FQN；渠道类实现已在 ai 模块（接口包 `com.chua.starter.ai.support.channel.spi.*`），邮箱类在 email-starter（接口包 `com.chua.starter.email.support.mail.*`），在本模块按旧 `account.*` 包名登记恒悬空（Class.forName 静默跳过）——新增登记先 grep 实现类真实包。
- 最近一次大任务结论：2026-12-23 AppKey 增加凭据类型（PROJECT/AI）与 AI baseUrl 字段，只做凭据存储与格式校验，不做上游探测；源码提交 `dcf66b53d`，194 已部署（`D:\monitor\upgrade-20261202\lib` 新 account jar，8082 重启后健康）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
