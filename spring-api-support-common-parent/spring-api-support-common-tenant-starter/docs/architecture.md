# spring-api-support-common-tenant-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 77 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 5"]
  L_Service["Service · 4"]
  L_ServiceImpl["ServiceImpl · 1"]
  L_Mapper["Mapper · 8"]
  L_Entity["Entity · 9"]
  L_VO["VO · 5"]
  L_Configuration["Configuration · 6"]
  L_AutoConfiguration["AutoConfiguration · 1"]
  L_Filter["Filter · 1"]
  L_Job["Job · 1"]
  L_Endpoint["Endpoint · 1"]
  L_Provider["Provider · 2"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_VO
  L_VO -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Filter
  L_Filter -.-> L_Job
  L_Job -.-> L_Endpoint
  L_Endpoint -.-> L_Provider
```

| 层 | 文件数 |
| --- | --- |
| Controller | 5 |
| Service | 4 |
| ServiceImpl | 1 |
| Mapper | 8 |
| Entity | 9 |
| VO | 5 |
| Configuration | 6 |
| AutoConfiguration | 1 |
| Filter | 1 |
| Job | 1 |
| Endpoint | 1 |
| Provider | 2 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_tenant_server["com.chua.starter.tenant.server · 50"]
  P_com_chua_starter_tenant_configuration["com.chua.starter.tenant.configuration · 9"]
  P_com_chua_starter_tenant_entity["com.chua.starter.tenant.entity · 9"]
  P_com_chua_starter_tenant_client["com.chua.starter.tenant.client · 4"]
  P_com_chua_starter_tenant_spi["com.chua.starter.tenant.spi · 2"]
  P_com_chua_starter_tenant_constant["com.chua.starter.tenant.constant · 1"]
  P_com_chua_starter_tenant_properties["com.chua.starter.tenant.properties · 1"]
  P_com_chua_starter_tenant_sync["com.chua.starter.tenant.sync · 1"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| SysServiceController | `/v2/service` | 9 | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceController.java |
| SysServiceModuleController | `/v2/service/module` | 8 | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceModuleController.java |
| SysServicePlanController | `/v2/service/plan` | 7 | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServicePlanController.java |
| SysTenantController | `/v2/tenant` | 20 | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysTenantController.java |
| TenantProvisionController | `/v2/tenant/provision` | 4 | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/provision/TenantProvisionController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.tenant.configuration.TenantAutoConfiguration`

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
