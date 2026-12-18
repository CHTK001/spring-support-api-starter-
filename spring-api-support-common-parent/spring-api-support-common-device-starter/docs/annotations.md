# spring-api-support-common-device-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@ConfigurationProperties` | 1 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/timeseries/DeviceTimeSeriesProperties.java:37` |
| `@RestController` | 24 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/AccessController.java:25`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/AttendanceController.java:25`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/BarrierGateController.java:36` |
| `@Configuration` | 1 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/realtime/DeviceRealtimeConfiguration.java:23` |
| `@AutoConfiguration` | 2 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:30`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceTimeSeriesConfiguration.java:40` |
| `@Component` | 10 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/provider/dahua/DahuaProvider.java:44`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/provider/hikvision/HikvisionProvider.java:49`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/provider/sennor/SennorProvider.java:31` |
| `@Service` | 22 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/service/DeviceStatusService.java:28`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/service/impl/DeviceAccessRecordServiceImpl.java:36`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/service/impl/DeviceAlarmServiceImpl.java:34` |
| `@Mapper` | 23 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/mapper/DeviceAccessRecordMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/mapper/DeviceAlarmMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/mapper/DeviceAttendanceRecordMapper.java:13` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:41` |
| `@ComponentScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:31` |
| `@Scheduled` | 1 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/timeseries/DeviceSeriesRecorder.java:183` |
| `@TokenForIgnore` | 5 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceWebhookController.java:131`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/security/DeviceWebhookDefaults.java:9` |
| `@Transactional` | 9 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/service/impl/DeviceGroupServiceImpl.java:83`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/service/impl/DeviceProviderCredentialServiceImpl.java:72` |
| `@ConditionalOnClass` | 2 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/realtime/DeviceRealtimeConfiguration.java:40` |
| `@ConditionalOnMissingBean` | 4 | `spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:96`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceTimeSeriesConfiguration.java:54`<br>`spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/realtime/DeviceRealtimeConfiguration.java:32` |

## 使用流程（按注解）

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
