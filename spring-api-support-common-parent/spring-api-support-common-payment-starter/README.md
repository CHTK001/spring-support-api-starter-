# spring-api-support-common-payment-starter

支付系统服务端 starter：承载商户管理、支付渠道配置、支付订单与退款、钱包账户与订单、微信支付分、第三方异步通知回调以及支付运营台等能力。
模块不提供全局开关，引入依赖并配合数据源后即通过自动配置装配（调度与运营台能力可单独关闭）。

## 一、模块能力

本模块为单 Maven 模块，无子模块；渠道能力由 `com.chua.payment.support.channel.impl` 包内的 10 个渠道实现类承载，
实际网关调用通过提供方 SPI（`AliyunAlipayGateway` / `TencentWechatPayGateway`）分发到 `spring-support-aliyun-starter` 与 `spring-support-tencent-starter`。

| 能力域 | 关键类 | 入口 |
|:-------|:-------|:-----|
| 自动配置 | `PaymentAutoConfiguration` | `META-INF/spring/...AutoConfiguration.imports` |
| 商户管理 | `MerchantService` / `MerchantController` | `GET/POST /merchant` |
| 渠道管理 | `MerchantChannelService` / `MerchantChannelController` | `/channel`（含 `/channel/catalog` 支付方式目录） |
| 商户支付配置 | `MerchantPaymentConfigService` | `/merchant/{merchantId}/payment-config`（`MerchantSettingController`） |
| 订单管理 | `PaymentOrderService` / `OrderController` | `/order`（创建/支付/同步/取消/退款/完成） |
| 退款单管理 | `PaymentRefundOrderService` / `RefundOrderController` | `/refund` |
| 交易流水 | `TransactionRecordService` / `TransactionController` | `/transaction` |
| 钱包账户 | `WalletAccountService` / `WalletAccountController` | `/wallet` |
| 钱包订单 | `WalletOrderService` / `WalletOrderController` | `/wallet/order`（充值/转账/提现） |
| 提现审批 | `WalletWithdrawApprovalService` / `WalletWithdrawApprovalController` | `/wallet/withdraw-approval` |
| 微信支付分 | `WechatPayScoreOrderService` / `WechatPayScoreOrderController` | `/wechat/payscore/order` |
| 账户自助 API | `CurrentAccountOrderController` / `CurrentAccountWalletController` / `MpWalletController` | `/account`、`/account/wallet`、`/mp/wallet` |
| 支付/退款/支付分回调 | `PaymentNotifyController`、`WalletNotifyController` | `/notify/**`（含 `/notify/wallet/**`） |
| 支付运营台 | `PaymentOpsController` / `PaymentDashboardService` | `/ops/**`（`plugin.payment.ops.enabled=true`） |
| 订单状态机 | `OrderStateMachineConfig` / `OrderStateMachineService` | 静态转移表（枚举→枚举，`nextState(from, event)`；不引入框架依赖） |
| 支付通道注册表 | `PaymentChannelRegistry` | 按 `channelType + channelSubType` 路由 `PaymentChannel` Bean |
| 提供方网关 SPI | `PaymentProviderGatewayRegistry` | `ServiceProvider` 加载支付宝/微信网关扩展 |
| 敏感字段加解密 | `PaymentCipherService`（AES + Base64） | 渠道 AppKey/私钥落库前加密 |
| 调度任务 | `PaymentManagedTask` 实现（7 个，`execute()` 标注 `@Job`） | `spring-support-job-starter` 派发；`plugin.payment.scheduler.enabled` 控制任务 Bean 创建 |
| 事件与日志 | `PaymentEventListener` / `PaymentEvent` 系列 | `plugin.payment.event.log-enabled=true` |
| OAuth 白名单 | `PaymentOauthWhitelistConfiguration` | 存在 `AuthClientProperties` 时反射合并 `/api/notify/**` |
| 服务信息登记 | `paymentServiceInfoContributor` | 控制台模块能力 |

### 渠道实现清单（channel.impl）

| 渠道类型 | 渠道子类型 | 关键类 | 网关方法 |
|:---------|:-----------|:-------|:---------|
| `WECHAT` / `EPAY` | `JSAPI` | `WechatJsapiPaymentChannel` | `TencentWechatPayGateway#jsapiPay` |
| `WECHAT` / `EPAY` | `NATIVE` | `WechatNativePaymentChannel` | `#nativePay` |
| `WECHAT` / `EPAY` | `MINI_PROGRAM` / `MINIPROGRAM` | `WechatMiniProgramPaymentChannel` | `#miniProgramPay` |
| `WECHAT` / `EPAY` | `H5` | `WechatH5PaymentChannel` | `#h5Pay` |
| `WECHAT` / `EPAY` | `APP` | `WechatAppPaymentChannel` | `#appPay` |
| `ALIPAY` | `WEB` | `AlipayWebPaymentChannel`（`FAST_INSTANT_TRADE_PAY`） | `AliyunAlipayGateway#pagePay` |
| `ALIPAY` | `WAP` | `AlipayWapPaymentChannel`（`QUICK_WAP_WAY`） | `#wapPay` |
| `ALIPAY` | `APP` | `AlipayAppPaymentChannel`（`QUICK_MSECURITY_PAY`） | `#appPay` |
| `WALLET` | `BALANCE` | `WalletBalancePaymentChannel` | 本地 `WalletAccountService#pay/refund` |
| `COMPOSITE` | `AGGREGATE_ROUTE` | `CompositeAggregateRoutePaymentChannel` | 按 extConfig `targetChannelId` 委派目标渠道 |

渠道类型枚举见 `PaymentChannelType`（微信支付/支付宝/易支付/运营网关/钱包）。

### 通用支付渠道 SPI（自 utils 层并入）

`com.chua.payment.spi.PaymentChannel` 及其请求/响应/场景/异常契约与两个渠道实现已并入本模块，包名与 SPI 名保持稳定，外部扩展仍可按原 SPI 名自注册：

| 契约 / 实现 | 说明 |
|:-----|:-----|
| `com.chua.payment.spi.PaymentChannel` | `@Spi` 契约；`pay` 为必需方法，`query` / `close` / `refund` 默认抛 `UnsupportedOperationException`；`getChannel(name)` 经 `ServiceProvider` 取扩展 |
| `com.chua.payment.support.PaymentRequest` / `PaymentResponse` | 统一支付请求与响应（Builder） |
| `com.chua.payment.support.Scene` | `APP` / `MINI_APP` / `H5` / `BAR_CODE` / `NATIVE` / `JSAPI` |
| `com.chua.payment.support.PayException` | 支付异常，携带渠道错误码 |
| `com.chua.payment.spi.alipay.AlipayProvider`（SPI 名 `alipay`） | 基于 `DefaultAlipayClient`，覆盖 `APP` / `MINI_APP` / `H5` / `BAR_CODE` / `NATIVE`；配置类 `AlipayConfig` |
| `com.chua.payment.spi.tenpay.TenpayProvider`（SPI 名 `tenpay`） | 基于 WxJava `WxPayService`，覆盖 `JSAPI` / `MINI_APP` / `APP` / `H5` / `NATIVE` / `BAR_CODE`；配置类 `TenpayConfig` |

两个实现只覆写 `pay()`，查单、关单、退款仍落到契约默认的 `UnsupportedOperationException`；SPI 无参实例不携带商户配置，需要真实下单时用 `AlipayProvider(AlipayConfig)` / `TenpayProvider(TenpayConfig)` 构造。索引在 `META-INF/extensions/com.chua.payment.spi.PaymentChannel`，扩展方按同一文件追加实现类 FQN。

业务下单主链路仍走上面的 `PaymentChannelRegistry` + `channel.impl` 渠道实现 + 提供方网关 SPI（订单、退款、回调、状态机都在那条链上）；通用 SPI 是面向外部扩展的独立渠道入口，两者按 `channelType + channelSubType` 与 SPI 名区分，不互相路由。

## 二、依赖与引入

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-payment-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

关键依赖：

| 依赖 | 作用 |
|:-----|:-----|
| `spring-webmvc`（`provided`） | REST 控制器编译契约；Web 容器由部署壳声明 |
| `spring-support-common-starter` | `ServiceInfoContributor`、统一返回/异常、`AuthService` / `CurrentUser` / `Permission` 共享契约 |
| `spring-support-mybatis-starter` | MyBatis 与数据源适配；模块自动配置扫描自己的 Mapper |
| `spring-support-redis-starter` | Redis（模块内仅声明 `RedisTemplate` 序列化方案，业务代码未使用） |
| `spring-support-swagger-starter`（`provided`） | OpenAPI 文档标注（`@Tag`/`@Operation`）；文档运行时由部署壳声明 |
| `spring-support-tencent-starter` | 微信支付网关 SPI（`TencentWechatPayGateway`） |
| `spring-support-aliyun-starter` | 支付宝网关 SPI（`AliyunAlipayGateway`） |
| `weixin-java-pay` | 通用支付 SPI 的 `tenpay` 实现（WxJava `WxPayService`）；版本在 API 根 POM 单源管理 |
| `spring-support-job-starter` | `@Job` 注解与调度派发（内置任务统一接入任务平台） |

本模块的父坐标是 `spring-api-support-common-parent:4.0.0.51`，版本统一在 API 根 POM 管理（当前继承 `spring-boot-starter-parent:4.1.2`，Java 25）。可执行入口为 `spring-api-support-payment-starter`；数据库驱动、Web 容器及部署级实现由该部署壳提供。

登录身份经 `PaymentAccountPrincipalResolver` 从 common 的 `AuthService` / `CurrentUser` 解析，未接入鉴权、空用户标识与匿名标识 `"0"` 均不构成有效登录身份。支付模块不直接依赖 OAuth 客户端实现；宿主装有 `AuthClientProperties` 时，`PaymentOauthWhitelistConfiguration` 才合并 `/api/notify/**` 白名单。

## 三、配置项

配置前缀共 6 段：`plugin.payment.provider`、`plugin.payment.callback`、`plugin.payment.scheduler`、
`plugin.payment.ops`、`plugin.payment.security`（另兼容 `payment.encryption`）、`plugin.payment.event`。

### 3.1 提供方 SPI（`plugin.payment.provider`）

来源：`PaymentProviderProperties`（`@ConfigurationProperties(prefix = "plugin.payment.provider")`）。

| key | 默认值 | 说明 |
|:----|:-------|:-----|
| `plugin.payment.provider.default-spi` | `default` | 全局兜底 provider SPI 标识（`AbstractMerchantPaymentChannel.DEFAULT_PROVIDER_SPI`） |
| `plugin.payment.provider.alipay-spi` | `default` | 支付宝渠道 SPI（可选 `default`、`alipay` 等） |
| `plugin.payment.provider.wechat-spi` | `default` | 微信渠道 SPI（可选 `default`、`wechat-pay`、`epay` 等） |
| `plugin.payment.provider.epay-spi` | `epay` | 易支付渠道 SPI |

渠道级 `extConfig.providerSpi`（或 `providerExtension`/`spi`）优先级高于全局配置（见 `AbstractMerchantPaymentChannel#providerSpi`）。

### 3.2 回调地址（`plugin.payment.callback`）

来源：`PaymentCallbackProperties`（`@ConfigurationProperties(prefix = "plugin.payment.callback")`）。

| key | 默认值 | 说明 |
|:----|:-------|:-----|
| `plugin.payment.callback.base-url` | 无默认值 | 对外可访问的支付服务根地址，如 `https://pay.example.com`；仅作为 `pay_global_config.paymentNotifyBaseUrl` 的兜底初始化值，未配置时无法生成 scoped 默认回调地址 |

### 3.3 调度（`plugin.payment.scheduler`）

7 个内置任务统一接入 `spring-support-job-starter`：`execute()` 方法标注 `@Job`，由任务平台按注解 cron 派发；
任务调度与治理统一由 job-starter 提供，运维操作使用其控制台。
`pay_scheduler_config` 表已废弃，保留 DDL 仅为兼容存量部署。

| key | 默认值 | 说明 |
|:----|:-------|:-----|
| `plugin.payment.scheduler.enabled` | `true` | 是否创建 7 个内置调度任务 Bean（`matchIfMissing=true`） |
| `plugin.payment.scheduler.engine` | 已废弃 | 旧 internal/job 双引擎开关已随内置引擎下线，配置不再生效 |
| `plugin.payment.scheduler.platform-*` | 已废弃 | 旧调度平台转发配置已随平台 Ops 服务下线，配置不再生效 |

内置任务默认 Cron（`@Job` 注解声明）：

| taskKey | 默认 Cron | 任务说明 |
|:--------|:----------|:---------|
| `payment-order-timeout-scan` | `0 */10 * * * ?` | 按商户支付配置扫描超时订单并自动取消 |
| `payment-notify-retry` | `0 */5 * * * ?` | 扫描待重试回调异常并回放 |
| `payment-notify-cleanup` | `0 0 2 * * ?` | 清理已解决且超 30 天的回调异常 |
| `payment.order.partition.create` | `0 0 2 * * ?` | 订单分表创建 |
| `payment.order.partition.migrate` | `0 30 2 * * ?` | 订单分表数据迁移 |
| `payment.transaction.partition.create` | `0 0 3 * * ?` | 流水分表创建 |
| `payment.transaction.partition.migrate` | `0 30 3 * * ?` | 流水分表数据迁移 |

### 3.4 运营台（`plugin.payment.ops`）

| key | 默认值 | 说明 |
|:----|:-------|:-----|
| `plugin.payment.ops.enabled` | `true` | 是否暴露 `/ops/**` 运营接口（`matchIfMissing=true`）；非支付中心服务可关闭 |

### 3.5 加密（`plugin.payment.security` / 兼容 `payment.encryption`）

来源：`PaymentCipherService`（AES 原语复用 utils `AesSymmetricCipher` jdk 提供者：AES/CBC/PKCS5Padding，密文为「16 字节随机 IV + 密文」的 Base64；密钥归一化为 16 字节 UTF-8）。

| key | 默认值 | 说明 |
|:----|:-------|:-----|
| `plugin.payment.security.key` | 无（回退内置密钥） | 当前加密密钥；备选键名 `plugin.payment.security.encryption-key`、`plugin.payment.security.encryptionKey`、`payment.encryption.key` 等 |
| `plugin.payment.security.legacy-keys` | 无 | 历史兼容密钥列表（逗号分隔），解密时按「当前密钥 → 历史列表 → 内置密钥」依次尝试 |
| 内置兼容密钥 | `PaymentSystem16` | `LEGACY_DEFAULT_KEY`，未配置任何密钥时的加密/解密兜底 |

### 3.6 事件日志（`plugin.payment.event`）

| key | 默认值 | 说明 |
|:----|:-------|:-----|
| `plugin.payment.event.log-enabled` | `true` | `PaymentEventListener` 是否打印订单创建/支付成功/退款成功/回调接收/回调失败事件日志 |

### 3.7 逐项配置示例（按功能分组）

以下按功能分组逐项给出含义、默认值与 YAML 写法；键名均可在源码中找到
（`PaymentProviderProperties`、`PaymentCallbackProperties`、各任务/控制器/监听器上的
`@ConditionalOnProperty`、`PaymentCipherService` 读取的 Environment 键）。

**提供方 SPI（`PaymentProviderProperties`，前缀 `plugin.payment.provider`）**

```yaml
plugin:
  payment:
    provider:
      default-spi: default    # 含义：全局兜底 SPI；默认值：default；为空时解析仍回落 default
      alipay-spi: alipay      # 含义：支付宝渠道 SPI；默认值：default；为空时回落 default-spi
      wechat-spi: wechat-pay  # 含义：微信渠道 SPI；默认值：default；为空时回落 default-spi
      epay-spi: epay          # 含义：易支付渠道 SPI；默认值：epay；为空时仍按 epay 处理
```

**回调地址（`PaymentCallbackProperties`，前缀 `plugin.payment.callback`）**

```yaml
plugin:
  payment:
    callback:
      base-url: https://pay.example.com   # 含义：对外回调根地址；默认值：无（不配置则无法生成 scoped 默认回调地址）
```

**调度开关（7 个内置任务类上的 `@ConditionalOnProperty`）**

```yaml
plugin:
  payment:
    scheduler:
      enabled: true   # 含义：是否创建内置调度任务 Bean；默认值：true（matchIfMissing=true）
```

**运营台开关（`PaymentOpsController` 上的 `@ConditionalOnProperty`）**

```yaml
plugin:
  payment:
    ops:
      enabled: true   # 含义：是否暴露 /ops/** 运营接口；默认值：true（matchIfMissing=true）
```

**加解密密钥（`PaymentCipherService` 读取的 Environment 键，非绑定式配置类）**

```yaml
plugin:
  payment:
    security:
      key: change-me-16bytes             # 含义：当前加密密钥（16 字节 UTF-8）；默认值：无（回退内置 PaymentSystem16）
      legacy-keys: old-key-1,old-key-2   # 含义：历史兼容密钥列表（逗号分隔）；默认值：无
```

**事件日志（`PaymentEventListener` 上的 `@ConditionalOnProperty`）**

```yaml
plugin:
  payment:
    event:
      log-enabled: true   # 含义：是否打印支付事件日志；默认值：true（matchIfMissing=true）
```

### 3.8 完整 YAML 示例与生产注意事项

支付中心宿主的完整配置示例（数据源按实际环境替换）：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/payment
    username: root
    password: your-password

plugin:
  payment:
    callback:
      base-url: https://pay.example.com   # 必填：对外可访问根地址
    provider:
      default-spi: default
      alipay-spi: alipay
      wechat-spi: wechat-pay
      epay-spi: epay
    scheduler:
      enabled: true       # 非支付中心服务建议 false
    ops:
      enabled: true       # 非支付中心服务建议 false
    security:
      key: change-me-16bytes              # 渠道敏感字段加密密钥（16 字节 UTF-8）
      legacy-keys: old-key-1              # 密钥轮换期间保留旧密钥
    event:
      log-enabled: true
```

生产注意事项：

1. **`callback.base-url` 必须对外可达**：第三方网关需要公网访问回调地址；内网/联调环境可在
   `pay_global_config.payment_notify_base_url` 中维护联调地址，并用 `/ops/notify/error/{id}/retry` 手工重放。
2. **密钥管理**：`security.key` 建议使用 16 字节强随机值并纳入密钥管理，切勿以内置 `PaymentSystem16` 上生产；
   轮换时把旧密钥放入 `legacy-keys`，保证历史密文可读；密文格式为「16 字节随机 IV + 密文」的 Base64。
3. **SPI 标识与依赖对应**：`wechat-spi: wechat-pay`、`epay-spi: epay` 依赖 `spring-support-tencent-starter`
   的对应扩展，`alipay-spi: alipay` 依赖 `spring-support-aliyun-starter`；自研网关需按 `META-INF/extensions`
   注册并标 `@Spi`。
4. **渠道 Bean 需宿主注册**：`channel.impl` 的 10 个实现类未自动装配，未注册的渠道在下单/支付时报
   「暂不支持的支付方式」。
5. **调度与运营台按需关闭**：多服务共享依赖时，非支付中心实例建议 `scheduler.enabled=false`、
   `ops.enabled=false`，避免重复跑批与暴露运营接口；任务治理走 `spring-support-job-starter` 控制台。
6. **回调安全**：回调接口依赖 provider 网关验签（模块内不二次验签），务必保证网关扩展验签开启，
   并通过 OAuth 白名单仅放行 `/api/notify/**`。

## 四、快速开始

**第一步：引入依赖**（见「二、依赖与引入」），并保证已配置数据源与 Mapper 扫描（模块自动配置自带
`@MapperScan("com.chua.payment.support.mapper")`）。

**第二步：执行建表与种子数据脚本**（`spring-boot-sql` 初始化或手动执行）：

- `src/main/resources/db/init/V1.0__init_all_payment.sql`（全部表结构，如 `pay_merchant`、`pay_merchant_channel`、`pay_order`、`pay_transaction_record`、`pay_wallet_account`、`pay_global_config`、`pay_product`、`pay_stat_config` 等；2026-12-17 由 V2.0/V3.2~V3.5/V4.0/V4.1 与商品域 DDL 合并后统一收敛为 V1.0；`pay_user_identity` 由外部账号系统写入、支付模块只读）
- `src/main/resources/db/init/V1.0__initdata_all_payment.sql`（种子数据）

**第三步：配置 yaml**

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/payment
    username: root
    password: your-password

plugin:
  payment:
    callback:
      base-url: https://pay.example.com     # 对外回调根地址，必填
    provider:
      default-spi: default
      alipay-spi: default
      wechat-spi: default
    scheduler:
      enabled: true
    ops:
      enabled: true
    security:
      key: change-me-16bytes               # 渠道敏感字段加密密钥，未配置时使用内置 PaymentSystem16
```

业务方服务（非支付运营中心）可关闭内置调度与运营接口：

```yaml
plugin:
  payment:
    scheduler:
      enabled: false
    ops:
      enabled: false
```

**第四步：注册渠道实现 Bean 并验证**

渠道实现类（`channel.impl`）不在模块内自动装配（详见「七、已知限制」），宿主需将用到的渠道注册为 Bean，
例如：

```java
@Configuration
public class PaymentChannelBeans {
    @Bean public PaymentChannel wechatNative(MerchantChannelService s, ObjectMapper m, PaymentProviderGatewayRegistry r) {
        return new WechatNativePaymentChannel(s, m, r);
    }
    @Bean public PaymentChannel alipayWeb(MerchantChannelService s, ObjectMapper m, PaymentProviderGatewayRegistry r) {
        return new AlipayWebPaymentChannel(s, m, r);
    }
}
```

启动成功后日志可见模块能力登记（由 `paymentServiceInfoContributor` 输出），随后：

1. 创建商户：`POST /merchant`；
2. 创建渠道：`POST /channel`（渠道类型/子类型见上表，微信渠道还需 extConfig 提供 `merchantSerialNumber`）；
3. 创建订单：`POST /order`；
4. 发起支付：`POST /order/{id}/pay`（JSAPI 等需传 `payerOpenId`，或实现 `UserOpenIdResolver`）；
5. 回调地址按 scoped 约定构造（见 `PaymentCallbackUrlResolver`）：
   - 微信支付 `/api/notify/wechat/pay/{orderNo}/{merchantId}`
   - 支付宝支付 `/api/notify/alipay/pay/{orderNo}/{merchantId}`
   - 微信退款 `/api/notify/wechat/refund/{refundNo}/{merchantId}`
   - 钱包 `/api/notify/wallet/{orderType}/{orderNo}`
   - 支付分 `/api/notify/wechat/payscore/{channelId}/{outOrderNo}`

> 控制器本身映射在 `/order`、`/notify/**` 等路径（无 `/api` 前缀）；OAuth 白名单与默认回调地址按
> `/api/notify/**` 约定，宿主可设置 `server.servlet.context-path=/api` 对齐。

## 五、运行示例

### 5.1 调用示例

```bash
# 创建订单（金额单位为元）
curl -X POST http://127.0.0.1:8080/order \
  -H 'Content-Type: application/json' \
  -d '{"merchantId": 1, "channelId": 10, "orderAmount": 99.50, "subject": "测试订单", "businessOrderNo": "BIZ-001"}'

# 发起真实支付（微信 JSAPI 需 payerOpenId）
curl -X POST http://127.0.0.1:8080/order/100/pay \
  -H 'Content-Type: application/json' \
  -d '{"payerOpenId": "oXXXX"}'

# 同步第三方支付状态
curl -X POST http://127.0.0.1:8080/order/100/sync

# 运营台：查询任务列表
curl http://127.0.0.1:8080/ops/scheduler/tasks

# 手动触发回调重试
curl -X POST http://127.0.0.1:8080/ops/notify/error/{id}/retry
```

订单状态机（`OrderState`）：`PENDING → PAYING → PAID → COMPLETED`，支路 `TIMEOUT`、`CANCELLED`、`FAILED`、
`REFUNDING → REFUNDED` 及退款失败回退 `PAID`。金额为 0 的订单在 `payOrder` 时直接标记支付成功
（第三方单号形如 `ZERO_AMOUNT_<orderNo>`）。

### 5.2 SPI 扩展示例

**1) `UserOpenIdResolver`（Spring Bean 覆盖）**：将内部 `userId` 映射为渠道 openId。
默认实现读取外部账号系统写入的 `pay_user_identity` 关联表，按
「商户 + 账号 + 平台 + 平台 AppID」精确匹配；未登记时返回 `null`，
回退使用请求 DTO 的 `payerOpenId`。四参数方法带默认实现委托三参数方法，
只实现三参数方法的旧 SPI 无需改动。

```java
@Component
public class MyUserOpenIdResolver implements UserOpenIdResolver {
    @Override
    public String resolveOpenId(Long merchantId, Long userId, String channelType) {
        return userOpenIdService.find(channelType, userId);   // 自行实现映射
    }
}
```

**2) 提供方网关 SPI（`PaymentProviderGatewayRegistry`）**：支付宝/微信网关走 `ServiceProvider`
（`META-INF/extensions` 注册），实现类用 `@Spi` 声明标识；默认实现位于
`spring-support-aliyun-starter`（`@Spi({"default","alipay"})`）与 `spring-support-tencent-starter`
（`@Spi({"default","wechat-pay"})`、`@Spi({"epay"})`）。通过 `plugin.payment.provider.*-spi` 或渠道
extConfig 的 `providerSpi` 切换。

```yaml
plugin:
  payment:
    provider:
      wechat-spi: wechat-pay   # 也可指向自研网关扩展
```

## 六、与其它 starter 的关系

| 模块 | 方向 | 说明 |
|:-----|:-----|:-----|
| `spring-support-common-starter` | 本模块依赖 | 统一返回协议、`ServiceInfoContributor`、`Permission` 注解 |
| `spring-support-mybatis-starter` | 本模块依赖 | Mapper/数据源/分页适配 |
| `spring-support-redis-starter` | 本模块依赖 | 提供 Redis 能力；模块内仅声明 `RedisTemplate` 序列化 Bean，业务未使用 |
| `spring-support-oauth-starter` | 由宿主选择 | 本模块经 common 鉴权契约取身份；存在 OAuth 客户端类时条件合并通知白名单 |
| `spring-support-tencent-starter` | 本模块依赖 | 微信支付网关 SPI（`TencentWechatPayGateway`），含 `epay` 扩展 |
| `spring-support-aliyun-starter` | 本模块依赖 | 支付宝网关 SPI（`AliyunAlipayGateway`），含沙箱开关 |
| `spring-support-job-starter` | 本模块依赖 | `@Job` 注解；`scheduler.engine=job` 时 `PaymentPlatformSchedulerTaskOpsService` 代理到调度平台 |
| `spring-support-swagger-starter` | 本模块 `provided` | OpenAPI 注解编译契约；部署壳提供文档运行时 |
| `spring-support-sync-starter` / `spring-support-dispatcher-starter` | 无直接依赖 | 支付事件经 Spring 事件转队列由宿主桥接（`PaymentEventListener` 注释说明） |

注意区分：`spring-api-support-common-payment-starter` 是**服务端支付业务模块**（商户/订单/渠道/回调落库为 `pay_*` 表）；
`spring-support-tencent-starter` / `spring-support-aliyun-starter` 仅提供网关 SPI 与调用方凭据封装，不承载支付业务状态。

## 七、已知限制

> 功能缺口类限制（分账/优惠/分表、对账、能力矩阵、Redis、支付分等）的整改路径已归口至
> 「[八、能力演进](#八能力演进)」，按 A/B/C 档排列；本节保留现状事实描述。

- **渠道实现 Bean 需宿主注册**：`channel.impl` 下 10 个实现类均未标注 `@Component`/`@Bean`，模块主代码未发现
  渠道 Bean 的自动装配入口；`PaymentChannelRegistry` 通过 `applicationContext.getBeansOfType(PaymentChannel.class)`
  收集，未注册的渠道在启用校验（`MerchantChannelServiceImpl#validateEnabledChannelSupport`）与下单/支付时都会报
  「暂不支持的支付方式」。
- **`plugin.payment.callback.base-url` 无默认值**：仅用于初始化 `pay_global_config.payment_notify_base_url`，
  不配置时 `PaymentCallbackUrlResolver` 无法生成任何 scoped 默认回调地址。
- **调度密码默认值不一致**：`PaymentPlatformSchedulerTaskOpsService` 代码默认 `${payment.console.password:}`
  （占位符原样返回），而 `additional-spring-configuration-metadata.json` 声明默认 `admin123456`；`engine=job`
  模式必须显式配置真实控制台密码，否则会按占位符字面量登录。
- **`engine=job` 依赖外部调度平台**：`PaymentPlatformSchedulerTaskOpsService` 需要 `platform-base-url` 指向的
  调度平台在线；`auto` 访问模式仅在请求携带 `x-oauth-token`/`Authorization` 头时走 `/v1/job-platform`，否则走
  轻量控制台登录（Cookie 会话）。
- **回调控制器隐藏且不二次验签**：`PaymentNotifyController`/`WalletNotifyController` 标注 `@Hidden` 与
  `@ApiReturnFormatIgnore`；签名校验由 provider 网关（`parsePayNotify`/`verifyAndParsePayNotify`）完成，
  `logNotify` 记录的 `signVerified` 初始为 `null`。
- **商户开关接线状态**：`pay_merchant.payment_profit_sharing_enabled`（分账）、`payment_coupon_enabled`（优惠券）、
  `payment_split_table_enabled`（自动分表）均已由对应业务消费——分账由 `ProfitSharingEventListener` 监听支付成功事件
  按商户开关触发执行引擎，优惠券由下单核销/退券链路消费，自动分表由 `PaymentSplitTableGate` 闸门控制 4 个分区任务
  （手动触发端点不受闸门限制）；渠道对账已落地（B1）：`PaymentReconciliationTask` 每日对昨日账单执行对账，
  `ReconciliationController` 提供触发与查询入口（见 8.2）。
- **Redis 未参与业务**：`RedisConfig` 声明的 `RedisTemplate` 序列化方案在模块业务代码中无引用，幂等/锁未使用 Redis。
- **优惠券冻结金额与提现口径**：`pay_wallet_account.pay_wallet_account_coupon_frozen_amount` 与提现冻结
  `pay_wallet_account_frozen_balance` 相互独立。券核销时按订单抵扣额计入，退券时按订单号释放；同一订单号幂等，
  没有冻结记录的订单不会释放其它订单的额度。提现与转出按「可用余额 - 优惠券冻结金额」校验。钱包消费不自动释放
  该额度（避免消费后退款把优惠券金额洗成可提现现金）；如业务需要按消费释放，须先补按订单追踪的消费/退款台账。
- **乐观锁字段**：`pay_wallet_account`、`pay_coupon`、`pay_coupon_template` 已增加 `version` 列与 `@Version`；
  钱包券冻结/释放、模板编辑、券状态流转均带版本或条件校验。模块内没有「首次充值/首次重置」业务，未接该流程；
  存量库由 `V2.1__init_all_payment.sql` 末尾的 `information_schema` 守卫补列。
- **回调重退机制**：失败重试退避固定为 1/5/15/30/60 分钟，`maxRetryCount=5`，超过后标 `ABANDONED`；
  清理任务仅删除 `RESOLVED` 且超过 30 天的记录。
- **金额校验双端**：微信/支付宝通知处理均校验回调金额与订单金额一致，不一致直接抛异常进入重试。
- **钱包通知渠道归属**：`WalletNotifyController` 的 `channelId` 为 `null`，钱包通知按订单号定位订单、按订单类型推导
  充值/转账/提现，不依赖渠道配置。
- **微信支付分仅覆盖支付链路**：`WechatPayScoreOrderService` 仅提供创建/查询/同步/完结/取消与回调，无分账/退款；
  支付分订单独立存储（`pay_wechat_pay_score_order`），不与标准订单表混用。
- **异常与响应信封复用平台协议**：`PaymentException` 继承 common-starter 的 `BusinessException`，由平台统一异常
  处理（`ApiExceptionAdvice`）接管：参数校验异常、`BindException`、`IllegalArgumentException` 与兜底 `Exception`
  均按统一协议返回；Controller 统一返回 utils `ReturnResult` / `ReturnPageResult`（分页经 `PageResultUtils.ok`），
  模块不再自带 `Result`/`PageResult`/`GlobalExceptionHandler`。

## 八、能力演进

本模块已登记在 API common-parent，由 `spring-api-support-payment-starter` 装配；管理端页面位于 `pages/payment`。以下保留源码能力与后续设计事项，运行结果须另行通过真实链路验证。

### 8.1 A 档：数据模型已就位，只差业务实现（性价比最高）

> **2026-11-25 更新：A 档三项已完成。** 优惠券域（模板/发放/下单核销/退券）、分账执行引擎
> （分账单/接收方/回退三表 + 微信/支付宝网关对接 + 支付成功事件触发）、自动分表商户开关接线
> （`PaymentSplitTableGate` 闸门）均已落地。

| 增强点 | 现状 | 待补 |
|:-------|:-----|:-----|
| 分账（SCP/利润分配） | ✅ 已完成：`pay_profit_sharing_order/receiver/return` 三表 + `ProfitSharingService` 执行引擎（登记/幂等/比例算钱/微信/支付宝执行/回退），监听 `PaymentSuccessEvent` 按 `payment_profit_sharing_enabled` 触发 | 无 |
| 优惠券发放与核销 | ✅ 已完成：券模板/发放/下单核销/退券全链路，提现侧「优惠券抵扣部分不可提现」校验闭环 | 无 |
| 自动分表接线 | ✅ 已完成：4 个分区创建/迁移任务经 `PaymentSplitTableGate` 按 `payment_split_table_enabled` 商户开关触发，无商户开启时自动跳过 | 无 |

### 8.2 B 档：对账能力与待补事项

1. **渠道对账**：✅ 已完成（2026-11-25）。新增 `pay_reconciliation_statement`（对账单）与
   `pay_reconciliation_diff`（差异明细）两表；`ReconciliationService` 经 provider 网关取账单下载地址
   （微信 `/v3/bill/tradebill`、支付宝 `alipay.data.dataservice.bill.downloadurl.query`），payment 侧用
   JDK `HttpClient` 下载并解析（微信 gzip CSV、支付宝 zip 内 GBK CSV），与本地 `pay_transaction_record`
   成功支付流水（transactionType=PAY、status=1、账单日当天）按商户订单号比对，产出
   LOCAL_MISSING / CHANNEL_MISSING / AMOUNT_MISMATCH 三类差异（差额=渠道−本地）；按
   （商户、渠道、账单日）唯一键幂等，重跑先删旧差异再重算。`ReconciliationController`（`/reconciliation`）
   提供触发与查询端点：`POST /run`、`GET /statements/page`、`GET /statements/{statementNo}`、
   `GET /statements/{statementNo}/diffs`、`GET /diffs/page`；`PaymentReconciliationTask`
   （`plugin.payment.scheduler` 门控，默认每日 04:00）对昨日账单对账，单渠道失败登记 FAILED 对账单不中断整体。
   支持渠道：WECHAT / ALIPAY。
2. **渠道能力矩阵显式化**：`PaymentChannel` 目前以 `UnsupportedOperationException` 表达「不支持充值/转账/提现」，
   调用方只能靠异常探测；可参照设备模块 `DeviceCapabilityMatrix` 口径做显式能力声明，路由与 UI 据此过滤。
3. **Redis 参与业务**：`RedisConfig` 空挂（见「已知限制」），幂等/防重全靠数据库；值得补回调通知幂等锁、
   同订单并发支付分布式锁、渠道限流。若确定不用，应删除死配置。
4. **微信支付分补全**：仅覆盖创建/查询/同步/完结/取消与回调，无支付分退款/分账；与标准订单双表并存，
   查询口径分裂。

### 8.3 C 档：健壮性与运维体验

- **回调二次验签开关**：目前完全信任 provider 网关验签（`signVerified` 初始为 null）；可加可选第二层验签，
  内网直连部署时兜底。
- **回调重试策略可配置 + 手工重放**：退避固定 1/5/15/30/60 分钟、5 次后 ABANDONED；任务治理已归 job-starter，
  但回调重放是业务动作，宜留在 payment 的 ops 接口。
- **密文迁移工具**：AES 原语已切至 utils `AesSymmetricCipher`（CBC + 随机 IV 前缀），历史 ECB 密文不可读；若既有环境存有旧密文，需先核实数据范围，再设计一次性迁移工具（按候选密钥解 ECB → 重加密为 CBC）。本轮未核验运行库。
- **支付指标埋点**：可同构接入平台指标库（参考 ai 的 `sys_ai_provider_metric`），采集支付成功率、渠道耗时、
  回调延迟，为渠道健康度与自动降级铺路。
- **订单号强有序（可选）**：`IdUtils.createOrderNo` 为毫秒 + 6 位随机，跨节点无协调；若需按单号范围扫描/排序，
  切 `IdUtils.createUuidv7()` 或雪花（`IdUtils` javadoc 已标注适用边界）。

### 8.4 管理端页面与接口

`pages/payment` 已包含订单、交易流水、退款、提现、钱包、商户渠道、对账、全局配置等页面。主要业务域与后端入口对应如下；下表不代表浏览器验收结论。

| 页面 | 对应 API | 关键交互 |
|:-----|:---------|:---------|
| 支付订单管理 | `OrderController`、`PaymentOpsController` | 多条件查询/详情/超时关单/发起支付；金额分单位展示 |
| 交易流水 | `TransactionController` | 按订单号/类型/状态筛选，第三方流水号对账用 |
| 退款工作台 | `RefundOrderController` | 退款单列表 + 审核/驳回，退款状态机可视化 |
| 提现审核台 | `WalletWithdrawApprovalController` | 审批/驳回；登录身份与角色经 common 鉴权契约解析 |
| 钱包账户 | `WalletAccountController`、`WalletOrderController` | 账户余额、流水、充值/转账/提现订单 |
| 商户与渠道配置 | `MerchantController`、`MerchantChannelController`、`MerchantSettingController` | 商户开关（分账/优惠/分表）、渠道费率与凭据（落库走 `PaymentCipherService` 加密） |
| 渠道对账 | `ReconciliationController` | 触发对账（按日/商户/渠道）、对账单列表与详情、差异明细分页（三类差异筛选），金额双侧对照 |
| 全局配置 | `PaymentGlobalConfigController`、`OrderConfigController` | 订单分区策略预览（`OrderConfigController` 已有 preview 端点，适合做成可视化向导） |

组件口径复用平台前端既有约定：`ReTable`/`ReSearch` 列表、`RePageHead` 操作区、`ReDialog` 弹层、
无顶部 header 版式；金额字段等宽数字右对齐；审批类页面（提现/退款）建议双栏常驻（左列表右详情）。

### 8.5 后续验证范围

1. 核对部署壳实际依赖和配置，再验证管理端页面、鉴权、订单状态与支付网关的真实链路。
2. 对账、退款、回调与钱包写入均需专用测试数据和还原步骤；源码存在不等于业务验收通过。
3. 订单号算法、Redis 锁等增强应以明确业务需求和并发证据决定。

### 8.6 三方集成接口（HTTP / RPC）

| 能力 | HTTP 端点 | RPC 方法 | 说明 |
|---|---|---|---|
| 创建订单 | `POST /order` | `PaymentOrderRpcService#createOrder(OrderCreateDTO)` | 返回 `OrderVO`，支持渠道/金额/业务单号 |
| 查询订单 | `GET /order/{id}`、`GET /order/list` | `getOrder(Long)`、`listOrders(PaymentOrderPageRequest)` | 分页 DTO 已对象化 |
| 发起支付 | `POST /order/{id}/pay` | `payOrder(Long, OrderPayDTO)` | 返回 `PaymentResult` |
| 支付成功回调 | `PUT /order/{id}/pay-success` | `paySuccess(Long, BigDecimal, String, String)` | 供渠道回调/人工补偿 |
| 支付失败回调 | `PUT /order/{id}/pay-fail` | `payFail(Long, String, String)` | 同上 |
| 取消订单 | `PUT /order/{id}/cancel` | `cancelOrder(Long, String, String)` | 主动关闭（`CancelType=USER/SERVICE`） |
| 关闭订单 | `PUT /order/{id}/close` | `closeOrder(Long, CloseOrderCommand)` | 履约关闭 `CLOSED` / 人工关闭 `MANUALLY_CLOSED` |
| 继续支付（重新预下单） | `POST /order/{id}/prepay` | `payOrder(Long, OrderPayDTO)` | 与创建订单分离；渠道单单次用尽需重预下单 |
| 退款申请 | `POST /order/{id}/refund` | `refundOrder(Long, RefundApplyDTO)` | 支持部分金额（`refundAmount`）与退款模式（`ORIGINAL/WALLET`） |
| 退款结果 | `PUT /refund/{id}/success`、`/fail` | `refundSuccess`、`refundFail` | 渠道/人工结算退款单 |
| 状态日志 | `GET /order/{id}/logs` | `listOrderLogs(Long)` | 订单状态流转审计 |
| 单号生成 | — | `generateOrderNo()` | 三方可复用统一单号规则 |
| 钱包账户 | `GET /wallet/account` | `WalletRpcService#getAccount/ensureAccount` | 按 `merchantId + userId` 定位 |
| 钱包充值 | `POST /wallet/account/recharge` | `WalletRpcService#recharge` | 入账 |
| 钱包支付 | 渠道 `WALLET/BALANCE` 走下单 | `WalletRpcService#pay` | 余额扣减、余额不足报错 |
| 钱包退款 | 由退款流程触发 | `WalletRpcService#refund` | 回补余额 |
| 钱包转账 | `POST /wallet/order/transfer` | `WalletRpcService#transfer` | 同商户内用户间转账 |
| 钱包订单查询 | `GET /wallet/order/page`、`/wallet/order/{orderNo}` | `WalletRpcService#pageWalletOrders/getWalletOrder` | 充值/提现/转账单 |

- RPC 均为 `@RpcService(interfaceClass = ..., version = "1.0.0")`，客户端用 `@RpcResource(version = "1.0.0", degrade = "springbean")` 注入；DTO/VO 全量 `Serializable`。
- **已知缺口**：三方按退款单独立分页查询尚无专用 RPC（可通过 `PaymentOrderRpcService#getOrder` + 订单状态日志间接获取）。以上均为源码实现，未部署/未验收。

### 8.7 订单状态与退款口径（已实现，统计/钱包真实链路已验收）

| 状态 | 含义 | 说明 |
|---|---|---|
| `PENDING` | 待支付 | 已创建未收款 |
| `PAYING` | 支付中 | 已向渠道发起，等回调 |
| `PAID` | 支付成功 | 渠道确认收款 |
| `COMPLETED` | 已完成 | 履约结束 |
| `TIMEOUT` | 已超时 | 超过有效期未支付（已有枚举与超时任务） |
| `PARTIALLY_REFUNDED` | 部分退款 | 按累计退款金额判断 |
| `REFUNDING` / `REFUNDED` | 退款中 / 已退款 | 全额退款终态 |
| `CLOSED` | 已关闭 | 履约完成后的业务关闭 |
| `MANUALLY_CLOSED` | 人工关闭 | 管理员手动关单，需记录操作人/原因 |

退款口径（源码已实现）：`RefundMode = ORIGINAL | WALLET`（原路退回 / 退回钱包余额）。`RefundApplyDTO` / `CreateRefundOrderDTO` 带 `refundMode`，`pay_refund_order` 增 `pay_refund_order_refund_mode` 列（V2.1 DDL，information_schema 守卫幂等）；`RefundChannelRegistry` 按模式选择 `OriginalRefundChannel` / `WalletRefundChannel`（钱包退回到 `WalletAccountService.refund`）。部分退款按累计退款金额与订单金额比较，未达全额转 `PARTIALLY_REFUNDED`、达到转 `REFUNDED`，申请金额受「订单金额 − 已退金额」约束。取消来源 `CancelType = USER | SERVICE` 与 `CANCELLED` 并存（`CancelOrderCommand`）；人工关闭 `PUT /order/{id}/close` 转 `MANUALLY_CLOSED`，履约完成关闭转 `CLOSED`。所有迁移经 `OrderStateMachineService`（Spring StateMachine），业务代码不手写状态判断。继续支付 `POST /order/{id}/prepay` 与创建订单分离（渠道预下单单次可用，重付重新预下单并保留日志）。

**资金安全口径（2026-12-04 实测修复）**：订单进入 `REFUNDED`（已全额退款）后，再次申请退款会明确拒绝「订单已全额退款，无可退金额」，不会再按幂等返回 success=true 造成假成功；并发状态机 DUPLICATED+REFUNDED 同样拒绝。部分退款仍按「订单金额 − 已退金额」校验，钱包退款逐笔写流水并核对余额。

**状态说明**：以上能力源码已实现且 `mvn -o -q compile` 通过；统计中文描述、钱包充值→支付→部分/全额退款、余额不足与超额退款边界均已部署 19127 并完成真实链路验收（2026-12-04）。RPC 跨模块调用、SDK parent 等未完成项不得对三方声称已上线可用。

### 8.8 本模块提供的 HTTP 接口清单

| 控制器 | 基础路径 | 职责 |
|---|---|---|
| `OrderController` | `/order` | 创建/查询/分页、发起支付、支付成功/失败、取消、退款申请、状态日志 |
| `RefundOrderController` | `/refund` | 退款单分页/详情、退款成功/失败、退款重试 |
| `TransactionController` | `/transaction` | 交易流水分页/详情、按订单/商户查询 |
| `ReconciliationController` | `/reconciliation` | 对账单分页/详情、差异分页、触发对账 |
| `MerchantController` | `/merchant` | 商户台账、状态启停、分页查询 |
| `MerchantChannelController` | `/channel` | 商户支付渠道配置、凭据、启停 |
| `MerchantSettingController` | `/merchant` | 商户默认回调/返回地址等设置 |
| `CouponTemplateController` | `/coupon-template` | 优惠券模板 CRUD、启停、分页 |
| `CouponController` | `/coupon` | 发券、用户优惠券分页/详情 |
| `WalletAccountController` | `/wallet` | 钱包账户查询、充值、流水分页 |
| `WalletOrderController` | `/wallet/order` | 钱包订单（充值/转账/提现）分页/详情/创建 |
| `WalletWithdrawApprovalController` | `/wallet/withdraw-approval` | 提现审批（通过/拒绝/到账确认/失败） |
| `WalletNotifyController` | `/notify/wallet` | 钱包渠道回调 |
| `PaymentNotifyController` | `/notify` | 微信支付/退款回调、按商户回调 |
| `PaymentGlobalConfigController` | `/payment-global-config` | 全局支付配置 |
| `OrderConfigController` | `/order-config` | 订单分表配置与预览 |
| `ProfitSharingController` | `/profit-sharing` | 分账订单、回退、接收方分页 |
| `ProfitSharingReceiverController` | `/profit-sharing/receiver` | 分账接收方 CRUD、启停 |
| `PaymentOpsController` | `/ops` | 运维看板（回调审计、订单号策略、日志） |
| `PaymentUserController` | `/user` | 用户侧支付入口 |
| `CurrentAccountOrderController` | `/account` | 当前账号订单 |
| `CurrentAccountWalletController` | `/account/wallet` | 当前账号钱包 |
| `MpWalletController` | `/mp/wallet` | 小程序钱包 |
| `WechatPayScoreOrderController` | `/wechat/payscore/order` | 微信支付分订单（后端能力保留，前端页面已删除） |

### 8.9 本模块提供的 RPC 接口

| RPC 接口 | 版本 | 方法 |
|---|---|---|
| `PaymentOrderRpcService` | 1.0.0 | `createOrder`、`getOrder`、`listOrders`、`payOrder`、`paySuccess`、`payFail`、`cancelOrder`、`refundOrder`、`refundSuccess`、`refundFail`、`listOrderLogs`、`generateOrderNo` |
| `WalletRpcService` | 1.0.0 | `getAccount`、`ensureAccount`、`recharge`、`pay`、`refund`、`transfer` |

- 注册方式：实现类标 `@RpcService(interfaceClass = Xxx.class, version = "1.0.0")`；调用方用 `@RpcResource(version = "1.0.0", degrade = "springbean")`。
- 契约约束：RPC DTO/VO 必须 `Serializable`，不得暴露实体或 Mapper；新增能力先扩接口再实现。

### 8.10 SDK 规划（未实现）

当前三方集成只能依赖本模块 jar（含实现、Mapper、Spring 装配），或自行复制 DTO/接口。规划新增内部 `sdk-parent`，**一个业务一个 SDK**，只放该业务的契约与客户端，不含实现：

```text
spring-api-support-sdk-parent
  ├── spring-api-support-payment-sdk      # 支付：订单/退款/钱包的 RPC 接口 + DTO/VO/枚举
  ├── spring-api-support-account-sdk      # 账号与凭据
  ├── spring-api-support-message-sdk      # 消息与模板
  ├── spring-api-support-server-sdk       # 服务器资产与运维
  └── ...                                 # 每个业务域各一个，禁止跨域合并
```

- **粒度铁律**：一个业务一个 SDK，SDK 名 = 业务域名；不得出现“大而全”的 common-sdk 或把多个业务塞进一个 SDK。
- 每个 SDK 只含该业务的 RPC 接口、DTO/VO、枚举与常量；实现模块 `implements` SDK 接口，RPC 注解与序列化契约留在 SDK。
- SDK 之间不互相依赖业务契约；共享基础类型（分页、货币、通用枚举）下沉到公共契约（如 `spring-support-common-starter` / 通用 DTO），不在 SDK 之间横向引用。
- SDK 不依赖 Spring Boot Web、数据库驱动、任何业务实现；版本跟随根 POM 单源管理。
- 迁移步骤（按业务逐个做）：抽接口/DTO 到该业务 SDK（包名不变，仅换坐标）→ 实现模块依赖 SDK → 消费方切换依赖 → 文档同步。
- **未实现**：该结构目前只是规划，仓库中尚无 `sdk-parent` 与任何 `*-sdk` 模块，不得据此声称可用的 SDK 已发布。

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["payment"]
  CUR --> DOWN0["payment（壳）"]
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：`spring-api-support-payment-starter`
- **外部基础 starter（编译期）**：`spring-support-aliyun-starter`、`spring-support-common-starter`、`spring-support-job-starter`、`spring-support-mybatis-starter`、`spring-support-redis-starter`、`spring-support-socket-sse-starter`、`spring-support-tencent-starter`、`utils-support-pay-alipay-starter`、`utils-support-pay-jdpay-starter`、`utils-support-pay-paypal-starter`、`utils-support-pay-qq-starter`、`utils-support-pay-starter`、`utils-support-pay-unionpay-starter`、`utils-support-pay-wallet-starter`、`utils-support-pay-wechat-starter`、`utils-support-zxing-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

