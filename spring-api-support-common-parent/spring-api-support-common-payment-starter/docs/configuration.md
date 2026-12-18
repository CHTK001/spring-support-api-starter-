# spring-api-support-common-payment-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `plugin.payment.callback`（PaymentCallbackProperties，spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentCallbackProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `baseUrl` | `String` | — |

```yaml
plugin.payment.callback:
  baseUrl: <<值>>
```

## `plugin.payment.provider`（PaymentProviderProperties，spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentProviderProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `defaultSpi` | `String` | `"default"` |
| `alipaySpi` | `String` | `"default"` |
| `wechatSpi` | `String` | `"default"` |
| `epaySpi` | `String` | `"epay"` |

```yaml
plugin.payment.provider:
  defaultSpi: "default"
  alipaySpi: "default"
  wechatSpi: "default"
  epaySpi: "epay"
```

## `plugin.payment.qrcode`（PaymentQrCodeProperties，spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentQrCodeProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `baseUrl` | `String` | — |
| `ttlSeconds` | `long` | `300L` |

```yaml
plugin.payment.qrcode:
  baseUrl: <<值>>
  ttlSeconds: 300L
```

## `plugin.payment.stock`（PaymentStockProperties，spring-api-support-common-parent/spring-api-support-common-payment-starter/src/main/java/com/chua/payment/support/configuration/PaymentStockProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `lock` | `Lock` | `new Lock()` |
| `idempotent` | `Idempotent` | `new Idempotent()` |
| `type` | `String` | `"object"` |
| `waitMillis` | `int` | `3000` |
| `enabled` | `boolean` | `true` |
| `type` | `String` | `"kv"` |
| `ttlSeconds` | `long` | `600` |
| `keyPrefix` | `String` | `"payment:stock:idempotent"` |

```yaml
plugin.payment.stock:
  lock: new Lock()
  idempotent: new Idempotent()
  type: "object"
  waitMillis: 3000
  enabled: true
  type: "kv"
  ttlSeconds: 600
  keyPrefix: "payment:stock:idempotent"
```
