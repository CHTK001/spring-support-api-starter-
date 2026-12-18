# spring-api-support-common-monitor-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 185 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 12"]
  L_Service["Service · 14"]
  L_ServiceImpl["ServiceImpl · 11"]
  L_Mapper["Mapper · 22"]
  L_Entity["Entity · 22"]
  L_DTO["DTO · 3"]
  L_Configuration["Configuration · 8"]
  L_AutoConfiguration["AutoConfiguration · 2"]
  L_Filter["Filter · 1"]
  L_Provider["Provider · 7"]
  L_Client["Client · 1"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_DTO
  L_DTO -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Filter
  L_Filter -.-> L_Provider
  L_Provider -.-> L_Client
```

| 层 | 文件数 |
| --- | --- |
| Controller | 12 |
| Service | 14 |
| ServiceImpl | 11 |
| Mapper | 22 |
| Entity | 22 |
| DTO | 3 |
| Configuration | 8 |
| AutoConfiguration | 2 |
| Filter | 1 |
| Provider | 7 |
| Client | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_monitor_support["com.chua.starter.monitor.support · 160"]
  P_com_chua_starter_monitor_core["com.chua.starter.monitor.core · 13"]
  P_com_chua_starter_monitor_service["com.chua.starter.monitor.service · 4"]
  P_com_chua_starter_monitor_controller["com.chua.starter.monitor.controller · 2"]
  P_com_chua_starter_monitor_entity["com.chua.starter.monitor.entity · 2"]
  P_com_chua_starter_monitor_mapper["com.chua.starter.monitor.mapper · 2"]
  P_com_chua_starter_monitor_pojo["com.chua.starter.monitor.pojo · 2"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| ServerComponentLayoutController | `/monitor/server/component/layout` | 15 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/controller/layout/ServerComponentLayoutController.java |
| ServerLayoutController | `/v1/gen/server/layout` | 15 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/controller/layout/ServerLayoutController.java |
| AssetLinkageController | `/ms/monitor/asset` | 2 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/asset/controller/AssetLinkageController.java |
| AgentEndpointController | `/ms/monitor/agent` | 5 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/AgentEndpointController.java |
| AlarmController | `/ms/monitor/alarm` | 19 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/AlarmController.java |
| HostMetricHistoryController | `/ms/monitor/host` | 1 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/HostMetricHistoryController.java |
| MetricSeriesController | `/ms/monitor/metric` | 2 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/MetricSeriesController.java |
| MonitorController | `/ms/monitor` | 46 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/MonitorController.java |
| SpeedTestController | `/ms/monitor/speedtest` | 5 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/SpeedTestController.java |
| TsharkCaptureController | `/ms/monitor/tshark` | 25 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/TsharkCaptureController.java |
| MonitorDiscoveryController | `/ms/monitor/node/discovery` | 3 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/node/MonitorDiscoveryController.java |
| MonitorNodeController | `/ms/monitor/node` | 3 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/node/MonitorNodeController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.monitor.support.config.MonitorAutoConfiguration`
- `com.chua.starter.monitor.core.client.MonitorClientAutoConfiguration`

**SPI 索引**（`META-INF/extensions` / `services`）：

| 类型 | 接口 | 条目数 | 文件 |
| --- | --- | --- | --- |
| extensions | `com.chua.common.support.nativeapi.SpeedTestProvider` | 1 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/resources/META-INF/extensions/com.chua.common.support.nativeapi.SpeedTestProvider |
| extensions | `com.chua.starter.monitor.support.service.alarm.NotifySender` | 2 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/resources/META-INF/extensions/com.chua.starter.monitor.support.service.alarm.NotifySender |
| extensions | `com.chua.starter.monitor.support.spi.MetricProvider` | 5 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/resources/META-INF/extensions/com.chua.starter.monitor.support.spi.MetricProvider |
| extensions | `com.chua.starter.server.support.spi.HostAgentHistoryWriter` | 1 | spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.HostAgentHistoryWriter |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
