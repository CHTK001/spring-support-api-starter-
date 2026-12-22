模块：spring-api-support-oauth-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-oauth-starter｜构建：pom.xml｜最后更新：2026-12-17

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
- ~~认证会话策略中心化 + 会话空闲超时（灰度）~~（2026-12-17，证据：新增 `policy/OauthPolicyModule`（keys：onlineMode/maxOnlineCount/tokenExpireSeconds/refreshExpireSeconds/renew/idleTimeoutMinutes/idleTimeoutEnforce）；`AuthServerProperties` 新增 `idleTimeoutMinutes`（默认 0=关闭）与 `idleTimeoutEnforce`（默认 false=只告警）；`RedisTokenResolver` 解析令牌时维护 `oauth:idle:{token}` 活跃基线（15s 节流），命中阈值吊销并写 `IDLE_TIMEOUT` 黑名单；`mvn -o -q compile -pl spring-api-support-oauth-starter` EXIT=0；运行态投递未实测）

## 5. 任务：进行中

- Formatter 缓存 locale 保持（2026-12-22）：指定 formatter 调用已完成 locale 保持修正，编译/编码已通过；完整人工审阅范围见 `D:/ch/project/temp/efficiency-api-review.json`，长文件部分输出未完整，运行态未实测。

- GraalVM Native 宿主构建（2026-12-17 开始，当前判定为**本机环境阻塞**）：`mvn -o package -Pnative` 与直接 `native-image @target\tmp\native-image-*.args AuthApplication` 均在 `[1/8] Initializing` 之后、`[2/8] Performing analysis` 之前**静默退出**。机制已定位两层：① builder 子进程（`java.exe @driverRoot-*/vminvocation.args`，主类 `com.oracle.svm.hosted.NativeImageGeneratorRunner`）被终结时无 hs_err、无 hprof、无 Java 级错误；② 启动器把"子进程非零退出且 stderr 无输出"包成 message 为空的 `com.oracle.svm.driver.NativeImage$NativeImageError`（`showError:2520 ← build:2095`），所以历史上只看到退出码。已排除：看门狗（三个 OpenChamber 定时任务全 `enabled=false`，`java-reaper.log`/`port-watchdog.log` 停在 12-03）、AV（Defender 实时防护 False）、工具链（hello world 162s 出 exe 且可运行）、系统事件（近 6h `Application` 1000/1001/2004 全 0）、外部杀 java（对照实验：普通 `java.exe -Xmx14g` 实占 3GB 连跑 931s、`CODE=0`）。线程数与存活时长强相关（12 线程 384s / 8 线程 253s / 4 线程 643s），最后一轮子进程私有内存涨到 8.55GB（上限 10GB）时消失，故判定为 **analysis 期内存/提交不足**。重试口径：≥32GB 可用提交 + `-H:NumberOfThreads=4 -J-Xmx16g -J-XX:-ExitOnOutOfMemoryError -J-XX:+HeapDumpOnOutOfMemoryError`。脚本：`temp\graalvm-accept\oauth-native-sp*.ps1`、`oauth-drive7.ps1`、`oauth-verbose2.ps1`、`sleeper\`。
- AOT 阶段占位符需注入 dummy 环境变量验证（仓库口径保持无默认值）

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：AdminController、AkSkAuthorizationHandler、AppIdAuthorizationHandler、AppKeyAuthorizationHandler、AuthApplication、AuthProtocolController、FingerprintController、GiteeBinderProvider、GiteeLoginProvider、JwksController 等 13 项
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 9 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 认证会话策略口径（2026-12-17）：会话并发本来就由 `AuthServerProperties.online + maxOnlineCount` 实现，`POST /admin/online-mode` 可热切；本轮新增 `OauthPolicyModule` 把它接入统一策略中心（模块名 `oauth`），保存即热生效。空闲超时默认关闭；`idleTimeoutMinutes > 0` 且 `idleTimeoutEnforce=false` 时只记 `[policy:oauth] idle-would-expire`（灰度观察），开启 enforce 才吊销（写 `IDLE_TIMEOUT` 黑名单并删令牌）。活跃基线键 `oauth:idle:{token}`，15 秒节流、TTL 对齐令牌过期；无基线首次触达只补写不判定，避免上线一次性踢掉存量会话。注意策略中心端点在**认证服务进程内**：系统管理台（18170）的策略页读的是它自己进程的中心，要编辑 oauth 模块需访问认证服务的 `/v2/policy-center`（如需在系统台统一编辑，再做服务间代理，勿复制业务）。
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
