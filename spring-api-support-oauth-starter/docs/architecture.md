# spring-api-support-oauth-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 103 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 5"]
  L_Service["Service · 8"]
  L_Mapper["Mapper · 2"]
  L_Entity["Entity · 3"]
  L_VO["VO · 6"]
  L_Configuration["Configuration · 6"]
  L_Filter["Filter · 6"]
  L_Provider["Provider · 2"]
  L_Application["Application · 1"]
  L_Controller -.-> L_Service
  L_Service -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_VO
  L_VO -.-> L_Configuration
  L_Configuration -.-> L_Filter
  L_Filter -.-> L_Provider
  L_Provider -.-> L_Application
```

| 层 | 文件数 |
| --- | --- |
| Controller | 5 |
| Service | 8 |
| Mapper | 2 |
| Entity | 3 |
| VO | 6 |
| Configuration | 6 |
| Filter | 6 |
| Provider | 2 |
| Application | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_oauth_sso["com.chua.starter.oauth.sso · 102"]
  P_com_chua_starter_oauth_server["com.chua.starter.oauth.server · 1"]
```

## 3. 入口与使用流程

- 启动类：`AuthApplication`（spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/AuthApplication.java）
- 流程：`main()` → Spring Boot 装配（`@SpringBootApplication`）→ 加载 `AutoConfiguration.imports` 与组件扫描 → 绑定 `plugin.*` 配置 → 数据源/迁移脚本执行 → Web 容器监听 → 控制器/SPI 对外提供能力。`

| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| AdminController | `/admin` | 9 | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/admin/AdminController.java |
| FingerprintController | `/oauth/admin/fingerprint` | 3 | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/controller/FingerprintController.java |
| GiteeBinderProvider | `${plugin.auth.server.context-path:/gitee/bind}` | 2 | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/gitee/GiteeBinderProvider.java |
| GiteeLoginProvider | `${plugin.auth.server.context-path:/gitee/login}` | 2 | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/gitee/GiteeLoginProvider.java |
| AuthProtocolController | `/` | 1 | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/AuthProtocolController.java |
| JwksController | `/` | 1 | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/JwksController.java |
| OAuth2LoginController | `${plugin.auth.server.context-path:}/oauth2` | 7 | spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/OAuth2LoginController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.oauth.sso.support.configuration.EnableAuthServerConfiguration`
- `com.chua.starter.oauth.sso.support.configuration.EnableRedisTokenManagerConfiguration`
- `com.chua.starter.oauth.sso.support.configuration.OauthSecurityConfiguration`

**SPI 索引**（`META-INF/extensions` / `services`）：

| 类型 | 接口 | 条目数 | 文件 |
| --- | --- | --- | --- |
| extensions | `com.chua.starter.oauth.sso.support.generation.TokenGeneration` | 2 | spring-api-support-oauth-starter/src/main/resources/META-INF/extensions/com.chua.starter.oauth.sso.support.generation.TokenGeneration |
| extensions | `com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler` | 8 | spring-api-support-oauth-starter/src/main/resources/META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler |
| extensions | `com.chua.starter.oauth.sso.support.resolver.SecretKeyResolver` | 1 | spring-api-support-oauth-starter/src/main/resources/META-INF/extensions/com.chua.starter.oauth.sso.support.resolver.SecretKeyResolver |
| extensions | `com.chua.starter.oauth.sso.support.token.TokenResolver` | 1 | spring-api-support-oauth-starter/src/main/resources/META-INF/extensions/com.chua.starter.oauth.sso.support.token.TokenResolver |
| extensions | `com.chua.starter.oauth.sso.support.validator.AppIdValidator` | 2 | spring-api-support-oauth-starter/src/main/resources/META-INF/extensions/com.chua.starter.oauth.sso.support.validator.AppIdValidator |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
