# spring-api-support-common-eduai-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 201 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 21"]
  L_Service["Service · 21"]
  L_ServiceImpl["ServiceImpl · 18"]
  L_Mapper["Mapper · 34"]
  L_Entity["Entity · 7"]
  L_VO["VO · 26"]
  L_DTO["DTO · 27"]
  L_Configuration["Configuration · 3"]
  L_AutoConfiguration["AutoConfiguration · 1"]
  L_Job["Job · 1"]
  L_Provider["Provider · 2"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_VO
  L_VO -.-> L_DTO
  L_DTO -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Job
  L_Job -.-> L_Provider
```

| 层 | 文件数 |
| --- | --- |
| Controller | 21 |
| Service | 21 |
| ServiceImpl | 18 |
| Mapper | 34 |
| Entity | 7 |
| VO | 26 |
| DTO | 27 |
| Configuration | 3 |
| AutoConfiguration | 1 |
| Job | 1 |
| Provider | 2 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_eduai_model["com.chua.starter.eduai.model · 81"]
  P_com_chua_starter_eduai_service["com.chua.starter.eduai.service · 38"]
  P_com_chua_starter_eduai_mapper["com.chua.starter.eduai.mapper · 27"]
  P_com_chua_starter_eduai_controller["com.chua.starter.eduai.controller · 19"]
  P_com_chua_starter_eduai_dimension["com.chua.starter.eduai.dimension · 17"]
  P_com_chua_starter_eduai_support["com.chua.starter.eduai.support · 12"]
  P_com_chua_starter_eduai_configuration["com.chua.starter.eduai.configuration · 3"]
  P_com_chua_starter_eduai_queue["com.chua.starter.eduai.queue · 2"]
  P_com_chua_starter_eduai_stream["com.chua.starter.eduai.stream · 1"]
  P_com_chua_starter_eduai_template["com.chua.starter.eduai.template · 1"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| EduAppConfigController | `/v2/edu/app-config` | 2 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduAppConfigController.java |
| EduExamController | `/v2/edu/exam` | 5 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduExamController.java |
| EduFunConfigController | `/v2/edu/fun` | 9 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduFunConfigController.java |
| EduHanziController | `/v2/edu/hanzi` | 5 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduHanziController.java |
| EduIdiomController | `/v2/edu/idiom` | 10 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduIdiomController.java |
| EduInsectController | `/v2/edu/insect` | 11 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduInsectController.java |
| EduKnowledgeDocController | `/v2/edu/knowledge-doc` | 4 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduKnowledgeDocController.java |
| EduKnowledgePointController | `/v2/edu/knowledge-point` | 9 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduKnowledgePointController.java |
| EduMarkingController | `/v2/edu/marking` | 14 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduMarkingController.java |
| EduPaperAssignController | `/v2/edu/paper-assign` | 5 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPaperAssignController.java |
| EduPaperController | `/v2/edu/paper` | 16 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPaperController.java |
| EduPaperTemplateController | `/v2/edu/paper-template` | 5 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPaperTemplateController.java |
| EduPoemChallengeController | `/v2/edu/poem-challenge` | 8 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPoemChallengeController.java |
| EduPoemController | `/v2/edu/poem` | 6 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduPoemController.java |
| EduQuestionController | `/v2/edu/question` | 12 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduQuestionController.java |
| EduStudentCenterController | `/v2/edu/student` | 13 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduStudentCenterController.java |
| EduTeacherCenterController | `/v2/edu/teacher` | 17 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduTeacherCenterController.java |
| EduWordController | `/v2/edu/word` | 6 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduWordController.java |
| EduWrongQuestionController | `/v2/edu/wrongbook` | 5 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduWrongQuestionController.java |
| EduDimensionController | `/v2/edu/dimension` | 24 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/controller/EduDimensionController.java |
| EduStudentAvatarController | `/v2/edu/student-avatar` | 2 | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/controller/EduStudentAvatarController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.eduai.configuration.EduAiAutoConfiguration`

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
