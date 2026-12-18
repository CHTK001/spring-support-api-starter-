# spring-api-support-common-parent · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `paperPipelineProperties` | `PaperPipelineProperties` | EduAiAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiAutoConfiguration.java:57 |
| `eduAiServiceInfoContributor` | `ServiceInfoContributor` | EduAiAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiAutoConfiguration.java:93 |
| `studentCredentialProvider` | `CredentialProvider` | EduCredentialConfiguration | — | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/support/credential/EduCredentialConfiguration.java:30 |
| `teacherCredentialProvider` | `CredentialProvider` | EduCredentialConfiguration | — | spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/support/credential/EduCredentialConfiguration.java:43 |

共 **4** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
