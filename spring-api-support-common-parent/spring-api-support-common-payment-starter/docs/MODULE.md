模块：spring-api-support-common-payment-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-payment-starter｜构建：pom.xml｜最后更新：2026-12-15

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
- ~~会员套餐/用户会员/开通订单域与商品折扣试算~~（2026-12-14，证据：`mvn -o compile` EXIT=0；19127 已部署新版 jar（SHA `174EF71C…C540C`，旧 jar 备份 `payment-common-20261214-195039.jar`）并回读 `/member/plan/page` 200；浏览器验收 `prod-member-preview.json` 18/18，截图 `MB-*`。重复购买开关关闭拒绝、开启续期叠加（到期 `2027-01-13→2027-02-12`）、时间轮到期与启动扫描兜底均有代码与链路证据；验收数据已按精确单号 `MO1,MO2`/套餐名清理回零）
- ~~会员折扣接入普通下单计价（含渠道归一化与幂等顺序修复）~~（2026-12-15，证据：`mvn -o compile` EXIT=0；19127 已部署新版 jar（SHA `783C7BA3…F55D`，旧 jar 备份 `payment-common-20261214-235537.jar`）；浏览器验收 `prod-member-order-discount.json` 14/14，截图 `MBD-*`。普通下单 100 元命中 9 折（应付 90/优惠 10）、同业务单号幂等回读同额、无会员对照 100 原价、WALLET/WECHAT 渠道口径同源；验收数据已按精确业务单号清理归零）
- ~~会员折扣多商品明细逐行命中（可选明细入参、行优惠落快照、合计校验）~~（2026-12-15，证据：`mvn -o compile` EXIT=0；19127 已部署新版 jar（SHA `0F90CEF4…CE`，旧 jar 备份 `payment-common-20261215-080448.jar`）；浏览器验收 `prod-member-lines-discount.json` 13/13，截图 `MBL-*`。两行下单仅命中行折扣（60 元命中行优惠 6、40 元未命中行优惠 0，应付 94），明细两行落库回读、无会员对照两行优惠均为 0、合计不一致被拒；验收数据已按精确业务单号清理归零）
- ~~WxJava 钉版升级（根 POM 4.7.3.B → 4.8.7.B，仅收口钉版）~~（2026-12-15，证据：`dependency:tree -Dverbose` 确认 `weixin-java-pay/common 4.8.7.B`、传递版本无降级；模块编译红仅 `ProductStockServiceImpl` 引未落盘的 `Product/ProductMapper`，4.7.3.B 同口径对照同样 10 条，与本次升级无关。微信渠道实际走官方 SDK 网关 `TencentWechatPayGateway`，`weixin-java-pay` 在本模块仍零源码引用）
- ~~GraalVM Native AOT 适配：订单状态机静态转移表并清理框架残留~~（2026-12-15，证据：增量编译 EXIT=0；19127 已部署新版 jar（SHA `93FB407C…2F3E4`，旧 jar 备份 `payment-common-20261215-085235.jar`）并回读 `/actuator/health` 200；浏览器验收 `prod-statemachine-verify.json` 主断言全过（建单 PENDING→取消 CANCELLED 回读），状态日志明细 `PENDING->CANCELLED/CANCEL` 落库回读；验收单已按精确业务单号清理归零。注：`clean compile` 因他会话未落盘的 `Product/ProductMapper` 源码失败，与本改动无关，发布走增量基线。原生镜像 `process-aot` 全程未实测）
- ~~删除零引用依赖 `weixin-java-pay`（R7）：删模块声明与 API 根 DM 钉版~~（2026-12-15，证据：源码 `binarywang/WxPay` 0 命中；`mvn -o validate` EXIT=0；`dependency:tree` 无 binarywang、commons-io 仍 2.22.0；`clean compile` 错误仅 `ProductStockServiceImpl` 引未落盘的 `Product/ProductMapper` 10 条，与升级前基线一致。微信渠道走官方 SDK 网关，WxJava 唯一真实消费方保留在 utils 腾讯模块）
- ~~微信支付 UI/功能增强（后端三项）~~（2026-12-15，证据：`mvn -o compile` EXIT=0；19127 已部署新版 jar 并真链回读：渠道自检端点对探针渠道回 `CREDENTIAL_INVALID`/200、分账同步端点就绪、订单详情 `channelPayload` 含交易号与脱敏报文。注：部署时发现 194 lib 与工作区源码存在接口改名批漂移（`AesSymmetricCipher`/`Sm4SymmetricCipher`/`PolicyModule`/`FileEngine.syncOnWrite`），已同批替换 5 个 jar 并对 `PasswordUtils` 做单类旧 FQN 注入恢复登录（备份均带日期后缀），根因是并发会话接口改名未整组发布）

## 5. 任务：进行中

- 会员多行折扣试算端点暴露（2026-12-15 开始）：`MemberController` 新增逐行试算（复用 `previewDiscountLines` 唯一口径），供前端会员页多行试算与第十二轮下单口径对账；完成后以增量编译 + 部署 19127 回读证据回写 §4/§6/§7
- 暂无

## 6. 任务：未完成

- 生产渠道真实资金未验收（原因：无生产凭据；前置：生产渠道凭据到位）

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：CouponController、CouponTemplateController、MerchantChannelController、MerchantController、MerchantSettingController、OrderConfigController、MemberController（`/member/*`）
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 9 个内部模块。会员：全局 `member_repeat_purchase` 默认 false（未过期不可再购，开启后从当前到期时刻叠加）；到期由进程内 `Timer` 时间轮回调置 EXPIRED，`MemberExpiryTask` 每分钟扫描兜底并在启动时重登记；开通订单独立表 `pay_member_order`，支付收口幂等（PAID 直接回读）。普通下单会员折扣在券抵扣后叠加，唯一口径是 `MemberService.previewDiscount`；渠道比较做枚举/中文别名归一（后端枚举为主）
- 易踩坑：字段注解后紧跟 Javadoc 的写法在本模块会触发 Lombok 解析失败（新实体须 Javadoc 在注解前）；`PaymentGlobalConfig` 为显式导入清单，新增 `FieldStrategy` 须补 import；19127 部署须整组 jar 一致、WMI 脱离 SSH 会话拉起，判活以 `/actuator/health` 200 为准；同业务单号幂等回读必须在待支付上限校验之前，否则上限为 1 时重复下单会被误拒
- 最近一次大任务结论：2026-12-14 会员域落地并经浏览器验收 18/18 收口；2026-12-15 会员折扣接入普通下单计价并经 14/14 收口；同日多商品明细逐行命中并经 13/13 收口；同日 GraalVM AOT 适配（状态机静态转移表、删除框架残留监听）经 19127 真实流转回读收口，原生镜像全程未实测。验收数据均精确清理归零
