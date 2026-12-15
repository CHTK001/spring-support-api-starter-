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

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-common-service-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（`plugin.optional.enable=false` 反向门控口径）~~（2026-12-15，证据：README.md §11 与本矩阵同步，BOM=False/FFFD=False）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 第三方 OAuth 实现迁移 SPI（原因：`SysSettingServiceImpl:882` 的 JustAuth 直调待建立 SPI 扩展点后迁移；前置：OAuth 扩展点定版）
- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：SpiOptionController、SysBankBinsController、SysCityController、SysDictController、SysDictItemController、SysDictItemPropertyController
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 11 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
