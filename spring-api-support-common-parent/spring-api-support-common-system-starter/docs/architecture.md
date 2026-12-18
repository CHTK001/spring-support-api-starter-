# spring-api-support-common-system-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 348 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 32"]
  L_Service["Service · 52"]
  L_ServiceImpl["ServiceImpl · 34"]
  L_Mapper["Mapper · 35"]
  L_Entity["Entity · 2"]
  L_Configuration["Configuration · 8"]
  L_AutoConfiguration["AutoConfiguration · 1"]
  L_Filter["Filter · 3"]
  L_Interceptor["Interceptor · 4"]
  L_Aspect["Aspect · 1"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Filter
  L_Filter -.-> L_Interceptor
  L_Interceptor -.-> L_Aspect
```

| 层 | 文件数 |
| --- | --- |
| Controller | 32 |
| Service | 52 |
| ServiceImpl | 34 |
| Mapper | 35 |
| Entity | 2 |
| Configuration | 8 |
| AutoConfiguration | 1 |
| Filter | 3 |
| Interceptor | 4 |
| Aspect | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_system_pojo["com.chua.starter.system.pojo · 78"]
  P_com_chua_starter_system_service["com.chua.starter.system.service · 72"]
  P_com_chua_starter_system_support["com.chua.starter.system.support · 49"]
  P_com_chua_starter_system_mapper["com.chua.starter.system.mapper · 35"]
  P_com_chua_starter_system_controller["com.chua.starter.system.controller · 32"]
  P_com_chua_starter_system_login["com.chua.starter.system.login · 21"]
  P_com_chua_starter_system_configuration["com.chua.starter.system.configuration · 15"]
  P_com_chua_starter_system_handler["com.chua.starter.system.handler · 5"]
  P_com_chua_starter_system_properties["com.chua.starter.system.properties · 5"]
  P_com_chua_starter_system_util["com.chua.starter.system.util · 5"]
  P_com_chua_starter_system_event["com.chua.starter.system.event · 4"]
  P_com_chua_starter_system_validator["com.chua.starter.system.validator · 4"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| Menu | `/` | 0 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/annotations/Menu.java |
| CacheController | `/v2/cache` | 8 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/CacheController.java |
| CaptchaController | `/v2/captcha` | 1 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/CaptchaController.java |
| LoginController | `/v2/user` | 8 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/LoginController.java |
| SecondFactorController | `/v2/user/login/second-factor` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SecondFactorController.java |
| SmsLoginController | `/v2/sms` | 2 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SmsLoginController.java |
| StepUpController | `/v2/security` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/StepUpController.java |
| SysAnnouncementController | `/v2/announcement` | 11 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysAnnouncementController.java |
| SysAvatarFrameController | `/v2/avatar-frame` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysAvatarFrameController.java |
| SysCacheController | `/v2/cache` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysCacheController.java |
| SysDeptController | `/v2/dept` | 4 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysDeptController.java |
| SysEmailController | `/v2/email` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysEmailController.java |
| SysErrorLogController | `/v2/log` | 8 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysErrorLogController.java |
| SysFeedbackController | `/v2/feedback` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysFeedbackController.java |
| SysIpController | `/v2/policy/ip-bw` | 4 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysIpController.java |
| SysJvmController | `/v2/jvm` | 12 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysJvmController.java |
| SysMenuController | `/v2/menu` | 10 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMenuController.java |
| SysMessageAdminController | `/v2/message/admin` | 4 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMessageAdminController.java |
| SysMessageController | `/v2/message/sys-message` | 7 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMessageController.java |
| SysMiniMenuController | `/v2/mini-menu` | 4 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMiniMenuController.java |
| SysOnlineController | `/v2/online` | 6 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysOnlineController.java |
| SysOrnamentController | `/v2/ornament` | 9 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysOrnamentController.java |
| SysPolicyController | `/v2/policy` | 30 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysPolicyController.java |
| SysPostController | `/v2/post` | 7 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysPostController.java |
| SysRedisController | `/v2/redis` | 1 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysRedisController.java |
| SysRoleController | `/v2/role` | 8 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysRoleController.java |
| SysScheduleTaskController | `/v2/schedule` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysScheduleTaskController.java |
| SysServerController | `/v2/server` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysServerController.java |
| SysUserController | `/v2/user` | 22 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysUserController.java |
| SysUserLogController | `/v2/user/log` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysUserLogController.java |
| SysWallpaperController | `/v2/wallpaper` | 6 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysWallpaperController.java |
| TotpController | `/v2/user/totp` | 7 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/TotpController.java |
| UserAgreementController | `/v2/user` | 1 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/UserAgreementController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.system.configuration.SystemAutoConfiguration`
- `com.chua.starter.system.configuration.CaptchaCodeStoreConfiguration`

**SPI 索引**（`META-INF/extensions` / `services`）：

| 类型 | 接口 | 条目数 | 文件 |
| --- | --- | --- | --- |
| extensions | `com.chua.starter.oauth.client.support.user.UserInfoService` | 13 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/resources/META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService |
| extensions | `com.chua.starter.system.handler.DefaultLoginHandler` | 1 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/resources/META-INF/extensions/com.chua.starter.system.handler.DefaultLoginHandler |
| extensions | `com.chua.starter.system.handler.LoginHandler` | 2 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/resources/META-INF/extensions/com.chua.starter.system.handler.LoginHandler |
| extensions | `com.chua.starter.system.login.AbstractUserLoginService` | 2 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/resources/META-INF/extensions/com.chua.starter.system.login.AbstractUserLoginService |
| extensions | `com.chua.starter.system.support.verify.SecondFactorChannel` | 3 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/resources/META-INF/extensions/com.chua.starter.system.support.verify.SecondFactorChannel |
| extensions | `com.chua.starter.system.support.verify.VerifyCodeChannel` | 2 | spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/resources/META-INF/extensions/com.chua.starter.system.support.verify.VerifyCodeChannel |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
