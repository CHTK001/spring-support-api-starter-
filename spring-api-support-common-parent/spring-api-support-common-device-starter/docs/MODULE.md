模块：spring-api-support-common-device-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：设备管理模块，支持海康/大华等多平台接入与视频、云台、门禁、事件、地图、离线检测能力（spring-api-support-common-device-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 2 条（com.chua.starter.device.support.configuration.DeviceAutoConfiguration、com.chua.starter.device.support.configuration.DeviceTimeSeriesConfiguration）
- 协作契约：提供 SPI：无；消费 SPI：com.chua.starter.device.spi.DeviceProvider、DevicePlatformSdkProvider
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 AccessController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/AccessController.java；端点 /api/device/access、/grant、/records 等 4 项 |
| 控制器 AttendanceController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/AttendanceController.java；端点 /api/device/attendance、/list、/page |
| 控制器 BarrierGateController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/BarrierGateController.java；端点 /{id}、/api/device/barrier、/list 等 9 项 |
| 控制器 ChannelController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/ChannelController.java；端点 /{id}、/{id}/status、/api/device/channel 等 4 项 |
| 控制器 DeviceAlarmController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceAlarmController.java；端点 /{id}/status、/api/device/alarms、/batch-status 等 4 项 |
| 控制器 DeviceCallbackController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceCallbackController.java；端点 /api/device/callbacks、/dispatch |
| 控制器 DeviceCapabilityController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceCapabilityController.java；端点 /api/device/capability、/by-vendor、/capabilities 等 5 项 |
| 控制器 DeviceController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceController.java；端点 /{id}、/{id}/offline-threshold、/{id}/reconnect 等 20 项 |
| 控制器 DeviceGroupController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceGroupController.java；端点 /{groupId}、/{groupId}/devices、/api/device/group 等 6 项 |
| 控制器 DeviceMetricController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceMetricController.java；端点 /{deviceId}、/{deviceId}/collect、/{deviceId}/history 等 4 项 |
| 控制器 DevicePlatformApiController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DevicePlatformApiController.java；端点 /{credentialId}/apis、/{credentialId}/invoke/{code}、/{credentialId}/probe 等 4 项 |
| 控制器 DeviceSeriesController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceSeriesController.java；端点 /access、/api/device/series、/categories 等 6 项 |
| 控制器 DeviceSyncController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceSyncController.java；端点 /{id}/push、/{id}/remote、/api/device/sync 等 5 项 |
| 控制器 DeviceSyncRecordController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceSyncRecordController.java；端点 /api/device/sync-records、/latest、/outbox/{id}/retry 等 7 项 |
| 控制器 DeviceTaskStateController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceTaskStateController.java；端点 /{taskName}/interval、/{taskName}/run、/api/device/tasks 等 4 项 |
| 控制器 DeviceTopologyController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceTopologyController.java；端点 /api/device/topology |
| 控制器 DeviceWebhookController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/DeviceWebhookController.java；端点 /api/device/webhook、/appkeys、/appkeys/{id} 等 5 项 |
| 控制器 EventController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/EventController.java；端点 /api/device/events |
| 控制器 PersonController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/PersonController.java；端点 /{id}、/{id}/face、/api/device/person 等 5 项 |
| 控制器 ProviderController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/ProviderController.java；端点 /api/device/provider、/vendors、/vendors/{vendor} |
| 控制器 ProviderCredentialController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/ProviderCredentialController.java；端点 /{id}、/{id}/enabled、/{id}/sync 等 10 项 |
| 控制器 PtzController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/PtzController.java；端点 /api/device/ptz、/control、/preset 等 5 项 |
| 控制器 VehicleController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/VehicleController.java；端点 /{id}、/{id}/renew、/api/device/vehicle 等 6 项 |
| 控制器 VideoController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/controller/VideoController.java；端点 /api/device/video、/live/start、/live/stop 等 6 项 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.starter.device.spi.DeviceProvider | - | -（消费） | spring-api-support-common-device-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/configuration/DeviceAutoConfiguration.java |
| DevicePlatformSdkProvider | - | -（消费） | spring-api-support-common-device-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/provider/sdk/DevicePlatformSdks.java |

## 4. 任务：已完成


- ~~全仓 `Class.forName` 收口到 `ReflectUtils`~~（2026-12-17，证据：本模块 2 处改为 `ReflectUtils.loadClass(...)`（`DeviceTimeSeriesConfiguration` / `RedisTimeSeriesEngineFactory` 的 Redis 引擎可选依赖探测），保留 `ClassNotFoundException` 语义；`mvn -o -q compile -Dmaven.test.skip=true` EXIT=0；BOM=0/严格 UTF-8/U+FFFD=0）

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（无总开关 + `plugin.device.timeseries.engine` 取值降级口径）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）

## 5. 任务：进行中

- Formatter 缓存 locale 保持（2026-12-22）：指定 formatter 调用已完成 locale 保持修正，编译/编码已通过；部分长文件全文审阅输出曾截断，完整人工审阅状态见 `D:/ch/project/temp/efficiency-api-review.json`，运行态未实测。

- 三仓全生产源码逐文件效率复核（2026-12-22）：萤石与车辆固定时间格式器已缓存；待统一台账和编码复核。

- 暂无

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：AccessController、AttendanceController、BarrierGateController、ChannelController、DeviceAlarmController、DeviceCallbackController
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 2 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
