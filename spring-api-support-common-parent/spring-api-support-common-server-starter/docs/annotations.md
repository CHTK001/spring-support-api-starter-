# spring-api-support-common-server-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Spi` | 71 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostAgentController.java:171`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/provider/project/MacosProjectPlatformProvider.java:15`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/provider/project/PosixProjectPlatformProvider.java:19` |
| `@ConfigurationProperties` | 5 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/AgentDeployProperties.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/MonitorSshProperties.java:12`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/SerialProperties.java:36` |
| `@RestController` | 33 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/ai/ReleaseAiController.java:30`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/AgentArtifactController.java:26`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ArthasController.java:32` |
| `@Configuration` | 3 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/ai/ReleaseAiConfiguration.java:18`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/TerminalWebSocketConfig.java:33`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/docker/DockerHostSupportConfiguration.java:27` |
| `@AutoConfiguration` | 3 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/ServerAutoConfiguration.java:27`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/schedule/ReleaseScheduleAutoConfiguration.java:18`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/serverjob/ServerJobAutoConfiguration.java:18` |
| `@Component` | 39 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/bootstrap/LocalHostAssetRegistrar.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/AgentDeployProperties.java:31`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/MonitorSshProperties.java:12` |
| `@Service` | 39 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/perf/WindowsPerfAgent.java:46`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/push/ProjectTaskService.java:67`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/push/ServerPushService.java:29` |
| `@Mapper` | 5 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/mapper/MonitorServerMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/mapper/MsServerConfigMapper.java:12`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/mapper/MsServerProjectMapper.java:13` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/ServerAutoConfiguration.java:30` |
| `@ComponentScan` | 2 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/ServerAutoConfiguration.java:28` |
| `@Scheduled` | 2 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/sse/HostAssetsSseHub.java:134`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/sse/ReleaseSseHub.java:165` |
| `@Permission` | 10 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HighlightRuleController.java:59`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostHistoryController.java:22`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostProfileController.java:71` |
| `@EventListener` | 4 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/connection/SshTimeouts.java:119`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/schedule/ReleaseScheduleServiceImpl.java:73`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/scheduler/ExecJobScheduler.java:89` |
| `@Transactional` | 29 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/service/impl/HostArchiveServiceImpl.java:154`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/service/impl/MaintenancePlanService.java:67`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/service/impl/ReleaseServiceImpl.java:292` |
| `@ConditionalOnProperty` | 2 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/bootstrap/LocalHostAssetRegistrar.java:34`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/ServerProperties.java:40` |
| `@ConditionalOnClass` | 5 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/DiscoveryFallbackController.java:21`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ServerDiscoveryController.java:56`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/WorkbenchController.java:41` |
| `@ConditionalOnMissingBean` | 6 | `spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/ai/ReleaseAiConfiguration.java:28`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/docker/DockerHostSupportConfiguration.java:31`<br>`spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/schedule/ReleaseScheduleAutoConfiguration.java:32` |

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
