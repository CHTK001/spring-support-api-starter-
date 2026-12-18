# spring-api-support-common-server-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 498 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 41"]
  L_Service["Service · 47"]
  L_ServiceImpl["ServiceImpl · 31"]
  L_Mapper["Mapper · 26"]
  L_Entity["Entity · 26"]
  L_VO["VO · 36"]
  L_DTO["DTO · 1"]
  L_Configuration["Configuration · 7"]
  L_AutoConfiguration["AutoConfiguration · 5"]
  L_Filter["Filter · 2"]
  L_Job["Job · 2"]
  L_Provider["Provider · 54"]
  L_Client["Client · 2"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_VO
  L_VO -.-> L_DTO
  L_DTO -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Filter
  L_Filter -.-> L_Job
  L_Job -.-> L_Provider
  L_Provider -.-> L_Client
```

| 层 | 文件数 |
| --- | --- |
| Controller | 41 |
| Service | 47 |
| ServiceImpl | 31 |
| Mapper | 26 |
| Entity | 26 |
| VO | 36 |
| DTO | 1 |
| Configuration | 7 |
| AutoConfiguration | 5 |
| Filter | 2 |
| Job | 2 |
| Provider | 54 |
| Client | 2 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_server_support["com.chua.starter.server.support · 491"]
  P_com_chua_starter_server_mcp["com.chua.starter.server.mcp · 5"]
  P_com_chua_starter_serverjob["com.chua.starter.serverjob · 2"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| AcmeCertificateController | `/v1/cert` | 16 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/acme/controller/AcmeCertificateController.java |
| AcmeChallengeController | `/` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/acme/controller/AcmeChallengeController.java |
| ReleaseAiController | `/` | 2 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/ai/ReleaseAiController.java |
| AgentArtifactController | `/ms/server/agent` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/AgentArtifactController.java |
| ArthasController | `/ms/server/arthas` | 6 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ArthasController.java |
| DiscoveryFallbackController | `/ms/monitor/discovery` | 3 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/DiscoveryFallbackController.java |
| ExecController | `/` | 8 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ExecController.java |
| HighlightRuleController | `/ms/server/host/highlight-rules` | 5 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HighlightRuleController.java |
| HostAgentController | `/` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostAgentController.java |
| HostArchiveController | `/` | 2 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostArchiveController.java |
| HostAssetsSseController | `/` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostAssetsSseController.java |
| HostFileController | `/` | 11 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostFileController.java |
| HostHistoryController | `/` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostHistoryController.java |
| HostNetworkController | `/` | 4 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostNetworkController.java |
| HostProfileController | `/` | 26 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/HostProfileController.java |
| MailboxConnectionController | `/ms/server/identity` | 3 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/MailboxConnectionController.java |
| MailboxController | `/` | 2 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/MailboxController.java |
| MaintenancePlanController | `/ms/server/maintenance-plan` | 4 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/MaintenancePlanController.java |
| MonitorServerController | `/v1/gen/server` | 7 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/MonitorServerController.java |
| ProxyController | `/` | 10 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ProxyController.java |
| ReleaseController | `/ms/server/release` | 62 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ReleaseController.java |
| ReleaseHostFileController | `/` | 11 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ReleaseHostFileController.java |
| ReleaseSseController | `/ms/server/release` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ReleaseSseController.java |
| RemoteControlPageController | `/` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/RemoteControlPageController.java |
| RemoteTokenController | `/` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/RemoteTokenController.java |
| ServerConfigController | `/` | 3 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ServerConfigController.java |
| ServerCredentialController | `/` | 9 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ServerCredentialController.java |
| ServerDiscoveryController | `/ms/monitor/discovery` | 3 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ServerDiscoveryController.java |
| ServerGroupController | `/` | 5 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ServerGroupController.java |
| ServerHostController | `/` | 21 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ServerHostController.java |
| ServerManageController | `/ms/monitor/server` | 29 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ServerManageController.java |
| ServerOperLogController | `/ms/monitor/server/oper-log` | 1 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/ServerOperLogController.java |
| SftpController | `/` | 8 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/SftpController.java |
| SipController | `/` | 5 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/SipController.java |
| SystemManageController | `/ms/system` | 31 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/SystemManageController.java |
| TerminalController | `/` | 11 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/TerminalController.java |
| TerminalShareController | `/` | 6 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/TerminalShareController.java |
| TerminalThemeController | `/` | 7 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/TerminalThemeController.java |
| TunnelController | `/` | 4 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/TunnelController.java |
| WorkbenchController | `/` | 20 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/controller/WorkbenchController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.server.support.config.ServerAutoConfiguration`
- `com.chua.starter.server.support.acme.config.AcmeAutoConfiguration`
- `com.chua.starter.server.support.schedule.ReleaseScheduleAutoConfiguration`
- `com.chua.starter.serverjob.ServerJobAutoConfiguration`
- `com.chua.starter.server.mcp.support.config.ServerMcpAutoConfiguration`

**SPI 索引**（`META-INF/extensions` / `services`）：

| 类型 | 接口 | 条目数 | 文件 |
| --- | --- | --- | --- |
| extensions | `com.chua.starter.server.support.spi.HostCollectProvider` | 6 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.HostCollectProvider |
| extensions | `com.chua.starter.server.support.spi.HostDetectProvider` | 7 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.HostDetectProvider |
| extensions | `com.chua.starter.server.support.spi.HostOperationsProvider` | 3 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.HostOperationsProvider |
| extensions | `com.chua.starter.server.support.spi.HostRemoteProvider` | 2 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.HostRemoteProvider |
| extensions | `com.chua.starter.server.support.spi.PackageManagerProvider` | 5 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.PackageManagerProvider |
| extensions | `com.chua.starter.server.support.spi.ProjectPlatformProvider` | 3 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.ProjectPlatformProvider |
| extensions | `com.chua.starter.server.support.spi.ProjectTypeProvider` | 8 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.ProjectTypeProvider |
| extensions | `com.chua.starter.server.support.spi.SystemInfoProvider` | 4 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.SystemInfoProvider |
| extensions | `com.chua.starter.server.support.spi.SystemServiceProvider` | 3 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.SystemServiceProvider |
| extensions | `com.chua.starter.server.support.spi.TerminalSessionChannel` | 6 | spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/resources/META-INF/extensions/com.chua.starter.server.support.spi.TerminalSessionChannel |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
