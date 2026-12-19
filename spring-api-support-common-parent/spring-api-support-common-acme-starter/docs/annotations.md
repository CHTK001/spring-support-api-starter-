# spring-api-support-common-acme-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@ConfigurationProperties` | 1 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/config/AcmeProperties.java:15` |
| `@RestController` | 2 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/controller/AcmeCertificateController.java:40`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/controller/AcmeChallengeController.java:23` |
| `@AutoConfiguration` | 1 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/config/AcmeAutoConfiguration.java:20` |
| `@Component` | 2 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/job/AcmeCertificateRenewJob.java:19`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/AcmeStartupRecovery.java:35` |
| `@Service` | 6 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/AcmeCertificateAsyncService.java:44`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/AcmeChallengeService.java:19`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/impl/AcmeCertificateServiceImpl.java:50` |
| `@Mapper` | 3 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/mapper/MonitorAcmeAccountMapper.java:13`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/mapper/MonitorAcmeCertificateMapper.java:16`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/mapper/MonitorAcmeOrderMapper.java:13` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/config/AcmeAutoConfiguration.java:22` |
| `@ComponentScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/config/AcmeAutoConfiguration.java:21` |
| `@Scheduled` | 1 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/job/AcmeCertificateRenewJob.java:37` |
| `@EventListener` | 1 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/AcmeStartupRecovery.java:59` |
| `@Transactional` | 7 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/impl/AcmeCertificateServiceImpl.java:151`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/impl/MonitorAcmeAccountServiceImpl.java:84`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/impl/MonitorAcmeCertificateServiceImpl.java:87` |
| `@ConditionalOnProperty` | 2 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/config/AcmeAutoConfiguration.java:26`<br>`spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/job/AcmeCertificateRenewJob.java:21` |
| `@ConditionalOnClass` | 1 | `spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/service/AcmeCertificateAsyncService.java:46` |

## 使用流程（按注解）

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
