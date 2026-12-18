# spring-api-support-common-software-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Spi` | 4 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/provider/GithubReleaseProvider.java:25`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/provider/OfficialSiteProvider.java:19`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/provider/TemplateProvider.java:12` |
| `@RestController` | 8 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareController.java:29`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareDirectoryController.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareEventController.java:16` |
| `@Configuration` | 1 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/config/SoftwareAutoConfiguration.java:11` |
| `@Component` | 3 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/http/SoftwareHttpClient.java:25`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/schedule/SoftwareCheckTimeWheelTask.java:25`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/support/SoftwareAccelerator.java:30` |
| `@Service` | 9 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/event/SoftwareEventService.java:20`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/provider/SoftwareProviderResolver.java:21`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/service/ProviderLogoService.java:32` |
| `@Mapper` | 6 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/mapper/SwDirectoryMapper.java:7`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/mapper/SwJobMapper.java:7`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/mapper/SwProviderMapper.java:7` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/config/SoftwareAutoConfiguration.java:13` |
| `@ComponentScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/config/SoftwareAutoConfiguration.java:12` |
| `@Permission` | 8 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareController.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareDirectoryController.java:27`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareEventController.java:19` |
| `@Transactional` | 15 | `spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/service/SoftwareCatalogService.java:307`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/service/SoftwareDirectoryService.java:59`<br>`spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/service/SoftwareProviderService.java:43` |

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
