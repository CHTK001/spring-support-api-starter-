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

- ~~支付宝沙箱网关换域（旧域证书过期导致沙箱不可用）~~（2026-12-17，证据：旧 `openapi.alipaydev.com` 证书 `NotAfter=2026-06-05` 仍过期（本机 curl `SEC_E_CERT_EXPIRED`），官方沙箱已迁 `openapi-sandbox.dl.alipaydev.com`（证书有效到 2027-05-23，`GET gateway.do` 返回真实报文 `isv.invalid-app-id`）；`AlipayPaymentChannel` 沙箱默认网关已改新域并抽常量，`mvn -o clean install` BUILD SUCCESS；本模块的凭据自检因此不再必然报 `NETWORK_ERROR`。**沙箱端到端（查单/退款/回调）仍未实测**：194 无 payment 宿主；且渠道私钥在库内加密存储，裸库导出无法直接调上游（实测 SDK 报 `InvalidKeyException: Unable to decode key content`））
- ~~钱包下沉批次 2（spring 适配 + 只读切换）~~（2026-12-16~17，证据：新增 `wallet/WalletMybatisStore`（条件 UPDATE + `TransactionTemplate` + 唯一键并发开户兜底）、`wallet/MerchantWalletGate`、`wallet/PaymentWalletIdempotency`，`PaymentAutoConfiguration` 注册 `WalletStore`/`WalletMerchantGate`/`WalletIdempotency`/`WalletLedger` 四 Bean（`@ConditionalOnMissingBean`）；`getAccount` 改走内核；pom 增 wallet starter 与 test-scope junit/h2。存储层门户测试 `WalletMybatisStoreTest` **10/10**：开户幂等、可用加减、扣负数返回空、冻结/解冻往返、冻结不足、扣冻结不足、流水命中、事务提交双落库、事务回滚双撤销、并发开户只留一行）
- ~~钱包下沉批次 3（写路径切换 + 删旧动账实现）~~（2026-12-17，证据：`recharge/pay/refund/transfer(OpDTO|DTO)/withdraw(request|DTO)/freezeForWithdraw/confirmWithdraw/cancelWithdraw/refundWithdraw` 共 12 个写入口全部改走 `WalletLedger`（`change/freeze/unfreeze/confirmFrozen/refundAfterWithdrawFailed`），统一经 `PaymentLockSupport` 做账户级锁与 `WalletException→PaymentException` 翻译（`PaymentLockSupport.translate`，业务方法里不再逐个 try-catch）；删除 `applyChange`/`doApplyChange`/`ensureAccountEnabled` 与 `IdempotentTemplate`/`PaymentIdempotentSupport` 字段（提现冻结不再用独立幂等键，改为内核幂等 + 流水判重）。`mvn -o compile` BUILD SUCCESS；服务层门户测试 `WalletAccountServiceLedgerTest` **10/10**（真实 MyBatis-Plus + H2）：充值写 IN 流水与前后余额、支付扣减、余额不足抛「钱包余额不足」且不留流水、退款入账、转账两账户各一条流水且禁止自转、冻结→到账确认（流水按冻结余额记 60→0）、冻结→取消且重复取消被拒、提现失败退还重复调用只加一次、直接提现扣款、商户未启用钱包被拒、`getAccount` 读路径与写路径同源。模块测试合计 **20/20**。**真实 MySQL 与 19127 运行态仍未回归**：194 已收敛为只跑 monitor，无 payment 宿主）

- ~~非微信渠道凭据自检（查单只读探测 + 错误分类）~~（2026-12-16，证据：`probeNonWechatCredential` 覆盖支付宝/易支付/QQ/银联/京东/PayPal，先用「不存在探测单号」查单，再经 `classifyProbe` **按「网络/TLS → 凭据 → 受理」顺序**归类——顺序不得调换，否则 TLS/证书失败会落进「上游已受理」被误报成凭据通过（实测支付宝沙箱 `certificate_expired` 首版即误判为 OK，已修）；钱包与运营网关标 `UNSUPPORTED` 并说明原因。`mvn -o compile` EXIT=0，19127 已部署 `SHA=61526508…35A43F` 并 health 200；复测钱包支付/退款净额 0、支付宝沙箱下单出真实 `alipay.trade.page.pay` 表单（action=`openapi.alipaydev.com`），自检如实回 `NETWORK_ERROR`）
- ~~支付 SPI 下沉 utils 并改为桥接消费（本模块删除原契约与 10 个渠道实现）~~（2026-12-15~16，证据：旧包名 grep = 0；`mvn -o compile` EXIT=0；19127 整批 26 jar 发版 SHA 双端核对 `SHA_BAD=0`、health 200；SPI 探针 16/16 与 7/7 实现可加载）
- ~~开通渠道目录与订单增加能力标签（按 SPI 实时判定已实现，资金状态单独标注）~~（2026-12-16，证据：`PaymentMethodGuideVO` 增 `implemented/supportLabel/acceptanceLabel`，`OrderVO` 增 `channelImplemented/channelSupportLabel`；部署 jar javap 可见新字段；前端 dist 的 `MerchantChannelsView-*` 含「暂未实现」「资金未实测」、`PaymentOrdersView-*` 含「暂未实现，不能发起支付」）
- ~~订单侧联动能力：未实现渠道拒绝建单与发起支付~~（2026-12-16，证据：`requireChannelImplemented` 在 `createOrder` 预下单前与 `payOrder` 发起前生效，文案「该支付方式当前版本暂未实现」，不再落到渠道层弱语义）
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

- 渠道页能力可用性增强（2026-12-16 开始）：#1 渠道弹窗按渠道渲染凭据字段并与后端必填同源、#2 目录加载失败态、#3 新增「支付能力矩阵」弹窗、#4 新渠道补退款通知地址与银联网关高级项。代码与编码校验已完成（单文件 SFC 解析 SCRIPT_OK/TEMPLATE_OK）；按 2026-12-16 新规不做 build 门禁，浏览器点选验收待有 payment 宿主可用时补跑

## 6. 任务：未完成

- 钱包下沉后的真实 MySQL 与宿主回归（2026-12-17 起挂起）：H2 已覆盖条件更新/事务/并发开户与 12 个写入口的业务结论，但真实 MySQL 下的 `DECIMAL` 往返、`setSql` 拼接执行、唯一键错误码翻译（H2 23505 / MySQL 1062）以及 19127 上的余额查询/流水查询/扫码支付仍未实测。前置：payment 宿主恢复运行（194 现只跑 monitor，payment 无计划任务，需 WMI 拉起）。
- 生产渠道真实资金未验收（原因：无生产凭据；前置：生产渠道凭据到位）
- 小程序端调起接口未提供（原因：需要小程序 SDK，后续版本给；当前只做服务端下单，`WECHAT/MINI_PROGRAM` 在目录里标「已实现 + 资金未实测」，客户端调起能力未标支持）

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：CouponController、CouponTemplateController、MerchantChannelController、MerchantController、MerchantSettingController、OrderConfigController、MemberController（`/member/*`）
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 9 个内部模块。会员：全局 `member_repeat_purchase` 默认 false（未过期不可再购，开启后从当前到期时刻叠加）；到期由进程内 `Timer` 时间轮回调置 EXPIRED，`MemberExpiryTask` 每分钟扫描兜底并在启动时重登记；开通订单独立表 `pay_member_order`，支付收口幂等（PAID 直接回读）。普通下单会员折扣在券抵扣后叠加，唯一口径是 `MemberService.previewDiscount`；渠道比较做枚举/中文别名归一（后端枚举为主）
- 易踩坑：字段注解后紧跟 Javadoc 的写法在本模块会触发 Lombok 解析失败（新实体须 Javadoc 在注解前）；`PaymentGlobalConfig` 为显式导入清单，新增 `FieldStrategy` 须补 import；19127 部署须整组 jar 一致、WMI 脱离 SSH 会话拉起，判活以 `/actuator/health` 200 为准；同业务单号幂等回读必须在待支付上限校验之前，否则上限为 1 时重复下单会被误拒；**动账异常翻译只放在 `PaymentLockSupport.translate` 一处**——锁已负责超时（抛「该操作正在处理中」）与释放，业务方法不要逐个 try-catch，也不要在 Service 里再包一层；`WalletException` 是 utils 层类型，漏翻译会以 500 抛给前端；**IJPay 的 `AliPayApiConfig` 必须在 `build()` 之前设全部字段**——`build()` 内部用当前字段构造 `DefaultAlipayClient`，build 之后再 `setServiceUrl` 不重建客户端，报「serviceUrl 未被赋值」（首个下单请求即暴露）；**凭据自检的错误分类必须网络优先**，且**沙箱网关已换域名**：旧 `openapi.alipaydev.com` 的证书 2026-06-05 过期（2026-12-17 复验 `NotAfter=2026-06-05`，curl `SEC_E_CERT_EXPIRED`），任何联网请求都抛 `PKIX path validation failed`；官方沙箱已迁到 `openapi-sandbox.dl.alipaydev.com`（证书有效到 2027-05-23，实测返回真实网关报文 `isv.invalid-app-id`），`AlipayPaymentChannel` 的沙箱默认网关已改为新域，`extConfig.serverUrl` 仍优先覆盖。**别用裸库导出的渠道私钥直连上游**：`pay_merchant_channel` 的私钥列是加密存储（MyBatis 字段加密），裸 SQL 拿到的是密文，SDK 会报 `InvalidKeyException: Unable to decode key content`——这不是密钥错，只有跑在宿主里的服务才拿得到明文；**给 `WalletStore` 写单测时 Environment 必须用 `SpringManagedTransactionFactory`**——用 `JdbcTransactionFactory` 时 `SqlSessionTemplate` 抛 `SqlSessionFactory must be using a SpringManagedTransactionFactory in order to use Spring transaction synchronization`，事务同步失效（也就测不出回滚）；测试里还要 `setLocalCacheScope(STATEMENT)`，否则同一会话 `selectById` 会读到一级缓存旧值。`MybatisSqlSessionFactoryBean` 在 `mybatis-plus-spring`（本模块未依赖），测试改用 core 的 `MybatisSqlSessionFactoryBuilder` + `SqlSessionTemplate` 即可，不要为测试新增 mybatis-plus-spring 依赖
- 最近一次大任务结论：2026-12-16 支付 SPI 已整体下沉 `utils-support-pay-*`（微信 v2/v3、支付宝、银联、京东、PayPal、QQ，共 17 个源文件、0 个 Spring 引用），本模块只保留 `PaymentChannelBridge` 桥接与订单编排；**钱包余额/流水业务（39 个 Wallet 源文件）仍在 spring-api，尚未按 `docs/WALLET-DOWN-MIGRATION.md` 下沉**，utils 侧只有形状适配器 `WalletPaymentChannel`。开通目录与订单均带能力标签（`implemented`/`supportLabel`/`acceptanceLabel`、`channelImplemented`/`channelSupportLabel`），未实现渠道在建单与发起支付前即被拒绝。真链路复测（19127）：钱包 1.00 下单→PAID→退款→REFUNDED、余额净变化 0；支付宝沙箱 0.01 下单并出真实 `alipay.trade.page.pay` 表单（action=沙箱网关）；非微信渠道凭据自检可用且如实区分网络/凭据失败。2026-12-14 会员域落地并经浏览器验收 18/18 收口；2026-12-15 会员折扣接入普通下单计价并经 14/14 收口；同日多商品明细逐行命中并经 13/13 收口；同日 GraalVM AOT 适配（状态机静态转移表、删除框架残留监听）经 19127 真实流转回读收口，原生镜像全程未实测。验收数据均精确清理归零
