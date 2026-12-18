# spring-api-support-common-software-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 56 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 8"]
  L_Service["Service · 8"]
  L_Mapper["Mapper · 6"]
  L_Entity["Entity · 6"]
  L_Configuration["Configuration · 1"]
  L_AutoConfiguration["AutoConfiguration · 1"]
  L_Job["Job · 1"]
  L_Provider["Provider · 6"]
  L_Client["Client · 1"]
  L_Controller -.-> L_Service
  L_Service -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Job
  L_Job -.-> L_Provider
  L_Provider -.-> L_Client
```

| 层 | 文件数 |
| --- | --- |
| Controller | 8 |
| Service | 8 |
| Mapper | 6 |
| Entity | 6 |
| Configuration | 1 |
| AutoConfiguration | 1 |
| Job | 1 |
| Provider | 6 |
| Client | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_software_support["com.chua.starter.software.support · 10"]
  P_com_chua_starter_software_dto["com.chua.starter.software.dto · 9"]
  P_com_chua_starter_software_controller["com.chua.starter.software.controller · 8"]
  P_com_chua_starter_software_service["com.chua.starter.software.service · 7"]
  P_com_chua_starter_software_entity["com.chua.starter.software.entity · 6"]
  P_com_chua_starter_software_mapper["com.chua.starter.software.mapper · 6"]
  P_com_chua_starter_software_provider["com.chua.starter.software.provider · 6"]
  P_com_chua_starter_software_config["com.chua.starter.software.config · 1"]
  P_com_chua_starter_software_event["com.chua.starter.software.event · 1"]
  P_com_chua_starter_software_http["com.chua.starter.software.http · 1"]
  P_com_chua_starter_software_schedule["com.chua.starter.software.schedule · 1"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| SoftwareController | `/ms/software/softwares` | 12 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareController.java |
| SoftwareDirectoryController | `/ms/software/directories` | 8 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareDirectoryController.java |
| SoftwareEventController | `/ms/software/events` | 2 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareEventController.java |
| SoftwareJobController | `/ms/software/jobs` | 5 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareJobController.java |
| SoftwareProviderController | `/ms/software/providers` | 10 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareProviderController.java |
| SoftwareProviderLogoController | `/ms/software/providers` | 1 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareProviderLogoController.java |
| SoftwareSettingController | `/ms/software/settings` | 2 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareSettingController.java |
| SoftwareVersionController | `/ms/software/versions` | 6 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareVersionController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.software.config.SoftwareAutoConfiguration`

**SPI 索引**（`META-INF/extensions` / `services`）：

| 类型 | 接口 | 条目数 | 文件 |
| --- | --- | --- | --- |
| extensions | `com.chua.starter.common.support.software.SoftwareProvider` | 5 | spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/resources/META-INF/extensions/com.chua.starter.common.support.software.SoftwareProvider |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
