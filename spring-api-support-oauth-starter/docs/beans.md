# spring-api-support-oauth-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `oauthProtocolServerManager` | `OauthProtocolServerManager` | EnableAuthServerConfiguration | — | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/EnableAuthServerConfiguration.java:133 |
| `loginCheck` | `LoginCheck` | EnableAuthServerConfiguration | — | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/EnableAuthServerConfiguration.java:149 |
| `authServerServiceInfoContributor` | `com.chua.starter.common.support.serviceinfo.ServiceInfoContributor` | EnableAuthServerConfiguration | — | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/EnableAuthServerConfiguration.java:159 |
| `rateLimitManager` | `RateLimitManager` | OauthSecurityConfiguration | `@ConditionalOnMissingBean` | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:47 |
| `oauthSecurityHeadersFilterRegistration` | `FilterRegistrationBean<OauthSecurityHeadersFilter>` | OauthSecurityConfiguration | `@ConditionalOnProperty(prefix = OauthSecurityProperties.PRE + ".headers", name = "enabled",` | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:59 |
| `oauthRateLimitFilterRegistration` | `FilterRegistrationBean<OauthRateLimitFilter>` | OauthSecurityConfiguration | `@ConditionalOnProperty(prefix = OauthSecurityProperties.PRE + ".rate-limit", name = "enabled",` | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:85 |
| `oauthAdminAuthFilterRegistration` | `FilterRegistrationBean<OauthAdminAuthFilter>` | OauthSecurityConfiguration | `@ConditionalOnProperty(prefix = OauthSecurityProperties.PRE + ".admin", name = "enabled",` | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:120 |
| `oauthCsrfFilterRegistration` | `FilterRegistrationBean<OauthCsrfFilter>` | OauthSecurityConfiguration | `@ConditionalOnProperty(prefix = OauthSecurityProperties.PRE + ".csrf", name = "enabled",` | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:151 |
| `oauthSessionFixationFilterRegistration` | `FilterRegistrationBean<OauthSessionFixationFilter>` | OauthSecurityConfiguration | `@ConditionalOnProperty(prefix = OauthSecurityProperties.PRE + ".session-fixation", name = "enabled",` | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OauthSecurityConfiguration.java:178 |
| `oauthTraceFilterRegistration` | `FilterRegistrationBean<OAuthTraceFilter>` | OAuthTraceConfiguration | — | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OAuthTraceConfiguration.java:29 |
| `customOpenAPI` | `OpenAPI` | OpenApiConfiguration | — | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/OpenApiConfiguration.java:32 |
| `ssoRedisTemplate` | `RedisTemplate<String, Object>` | SsoRedisConfiguration | — | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/configuration/SsoRedisConfiguration.java:23 |

共 **12** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
