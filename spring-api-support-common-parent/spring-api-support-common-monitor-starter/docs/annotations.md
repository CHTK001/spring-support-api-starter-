# spring-api-support-common-monitor-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Spi` | 12 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/ProductionAuthGuard.java:57`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/provider/PrometheusProvider.java:41`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/provider/redis/RedisLocalProvider.java:33` |
| `@ConfigurationProperties` | 5 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/core/client/MonitorClientProperties.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorInfluxProperties.java:27`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorTimeseriesProperties.java:33` |
| `@RestController` | 12 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/controller/layout/ServerComponentLayoutController.java:34`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/controller/layout/ServerLayoutController.java:35`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/asset/controller/AssetLinkageController.java:28` |
| `@Configuration` | 6 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/AgentTcpServerConfiguration.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/HostPushBridgeConfiguration.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/HostRealtimePushConfiguration.java:32` |
| `@AutoConfiguration` | 2 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/core/client/MonitorClientAutoConfiguration.java:27`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorAutoConfiguration.java:27` |
| `@Component` | 20 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/alarm/AlarmEventStreamRegistry.java:33`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/DebugBeanTrace.java:17`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/ProductionAuthGuard.java:38` |
| `@Service` | 15 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/service/impl/MonitorSysGenServerComponentLayoutServiceImpl.java:25`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/service/impl/MonitorSysGenServerLayoutServiceImpl.java:36`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/asset/service/AssetLinkageService.java:40` |
| `@Mapper` | 4 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/mapper/MonitorSysGenServerComponentLayoutMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/mapper/MonitorSysGenServerLayoutMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/mapper/MsTsharkPacketMapper.java:18` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorAutoConfiguration.java:30` |
| `@ComponentScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorAutoConfiguration.java:28` |
| `@Scheduled` | 9 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/alarm/AlarmEventStreamRegistry.java:172`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/scheduler/AgentOfflineChecker.java:48`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/scheduler/MonitorScheduler.java:116` |
| `@EventListener` | 4 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/event/HostPortScanEventListener.java:39`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/event/MetricCollectedEventListener.java:51`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/node/MonitorNodeSyncRegistrar.java:31` |
| `@Transactional` | 26 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/service/impl/MonitorSysGenServerComponentLayoutServiceImpl.java:140`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/service/impl/MonitorSysGenServerLayoutServiceImpl.java:216`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/service/alarm/impl/AlarmEngineServiceImpl.java:296` |
| `@ConditionalOnProperty` | 3 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/core/client/MonitorClientAutoConfiguration.java:28`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorSseCompatibilityConfiguration.java:24`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/ProductionAuthGuard.java:39` |
| `@ConditionalOnClass` | 1 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorSseCompatibilityConfiguration.java:23` |
| `@ConditionalOnMissingBean` | 2 | `spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/core/client/MonitorClientAutoConfiguration.java:40`<br>`spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorSocketQueueConfiguration.java:21` |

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
