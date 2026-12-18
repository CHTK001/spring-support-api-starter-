# spring-api-support-system-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@ConfigurationProperties` | 1 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/config/SystemProperties.java:43` |
| `@RestController` | 1 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/web/SystemAdminController.java:51` |
| `@Configuration` | 3 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/config/EnableSystemServerConfiguration.java:38`<br>`spring-api-support-system-starter/src/main/java/com/chua/starter/system/config/OAuthClientFallbackConfiguration.java:21`<br>`spring-api-support-system-starter/src/main/java/com/chua/starter/system/fix/CaptchaPropertiesFix.java:14` |
| `@Component` | 4 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/config/FileSystemBeanRemover.java:15`<br>`spring-api-support-system-starter/src/main/java/com/chua/starter/system/health/SystemServerHealthIndicator.java:33`<br>`spring-api-support-system-starter/src/main/java/com/chua/starter/system/job/SystemJobEmailAlarmNotifier.java:43` |
| `@MapperScan` | 1 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/SystemApplication.java:27` |
| `@Job` | 1 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/demo/JobConfiguration.java:24` |
| `@Permission` | 1 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/web/SystemAdminController.java:55` |
| `@Import` | 1 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/SystemApplication.java:45` |
| `@ConditionalOnProperty` | 1 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/SystemApplication.java:32` |
| `@ConditionalOnClass` | 2 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/job/SystemJobEmailAlarmNotifier.java:45`<br>`spring-api-support-system-starter/src/main/java/com/chua/starter/system/job/SystemJobWebhookAlarmNotifier.java:42` |
| `@ConditionalOnMissingBean` | 1 | `spring-api-support-system-starter/src/main/java/com/chua/starter/system/config/OAuthClientFallbackConfiguration.java:57` |

## 使用流程（按注解）

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

### `@Job` 调度任务

1. 类实现 `JobHandler`（或对应契约）并加 `@Job(name = "...")`。
2. 由 `spring-support-job-starter` 扫描注册，经 asynctask 底座执行；`plugin.job.*` 控制选主与并发。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
