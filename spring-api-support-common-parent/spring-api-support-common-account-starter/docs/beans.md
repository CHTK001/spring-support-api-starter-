# spring-api-support-common-account-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `legacyAppKeyMigrator` | `LegacyAppKeyMigrator` | AccountAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountAutoConfiguration.java:127 |
| `accountAppKeyCache` | `AccountAppKeyCache` | AccountCredentialCacheConfiguration | — | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountCredentialCacheConfiguration.java:29 |
| `accountAkSkCache` | `AccountAkSkCache` | AccountCredentialCacheConfiguration | — | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountCredentialCacheConfiguration.java:39 |
| `akSkNonceStore` | `AkSkNonceStore` | AccountCredentialCacheConfiguration | — | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/configuration/AccountCredentialCacheConfiguration.java:49 |

共 **4** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
