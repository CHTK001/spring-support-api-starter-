# spring-api-support-common-service-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@ConfigurationProperties` | 3 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/properties/FileSystemProperties.java:11`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/properties/SysFileUploadProperties.java:17`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/ServiceConfiguration.java:19` |
| `@RestController` | 13 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SpiOptionController.java:41`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysBankBinsController.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysCityController.java:28` |
| `@AutoConfiguration` | 1 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/ServiceConfiguration.java:15` |
| `@Component` | 12 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/CommonServiceSchemaInitializer.java:45`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/hotreload/HotReloadConfigAspect.java:29`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/hotreload/HotReloadConfigEventBridge.java:36` |
| `@Service` | 16 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/hotreload/HotReloadConfigService.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/impl/SsoSettingServiceImpl.java:19`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/impl/SysBankBinsServiceImpl.java:25` |
| `@Mapper` | 17 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/mapper/SysBankBinsMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/mapper/SysCityMapper.java:18`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/mapper/SysDictItemMapper.java:17` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/ServiceConfiguration.java:16` |
| `@ComponentScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/ServiceConfiguration.java:17` |
| `@Scheduled` | 3 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/task/SysFileSystemCleanTask.java:57` |
| `@Permission` | 35 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictController.java:99`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictItemController.java:161`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysFileSystemController.java:169` |
| `@TokenForIgnore` | 3 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysFileUploadController.java:109`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysSettingController.java:222` |
| `@EventListener` | 3 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/hotreload/HotReloadConfigEventBridge.java:55`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/impl/SysFileSystemGroupServiceImpl.java:36`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/impl/SysSettingServiceImpl.java:1331` |
| `@Transactional` | 15 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictController.java:98`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictItemController.java:160`<br>`spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/impl/SysFileSystemGroupServiceImpl.java:73` |
| `@Aspect` | 1 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/hotreload/HotReloadConfigAspect.java:28` |
| `@ConditionalOnProperty` | 1 | `spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SpiOptionController.java:43` |

## 使用流程（按注解）

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
