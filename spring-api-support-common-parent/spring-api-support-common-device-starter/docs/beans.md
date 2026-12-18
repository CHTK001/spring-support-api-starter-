# spring-api-support-common-parent · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `deviceProviders` | `List<DeviceProvider>` | DeviceAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:57 |
| `devicePlatformSdkProviders` | `List<DevicePlatformSdkProvider>` | DeviceAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:78 |
| `deviceServiceInfoContributor` | `ServiceInfoContributor` | DeviceAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java:108 |

共 **3** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
