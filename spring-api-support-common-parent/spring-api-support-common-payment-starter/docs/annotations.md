# spring-api-support-common-payment-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@ConfigurationProperties` | 4 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentCallbackProperties.java:29`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentProviderProperties.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentQrCodeProperties.java:19` |
| `@RestController` | 30 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/CouponController.java:32`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/CouponTemplateController.java:35`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/external/CurrentAccountOrderController.java:34` |
| `@Configuration` | 2 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/config/RedisConfig.java:20`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentOauthWhitelistConfiguration.java:24` |
| `@AutoConfiguration` | 2 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:47`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentEndpointAutoConfiguration.java:29` |
| `@Component` | 27 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/cache/PaymentMerchantCache.java:29`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/channel/bridge/PaymentChannelBridge.java:38`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/config/MetaObjectHandlerConfig.java:16` |
| `@Service` | 36 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/rpc/client/UserPaymentRpcServiceImpl.java:28`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/rpc/PaymentOrderRpcServiceImpl.java:38`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/rpc/WalletRpcServiceImpl.java:32` |
| `@Mapper` | 33 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/mapper/CouponMapper.java:14`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/mapper/CouponTemplateMapper.java:14`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/mapper/MemberOrderMapper.java:14` |
| `@MapperScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:48` |
| `@ComponentScan` | 1 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:49` |
| `@Job` | 10 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:37`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/task/MemberExpiryTask.java:126`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/task/PaymentNotifyCleanupTask.java:85` |
| `@Permission` | 50 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/CouponTemplateController.java:38`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MemberController.java:47`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MerchantChannelController.java:35` |
| `@TokenForIgnore` | 1 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentQrCodeController.java:58` |
| `@WebEndpoint` | 1 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/endpoint/PaymentOpsEndpoint.java:44` |
| `@EventListener` | 2 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/listener/ProfitSharingEventListener.java:34`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/task/MemberExpiryTask.java:45` |
| `@Transactional` | 118 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/service/impl/CouponServiceImpl.java:68`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/service/impl/CouponTemplateServiceImpl.java:55`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/service/impl/MemberServiceImpl.java:135` |
| `@Import` | 2 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:42` |
| `@ConditionalOnProperty` | 14 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:31`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentEndpointAutoConfiguration.java:31`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentOpsController.java:44` |
| `@ConditionalOnClass` | 2 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentEndpointAutoConfiguration.java:30`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentOauthWhitelistConfiguration.java:25` |
| `@ConditionalOnMissingBean` | 8 | `spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/config/MetaObjectHandlerConfig.java:17`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:30`<br>`spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentEndpointAutoConfiguration.java:47` |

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
