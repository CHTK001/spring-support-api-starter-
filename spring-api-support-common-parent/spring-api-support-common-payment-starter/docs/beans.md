# spring-api-support-common-payment-starter · Spring Bean 清单

> 从 `@Configuration` / `@AutoConfiguration` 类中的 `@Bean` 方法自动抽取（2026-12-18）。条件装配的生效判断以宿主环境为准。

| Bean 名称 | 返回类型 | 声明类 | 条件 | 位置 |
| --- | --- | --- | --- | --- |
| `defaultUserOpenIdResolver` | `UserOpenIdResolver` | PaymentAutoConfiguration | `@ConditionalOnMissingBean(UserOpenIdResolver.class)` | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:54 |
| `paymentServiceInfoContributor` | `ServiceInfoContributor` | PaymentAutoConfiguration | — | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:67 |
| `walletStore` | `WalletStore` | PaymentAutoConfiguration | `@ConditionalOnMissingBean(WalletStore.class)` | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:79 |
| `walletMerchantGate` | `WalletMerchantGate` | PaymentAutoConfiguration | `@ConditionalOnMissingBean(WalletMerchantGate.class)` | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:95 |
| `walletIdempotency` | `WalletIdempotency` | PaymentAutoConfiguration | `@ConditionalOnMissingBean(WalletIdempotency.class)` | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:107 |
| `walletLedger` | `WalletLedger` | PaymentAutoConfiguration | `@ConditionalOnMissingBean(WalletLedger.class)` | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentAutoConfiguration.java:119 |
| `paymentOpsEndpoint` | `PaymentOpsEndpoint` | PaymentEndpointAutoConfiguration | `@ConditionalOnMissingBean` | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentEndpointAutoConfiguration.java:46 |
| `paymentOauthWhitelistInitializer` | `SmartInitializingSingleton` | PaymentOauthWhitelistConfiguration | — | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentOauthWhitelistConfiguration.java:37 |

共 **8** 个 `@Bean`。宿主可用 `ApplicationContext#getBeanNamesForType` 复核实际装配结果。
