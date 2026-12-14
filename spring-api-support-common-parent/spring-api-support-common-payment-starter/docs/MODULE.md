模块：spring-api-support-common-payment-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：支付系统 - 商户管理、支付渠道配置、订单管理、状态机（spring-api-support-common-payment-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 1 条（com.chua.payment.support.configuration.PaymentAutoConfiguration）
- 协作契约：提供 SPI：无；消费 SPI：无（ServiceProvider.of 命中 0 处）
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 CouponController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/CouponController.java；端点 /coupon、/issue、/mine 等 4 项 |
| 控制器 CouponTemplateController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/CouponTemplateController.java；端点 /{id}、/coupon-template、/page |
| 控制器 CurrentAccountOrderController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/external/CurrentAccountOrderController.java；端点 /account、/orders、/orders/{id} 等 6 项 |
| 控制器 CurrentAccountWalletController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/external/CurrentAccountWalletController.java；端点 /account/wallet、/log/page、/order/page 等 8 项 |
| 控制器 MerchantChannelController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MerchantChannelController.java；端点 /{id}、/{id}/disable、/{id}/enable 等 7 项 |
| 控制器 MerchantController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MerchantController.java；端点 /{id}、/{id}/activate、/{id}/deactivate 等 5 项 |
| 控制器 MerchantSettingController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/MerchantSettingController.java；端点 /{merchantId}/payment-config、/{merchantId}/wallet-limit、/merchant |
| 控制器 MpWalletController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/external/MpWalletController.java；端点 /log/page、/mp/wallet、/order/page 等 5 项 |
| 控制器 OrderConfigController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/OrderConfigController.java；端点 /order-config、/partitions、/partitions/{businessType} 等 6 项 |
| 控制器 OrderController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/OrderController.java；端点 /{id}、/{id}/cancel、/{id}/complete 等 15 项 |
| 控制器 PaymentGlobalConfigController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentGlobalConfigController.java；端点 /payment-global-config |
| 控制器 PaymentNotifyController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentNotifyController.java；端点 /alipay/pay/{channelId}、/alipay/pay/{channelId}/{orderNo}、/alipay/pay/{orderNo}/{merchantId} 等 13 项 |
| 控制器 PaymentOpsController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentOpsController.java；端点 /dashboard/summary、/notify/error/{id}/retry、/notify/error/page 等 6 项 |
| 控制器 PaymentQrCodeController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PaymentQrCodeController.java；端点 /generate、/image、/qrcode 等 4 项 |
| 控制器 PrepayController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/PrepayController.java；端点 /consume、/order、/prepay 等 4 项 |
| 控制器 ProfitSharingController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/ProfitSharingController.java；端点 /orders/{sharingOrderNo}、/orders/{sharingOrderNo}/returns、/orders/page 等 5 项 |
| 控制器 ProfitSharingReceiverController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/ProfitSharingReceiverController.java；端点 /{id}、/{id}/disable、/{id}/enable 等 5 项 |
| 控制器 ReconciliationController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/ReconciliationController.java；端点 /diffs/page、/reconciliation、/run 等 6 项 |
| 控制器 RefundOrderController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/RefundOrderController.java；端点 /{id}、/{id}/fail、/{id}/success 等 6 项 |
| 控制器 StockController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/StockController.java；端点 /{productId}、/{productId}/adjust、/alerts 等 7 项 |
| 控制器 TransactionController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/TransactionController.java；端点 /{id}、/merchant/{merchantId}、/order/{orderNo} 等 5 项 |
| 控制器 WalletAccountController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WalletAccountController.java；端点 /account、/account/log/page、/account/page 等 5 项 |
| 控制器 WalletNotifyController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WalletNotifyController.java；端点 /{orderType}/{orderNo}、/notify/wallet |
| 控制器 WalletOrderController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WalletOrderController.java；端点 /{orderNo}、/page、/recharge 等 6 项 |
| 控制器 WalletWithdrawApprovalController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WalletWithdrawApprovalController.java；端点 /{id}、/{id}/approve、/{id}/reject 等 7 项 |
| 控制器 WechatPayScoreOrderController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/controller/WechatPayScoreOrderController.java；端点 /{outOrderNo}、/{outOrderNo}/cancel、/{outOrderNo}/complete 等 6 项 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-common-payment-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成

- ~~codec 旧名切换（PaymentCipherService 的 `AesCipher`→`AesSymmetricCipher`）~~（2026-12-14，证据：spring-api-support-common-payment-starter mvn -o compile EXIT=0；多密钥兼容解密顺序不变）
- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）

## 5. 任务：进行中

- 会员开通与商品折扣（2026-12-14 开始）：新增会员套餐/用户会员/开通订单域（套餐折扣率、适用商品/商户/渠道范围、时长、重复购买开关与续期叠加、时间轮过期处理、支付成功开通钩子）；商品预览左属性右商品（前端）。完成后以编译+浏览器验收证据回写 §4/§6/§7。

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：CouponController、CouponTemplateController、MerchantChannelController、MerchantController、MerchantSettingController、OrderConfigController
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 9 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
