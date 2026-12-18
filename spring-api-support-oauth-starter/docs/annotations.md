# spring-api-support-oauth-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Spi` | 13 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/check/LoginCheck.java:247`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/generation/JwtTokenGeneration.java:37`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/generation/SimpleTokenGeneration.java:12` |
| `@ConfigurationProperties` | 6 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/properties/AuthServerProperties.java:54`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/properties/CasProperties.java:13`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/properties/OauthProtocolServersProperties.java:52` |
| `@RestController` | 5 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/admin/AdminController.java:23`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/controller/FingerprintController.java:27`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/AuthProtocolController.java:38` |
| `@Configuration` | 6 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/AuthServerConfigValidator.java:27`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/EnableAuthServerConfiguration.java:84`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:32` |
| `@Component` | 7 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/admin/RateLimitManager.java:19`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/DefaultAuthService.java:15`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/health/OAuthServerHealthIndicator.java:32` |
| `@Service` | 9 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/check/LoginCheck.java:246`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/core/AuthCoreService.java:34`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/core/OAuth2CoreService.java:37` |
| `@Mapper` | 2 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/mapper/SysFingerprintMapper.java:13`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/mapper/SysOAuthTraceLogMapper.java:13` |
| `@MapperScan` | 1 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/AuthApplication.java:27` |
| `@ConditionalOnProperty` | 10 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/EnableRedisTokenManagerConfiguration.java:24`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:34`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OAuthTraceConfiguration.java:21` |
| `@ConditionalOnMissingBean` | 6 | `spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/DefaultAuthService.java:16`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/EnableRedisTokenManagerConfiguration.java:36`<br>`spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:48` |

## 使用流程（按注解）

### `@Spi` 扩展点

1. 实现接口并在类上加 `@Spi("别名")`。
2. 在 `src/main/resources/META-INF/extensions/<接口全限定名>` 登记：`别名=实现类FQN`（或裸 FQN）。
3. 消费方用 `ServiceProvider.of(接口).getExtension("别名")` 取用；有构造参数时用 `getNewExtension("别名", args...)`。
4. 未登记索引的实现不会被发现（同包实现可被同包扫描发现）。

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
