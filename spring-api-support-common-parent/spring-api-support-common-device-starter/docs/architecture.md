# spring-api-support-common-device-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 254 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 24"]
  L_Service["Service · 22"]
  L_ServiceImpl["ServiceImpl · 21"]
  L_Mapper["Mapper · 23"]
  L_Entity["Entity · 23"]
  L_Configuration["Configuration · 3"]
  L_AutoConfiguration["AutoConfiguration · 1"]
  L_Provider["Provider · 8"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Provider
```

| 层 | 文件数 |
| --- | --- |
| Controller | 24 |
| Service | 22 |
| ServiceImpl | 21 |
| Mapper | 23 |
| Entity | 23 |
| Configuration | 3 |
| AutoConfiguration | 1 |
| Provider | 8 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_device_support["com.chua.starter.device.support · 173"]
  P_com_chua_starter_device_provider["com.chua.starter.device.provider · 55"]
  P_com_chua_starter_device_spi["com.chua.starter.device.spi · 26"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| AccessController | `/api/device/access` | 3 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/AccessController.java |
| AttendanceController | `/api/device/attendance` | 2 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/AttendanceController.java |
| BarrierGateController | `/api/device/barrier` | 11 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/BarrierGateController.java |
| ChannelController | `/api/device/channel` | 6 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/ChannelController.java |
| DeviceAlarmController | `/api/device/alarms` | 4 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceAlarmController.java |
| DeviceCallbackController | `/api/device/callbacks` | 2 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceCallbackController.java |
| DeviceCapabilityController | `/api/device/capability` | 4 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceCapabilityController.java |
| DeviceController | `/api/device` | 22 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceController.java |
| DeviceGroupController | `/api/device/group` | 9 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceGroupController.java |
| DeviceMetricController | `/api/device/metrics` | 3 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceMetricController.java |
| DevicePlatformApiController | `/api/device/platform` | 3 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DevicePlatformApiController.java |
| DeviceSeriesController | `/api/device/series` | 7 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceSeriesController.java |
| DeviceSyncController | `/api/device/sync` | 5 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceSyncController.java |
| DeviceSyncRecordController | `/api/device/sync-records` | 6 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceSyncRecordController.java |
| DeviceTaskStateController | `/api/device/tasks` | 3 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceTaskStateController.java |
| DeviceTopologyController | `/api/device/topology` | 1 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceTopologyController.java |
| DeviceWebhookController | `/api/device/webhook` | 9 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceWebhookController.java |
| EventController | `/api/device/events` | 1 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/EventController.java |
| PersonController | `/api/device/person` | 8 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/PersonController.java |
| ProviderController | `/api/device/provider` | 2 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/ProviderController.java |
| ProviderCredentialController | `/api/device/provider-credential` | 12 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/ProviderCredentialController.java |
| PtzController | `/api/device/ptz` | 5 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/PtzController.java |
| VehicleController | `/api/device/vehicle` | 8 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/VehicleController.java |
| VideoController | `/api/device/video` | 5 | spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/VideoController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.device.support.configuration.DeviceAutoConfiguration`
- `com.chua.starter.device.support.configuration.DeviceTimeSeriesConfiguration`

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
