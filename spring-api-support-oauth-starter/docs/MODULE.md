模块：spring-api-support-oauth-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-oauth-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：OAuth单点登录系统（spring-api-support-oauth-starter，spring-support-api-starter/spring-api-support-oauth-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 3 条（com.chua.starter.oauth.sso.support.configuration.EnableAuthServerConfiguration、com.chua.starter.oauth.sso.support.configuration.EnableRedisTokenManagerConfiguration、com.chua.starter.oauth.sso.support.configuration.OauthSecurityConfiguration）；@SpringBootApplication AuthApplication；SPI 索引 META-INF/extensions 提供 5 个接口、14 条实现登记
- 协作契约：提供 SPI：com.chua.starter.oauth.sso.support.generation.TokenGeneration、com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler、com.chua.starter.oauth.sso.support.resolver.SecretKeyResolver、com.chua.starter.oauth.sso.support.token.TokenResolver、com.chua.starter.oauth.sso.support.validator.AppIdValidator；消费 SPI：com.chua.common.support.network.server.Server、com.chua.starter.oauth.client.support.user.UserInfoService、com.chua.starter.oauth.sso.support.generation.TokenGeneration、com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler、com.chua.starter.oauth.sso.support.token.TokenResolver、com.chua.starter.oauth.sso.support.validator.AppIdValidator、SecretKeyResolver
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 AdminController | 支持 | spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/admin/AdminController.java；端点 /admin、/expire、/metrics 等 10 项 |
| 控制器 AuthProtocolController | 支持 | spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/AuthProtocolController.java；端点 /login、/logout、/oauth 等 6 项 |
| 控制器 FingerprintController | 支持 | spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/controller/FingerprintController.java；端点 /by-fingerprint、/by-ip、/cache/evict 等 4 项 |
| 控制器 GiteeBinderProvider | 支持 | spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/gitee/GiteeBinderProvider.java；端点 /callback、${plugin.auth.server.context-path:/gitee/bind}、loginCodeType |
| 控制器 GiteeLoginProvider | 支持 | spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/gitee/GiteeLoginProvider.java；端点 /callback、${plugin.auth.server.context-path:/gitee/login}、loginCodeType |
| 控制器 JwksController | 支持 | spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/JwksController.java；端点 /.well-known/jwks.json |
| 控制器 OAuth2LoginController | 支持 | spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/OAuth2LoginController.java；端点 /authorize/{platform}、/callback/{platform}、/login/wechat_mini 等 7 项 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.starter.oauth.sso.support.generation.TokenGeneration | jwt | com.chua.starter.oauth.sso.support.generation.JwtTokenGeneration | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.generation.TokenGeneration 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.generation.TokenGeneration | simple | com.chua.starter.oauth.sso.support.generation.SimpleTokenGeneration | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.generation.TokenGeneration 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | aksk | com.chua.starter.oauth.sso.support.parser.handler.AkSkAuthorizationHandler | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | appid | com.chua.starter.oauth.sso.support.parser.handler.AppIdAuthorizationHandler | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | appkey | com.chua.starter.oauth.sso.support.parser.handler.AppKeyAuthorizationHandler | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | bearer | com.chua.starter.oauth.sso.support.parser.handler.BearerAuthorizationHandler | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | default | com.chua.starter.oauth.sso.support.parser.handler.DefaultAuthorizationHandler | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | jwt | com.chua.starter.oauth.sso.support.parser.handler.JwtAuthorizationHandler | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | oauth2 | com.chua.starter.oauth.sso.support.parser.handler.OAuth2AuthorizationHandler | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | sign | com.chua.starter.oauth.sso.support.parser.handler.SignAuthorizationHandler | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.resolver.SecretKeyResolver | - | com.chua.starter.oauth.sso.support.resolver.DatabaseSecretKeyResolver | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.resolver.SecretKeyResolver 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.token.TokenResolver | - | com.chua.starter.oauth.sso.support.token.RedisTokenResolver | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.token.TokenResolver 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.validator.AppIdValidator | - | com.chua.starter.oauth.sso.support.validator.DefaultAppIdValidator | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.validator.AppIdValidator 索引登记；本模块源码含实现类 |
| com.chua.starter.oauth.sso.support.validator.AppIdValidator | hmac-sha256 | com.chua.starter.oauth.sso.support.validator.HmacSha256AppIdValidator | spring-api-support-oauth-starter | 支持 | META-INF/extensions/com.chua.starter.oauth.sso.support.validator.AppIdValidator 索引登记；本模块源码含实现类 |
| com.chua.common.support.network.server.Server | - | -（消费） | spring-api-support-oauth-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/OauthProtocolServerManager.java、spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/OauthProtocolServerManager.java |
| com.chua.starter.oauth.client.support.user.UserInfoService | - | -（消费） | spring-api-support-oauth-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/check/LoginCheck.java、spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/check/LoginCheck.java |
| com.chua.starter.oauth.sso.support.generation.TokenGeneration | - | -（消费） | spring-api-support-oauth-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/parser/handler/JwtAuthorizationHandler.java、spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/protocol/JwksController.java |
| com.chua.starter.oauth.sso.support.parser.handler.AuthorizationHandler | - | -（消费） | spring-api-support-oauth-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/parser/OauthAuthorization.java |
| com.chua.starter.oauth.sso.support.token.TokenResolver | - | -（消费） | spring-api-support-oauth-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/check/LoginCheck.java |
| com.chua.starter.oauth.sso.support.validator.AppIdValidator | - | -（消费） | spring-api-support-oauth-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/parser/handler/AppIdAuthorizationHandler.java |
| SecretKeyResolver | - | -（消费） | spring-api-support-oauth-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/resolver/AkSkDecryptor.java、spring-support-api-starter/spring-api-support-oauth-starter/src/main/java/com/chua/starter/oauth/sso/support/resolver/AkSkDecryptor.java |

## 4. 任务：已完成

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（安全五子开关、令牌取值门控、JWKS 与链路日志口径）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）

## 5. 任务：进行中

- GraalVM Native AOT 适配：占位符在 AOT 阶段需注入 dummy 环境变量验证（仓库口径保持无默认值，2026-12-15 开始，下一步：带 dummy env 复跑 process-aot）

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：AdminController、AkSkAuthorizationHandler、AppIdAuthorizationHandler、AppKeyAuthorizationHandler、AuthApplication、AuthProtocolController、FingerprintController、GiteeBinderProvider、GiteeLoginProvider、JwksController 等 13 项
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 9 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
