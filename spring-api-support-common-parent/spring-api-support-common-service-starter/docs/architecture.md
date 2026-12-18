# spring-api-support-common-service-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 99 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 13"]
  L_Service["Service · 16"]
  L_ServiceImpl["ServiceImpl · 15"]
  L_Mapper["Mapper · 17"]
  L_DTO["DTO · 1"]
  L_Configuration["Configuration · 1"]
  L_Aspect["Aspect · 1"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_DTO
  L_DTO -.-> L_Configuration
  L_Configuration -.-> L_Aspect
```

| 层 | 文件数 |
| --- | --- |
| Controller | 13 |
| Service | 16 |
| ServiceImpl | 15 |
| Mapper | 17 |
| DTO | 1 |
| Configuration | 1 |
| Aspect | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_service["com.chua.starter.service · 17"]
  P_com_chua_starter_service_mapper["com.chua.starter.service.mapper · 17"]
  P_com_chua_starter_service_impl["com.chua.starter.service.impl · 15"]
  P_com_chua_starter_service_controller["com.chua.starter.service.controller · 13"]
  P_com_chua_starter_service_pojo["com.chua.starter.service.pojo · 11"]
  P_com_chua_starter_service_hotreload["com.chua.starter.service.hotreload · 6"]
  P_com_chua_starter_service_dto["com.chua.starter.service.dto · 4"]
  P_com_chua_starter_service_support["com.chua.starter.service.support · 3"]
  P_com_chua_starter_service_task["com.chua.starter.service.task · 3"]
  P_com_chua_starter_service_event["com.chua.starter.service.event · 2"]
  P_com_chua_starter_service_properties["com.chua.starter.service.properties · 2"]
  P_com_chua_starter_service_utils["com.chua.starter.service.utils · 2"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| SpiOptionController | `/v1/option` | 3 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SpiOptionController.java |
| SysBankBinsController | `/v2/bank` | 2 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysBankBinsController.java |
| SysCityController | `/v2/city` | 2 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysCityController.java |
| SysDictController | `/v2/dict` | 7 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictController.java |
| SysDictItemController | `/v2/dict/item` | 9 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictItemController.java |
| SysDictItemPropertyController | `/v2/dict/item/property` | 1 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictItemPropertyController.java |
| SysFileSystemController | `/v2/file` | 21 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysFileSystemController.java |
| SysFileUploadController | `/v2/file` | 1 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysFileUploadController.java |
| SysHolidayController | `/v2/holiday-manage` | 1 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysHolidayController.java |
| SysLogController | `/v2/log` | 2 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysLogController.java |
| SysSettingController | `/v2/setting` | 17 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysSettingController.java |
| SysSettingGroupController | `/v2/setting/group` | 3 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysSettingGroupController.java |
| WeatherController | `/v1/weather` | 2 | spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/WeatherController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.service.ServiceConfiguration`

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
