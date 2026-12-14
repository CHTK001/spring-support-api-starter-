模块：spring-api-support-common-account-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：Spring Support框架账号凭据模块，提供账号密码、AK/SK、AppKey与Cookie管理（spring-api-support-common-account-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 2 条（com.chua.starter.account.configuration.AccountAutoConfiguration、com.chua.starter.account.configuration.AccountCredentialCacheConfiguration）；SPI 索引 META-INF/extensions 提供 17 个接口、43 条实现登记
- 协作契约：提供 SPI：com.chua.common.support.ai.chat.ChatClient、com.chua.common.support.ai.image.ImageClient、com.chua.common.support.ai.video.VideoClient、com.chua.starter.account.spi.AccountInboxProvider、com.chua.starter.account.spi.AccountKindProvider、com.chua.starter.account.spi.AccountVerifier、com.chua.starter.account.spi.ChannelConfigImportParser、com.chua.starter.account.spi.ChatChannelProvider 等 17 项；消费 SPI：com.chua.common.support.mock.MockString、com.chua.starter.account.spi.AccountKindProvider、com.chua.starter.account.spi.AccountVerifier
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

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.common.support.ai.chat.ChatClient | free-channel | com.chua.starter.account.channel.free.FreeChannelChatClient | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.common.support.ai.chat.ChatClient 索引登记；本模块未找到实现类文件 |
| com.chua.common.support.ai.image.ImageClient | free-channel | com.chua.starter.account.channel.free.FreeChannelImageClient | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.common.support.ai.image.ImageClient 索引登记；本模块未找到实现类文件 |
| com.chua.common.support.ai.video.VideoClient | free-channel | com.chua.starter.account.channel.free.FreeChannelVideoClient | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.common.support.ai.video.VideoClient 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.account.mail.impl.EmailInboxProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.AccountInboxProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.account.mail.impl.EmailPop3InboxProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.AccountInboxProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.account.mail.impl.GuerrillaMailInboxProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.AccountInboxProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.account.mail.impl.TempMailInboxProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.AccountInboxProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.account.mail.impl.TempMailIoInboxProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.AccountInboxProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.account.phone.PhoneInboxProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.AccountInboxProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.AccountInboxProvider | - | com.chua.starter.account.phone.TempPhoneInboxProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.AccountInboxProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.AccountKindProvider | credit-card | com.chua.starter.account.creditcard.TempCreditCardKindProvider | spring-api-support-common-account-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountKindProvider | api-key | com.chua.starter.account.spi.impl.ApiKeyKindProvider | spring-api-support-common-account-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountVerifier | - | com.chua.starter.account.mail.impl.EmailAccountVerifier | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.AccountVerifier 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.account.spi.impl.CcSwitchConfigImportParser | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChannelConfigImportParser 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.account.spi.impl.ClaudeSettingsConfigImportParser | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChannelConfigImportParser 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.account.spi.impl.CodexCliConfigImportParser | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChannelConfigImportParser 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.account.spi.impl.CursorConfigImportParser | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChannelConfigImportParser 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.account.spi.impl.EnvConfigImportParser | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChannelConfigImportParser 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.account.spi.impl.GeminiCliConfigImportParser | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChannelConfigImportParser 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.account.spi.impl.MagpieConfigImportParser | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChannelConfigImportParser 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChannelConfigImportParser | - | com.chua.starter.account.spi.impl.OpencodeConfigImportParser | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChannelConfigImportParser 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChatChannelProvider | - | com.chua.starter.account.spi.impl.CustomChatChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChatChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChatChannelProvider | - | com.chua.starter.account.spi.impl.DuckDuckGoChatChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChatChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ChatChannelProvider | - | com.chua.starter.account.spi.impl.PollinationsChatChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ChatChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ImageChannelProvider | - | com.chua.starter.account.spi.impl.DuckDuckGoImageChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ImageChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.ImageChannelProvider | - | com.chua.starter.account.spi.impl.PollinationsImageChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.ImageChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.Model3DChannelProvider | - | com.chua.starter.account.spi.impl.ForgeModel3DChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.Model3DChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.Model3DChannelProvider | - | com.chua.starter.account.spi.impl.ThreeWsModel3DChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.Model3DChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.VideoChannelProvider | - | com.chua.starter.account.spi.impl.DoubaoVideoChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.VideoChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.VideoChannelProvider | - | com.chua.starter.account.spi.impl.QwenVideoChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.VideoChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.account.spi.VideoChannelProvider | - | com.chua.starter.account.spi.impl.ViduVideoChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.account.spi.VideoChannelProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.AccountChannelAuthManager | - | com.chua.starter.account.channel.magpie.MagpieAccountChannelAuthManager | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.AccountChannelAuthManager 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.ChannelUpstreamAdmin | - | com.chua.starter.account.channel.magpie.MagpieUpstreamAdmin | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.ChannelUpstreamAdmin 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.ChannelUpstreamCodec | - | com.chua.starter.account.channel.magpie.MagpieProviderCodec | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.ChannelUpstreamCodec 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.ChannelUpstreamProvider | - | com.chua.starter.account.channel.magpie.MagpieDbCreditProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.ChannelUpstreamProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.ChannelUpstreamProvider | - | com.chua.starter.account.channel.magpie.MagpieUpstreamProvider | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.ChannelUpstreamProvider 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.KeylessChatChannel | - | com.chua.starter.account.spi.impl.CustomChatChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.KeylessChatChannel 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.KeylessChatChannel | - | com.chua.starter.account.spi.impl.DuckDuckGoChatChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.KeylessChatChannel 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.KeylessChatChannel | - | com.chua.starter.account.spi.impl.PollinationsChatChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.KeylessChatChannel 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.KeylessMediaChannel | - | com.chua.starter.account.spi.impl.DoubaoVideoChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.KeylessMediaChannel 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.KeylessMediaChannel | - | com.chua.starter.account.spi.impl.DuckDuckGoImageChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.KeylessMediaChannel 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.KeylessMediaChannel | - | com.chua.starter.account.spi.impl.PollinationsImageChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.KeylessMediaChannel 索引登记；本模块未找到实现类文件 |
| com.chua.starter.common.support.channel.KeylessMediaChannel | - | com.chua.starter.account.spi.impl.QwenVideoChannel | spring-api-support-common-account-starter | 未实测 | META-INF/extensions/com.chua.starter.common.support.channel.KeylessMediaChannel 索引登记；本模块未找到实现类文件 |
| com.chua.common.support.mock.MockString | - | -（消费） | spring-api-support-common-account-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountMockDraftController.java |
| com.chua.starter.account.spi.AccountKindProvider | - | -（消费） | spring-api-support-common-account-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/AccountKindCatalog.java |
| com.chua.starter.account.spi.AccountVerifier | - | -（消费） | spring-api-support-common-account-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/service/impl/ManageAccountServiceImpl.java |

## 4. 任务：已完成

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：AccountAkSkController、AccountAppKeyController、AccountController、AccountCookieController、AccountCreditConfigController、AccountMockDraftController、EmailInboxProvider、EmailPop3InboxProvider、FreeChannelChatClient、FreeChannelImageClient 等 12 项
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 5 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
