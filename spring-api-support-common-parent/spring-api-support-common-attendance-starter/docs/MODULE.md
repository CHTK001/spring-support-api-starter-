模块：spring-api-support-common-attendance-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-attendance-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：考勤业务公共模块（打卡、排班、规则、统计）。
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 1 条（com.chua.starter.attendance.config.AttendanceAutoConfiguration）
- 协作契约：提供 SPI：无；消费 SPI：com.chua.common.support.datasearch.holiday.spi.HolidayProvider
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 AttController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-attendance-starter/src/main/java/com/chua/starter/attendance/controller/AttController.java；端点 /attendance、/checkin/{userId}、/rules 等 9 项 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.common.support.datasearch.holiday.spi.HolidayProvider | - | -（消费） | spring-api-support-common-attendance-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-attendance-starter/src/main/java/com/chua/starter/attendance/service/AttService.java |

## 4. 任务：已完成

- ~~P3C 逐文件深度审查修复 AttService 大括号缺失~~（2026-12-14，证据：6 处 `if (...) { ... }` 已在工作树（281/290/293/296/299/478 行），待模块编译输出回填）
- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）

## 5. 任务：进行中

- P3C 逐文件深度审查续跑（2026-12-14；基线 temp/p3c-deep.json，逐文件分类真违规并修复）

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：AttController
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 4 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
