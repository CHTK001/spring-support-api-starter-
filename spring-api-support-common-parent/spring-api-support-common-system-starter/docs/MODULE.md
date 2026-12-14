模块：spring-api-support-common-system-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：基础功能模块 - 提供系统通用功能支持，包括配置管理、服务发现、Excel处理、Swagger文档、MyBatis集成等核心组件（spring-api-support-common-system-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 1 条（com.chua.starter.system.configuration.SystemAutoConfiguration）；SPI 索引 META-INF/extensions 提供 5 个接口、20 条实现登记
- 协作契约：提供 SPI：com.chua.starter.oauth.client.support.user.UserInfoService、com.chua.starter.system.handler.DefaultLoginHandler、com.chua.starter.system.handler.LoginHandler、com.chua.starter.system.login.AbstractUserLoginService、com.chua.starter.system.support.verify.VerifyCodeChannel；消费 SPI：com.chua.starter.system.handler.LoginHandler、com.chua.starter.system.support.verify.VerifyCodeChannel
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 CacheController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/CacheController.java；端点 /all、/key、/keys 等 8 项 |
| 控制器 CaptchaController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/CaptchaController.java；端点 /v2/captcha |
| 控制器 JobConsoleController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/annotations/Menu.java；端点 （无字面量路径，见类注解） |
| 控制器 LoginController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/LoginController.java；端点 /login、/logout、/me 等 9 项 |
| 控制器 SecondFactorController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SecondFactorController.java；端点 /complete、/send、/v2/user/login/second-factor |
| 控制器 SmsLoginController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SmsLoginController.java；端点 /login、/send、/v2/sms |
| 控制器 SysAnnouncementController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysAnnouncementController.java；端点 /active、/delete、/get 等 12 项 |
| 控制器 SysAvatarFrameController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysAvatarFrameController.java；端点 /acquire、/list、/user 等 4 项 |
| 控制器 SysCacheController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysCacheController.java；端点 /list、/refresh、/refresh/all 等 4 项 |
| 控制器 SysDeptController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysDeptController.java；端点 /delete、/list、/save 等 5 项 |
| 控制器 SysEmailController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysEmailController.java；端点 /check、/login、/send 等 4 项 |
| 控制器 SysErrorLogController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysErrorLogController.java；端点 /error-detail、/error-page、/error-source-statistic 等 9 项 |
| 控制器 SysFeedbackController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysFeedbackController.java；端点 /issue、/page、/statistic 等 4 项 |
| 控制器 SysIpController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysIpController.java；端点 /delete、/page、/save 等 5 项 |
| 控制器 SysJvmController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysJvmController.java；端点 /business-analysis、/diagnostic、/gc 等 13 项 |
| 控制器 SysMenuController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMenuController.java；端点 /all、/button/batch-delete、/button/batch-save 等 11 项 |
| 控制器 SysMessageAdminController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMessageAdminController.java；端点 /delete、/page、/save 等 5 项 |
| 控制器 SysMessageController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMessageController.java；端点 /admin/delete、/admin/page、/admin/recall 等 8 项 |
| 控制器 SysMessageLogController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMessageLogController.java；端点 /clean、/page、/v2/message/log |
| 控制器 SysMessagePushController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMessagePushController.java；端点 /recipient/stats、/send、/send/by-code 等 5 项 |
| 控制器 SysMessageTemplateController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMessageTemplateController.java；端点 /delete、/list、/page 等 8 项 |
| 控制器 SysMiniMenuController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysMiniMenuController.java；端点 /delete、/list、/save 等 5 项 |
| 控制器 SysOnlineController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysOnlineController.java；端点 /count、/kick/{userId}、/kick/batch 等 7 项 |
| 控制器 SysOrnamentController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysOrnamentController.java；端点 /acquire、/grants、/list 等 8 项 |
| 控制器 SysPolicyController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysPolicyController.java；端点 /account-bw/delete、/account-bw/page、/account-bw/save 等 31 项 |
| 控制器 SysPostController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysPostController.java；端点 /delete、/list、/page 等 8 项 |
| 控制器 SysRedisController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysRedisController.java；端点 /info、/v2/redis |
| 控制器 SysRoleController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysRoleController.java；端点 /delete、/get_menu、/page 等 9 项 |
| 控制器 SysScheduleTaskController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysScheduleTaskController.java；端点 /tasks、/tasks/{key}、/tasks/{key}/run 等 4 项 |
| 控制器 SysServerController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysServerController.java；端点 /api/stats、/info、/info/stream 等 4 项 |
| 控制器 SysUserController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysUserController.java；端点 /delete、/delete/batch、/export 等 18 项 |
| 控制器 SysUserLogController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysUserLogController.java；端点 /export、/mine-logs、/page 等 4 项 |
| 控制器 SysWallpaperController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/SysWallpaperController.java；端点 /list、/mine、/uploads 等 5 项 |
| 控制器 TotpController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/TotpController.java；端点 /admin/unbind、/bind、/generate 等 8 项 |
| 控制器 UserAgreementController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/controller/UserAgreementController.java；端点 /agreement、/v2/user |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.starter.oauth.client.support.user.UserInfoService | - | com.chua.starter.system.login.DingtalkLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | EMAIL | com.chua.starter.system.login.EmailVerifiedLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | - | com.chua.starter.system.login.GiteeLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | - | com.chua.starter.system.login.GithubLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | - | com.chua.starter.system.login.GoogleLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | SMS | com.chua.starter.system.login.SmsVerifiedLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | STUDENT | com.chua.starter.system.login.StudentLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | - | com.chua.starter.system.login.TemporaryTokenLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | tenant | com.chua.starter.system.login.TenantUserLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | THIRD_PARTY | com.chua.starter.system.login.ThirdPartyLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | WEB | com.chua.starter.system.login.UserLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | - | com.chua.starter.system.login.WechatEnterpriseLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.client.support.user.UserInfoService | wechat_mini | com.chua.starter.system.login.WeixinMiniLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.client.support.user.UserInfoService 索引登记；本模块源码含实现类 |
| com.chua.starter.system.handler.DefaultLoginHandler | TENANT | com.chua.starter.system.handler.TenantLoginHandler | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.system.handler.DefaultLoginHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.system.handler.LoginHandler | WEB | com.chua.starter.system.handler.DefaultLoginHandler | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.system.handler.LoginHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.system.handler.LoginHandler | WECHAT | com.chua.starter.system.handler.WeixinMiniLoginHandler | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.system.handler.LoginHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.system.login.AbstractUserLoginService | tenant | com.chua.starter.system.login.TenantUserLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.system.login.AbstractUserLoginService 索引登记；本模块源码含实现类 |
| com.chua.starter.system.login.AbstractUserLoginService | WEB | com.chua.starter.system.login.UserLoginService | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.system.login.AbstractUserLoginService 索引登记；本模块源码含实现类 |
| com.chua.starter.system.support.verify.VerifyCodeChannel | EMAIL | com.chua.starter.system.support.verify.EmailVerifyCodeChannel | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.system.support.verify.VerifyCodeChannel 索引登记；本模块源码含实现类 |
| com.chua.starter.system.support.verify.VerifyCodeChannel | SMS | com.chua.starter.system.support.verify.SmsVerifyCodeChannel | spring-api-support-common-system-starter | 支持 | META-INF/extensions/com.chua.starter.system.support.verify.VerifyCodeChannel 索引登记；本模块源码含实现类 |
| com.chua.starter.system.handler.LoginHandler | - | -（消费） | spring-api-support-common-system-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/service/impl/SysLoginServiceImpl.java |
| com.chua.starter.system.support.verify.VerifyCodeChannel | - | -（消费） | spring-api-support-common-system-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/service/impl/VerifyCodeServiceImpl.java |

## 4. 任务：已完成

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）

## 5. 任务：进行中

- 登录邮箱二次验证 + 验证码永久模式生产级人眼验收（2026-12-14 开始，阻塞：194 的 8082 高压冷启慢、多会话共改 `monitor.args`；下一步：8082 就绪后按 `test/oauth/human-login-mine-accept.mjs` 分段真点验收并截图到验收报告目录，验收后把 `second-factor.enabled` 还原 false）
- 统一策略中心 system 适配（2026-12-14 开始）：`SystemPolicyModule` 已注册（全局限流走既有 `SystemRateLimitManager.update`，不复制过滤逻辑）；待编译与真实链路复验（阻塞：heavy 编译槽位）
- 在线列表可信口径修复（2026-12-14 开始）：列表取数失败/计数失败透出真实错误而非空列表与 0；返回样本截断与登录历史可用标记；按 userId 批量补部门名；前端统计同步消费新结构并接柱子下钻。前后端代码已改完且编码自检通过（BOM=0），待 heavy 编译槽位空出后做模块编译与真链路复验（18170 部署或等价宿主）

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：CacheController、CaptchaController、DingtalkLoginService、EmailVerifiedLoginService、JobConsoleController、LoginController、SecondFactorController、SmsLoginController、SmsVerifiedLoginService、TenantUserLoginService 等 12 项
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 13 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
