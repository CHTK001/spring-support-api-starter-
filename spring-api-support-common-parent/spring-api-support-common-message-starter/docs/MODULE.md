模块：spring-api-support-common-message-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter｜构建：pom.xml｜最后更新：2026-12-18

## 1. 模块说明

- 一句话定位：Spring Support框架消息推送模块，提供消息提供商、消息模板管理及统一消息推送功能（spring-api-support-common-message-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 3 条（com.chua.starter.message.support.configuration.MessageAutoConfiguration、com.chua.starter.message.support.template.support.configuration.TemplateAutoConfiguration、com.chua.starter.message.support.socket.AccountSocketAutoConfiguration）；SPI 索引 META-INF/extensions 提供 4 个接口、11 条实现登记
- 协作契约：提供 SPI：com.chua.common.support.task.message.MessagePush、com.chua.starter.account.spi.AccountKindProvider、com.chua.starter.account.spi.AccountVerifier、com.chua.starter.email.support.mail.AccountInboxProvider；消费 SPI：com.chua.common.support.task.message.MessagePush
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 MessageTemplateController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/MessageTemplateController.java；端点 /{templateId}、/{templateId}/default、/api/channels/templates 等 5 项 |
| 控制器 SendLogController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/sendlog/SendLogController.java；端点 /api/accounts/send-logs |
| 控制器 SmsTemplateSyncController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mail/SmsTemplateSyncController.java；端点 /{accountId}/sms/templates/sync、/api/accounts |
| 控制器 SysMessageController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/controller/SysMessageController.java；端点 /channel/list、/log/clean、/log/page 等 21 项 |
| 控制器 TemplateController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/support/controller/TemplateController.java；端点 /{id}、/{id}/designer、/{id}/detail 等 16 项 |
| 控制器 TempPhoneController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/phone/TempPhoneController.java；端点 /{accountId}、/api/accounts/temp-phone、/providers |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.common.support.task.message.MessagePush | dispatcher | com.chua.starter.message.support.push.DispatcherMessagePush | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.common.support.task.message.MessagePush 索引登记；本模块源码含实现类 |
| com.chua.common.support.task.message.MessagePush | socket（消费） | com.chua.socket.support.push.SocketBeanMessagePush | spring-support-socket-starter | 支持 | 本模块只消费渠道结果；实现迁入 socket-starter 的 socket-bean 适配（2026-12-15），索引在本模块已摘除 socket 行 |
| com.chua.common.support.task.message.MessagePush | station | com.chua.starter.message.support.push.StationMessagePush | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.common.support.task.message.MessagePush 索引登记；本模块源码含实现类 |
| com.chua.common.support.task.message.MessagePush | hook | com.chua.starter.message.support.push.WebhookMessagePush | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.common.support.task.message.MessagePush 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountKindProvider | email | com.chua.starter.message.support.mail.EmailKindProvider | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountKindProvider | phone | com.chua.starter.message.support.phone.PhoneKindProvider | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountKindProvider | sms | com.chua.starter.message.support.phone.SmsKindProvider | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountKindProvider | temp-phone | com.chua.starter.message.support.phone.TempPhoneKindProvider | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.account.spi.AccountVerifier | email-imap-verify | com.chua.starter.message.support.mail.impl.EmailAccountVerifier | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.starter.account.spi.AccountVerifier 索引登记；本模块源码含实现类 |
| com.chua.starter.email.support.mail.AccountInboxProvider | phone | com.chua.starter.message.support.phone.PhoneInboxProvider | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.starter.email.support.mail.AccountInboxProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.email.support.mail.AccountInboxProvider | temp-phone | com.chua.starter.message.support.phone.TempPhoneInboxProvider | spring-api-support-common-message-starter | 支持 | META-INF/extensions/com.chua.starter.email.support.mail.AccountInboxProvider 索引登记；本模块源码含实现类 |
| com.chua.common.support.task.message.MessagePush | - | -（消费） | spring-api-support-common-message-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/service/impl/SysMessageServiceImpl.java |

## 4. 任务：已完成


- ~~新邮件 Socket 推送改账号级开关~~（2026-12-21，证据：`MailNewMessagePoller` 轮询总开关 `plugin.account.mail-notify.enable` 缺省开启（`matchIfMissing=true`）；Socket 推送读账号 `config.notifySocket`（默认关），仅开启才经 `SocketNewMailPublisher`（`SocketSessionTemplate.broadcast("message", …)`）推送，SSE 不受影响；提交 `3142dc1ca`。前端账号表单新增「Socket 推送」开关（`02c882de4`）。**已部署 194 并浏览器验收 PASS**：core common-message jar 换入 `D:\monitor\upgrade-20261202\lib`（SHA 校验一致、新 PID 晚于替换），真实浏览器编辑 163 账号 → 高级配置 → 两开关默认关 → 点击后 `aria-checked=true` → 保存 ACC_SAVE 200 → 回读 `config.notifySocket=true` 持久化 → 验后还原关闭。`mvn -o -q package` EXIT=0、前端定向 vue-tsc 0 错误、截图 `120-账号-Socket推送开关.png`）
- ~~新增签到/打卡成功通知模板与 station 渠道~~（2026-12-17，证据：`db/init/V1.0__initdata_all_message.sql`（V2.4 版本：把签到/打卡模板与 station 渠道并入 initdata，存量库才会重跑） 追加 `sys_message_provider('station','站内事件通知','STATION','station')` 与两条模板 `SIGNIN_SUCCESS`（`{{points}}/{{streak}}/{{totalPoints}}`）、`ATTENDANCE_CHECKIN_SUCCESS`（`{{slotNo}}/{{date}}`），均 `INSERT IGNORE`（`uk_provider_code` / `uk_template_channel_code` 去重），可用 `POST /v2/message/send/by-code` 按 `target=userId` 发送；SQL 仅入库未在库执行；BOM=0/UTF8/U+FFFD=0）

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（短信目录/邮件轮询两键无 matchIfMissing 且后者需 socket）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）
- ~~短信通道收敛后的发送口径对齐~~（2026-12-17，证据：`sendContent` 对 SMS 改走账号侧 `smsPush` 并渲染占位符、EMAIL 返回可读原因；`syncTemplate` 对 SMS 返回「模板由运营商控制台维护」；`mvn -o -q compile`（影子编译）EXIT=0；渠道目录经 sms-starter 去重后只返回 `SMS`）
- ~~短信两种发送方式与占位符~~（2026-12-17，证据：`SmsMessagePush` 支持模板 ID / 自有内容，`MessageTemplateRenderer` 统一 `${}`/`{{}}`；邮箱工作台与消息模板发送弹窗均加发送方式切换）

## 5. 任务：进行中

- Formatter 缓存 locale 保持（2026-12-22）：指定 formatter 调用已完成 locale 保持修正，编译/编码已通过；部分长文件全文审阅输出曾截断，完整人工审阅状态见 `D:/ch/project/temp/efficiency-api-review.json`，运行态未实测。

- 三仓全生产源码逐文件效率复核（2026-12-22）：内置消息时间格式器已缓存；待统一台账和编码复核。

- ~~socket 渠道实现迁出：`SocketMessagePush` 移入 spring-support-socket-starter 的 `socket-bean`，本模块索引只留 station/dispatcher/hook~~（2026-12-15，证据：clean compile EXIT=0、18170 渠道列表含 SOCKET-BEAN，提交 `5a16ca263`）

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：DispatcherMessagePush、EmailKindProvider、MessageTemplateController、SendLogController、SmsKindProvider、SmsTemplateSyncController、StationMessagePush、SysMessageController、TemplateController 等 12 项（socket 渠道实现已迁出至 socket-starter 的 SocketBeanMessagePush）
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 8 个内部模块
- **短信两种方式、邮件只走模板**：`sendContent` 的 SMS 走 `MailboxService.smsPush(...)`（凭据在账号侧）并渲染 `${var}` / `{{var}}` 占位符；EMAIL 返回可读原因。`MailboxSendRequest.mode=template|content`。短信模板没有可枚举来源，`/v2/message/template/sync` 对 SMS 恒为 0，模板与运营商模板码（`sysMessageExternalCode`）由控制台维护后手工录入（前端模板表单/列表已支持）。
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
