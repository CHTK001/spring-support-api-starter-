# spring-api-support-common-eduai-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@ConfigurationProperties` | 1 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiProperties.java:56` |
| `@RestController` | 21 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduAppConfigController.java:26`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduExamController.java:30`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduFunConfigController.java:29` |
| `@Configuration` | 2 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiCachePrimaryConfiguration.java:29`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/support/credential/EduCredentialConfiguration.java:21` |
| `@AutoConfiguration` | 1 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiAutoConfiguration.java:23` |
| `@Component` | 3 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/queue/MarkingMessageListener.java:23`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/stream/EduMarkingProgressHub.java:41`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/template/EduPaperTemplateSyncer.java:31` |
| `@Service` | 21 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/service/EduDimensionService.java:61`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/service/EduAppConfigService.java:29`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/service/impl/EduExamServiceImpl.java:26` |
| `@Mapper` | 34 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/mapper/EduAppConfigMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/mapper/EduClassMapper.java:17`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/mapper/EduGradeMapper.java:17` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiAutoConfiguration.java:24` |
| `@ComponentScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiAutoConfiguration.java:28` |
| `@Scheduled` | 1 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/stream/EduMarkingProgressHub.java:70` |
| `@Permission` | 22 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduAppConfigController.java:29`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduFunConfigController.java:43`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/controller/EduMarkingController.java:73` |
| `@EventListener` | 1 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/service/impl/EduMarkingServiceImpl.java:903` |
| `@Transactional` | 64 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/dimension/service/EduDimensionService.java:198`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/mapper/EduPaperMapper.java:60`<br>`spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/service/EduAppConfigService.java:58` |
| `@Import` | 1 | `spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiAutoConfiguration.java:45` |

## 使用流程（按注解）

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
