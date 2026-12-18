# spring-api-support-common-tenant-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `tenantPasswordCipher` | `TenantPasswordCipher` | TenantClientConfiguration | — | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantClientConfiguration.java:47 |
| `tenantDataSourceFilterRegistration` | `FilterRegistrationBean<TenantDataSourceFilter>` | TenantDataSourceFilterConfiguration | — | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantDataSourceFilterConfiguration.java:65 |
| `tenantClientDirectory` | `TenantClientDirectory` | TenantEndpointConfiguration | — | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantEndpointConfiguration.java:34 |
| `tenantClientMybatisPlusInterceptor` | `MybatisPlusInterceptor` | TenantMybatisConfiguration | — | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantMybatisConfiguration.java:42 |
| `tenantServerMybatisPlusInterceptor` | `MybatisPlusInterceptor` | TenantMybatisConfiguration | — | spring-api-support-common-parent/spring-api-support-common-tenant-starter/src/main/java/com/chua/starter/tenant/configuration/TenantMybatisConfiguration.java:68 |

共 **5** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
