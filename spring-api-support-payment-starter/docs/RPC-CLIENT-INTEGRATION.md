# 支付客户端 RPC 接入文档

> **本文件为模块内留存副本；对外唯一接入文档是仓库根 `docs/支付RPC接入文档.md`（SDK、签名、错误表、限流审计、协议切换均已收录）——修改请先改那份，再同步本副本。**
> 面向手机端 BFF / 三方服务。接口为 JSON-RPC 2.0 over HTTP（默认端口 `20980`），只提供**只读**查询：订单、订单状态日志、交易流水。下单/退款/取消仍走管理面或原有 HTTP 管理接口。
> SDK：`payment-rpc-sdk/`（Node/浏览器 JS/TS + Java）；验收报告：`D:\ch\验收报告\05-支付\支付客户端RPC接口\`。

## 1. 端点与协议

```
POST http://<host>:20980/
Content-Type: application/json
X-RPC-Version: 1.0.0
```

请求体（JSON-RPC 2.0）：

```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "service": "com.chua.payment.support.rpc.client.UserPaymentRpcService",
  "method": "pageOrders",
  "params": [{"userId": null, "page": 1, "size": 10}]
}
```

- `X-RPC-Version: 1.0.0` 必填，缺失或不匹配返回 **403**（不进业务层）。
- 成功响应 `{"jsonrpc":"2.0","id":1,"result":…}`；鉴权失败/越权/限流/业务错误为 `{"jsonrpc":"2.0","id":1,"error":{"code":-32001,"message":"…","data":{…}}}`（HTTP 仍为 200）。
- HTTP 层：`404` = 服务未注册/路径错；`400` = 空体或非 POST；`403` = 版本头不匹配。

## 2. 方法清单

| 方法 | 参数（位置） | 返回 |
|---|---|---|
| `pageOrders` | 一个对象 `{page, size, orderNo?, status?, userId?}` | `Page<OrderVO>`：`records/total/size/current/pages` |
| `getOrder` | `userId`（可为 null）, `orderId` | `OrderVO` |
| `listOrderLogs` | `userId`（可为 null）, `orderId` | `List<OrderStateLogVO>`（`id,orderId,fromState,toState,event,…`） |
| `pageTransactions` | 一个对象 `{pageNum, pageSize, orderNo?, transactionType?, status?, userId?}` | `Page<TransactionRecord>` |

- **身份只由凭据决定**，`userId` 不需要传；传了必须等于令牌身份，否则返回「拒绝越权：报文 userId=… 与令牌身份 userId=… 不一致」。SDK 的快捷方法不传 `userId`。
- 分页 `size`/`pageSize` 由服务端归一：`page`/`pageNum` ≥1，`size`/`pageSize` 1..100（默认 10）。
- 时间字段为 ISO-8601 字符串（如 `2026-12-15T09:09:02`）；金额为十进制数字；缺失为 `null`。
- `OrderVO.status` 取值 `PENDING/PAYING/PAID/COMPLETED/CANCELLED/TIMEOUT/FAILED/REFUNDING/REFUNDED`。
- `OrderVO` 常用字段：`id, orderNo, businessOrderNo, merchantId, merchantName, channelId, channelName, userId, channelType, channelSubType, orderAmount, paidAmount, refundAmount, discountAmount, currency, status, statusDesc, subject, body, expireTime, payTime, completeTime, refundTime, thirdPartyOrderNo, createdAt, updatedAt, items[], channelPayload, channelImplemented, channelSupportLabel`。
- `TransactionRecord` 的 `requestPayload` / `responsePayload` 为渠道原始报文，第三方如无需请忽略，不要落日志或对外展示。

## 3. 凭据：三选一

### 3.1 AK/SK 签名（三方推荐）

平台管理员通过管理接口创建 AppKey（需管理员 token）：

```http
POST /api/accounts/app-keys
Authorization: Bearer <管理员访问令牌>
Content-Type: application/json

{"name":"三方接入-XX系统","status":1,"scope":"*"}
```

响应 `data` 中有 `appKeyId`、`appKey`（`ak_…`）、`plainSecret`（`sk_…`，**只在创建/轮换响应里出现一次**，务必立即保存；服务端只存密文）。

- **不要手填 `owner`**：省略时由服务端取当前登录用户标识。手填与当前用户不一致时，管理端列表/删除会找不到该密钥（AK/SK 校验本身仍可用，但无法在管理端管理）。
- 可选字段：`expireAt`（毫秒时间戳）、`ipWhitelist`、`callLimit`。
- 轮换：`POST /api/accounts/app-keys/{appKeyId}/rotate`；删除：`DELETE /api/accounts/app-keys/{appKeyId}`。

调用方每次请求带三个头：

```
X-RPC-AppKey: ak_xxx
X-RPC-Timestamp: 1797640623190          # 毫秒时间戳，与服务端偏差 ≤ 5 分钟
X-RPC-Sign: <小写十六进制>
```

签名内容（UTF-8，`\n` 为 LF）：

```
sign = HMAC-SHA256(secret, appKey + "\n" + timestamp + "\n" + serviceName)
```

`serviceName` 固定为 `com.chua.payment.support.rpc.client.UserPaymentRpcService`。服务端校验：AppKey 存在、启用、未过期、来源 IP 在白名单内、时间戳 ±5 分钟、签名一致；**secret 只在调用方本地参与计算，不随请求发送**。

### 3.2 平台访问令牌（手机端）

登录后拿到的 `accessToken`，放 `X-RPC-Token: <token>`（或 `Authorization: Bearer <token>`）。服务端经 OAuth 客户端解析出 `uid` / `userId`，身份即该用户。

### 3.3 AppKey JWT（可选）

若宿主升级了账号模块（含 `AppKeyJwtService`），可先 `POST /api/accounts/app-keys/{appKeyId}/jwt` 换取三段式 JWT，再放 `X-RPC-Token: <jwt>`。**本部署的账号 jar（12-02 构建）不含该类，该分支会明确拒绝**，三方接入以 AK/SK 签名为准。

## 4. 错误对照

| 场景 | `error.message` |
|---|---|
| 没带任何凭据 | `缺少 X-RPC-Token（平台访问令牌 / AppKey JWT）或 X-RPC-AppKey + X-RPC-Timestamp + X-RPC-Sign` |
| AK/SK 缺头 | `AK/SK 调用缺少 X-RPC-Timestamp 或 X-RPC-Sign` |
| 时间戳非数字 | `X-RPC-Timestamp 必须是毫秒时间戳` |
| 时间戳超窗 | `请求时间戳超出 ±5 分钟，请校准时钟后重试` |
| 签名错误 | `X-RPC-Sign 校验失败` |
| AppKey 不存在 | `AppKey 不存在` |
| AppKey 失效 | `AppKey 已停用、已过期或来源 IP 不在白名单` |
| 令牌无效 | `平台令牌无效或已过期` |
| 越权 | `拒绝越权：报文 userId=… 与令牌身份 userId=… 不一致，身份一律以 X-RPC-Token 为准` |
| 频率超限 | `调用频率超限：每分钟最多 120 次` |
| 身份缺失 | `缺少有效的 userId：RPC 查询必须显式指定用户身份` |

## 5. 限流与审计

- **限流**：每个凭据身份（`tokenKind + subject + userId`）60 秒滑动窗口，默认 120 次/分钟（`plugin.payment.rpc.rate-limit-per-minute`，0 表示不限）。超限返回错误且计入 `limitedCalls`。单实例内存窗口，多实例横向扩容前需改共享存储。
- **审计**：每次调用（含鉴权失败、越权、限流）都写结构化日志 `[payment-rpc] audit subject=… method=… outcome=… cost=…ms`，并**异步落库**到 `pay_rpc_audit_log`（单线程守护队列，有界 2048，满了丢弃并计 `droppedAuditWrites`，不影响 RPC 响应）：`subject`、`user_id`、`token_kind`（`appkey-aksk` / `appkey-jwt` / `oauth-token`）、`method`、`outcome`（`OK` / `ERROR` / `RATE_LIMITED` / `NO_TOKEN` / `INVALID_TOKEN` / `INVALID_AKSK`）、`cost_ms`、`remote_address`、`created_at`。不记令牌与密钥。
- **审计查询**（管理员，只读，无写入/删除接口）：`GET /rpc/audit/page?pageNum=1&pageSize=20&subject=&method=&outcome=`（按时间倒序）。注意路径是 `/rpc/audit/page`；前端经 `/api` 代理时由代理剥前缀，直连后端不要加 `/api`。

## 6. SDK 与示例

SDK 位置：`payment-rpc-sdk/`（JS/TS + Java，均不依赖服务端模块）。

### 6.1 JavaScript / TypeScript（Node ≥ 18，零依赖）

```js
import { createPaymentRpcClient } from '@chua/payment-rpc-sdk';

const client = createPaymentRpcClient({
  endpoint: 'http://pay.example:20980/',
  appKey: process.env.PAYMENT_RPC_APPKEY,
  secret: process.env.PAYMENT_RPC_SECRET
});
const page = await client.pageOrders({ page: 1, size: 10 });
const order = await client.getOrder(page.records[0].id);
```

浏览器 / 小程序（有 WebCrypto）：`signer: createWebCryptoSigner(secret)`（`payment-rpc-sdk/src/webcrypto.mjs`）；没有 `crypto.subtle` 时传自定义 `signer(content) => hex`。手机端可只传 `token`（不签名）。错误统一抛 `PaymentRpcError`（`message` 即服务端文案）。

### 6.2 Java（JDK 17+，仅依赖 Jackson databind）

`payment-rpc-sdk/java/src/main/java/com/chua/payment/rpc/sdk/PaymentRpcClient.java`、`PaymentRpcException.java`：

```java
PaymentRpcClient client = PaymentRpcClient.akSk("http://pay.example:20980/", appKey, secret);
Map<String, Object> page = client.pageOrders(PaymentRpcClient.OrderPageQuery.of(1, 10, null, null));
Map<String, Object> order = client.getOrder(166L);
List<Map<String, Object>> logs = client.listOrderLogs(166L);
Map<String, Object> tx = client.pageTransactions(PaymentRpcClient.TransactionPageQuery.of(1, 10, null, null, null));
```

令牌模式：`PaymentRpcClient.token(endpoint, accessToken)`。错误为 `PaymentRpcException`（`getJsonRpcCode()` / `getDetail()` / `getHttpStatus()`）。

### 6.3 curl（AK/SK，Linux/macOS）

```bash
TS=$(date +%s%3N)
SVC=com.chua.payment.support.rpc.client.UserPaymentRpcService
SIGN=$(printf '%s\n%s\n%s' "$APP_KEY" "$TS" "$SVC" | openssl dgst -sha256 -hmac "$SECRET" -hex | awk '{print $NF}')
curl -s -X POST http://pay.example:20980/ \
  -H 'Content-Type: application/json' -H 'X-RPC-Version: 1.0.0' \
  -H "X-RPC-AppKey: $APP_KEY" -H "X-RPC-Timestamp: $TS" -H "X-RPC-Sign: $SIGN" \
  -d "{\"jsonrpc\":\"2.0\",\"id\":1,\"service\":\"$SVC\",\"method\":\"pageOrders\",\"params\":[{\"userId\":null,\"page\":1,\"size\":20}]}"
```

## 7. 部署与安全边界

- 默认端口 `20980` 绑 `0.0.0.0`（传输实现不读 host 配置），除 `X-RPC-Version` 外只有上面的业务鉴权；**对外必须经网关**（TLS 在网关终止、只放行 `/`、限制来源 IP、原样转发 `X-RPC-*` 头且不缓存 POST），或至少限内网/专线。
- 调用方时钟需与服务器同步（±5 分钟），否则 AK/SK 全部被拒。
- 每一方一组 AppKey（便于停用与审计）；secret 只存调用方密钥库；轮换后旧 secret 立即失效。
- 审计表建表语句在 payment 模块 `db/init/V1.0__init_all_payment.sql`（`pay_rpc_audit_log` + 两个索引）。
- 协议升级（`version`）会破坏兼容性，新版本以新的 `@RpcService(version)` 发布。
- 未完成项：限流多实例共享存储；AppKey JWT 分支实测（需同批升级账号模块）。
