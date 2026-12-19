模块：spring-api-support-payment-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-payment-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：支付系统可部署载体：启动类 + 鉴权装配 + 打包形态。
    商户 / 渠道 / 订单 / 钱包等业务由 spring-api-support-common-payment-starter 提供，
    本模块只做装配与打包，不含业务实现。（spring-api-support-payment-starter，spring-support-api-starter/spring-api-support-payment-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：@SpringBootApplication PaymentServerApplication
- 协作契约：提供 SPI：无；消费 SPI：无（ServiceProvider.of 命中 0 处）
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 公开 API 包 com.chua.starter.payment | 支持 | 源码包 com.chua.starter.payment（1 个 Java 文件）；无端点、无 SPI 索引 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-payment-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成

- ~~RPC 客户端查询的鉴权/限流/越权校验与审计落库~~（2026-12-19，证据：`rpc/RpcAuthGateway`（AK/SK 签名 `X-RPC-AppKey/Timestamp/Sign` 经账号模块 AppKey 台账 + `UserQuery` 映射 userId；平台令牌经 `AuthClientExecute`；60 秒窗口限流默认 120/分钟；结构化日志 + 异步落库 `pay_rpc_audit_log`）、`rpc/GuardedUserPaymentRpcServiceImpl`（`@Primary`，报文 userId 与令牌身份不一致按越权拒绝）、`PaymentRpcExporter`（导出 `@Primary` 实现）；模块内 `UserPaymentRpcService(+Impl)` 保持纯查询。实测：无令牌/伪造令牌/错签/超窗/越权可读报错，130 连发 `ok=120 limited=10`，审计 19 行落库，`GET /rpc/audit/page` 200。`RpcSdkClient` 与独立 SDK 重复已删，壳 jar clean 重建 2742806B，条目与 10:18 部署版一致）
- ~~README 从无到有补齐（部署壳口径：19127、聚合四模块、鉴权定版与薄包形态、端点来源）~~（2026-12-15，证据：新建 README.md 与本模块矩阵同步，BOM=False/FFFD=False）
- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 多实例部署时 RPC 限流需改共享存储（当前为单实例内存窗口）
- 20980 端口绑 0.0.0.0、无 TLS：对外发布需前置网关（原样转发 `X-RPC-*` 头）

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：PaymentServerApplication；RPC 鉴权从 `rpc/RpcAuthGateway` 进（`GuardedUserPaymentRpcServiceImpl` 为 `@Primary`），导出由 `PaymentRpcExporter` 就绪后注册到 `RpcServerHolder`；接入文档 `docs/RPC-CLIENT-INTEGRATION.md`；SDK 在仓库外 `D:\ch\project\payment-rpc-sdk\`（JS/TS + Java）。
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 6 个内部模块。
- 易踩坑：① 建 AppKey 不要手填 owner（省略=当前登录用户标识；手填不一致会让管理列表/删除找不到密钥）；② `JsonRpcServer` 不读 host 配置，20980 实际绑 0.0.0.0；③ 部署版 `utils-common` 缺 `ReflectUtils.invoke(Object,String,Object...)`，可选依赖反射走 JDK 反射 `RpcAuthGateway#call`；④ 增量 `mvn package` 不会删掉源码已删除类的旧 `.class`（`RpcSdkClient` 残留），必须删 target/classes 残留或 clean 重建。
- 最近一次大任务结论：2026-12-19 RPC AK/SK 鉴权 + 审计落库 + JS/Java SDK 交付并实测（见 `D:\ch\验收报告\05-支付\支付客户端RPC接口\`）。
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
