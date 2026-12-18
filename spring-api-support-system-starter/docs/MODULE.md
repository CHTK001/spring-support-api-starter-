模块：spring-api-support-system-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-system-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：平台端（spring-api-support-system-starter，spring-support-api-starter/spring-api-support-system-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：@SpringBootApplication SystemApplication
- 协作契约：提供 SPI：无；消费 SPI：无（ServiceProvider.of 命中 0 处）
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 SystemAdminController | 支持 | spring-support-api-starter/spring-api-support-system-starter/src/main/java/com/chua/starter/system/web/SystemAdminController.java；端点 /debug/disable、/debug/enable、/debug/status 等 11 项 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-system-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（`plugin.system.server.enable` 总开关与 job 治理开关）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）
- ~~Actuator 暴露收敛：把「排除 mybatis-extension、其余全暴露」改为只暴露 health~~（2026-12-17，证据：`management.endpoints.web.exposure.include: health` + `show-details: never`（`mybatis-extension` 端点本身是 Mapper 元数据/SQL 泄漏面，只排除它等于 env/beans/configprops/loggers 全匿名可读）；194 部署配置 `D:/apps/system/config/application.yml` 同步改动（备份 `application.yml.bak-actuator-20261217-184933`，155→160 行，SHA256 `8FD544B4…ACDF4`→`4FFB4746…C58A`）；该宿主随后自行启动加载新配置，LAN 实测 `/actuator/env|beans|configprops|loggers` 全 404、`/actuator/health` 200 仅回 `{status,groups}`、`/v2/setting/default` 200，见 `07-平台能力/Actuator端点暴露收敛` §4.1）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：SystemAdminController、SystemApplication
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 11 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
