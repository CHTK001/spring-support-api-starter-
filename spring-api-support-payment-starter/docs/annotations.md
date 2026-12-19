# spring-api-support-payment-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@Component` | 2 | `spring-api-support-payment-starter/src/main/java/com/chua/starter/payment/PaymentRpcExporter.java:24`<br>`spring-api-support-payment-starter/src/main/java/com/chua/starter/payment/rpc/RpcAuthGateway.java:51` |
| `@Service` | 1 | `spring-api-support-payment-starter/src/main/java/com/chua/starter/payment/rpc/GuardedUserPaymentRpcServiceImpl.java:30` |
| `@ConditionalOnProperty` | 1 | `spring-api-support-payment-starter/src/main/java/com/chua/starter/payment/PaymentRpcExporter.java:25` |

## 使用流程（按注解）

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
