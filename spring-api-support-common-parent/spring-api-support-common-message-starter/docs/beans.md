# spring-api-support-common-message-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `messageServiceInfoContributor` | `ServiceInfoContributor` | MessageAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/configuration/MessageAutoConfiguration.java:59 |
| `stationMessagePusherInitializer` | `ApplicationRunner` | MessageAutoConfiguration | `@ConditionalOnClass(name = "com.chua.socket.support.session.SocketSessionTemplate")`<br>`@ConditionalOnBean(SocketSessionTemplate.class)` | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/configuration/MessageAutoConfiguration.java:77 |
| `socketNewMailPublisher` | `SocketNewMailPublisher` | AccountSocketAutoConfiguration | `@ConditionalOnMissingBean(SocketNewMailPublisher.class)` | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/socket/AccountSocketAutoConfiguration.java:35 |
| `templateMybatisPlusInterceptor` | `MybatisPlusInterceptor` | TemplateAutoConfiguration | `@ConditionalOnMissingBean(MybatisPlusInterceptor.class)` | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/support/configuration/TemplateAutoConfiguration.java:48 |
| `templateServiceInfoContributor` | `ServiceInfoContributor` | TemplateAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/support/configuration/TemplateAutoConfiguration.java:63 |

共 **5** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
