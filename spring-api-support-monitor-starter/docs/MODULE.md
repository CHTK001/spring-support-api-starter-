模块：spring-api-support-monitor-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-monitor-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：监控部署宿主：装配监控、系统、采集、数据湖与运维能力（spring-api-support-monitor-starter，spring-support-api-starter/spring-api-support-monitor-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：@SpringBootApplication MonitorServerApplication
- 协作契约：提供 SPI：无；消费 SPI：无（ServiceProvider.of 命中 0 处）
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 公开 API 包 com.chua.starter.monitor | 支持 | 源码包 com.chua.starter.monitor（1 个 Java 文件）；无端点、无 SPI 索引 |
| 公开 API 包 com.chua.starter.monitor.host | 支持 | 源码包 com.chua.starter.monitor.host（1 个 Java 文件）；无端点、无 SPI 索引 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-monitor-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成

- ~~服务管理协议目录增强：monitor 宿主装配 Modbus 与 SPI 默认端口~~（2026-12-14，证据：monitor `compile` EXIT=0）
- ~~README 尾部能力矩阵与开关小节补齐（`system.metric.enable` 与 `monitor.acme.enabled` 双缺省开启口径）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）
- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~Actuator 暴露收敛：宿主 `application.yml` 只暴露 health 且不显示详情~~（2026-12-17，证据：`management.endpoints.web.exposure.include: health` + `management.endpoint.health.show-details: never`；194 部署配置同名改动（备份 `application.yml.bak-actuator-20261217-183008`），实测 `/actuator/env|beans|configprops|loggers|threaddump|mappings|info` 全 404、`/actuator/health` 200 仅回 `{status,groups}`、业务 `/ms/server/host` 200，见 `07-平台能力/Actuator端点暴露收敛`）

## 5. 任务：进行中

- 194 Monitor 宿主迁移后启动修复与项目管理真实验收（2026-12-21）：重建宿主薄 jar 及 common-server/release/acme 迁移依赖，清除旧 server/ACME/release 类残留后复用 8848 验收 `/projects` 全功能并留截图。
## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：MonitorServerApplication
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 18 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
