模块：spring-api-support-common-eduai-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：Spring Support框架教育AI模块，提供题库管理、AI组卷、AI阅卷、知识库、错题库等AI教学能力（spring-api-support-common-eduai-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 1 条（com.chua.starter.eduai.configuration.EduAiAutoConfiguration）
- 协作契约：提供 SPI：无；消费 SPI：无（ServiceProvider.of 命中 0 处）
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 EduAppConfigController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduAppConfigController.java；端点 /{key}、/v2/edu/app-config |
| 控制器 EduDimensionController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/controller/EduDimensionController.java；端点 /classes、/classes/{id}、/classes/page 等 24 项 |
| 控制器 EduExamController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduExamController.java；端点 /{id}、/create、/page 等 5 项 |
| 控制器 EduFunConfigController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduFunConfigController.java；端点 /batch-save、/delete/{configId}、/detail/{moduleCode} 等 10 项 |
| 控制器 EduHanziController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduHanziController.java；端点 /{id}、/page、/practice 等 5 项 |
| 控制器 EduIdiomController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduIdiomController.java；端点 /chain/hint、/chain/start、/chain/validate 等 11 项 |
| 控制器 EduInsectController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduInsectController.java；端点 /all、/delete/{insectId}、/detail/{insectId} 等 12 项 |
| 控制器 EduKnowledgeDocController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduKnowledgeDocController.java；端点 /{id}、/page、/search 等 5 项 |
| 控制器 EduKnowledgePointController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduKnowledgePointController.java；端点 /{id}、/{id}/files、/cards 等 9 项 |
| 控制器 EduMarkingController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduMarkingController.java；端点 /{taskId}/finish、/{taskId}/regrade-failed、/{taskId}/to-bank 等 15 项 |
| 控制器 EduPaperAssignController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPaperAssignController.java；端点 /{id}、/mine、/my-class 等 5 项 |
| 控制器 EduPaperController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPaperController.java；端点 /{id}、/{id}/archive、/{id}/history 等 15 项 |
| 控制器 EduPaperTemplateController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPaperTemplateController.java；端点 /{id}、/page、/v2/edu/paper-template |
| 控制器 EduPoemChallengeController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPoemChallengeController.java；端点 /author、/dynasty、/feihualing 等 9 项 |
| 控制器 EduPoemController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPoemController.java；端点 /delete/{poemId}、/detail/{poemId}、/game/generate 等 7 项 |
| 控制器 EduQuestionController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduQuestionController.java；端点 /{id}、/ai-generate、/ai-select 等 12 项 |
| 控制器 EduStudentAvatarController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/controller/EduStudentAvatarController.java；端点 /file、/upload、/v2/edu/student-avatar |
| 控制器 EduStudentCenterController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduStudentCenterController.java；端点 /bind、/change-password、/marking/result/{taskId} 等 14 项 |
| 控制器 EduTeacherCenterController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduTeacherCenterController.java；端点 /bind、/classes、/classes/{classId}/students 等 16 项 |
| 控制器 EduWordController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduWordController.java；端点 /{id}、/page、/related 等 6 项 |
| 控制器 EduWrongQuestionController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduWrongQuestionController.java；端点 /correct/{wrongId}、/mastery、/page 等 6 项 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-common-eduai-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（无总开关 + 阅卷 async/timeout 字段项口径）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：EduAppConfigController、EduExamController、EduFunConfigController、EduHanziController、EduIdiomController、EduInsectController
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 10 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
