# spring-api-support-common-system-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Spi` | 17 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/handler/DefaultLoginHandler.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/handler/TenantLoginHandler.java:11`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/handler/WeixinMiniLoginHandler.java:41` |
| `@ConfigurationProperties` | 6 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/EduAuthDataSourceConfiguration.java:75`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/properties/HeaderPolicyProperties.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/properties/StepUpProperties.java:23` |
| `@RestController` | 33 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/annotations/Menu.java:22`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/CacheController.java:43`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/CaptchaController.java:31` |
| `@Configuration` | 10 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/AsyncConfiguration.java:22`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/CaptchaCodeStoreConfiguration.java:28`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/DefaultCacheManagerConfiguration.java:27` |
| `@Component` | 49 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/ApiRouteStartupInitializer.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/CodecKeylogSettingInitializer.java:36`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/CodecSniffSettingInitializer.java:29` |
| `@Service` | 54 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/async/MessageLogAsyncWriter.java:26`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/async/SmsLogAsyncWriter.java:23`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/login/DingtalkLoginService.java:25` |
| `@Mapper` | 33 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/mapper/SysAccountMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/mapper/SysAnnouncementReadMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/mapper/SysAppIdMapper.java:14` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/SystemAutoConfiguration.java:46` |
| `@ComponentScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/SystemAutoConfiguration.java:37` |
| `@Scheduled` | 1 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/task/DynamicScheduleRegistry.java:28` |
| `@Permission` | 104 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/CacheController.java:103`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SecondFactorController.java:69`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysCacheController.java:42` |
| `@TokenForIgnore` | 4 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/CaptchaController.java:54`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/LoginController.java:118`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SecondFactorController.java:47` |
| `@EventListener` | 4 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/ApiRouteStartupInitializer.java:56`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/listener/BotSniffLogListener.java:66`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/listener/HotReloadChangedListener.java:35` |
| `@Transactional` | 56 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysDeptController.java:82`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysErrorLogController.java:139`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMenuController.java:130` |
| `@Aspect` | 1 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/support/debounce/DebounceAspect.java:30` |
| `@ConditionalOnProperty` | 5 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/EduAuthDataSourceConfiguration.java:51`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/FeedbackMenuInitializer.java:35`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/UserAgreementSettingInitializer.java:29` |
| `@ConditionalOnMissingBean` | 3 | `spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/DefaultCacheManagerConfiguration.java:36`<br>`spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/EduAuthDataSourceConfiguration.java:38` |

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
