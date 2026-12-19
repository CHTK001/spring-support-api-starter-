# spring-api-support-common-account-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 76 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 9"]
  L_Service["Service · 10"]
  L_ServiceImpl["ServiceImpl · 7"]
  L_Mapper["Mapper · 8"]
  L_Configuration["Configuration · 2"]
  L_AutoConfiguration["AutoConfiguration · 1"]
  L_Filter["Filter · 1"]
  L_Provider["Provider · 3"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Filter
  L_Filter -.-> L_Provider
```

| 层 | 文件数 |
| --- | --- |
| Controller | 9 |
| Service | 10 |
| ServiceImpl | 7 |
| Mapper | 8 |
| Configuration | 2 |
| AutoConfiguration | 1 |
| Filter | 1 |
| Provider | 3 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_account_manage["com.chua.starter.account.manage · 60"]
  P_com_chua_starter_account_spi["com.chua.starter.account.spi · 6"]
  P_com_chua_starter_account_common["com.chua.starter.account.common · 3"]
  P_com_chua_starter_account_configuration["com.chua.starter.account.configuration · 2"]
  P_com_chua_starter_account_template["com.chua.starter.account.template · 2"]
  P_com_chua_starter_account["com.chua.starter.account · 1"]
  P_com_chua_starter_account_creditcard["com.chua.starter.account.creditcard · 1"]
  P_com_chua_starter_account_support["com.chua.starter.account.support · 1"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| AccountAkSkController | `/api/accounts/ak-sk` | 6 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountAkSkController.java |
| AccountAppKeyController | `/api/accounts/app-keys` | 7 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountAppKeyController.java |
| AccountController | `/api/accounts` | 11 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountController.java |
| AccountCookieController | `/api/accounts/cookies` | 5 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountCookieController.java |
| AccountCreditConfigController | `/api/accounts/credit-configs` | 6 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountCreditConfigController.java |
| AccountMockDraftController | `/api/accounts/mock-draft` | 1 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountMockDraftController.java |
| AccountOpenApiProbeController | `/api/open` | 1 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountOpenApiProbeController.java |
| AccountSecretController | `/api/accounts/secrets` | 5 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/controller/AccountSecretController.java |
| AccountEventController | `/api/accounts/events` | 2 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/event/AccountEventController.java |
| AccountApiExceptionAdvice | `/` | 0 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/java/com/chua/starter/account/manage/support/AccountApiExceptionAdvice.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.account.configuration.AccountAutoConfiguration`
- `com.chua.starter.account.configuration.AccountCredentialCacheConfiguration`

**SPI 索引**（`META-INF/extensions` / `services`）：

| 类型 | 接口 | 条目数 | 文件 |
| --- | --- | --- | --- |
| extensions | `com.chua.starter.account.spi.AccountInboxProvider` | 2 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/resources/META-INF/extensions/com.chua.starter.account.spi.AccountInboxProvider |
| extensions | `com.chua.starter.account.spi.AccountKindProvider` | 2 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/resources/META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider |
| extensions | `com.chua.starter.account.spi.AccountVerifier` | 1 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/resources/META-INF/extensions/com.chua.starter.account.spi.AccountVerifier |
| services | `com.chua.starter.datasearch.credit.spi.CreditQueryProvider` | 14 | spring-api-support-common-parent/spring-api-support-common-account-starter/src/main/resources/META-INF/services/com.chua.starter.datasearch.credit.spi.CreditQueryProvider |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
