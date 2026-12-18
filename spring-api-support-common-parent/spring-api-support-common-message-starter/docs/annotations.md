# spring-api-support-common-message-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Spi` | 10 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mail/EmailKindProvider.java:23`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mail/impl/EmailAccountVerifier.java:43`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/phone/PhoneInboxProvider.java:30` |
| `@ConfigurationProperties` | 1 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/configuration/MessageTrackProperties.java:26` |
| `@RestController` | 6 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/controller/SysMessageController.java:61`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mail/SmsTemplateSyncController.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/phone/TempPhoneController.java:38` |
| `@AutoConfiguration` | 3 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/configuration/MessageAutoConfiguration.java:27`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/socket/AccountSocketAutoConfiguration.java:25`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/support/configuration/TemplateAutoConfiguration.java:23` |
| `@Component` | 8 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/schedule/MailNewMessagePoller.java:46`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/schedule/SmsDirectoryPoller.java:53`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/sendlog/MailboxSendLogSinkAdapter.java:19` |
| `@Service` | 8 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mail/SmsTemplateSyncService.java:39`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/phone/TempPhonePoolService.java:39`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/phone/TempPhoneService.java:35` |
| `@Mapper` | 10 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mapper/SysMessageLogMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mapper/SysMessageProviderMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mapper/SysMessageRecipientMapper.java:15` |
| `@MapperScan` | 2 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/configuration/MessageAutoConfiguration.java:28`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/support/configuration/TemplateAutoConfiguration.java:30` |
| `@ComponentScan` | 2 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/configuration/MessageAutoConfiguration.java:35`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/support/configuration/TemplateAutoConfiguration.java:24` |
| `@Scheduled` | 2 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/schedule/MailNewMessagePoller.java:105`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/schedule/SmsDirectoryPoller.java:100` |
| `@Permission` | 20 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/controller/SysMessageController.java:75`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/MessageTemplateController.java:48` |
| `@Transactional` | 20 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/controller/SysMessageController.java:177`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/service/impl/SysMessageStationServiceImpl.java:86`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/MessageTemplateService.java:153` |
| `@ConditionalOnProperty` | 6 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/schedule/MailNewMessagePoller.java:48`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/schedule/SmsDirectoryPoller.java:45` |
| `@ConditionalOnClass` | 2 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/configuration/MessageAutoConfiguration.java:78`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/socket/AccountSocketAutoConfiguration.java:26` |
| `@ConditionalOnMissingBean` | 2 | `spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/socket/AccountSocketAutoConfiguration.java:36`<br>`spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/support/configuration/TemplateAutoConfiguration.java:49` |

## 使用流程（按注解）

### `@Spi` 扩展点

1. 实现接口并在类上加 `@Spi("别名")`。
2. 在 `src/main/resources/META-INF/extensions/<接口全限定名>` 登记：`别名=实现类FQN`（或裸 FQN）。
3. 消费方用 `ServiceProvider.of(接口).getExtension("别名")` 取用；有构造参数时用 `getNewExtension("别名", args...)`。
4. 未登记索引的实现不会被发现（同包实现可被同包扫描发现）。

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
