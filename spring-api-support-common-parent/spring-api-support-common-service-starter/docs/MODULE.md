模块：spring-api-support-common-service-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：通用服务模块，提供基础服务支持能力，包括OAuth认证、通用实体管理等功能（spring-api-support-common-service-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 1 条（com.chua.starter.service.ServiceConfiguration）
- 协作契约：提供 SPI：无；消费 SPI：无（ServiceProvider.of 命中 0 处）
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 SpiOptionController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SpiOptionController.java；端点 /v1/option、get、list 等 4 项 |
| 控制器 SysBankBinsController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysBankBinsController.java；端点 /all、/bin、/v2/bank |
| 控制器 SysCityController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysCityController.java；端点 /children、/childrenAll、/v2/city |
| 控制器 SysDictController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictController.java；端点 /cache/refresh、/delete、/list 等 8 项 |
| 控制器 SysDictItemController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictItemController.java；端点 /code、/delete、/list 等 10 项 |
| 控制器 SysDictItemPropertyController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysDictItemPropertyController.java；端点 /saveOrUpdate、/v2/dict/item/property |
| 控制器 SysFileSystemController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysFileSystemController.java；端点 /{fileId}、/group、/group/{groupId} 等 20 项 |
| 控制器 SysFileUploadController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysFileUploadController.java；端点 /upload、/v2/file、/view/{bucket}/{fileName} |
| 控制器 SysHolidayController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysHolidayController.java；端点 /sync、/v2/holiday-manage |
| 控制器 SysLogController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysLogController.java；端点 /export、/page、/v2/log |
| 控制器 SysSettingController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysSettingController.java；端点 /decrypt、/default、/delete 等 18 项 |
| 控制器 SysSettingGroupController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/SysSettingGroupController.java；端点 /batchUpdate、/delete、/list 等 5 项 |
| 控制器 WeatherController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-service-starter/src/main/java/com/chua/starter/service/controller/WeatherController.java；端点 /v1/weather、address、city |
| 热重载配置（hot_reload 分组） | 支持 | `HotReloadConfigReader`（`@HotReloadConfig` 注解→`HotReloadConfigService.get(code)` 读缓存）+ 保存/删除经 `HotUpdateFlow`：`HotReloadSettingRefresher`（资源 `hot_reload[:code]`）清 `sys:hot-reload:config`；`HotReloadConfigEventBridge` 把事务后事件翻译成一次门面调用，门面缺失时回落直接清缓存 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-common-service-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成


- ~~setting 热重载改用 `HotUpdateFlow` 编排（覆盖「功能额度/限流额度」等 `hot_reload` 分组）：新增 `HotReloadSettingRefresher`（资源 `hot_reload` / `hot_reload:<code>`，清理 Redis 值缓存）+ `HotReloadCacheEvictor` 契约；`HotReloadConfigEventBridge` 由「直接 evict」改为「调门面」，门面缺失/失败时回落直接清缓存；`deleteHotReload` 改为事务提交后经门面清理~~（2026-12-16，证据：`mvn -o -q install` common-starter `EXIT=0`、common-service/system `compile EXIT=0`；行为探针 `temp/hotupdate-setting-probe` **17/17**（单键/整组/空编码/删除路由、setting 域不抢答、未知资源失败、桥走门面/缺门面回落/门面失败兜底）；策略包回归 57/57）
- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（`plugin.optional.enable=false` 反向门控口径）~~（2026-12-15，证据：README.md §11 与本矩阵同步，BOM=False/FFFD=False）

## 5. 任务：进行中

- Formatter 缓存 locale 保持（2026-12-22）：指定 formatter 调用已完成 locale 保持修正，编译/编码已通过；部分长文件全文审阅输出曾截断，完整人工审阅状态见 `D:/ch/project/temp/efficiency-api-review.json`，运行态未实测。

- 暂无

## 6. 任务：未完成

- 第三方 OAuth 实现迁移 SPI（原因：`SysSettingServiceImpl:882` 的 JustAuth 直调待建立 SPI 扩展点后迁移；前置：OAuth 扩展点定版）
- 暂无

## 7. 上下文说明（大任务后必更新）

- **setting 热重载口径（2026-12-16 定版）**：`hot_reload` 分组（限流额度 `policy.rate-limit.*`、功能开关 `policy.access.*` 等）的「保存后生效」统一由 `HotUpdateFlow` 编排——保存事件（事务提交后）由 `HotReloadConfigEventBridge` 翻成一次 `flow.run("hot_reload:<code>", {...})`，`HotReloadSettingRefresher` 清 `sys:hot-reload:config` 的值缓存，下一次 `HotReloadConfigReader` / `@HotReloadConfig` 读即拿库内新值（lazy reload）；删除走同一门面（`deleted=true`），事务提交后才清理，避免并发请求回填即将被回滚的旧值。**门面未装配（`plugin.policy.enable=false`）或刷新失败时回落直接 evict**，热更新不会因缺门面失效；`HotReloadChangedListener`（系统侧）仍负责清列表缓存与分发 `HotReloadRuntimeConsumer`，语义未改。**本轮未动的部分**：通用 `sys_setting` 保存路径（`GlobalSettingFactory.set` + `refreshGroupBinding`，针对 `config`/`default` 等强类型分组）仍是同步写运行时，它不属于「热重载」链路；要一并迁入门面需先确认 `setting:<group>:<name>` 资源与 `Upgrade` 自升级链的等价性。
- 关键类/入口：SpiOptionController、SysBankBinsController、SysCityController、SysDictController、SysDictItemController、SysDictItemPropertyController
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 11 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
