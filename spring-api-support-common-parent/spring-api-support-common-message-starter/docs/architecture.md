# spring-api-support-common-message-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 92 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 6"]
  L_Service["Service · 8"]
  L_ServiceImpl["ServiceImpl · 3"]
  L_Mapper["Mapper · 11"]
  L_Entity["Entity · 7"]
  L_Configuration["Configuration · 3"]
  L_AutoConfiguration["AutoConfiguration · 3"]
  L_Provider["Provider · 8"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Provider
```

| 层 | 文件数 |
| --- | --- |
| Controller | 6 |
| Service | 8 |
| ServiceImpl | 3 |
| Mapper | 11 |
| Entity | 7 |
| Configuration | 3 |
| AutoConfiguration | 3 |
| Provider | 8 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_message_support["com.chua.starter.message.support · 92"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| SysMessageController | `/v2/message` | 20 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/controller/SysMessageController.java |
| SmsTemplateSyncController | `/api/accounts` | 1 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/mail/SmsTemplateSyncController.java |
| TempPhoneController | `/api/accounts/temp-phone` | 4 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/phone/TempPhoneController.java |
| SendLogController | `/api/accounts/send-logs` | 2 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/sendlog/SendLogController.java |
| MessageTemplateController | `/api/channels/templates` | 6 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/MessageTemplateController.java |
| TemplateController | `/api/template` | 19 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/java/com/chua/starter/message/support/template/support/controller/TemplateController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.message.support.configuration.MessageAutoConfiguration`
- `com.chua.starter.message.support.template.support.configuration.TemplateAutoConfiguration`
- `com.chua.starter.message.support.socket.AccountSocketAutoConfiguration`

**SPI 索引**（`META-INF/extensions` / `services`）：

| 类型 | 接口 | 条目数 | 文件 |
| --- | --- | --- | --- |
| extensions | `com.chua.common.support.task.message.MessagePush` | 3 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/resources/META-INF/extensions/com.chua.common.support.task.message.MessagePush |
| extensions | `com.chua.starter.account.spi.AccountKindProvider` | 4 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/resources/META-INF/extensions/com.chua.starter.account.spi.AccountKindProvider |
| extensions | `com.chua.starter.account.spi.AccountVerifier` | 1 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/resources/META-INF/extensions/com.chua.starter.account.spi.AccountVerifier |
| extensions | `com.chua.starter.email.support.mail.AccountInboxProvider` | 2 | spring-api-support-common-parent/spring-api-support-common-message-starter/src/main/resources/META-INF/extensions/com.chua.starter.email.support.mail.AccountInboxProvider |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
