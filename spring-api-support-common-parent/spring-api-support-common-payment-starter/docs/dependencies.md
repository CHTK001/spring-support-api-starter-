# spring-api-support-common-payment-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-payment"]
  CUR --> DOWN0["spring-api-support-payment"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-support-redis-starter` | compile |  |
| `com.chua:spring-support-tencent-starter` | compile |  |
| `com.chua:spring-support-aliyun-starter` | compile |  |
| `com.chua:utils-support-pay-starter` | compile |  |
| `com.chua:utils-support-pay-wechat-starter` | compile |  |
| `com.chua:utils-support-pay-alipay-starter` | compile |  |
| `com.chua:utils-support-pay-unionpay-starter` | compile |  |
| `com.chua:utils-support-pay-jdpay-starter` | compile |  |
| `com.chua:utils-support-pay-paypal-starter` | compile |  |
| `com.chua:utils-support-pay-qq-starter` | compile |  |
| `com.chua:utils-support-pay-wallet-starter` | compile |  |
| `com.chua:utils-support-zxing-starter` | compile |  |
| `com.chua:spring-support-job-starter` | compile |  |
| `com.chua:spring-support-socket-sse-starter` | compile |  |
| `org.junit.jupiter:junit-jupiter` | test |  |
| `com.h2database:h2` | test |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-payment-starter`

## 归类

- 同仓内部：无
- 外部基础 starter：`spring-support-common-starter`、`spring-support-swagger-starter`、`spring-support-mybatis-starter`、`spring-support-redis-starter`、`spring-support-tencent-starter`、`spring-support-aliyun-starter`、`utils-support-pay-starter`、`utils-support-pay-wechat-starter`、`utils-support-pay-alipay-starter`、`utils-support-pay-unionpay-starter`、`utils-support-pay-jdpay-starter`、`utils-support-pay-paypal-starter`、`utils-support-pay-qq-starter`、`utils-support-pay-wallet-starter`、`utils-support-zxing-starter`、`spring-support-job-starter`、`spring-support-socket-sse-starter`
- 第三方：`org.junit.jupiter:junit-jupiter`、`com.h2database:h2`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
