# spring-api-support-common-device-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `deviceProviders` | `List<DeviceProvider>` | DeviceAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:58 |
| `devicePlatformSdkProviders` | `List<DevicePlatformSdkProvider>` | DeviceAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:79 |
| `deviceMybatisPlusInterceptor` | `MybatisPlusInterceptor` | DeviceAutoConfiguration | `@ConditionalOnMissingBean(MybatisPlusInterceptor.class)` | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:95 |
| `deviceServiceInfoContributor` | `ServiceInfoContributor` | DeviceAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:109 |
| `deviceTimeSeriesEngine` | `DeviceTimeSeriesEngine` | DeviceTimeSeriesConfiguration | `@ConditionalOnMissingBean(DeviceTimeSeriesEngine.class)` | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceTimeSeriesConfiguration.java:53 |
| `deviceSeriesRecorder` | `DeviceSeriesRecorder` | DeviceTimeSeriesConfiguration | `@ConditionalOnMissingBean` | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceTimeSeriesConfiguration.java:85 |
| `noopDeviceRealtimePublisher` | `DeviceRealtimePublisher` | DeviceRealtimeConfiguration | `@ConditionalOnMissingBean(DeviceRealtimePublisher.class)` | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/realtime/DeviceRealtimeConfiguration.java:31 |
| `socketDeviceRealtimePublisher` | `DeviceRealtimePublisher` | DeviceRealtimeConfiguration | `@ConditionalOnClass(name = "com.chua.socket.support.session.SocketSessionTemplate")` | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/realtime/DeviceRealtimeConfiguration.java:46 |

共 **8** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
