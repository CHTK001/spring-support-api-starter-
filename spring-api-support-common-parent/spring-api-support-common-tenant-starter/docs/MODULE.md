模块：spring-api-support-common-tenant-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-tenant-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：租户管理模块 - 提供多租户管理功能，包括租户管理、服务管理、服务模块管理，以及租户数据同步等核心功能（spring-api-support-common-tenant-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-tenant-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 1 条（com.chua.starter.tenant.configuration.TenantAutoConfiguration）
- 协作契约：提供 SPI：无；消费 SPI：com.chua.common.support.lang.datasource.flyway.Flyway
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 SysServiceController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceController.java；端点 /v2/service、bind、delete 等 10 项 |
| 控制器 SysServiceModuleController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServiceModuleController.java；端点 /v2/service/module、delete、get 等 9 项 |
| 控制器 SysServicePlanController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysServicePlanController.java；端点 /v2/service/plan、delete、get 等 8 项 |
| 控制器 SysTenantController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/controller/SysTenantController.java；端点 /v2/tenant、bind/service、datasource/backfill-accounts 等 21 项 |
| 控制器 TenantProvisionController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/provision/TenantProvisionController.java；端点 /cancel、/capabilities、/create 等 5 项 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.common.support.lang.datasource.flyway.Flyway | - | -（消费） | spring-api-support-common-tenant-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/server/support/TenantDatabaseInitializer.java |

## 4. 任务：已完成

- ~~codec 旧名切换（TenantPasswordCipher 的 `AesCipher`→`AesSymmetricCipher`）~~（2026-12-14，证据：spring-api-support-common-tenant-starter mvn -o compile EXIT=0；ENC: 前缀与历史明文兼容不变）
- ~~README 尾部能力矩阵与开关小节补齐（server/client 双面 enable 与 tenant-line/auto-add-column 门控）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）
- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：SysServiceController、SysServiceModuleController、SysServicePlanController、SysTenantController、TenantProvisionController
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 6 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
