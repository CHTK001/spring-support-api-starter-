# spring-api-support-common-signin-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@ConfigurationProperties` | 3 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/config/SignInAutoConfiguration.java:56`<br>`spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/config/SignInNotifyProperties.java:38`<br>`spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/config/SignInPushProperties.java:33` |
| `@RestController` | 1 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/controller/SignInController.java:53` |
| `@Configuration` | 1 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/config/SignInAutoConfiguration.java:29` |
| `@Service` | 4 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/service/SignInLevelService.java:50`<br>`spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/service/SignInPointsService.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/service/SignInPushService.java:45` |
| `@Mapper` | 6 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/mapper/SignInConfigAuditMapper.java:10`<br>`spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/mapper/SignInLevelConfigMapper.java:10`<br>`spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/mapper/SignInLevelRuleMapper.java:10` |
| `@MapperScan` | 2 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/config/SignInAutoConfiguration.java:16` |
| `@ComponentScan` | 2 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/config/SignInAutoConfiguration.java:16` |
| `@Permission` | 8 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/controller/SignInController.java:170` |
| `@EventListener` | 2 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/service/SignInPushService.java:76` |
| `@Transactional` | 3 | `spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/service/SignInLevelService.java:182`<br>`spring-api-support-common-parent/spring-api-support-common-signin-starter/src/main/java/com/chua/starter/signin/service/SignInService.java:103` |

## 使用流程（按注解）

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
