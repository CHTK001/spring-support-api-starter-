模块：spring-api-support-common-system-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-system-starter｜构建：pom.xml｜最后更新：2026-12-15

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
| 在线登录按登录类型日聚合 | 支持 | `SysUserLogMapper.xml`（`loginType` 分组 + 空归 `UNKNOWN`）+ `SysOnlineServiceImpl.listLoginDayStats`；`OnlineLoginDayStat`/`OnlineLoginDayVO`；浏览器 enhance 15/15（`04-系统/在线用户/在线用户.md`） |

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

- ~~统一策略中心 system 适配~~（2026-12-15，证据：宿主 `spring-support-common-starter` 单轮类级注入 21 条策略/codec 类（备份 `.bak-policy-20261214-2300`、`STAGE_MATCH_BAD=0`）并修复 `PathTraversalFilter` 协议头误拦（门户测试 10/10，提交 `45e4f85c5`）；`SystemPolicyModule.class` 单类注入 common-system jar（548→549、备份 `.bak-syspolicy-20261215-0015`）；重启后 `GET /v2/policy-center/modules` 返回 codec/cors/nonce/path/system 五模块，`/ms/server/host` 200）
- ~~README 尾部能力矩阵与开关小节补齐（用户协议/反馈菜单种子与学生库键存在门控）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）
- ~~登录邮箱二次验证 + 验证码永久模式生产级人眼验收~~（2026-12-14，证据：单命令原子窗口备份 `monitor.args.bak-sfwindow-20261214-195004`、开 `second-factor.enabled=true` 后 WMI 重启、探针 `test/oauth/human-login2-accept.mjs` 续段 8/8（发码成功、Redis 字母 OTP、错码被拒、填对完成进 `#/home`，截图 `21`~`24`），探针后以备份还原 `false` 并重启确认；报告 §登录二次认证填码完成）
- ~~邮箱一人一号 + 支持解绑~~（2026-12-14，证据：`SysUserServiceImpl.normalizeEmail/isEmailOccupied/unbindEmail` + `SysUserController POST /v2/user/verify-code/unbind` + `V1.4` 唯一索引 `(sys_user_email, sys_user_delete)`；194 热补备份 `.bak-email-20261214-1645`、条目 548→548、`STAGE_MATCH_BAD=0`；探针 `test/oauth/email-unique-unbind-accept.mjs` 重复绑定 10/10、解绑 17/17，截图与结论见验收报告 §邮箱一人一号）
- ~~在线列表可信口径修复（后端）~~（2026-12-14，证据：`SysOnlineServiceImpl`/`SysOnlineService`/`SysOnlineController`/`OnlineListVO` 编译产物时间 15:20:56–15:20:57 且 `javap` 确认 `users/total/truncated/loginActivityReady`；取数失败与计数失败抛真实错误、截断在筛选前判定、部门名批量补齐；18170 已部署新 jar（备份 `...bak-20261214-165636-onlinefix2`、新哈希 `3CBB513F…052391`）并健康通过，报告 `04-系统/在线用户/在线用户.md` 部署后复跑三段 43/43）
- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~登录类型透传修复~~（2026-12-15，证据：`SysLoginServiceImpl.issueValidatedLocalToken(SysUser, AuthType)` 补类型并 `setLoginType(type.name())`（远程链 `LoginCheck` 本已写入，断点仅在 static 本地签发）；`mvn -o compile` EXIT=0 后以 Maven 产物单类热补现网 `lib`（备份 `.bak-logintype-20261215-081110`、原哈希 `3CBB513F…052391`、新哈希 `178E019E…8B253`、条目 SHA 与暂存类 `DFBAF44C…42C043` 一致，未整包替换以免带入在途 `MapperScan` 改动）；部署中任务变 `Disabled`/`Queued` 且进程于 Socket 启动后消失（日志无异常栈），经 WMI 拉起 `start.cmd` 恢复探活 200 并清 Queued 残留；浏览器复验三段 43/43，图例「网页 1 个账号」、表格「登录方式」列「网页」、柱体 aria「网页，12-10，登录次数 1 次」，报告 `04-系统/在线用户/在线用户.md`）
- ~~在线踢人成功路径真实链路验收（专用可恢复账号）~~（2026-12-15，证据：建 `probe_kick_*` 账号后用独立上下文真实表单登录，管理员在在线页真点「强制下线」→确认框→`DELETE /v2/online/kick/9` 200，被踢账号令牌 `/v2/user/me` 回 401、在线列表移除；验后删除账号并独立回读用户总数 2（仅 admin/ops），探针 `temp/online-stats-accept/probe-kick.mjs` 15/15、`verify-kick-cleanup.mjs` CLEAN，报告 `04-系统/在线用户/在线用户.md`）
- ~~在线用户列表增强：登录类型按日聚合与类型透传~~（2026-12-15，证据：`SysUserLogMapper.xml` 新增 `loginType` 分组查询与 `SysOnlineServiceImpl.listLoginDayStats` 拆日（空归 `UNKNOWN`），新增 `OnlineLoginDayStat`/`OnlineLoginDayVO` 并按日期合并计数、列表行透传 `loginType`；`mvn -o compile` EXIT=0 后四件套单类热补 18170（备份 `.bak-onlineenh-20261215-135720`、新哈希 `D3EC0417…5900`）并探活；浏览器复验 enhance 15/15 + 三段 43/43、`pageErrors=0`，柱图下钻「网页 · 2026-12-10」、趋势下钻「2026-12-13 · 成功」，报告 `04-系统/在线用户/在线用户.md`）
- ~~RESTful 统计窗口 RPS 双写字段~~（2026-12-15，证据：`RestfulStatsSummaryVO` 新增 `windowRps` 与历史 `windowQps` 同值双槽；`RestfulTrendPointVO` 新增 `rps` 与历史 `qps` 同值双槽；`RestfulStatsCollector` 两构造点同步传值（窗口请求数等于窗口 RPS）；common-system-starter `mvn -o compile -DskipTests` EXIT=0；三文件 BOM=0/U+FFFD=0；194 部署与浏览器复验待后端窗口恢复后补）

## 5. 任务：进行中

- GraalVM Native AOT 适配：本模块 MapperScan 改全限定名生成，与 message 侧对齐，避免同名接口在 tenanted 宿主下撞名（2026-12-15 开始，下一步：install 后复验 tenanted AOT）
- ~~消息发送双映射收敛：删除 system 侧 `SysMessagePushController`/`SysMessagePushService(Impl)` 与模板 `/sync` 代理，`/v2/message/send*`、`/recipient/stats`、`/template/*` 只留 message 模块一套~~（2026-12-15，证据：clean compile EXIT=0、Hook 内容发送 200 且接收端 HMAC 命中，提交 `ab63a7a46`）

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：CacheController、CaptchaController、DingtalkLoginService、EmailVerifiedLoginService、JobConsoleController、LoginController、SecondFactorController、SmsLoginController、SmsVerifiedLoginService、TenantUserLoginService 等 12 项；`SysUserController`（`/v2/user`，含 `POST /verify-code/unbind`）、`SysUserServiceImpl`（邮箱归一化查重与解绑）
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 13 个内部模块；邮箱一人一号：归一化 trim+小写、空→NULL 未绑，查重只看未删除行，解绑用 wrapper 显式落 NULL 并清验证结论（`updateById` 跳 null）
- 易踩坑：8848 属主频繁易主、`vite preview` 旧产物会让新页面控件看起来不存在，验收前先核对监听属主命令行并等 `.vite-cache/deps` 落盘；自助保存时手机号空值与库内非空值差异会先触发手机号守卫，邮箱占用提示在该守卫之后（本轮走管理员路径取证，未改该语义）
- 最近一次大任务结论：2026-12-15 在线用户增强与踢人链路均闭环——登录日志按 `sys_log_login_type` 拆日聚合（空归 `UNKNOWN`，四件套热补 18170，备份 `.bak-onlineenh-20261215-135720`、新哈希 `D3EC0417…5900`）+ 前端 enhance 15/15、三段 43/43；踢人用专用可恢复账号真链路 15/15（kick 200、被踢令牌 401、列表移除、账号删除后仅余 admin/ops），报告 `04-系统/在线用户/在线用户.md`。同日登录类型透传已上线（static 本地签发补 `AuthType` 落令牌，远程链不变；备份 `.bak-logintype-20261215-081110`，新哈希 `178E019E…8B253`）。2026-12-15 统一策略中心已上线（五模块台账可见，`PathTraversalFilter` 协议头误拦已修并单测钉住）；2026-12-14 登录 EMAIL 二次认证浏览器填码已完整跑通（续段 8/8，报告 §登录二次认证填码完成），全局开关已还原 `false`（sa/ops 未绑邮箱，不可直接上线开）；同日邮箱一人一号 + 解绑已上线并真链路双段通过（重复绑定 10/10、解绑 17/17，探针 `test/oauth/email-unique-unbind-accept.mjs`，报告 §邮箱一人一号）；存量库唯一索引 `(sys_user_email, sys_user_delete)` 已于 2026-12-14 在 194 现库补建并回读确认
