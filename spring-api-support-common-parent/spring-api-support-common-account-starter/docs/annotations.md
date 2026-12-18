# spring-api-support-common-account-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Spi` | 4 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/AccountKindCatalog.java:22`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/creditcard/TempCreditCardKindProvider.java:28`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/spi/AccountKindProvider.java:16` |
| `@RestController` | 9 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountAkSkController.java:30`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountAppKeyController.java:38`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountController.java:47` |
| `@AutoConfiguration` | 2 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountAutoConfiguration.java:60`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountCredentialCacheConfiguration.java:19` |
| `@Component` | 4 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/event/AccountRealtimeEventListener.java:21`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/mailbox/MailboxAccountSelectionAdapter.java:20`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/mailbox/MailboxCredentialResolverAdapter.java:29` |
| `@Service` | 10 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/event/AccountEventSseService.java:39`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/event/CredentialRealtimeService.java:44`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/mapper/ManageAccountMapper.java:13` |
| `@Mapper` | 8 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/mapper/ManageAccountMapper.java:21`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/mapper/SysAccountAkSkMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/mapper/SysAccountAppKeyMapper.java:13` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountAutoConfiguration.java:103` |
| `@ComponentScan` | 2 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountAutoConfiguration.java:61` |
| `@Permission` | 3 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/support/AccountApiCredentialFilter.java:119` |
| `@TokenForIgnore` | 2 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountOpenApiProbeController.java:26`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/support/AccountApiCredentialFilter.java:35` |
| `@EventListener` | 1 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/event/AccountRealtimeEventListener.java:32` |
| `@Transactional` | 24 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/service/impl/ManageAccountServiceImpl.java:191`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/service/impl/SysAccountAkSkServiceImpl.java:118`<br>`spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/service/impl/SysAccountAppKeyServiceImpl.java:116` |
| `@ConditionalOnClass` | 1 | `spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountCredentialCacheConfiguration.java:21` |

## 使用流程（按注解）

### `@Spi` 扩展点

1. 实现接口并在类上加 `@Spi("别名")`。
2. 在 `src/main/resources/META-INF/extensions/<接口全限定名>` 登记：`别名=实现类FQN`（或裸 FQN）。
3. 消费方用 `ServiceProvider.of(接口).getExtension("别名")` 取用；有构造参数时用 `getNewExtension("别名", args...)`。
4. 未登记索引的实现不会被发现（同包实现可被同包扫描发现）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
