# spring-api-support-common-payment-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 372 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 30"]
  L_Service["Service · 37"]
  L_ServiceImpl["ServiceImpl · 35"]
  L_Mapper["Mapper · 36"]
  L_Entity["Entity · 36"]
  L_VO["VO · 42"]
  L_DTO["DTO · 50"]
  L_Configuration["Configuration · 3"]
  L_AutoConfiguration["AutoConfiguration · 2"]
  L_Endpoint["Endpoint · 1"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_VO
  L_VO -.-> L_DTO
  L_DTO -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Endpoint
```

| 层 | 文件数 |
| --- | --- |
| Controller | 30 |
| Service | 37 |
| ServiceImpl | 35 |
| Mapper | 36 |
| Entity | 36 |
| VO | 42 |
| DTO | 50 |
| Configuration | 3 |
| AutoConfiguration | 2 |
| Endpoint | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_payment_support_dto["com.chua.payment.support.dto · 80"]
  P_com_chua_payment_support_service["com.chua.payment.support.service · 66"]
  P_com_chua_payment_support_vo["com.chua.payment.support.vo · 46"]
  P_com_chua_payment_support_entity["com.chua.payment.support.entity · 36"]
  P_com_chua_payment_support_mapper["com.chua.payment.support.mapper · 36"]
  P_com_chua_payment_support_controller["com.chua.payment.support.controller · 29"]
  P_com_chua_payment_support_enums["com.chua.payment.support.enums · 15"]
  P_com_chua_payment_support_stat["com.chua.payment.support.stat · 13"]
  P_com_chua_payment_support_task["com.chua.payment.support.task · 11"]
  P_com_chua_payment_support_configuration["com.chua.payment.support.configuration · 10"]
  P_com_chua_payment_support_event["com.chua.payment.support.event · 6"]
  P_com_chua_payment_support_rpc["com.chua.payment.support.rpc · 6"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| CouponController | `/coupon` | 3 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/CouponController.java |
| CouponTemplateController | `/coupon-template` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/CouponTemplateController.java |
| CurrentAccountOrderController | `/account` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/external/CurrentAccountOrderController.java |
| CurrentAccountWalletController | `/account/wallet` | 8 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/external/CurrentAccountWalletController.java |
| MpWalletController | `/mp/wallet` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/external/MpWalletController.java |
| MemberController | `/member` | 15 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MemberController.java |
| MerchantChannelController | `/channel` | 10 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MerchantChannelController.java |
| MerchantController | `/merchant` | 7 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MerchantController.java |
| MerchantSettingController | `/merchant` | 4 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MerchantSettingController.java |
| OrderConfigController | `/order-config` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/OrderConfigController.java |
| OrderController | `/order` | 16 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/OrderController.java |
| PaymentGlobalConfigController | `/payment-global-config` | 2 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentGlobalConfigController.java |
| PaymentNotifyController | `/notify` | 12 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentNotifyController.java |
| PaymentOpsController | `/ops` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentOpsController.java |
| PaymentQrCodeController | `/qrcode` | 3 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentQrCodeController.java |
| PrepayController | `/prepay` | 4 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PrepayController.java |
| ProductController | `/product` | 13 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/ProductController.java |
| ProfitSharingController | `/profit-sharing` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/ProfitSharingController.java |
| ProfitSharingReceiverController | `/profit-sharing/receiver` | 7 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/ProfitSharingReceiverController.java |
| ReconciliationController | `/reconciliation` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/ReconciliationController.java |
| RefundOrderController | `/refund` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/RefundOrderController.java |
| RpcAuditController | `/rpc/audit` | 1 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/RpcAuditController.java |
| StockController | `/stock` | 7 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/StockController.java |
| TransactionController | `/transaction` | 4 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/TransactionController.java |
| WalletAccountController | `/wallet` | 4 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WalletAccountController.java |
| WalletNotifyController | `/notify/wallet` | 1 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WalletNotifyController.java |
| WalletOrderController | `/wallet/order` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WalletOrderController.java |
| WalletWithdrawApprovalController | `/wallet/withdraw-approval` | 6 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WalletWithdrawApprovalController.java |
| WechatPayScoreOrderController | `/wechat/payscore/order` | 6 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WechatPayScoreOrderController.java |
| PaymentStatController | `/stat` | 5 | spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/stat/PaymentStatController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.payment.support.configuration.PaymentAutoConfiguration`
- `com.chua.payment.support.configuration.PaymentEndpointAutoConfiguration`

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
