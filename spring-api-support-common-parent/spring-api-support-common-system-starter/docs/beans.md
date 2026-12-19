# spring-api-support-common-system-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `taskExecutor` | `Executor` | AsyncConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/AsyncConfiguration.java:70 |
| `captchaCodeStore` | `CaptchaCodeStore` | CaptchaCodeStoreConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/CaptchaCodeStoreConfiguration.java:39 |
| `aiCacheManager` | `CacheManager` | DefaultCacheManagerConfiguration | `@ConditionalOnMissingBean(name = {"aiCacheManager"})` | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/DefaultCacheManagerConfiguration.java:51 |
| `primaryCacheManager` | `CacheManager` | DefaultCacheManagerConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/DefaultCacheManagerConfiguration.java:82 |
| `defaultCacheManager` | `CacheManager` | DefaultCacheManagerConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/DefaultCacheManagerConfiguration.java:112 |
| `cacheWithRedisCacheManager` | `CacheManager` | DefaultCacheManagerConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/DefaultCacheManagerConfiguration.java:123 |
| `eduAuthDataSourceProperties` | `EduAuthDataSourceProperties` | EduAuthDataSourceConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/EduAuthDataSourceConfiguration.java:74 |
| `eduAuthDataSource` | `DataSource` | EduAuthDataSourceConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/EduAuthDataSourceConfiguration.java:95 |
| `eduAuthJdbcTemplate` | `JdbcTemplate` | EduAuthDataSourceConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/EduAuthDataSourceConfiguration.java:111 |
| `privilegedVisibilityInnerInterceptor` | `InnerInterceptor` | SystemAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/SystemAutoConfiguration.java:65 |
| `authClientPropertiesBridge` | `ApplicationRunner` | SystemAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/SystemAutoConfiguration.java:86 |
| `systemServiceInfoContributor` | `ServiceInfoContributor` | SystemAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/SystemAutoConfiguration.java:161 |

共 **12** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
