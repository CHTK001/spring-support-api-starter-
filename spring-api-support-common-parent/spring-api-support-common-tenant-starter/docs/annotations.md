# spring-api-support-common-tenant-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Spi` | 1 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/client/TenantClientSyncHandler.java:38` |
| `@ConfigurationProperties` | 1 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/properties/TenantProperties.java:17` |
| `@RestController` | 5 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceController.java:51`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceModuleController.java:39`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServicePlanController.java:51` |
| `@Configuration` | 6 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantAutoConfiguration.java:14`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantClientConfiguration.java:19`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantDataSourceFilterConfiguration.java:41` |
| `@Component` | 26 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/client/TenantAutoAddColumnInitializer.java:42`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/client/TenantClientSyncHandler.java:37`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/client/TenantSyncClientCustomizer.java:29` |
| `@Service` | 3 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantServerConfiguration.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/provision/TenantProvisionService.java:59`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/service/impl/SysTenantServiceImpl.java:55` |
| `@Mapper` | 8 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/mapper/SysServiceMapper.java:16`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/mapper/SysServiceMenuMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/mapper/SysServiceModuleItemMapper.java:14` |
| `@MapperScan` | 2 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantClientConfiguration.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantServerConfiguration.java:21` |
| `@ComponentScan` | 2 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantClientConfiguration.java:25`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantServerConfiguration.java:22` |
| `@Scheduled` | 4 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/provision/TenantProvisionService.java:706`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/support/TenantServiceExpiryJob.java:73` |
| `@Permission` | 29 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceController.java:152`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServicePlanController.java:125`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysTenantController.java:185` |
| `@EventListener` | 1 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/sync/TenantMenuChangeListener.java:39` |
| `@Transactional` | 12 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceController.java:155`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceModuleController.java:158`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServicePlanController.java:128` |
| `@Import` | 1 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantAutoConfiguration.java:16` |
| `@ConditionalOnProperty` | 16 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/client/TenantAutoAddColumnInitializer.java:44`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/client/TenantClientSyncHandler.java:40`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/client/TenantSyncClientCustomizer.java:31` |
| `@ConditionalOnClass` | 1 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/client/TenantClientSyncHandler.java:39` |
| `@ConditionalOnMissingBean` | 3 | `spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantClientConfiguration.java:48`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantDataSourceFilterConfiguration.java:66`<br>`spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantEndpointConfiguration.java:35` |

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
