# spring-api-support-payment-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 7 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_ServiceImpl["ServiceImpl · 1"]
  L_Client["Client · 1"]
  L_Application["Application · 1"]
  L_ServiceImpl -.-> L_Client
  L_Client -.-> L_Application
```

| 层 | 文件数 |
| --- | --- |
| ServiceImpl | 1 |
| Client | 1 |
| Application | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_payment_rpc["com.chua.starter.payment.rpc · 5"]
  P_com_chua_starter_payment["com.chua.starter.payment · 2"]
```

## 3. 入口与使用流程

- 启动类：`PaymentServerApplication`（spring-api-support-payment-starter/src/main/java/com/chua/starter/payment/PaymentServerApplication.java）
- 流程：`main()` → Spring Boot 装配（`@SpringBootApplication`）→ 加载 `AutoConfiguration.imports` 与组件扫描 → 绑定 `plugin.*` 配置 → 数据源/迁移脚本执行 → Web 容器监听 → 控制器/SPI 对外提供能力。`

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
