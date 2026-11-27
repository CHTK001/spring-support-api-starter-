# AGENTS.md — spring-support-api-starter

> **模块边界与依赖铁律：[`../规则.md`](../规则.md)（`D:\ch\project\规则.md`），动手前必须先读并遵守。违反 R1/R2 = S0 严重 bug。**
> 全局规则：`C:\Users\Administrator\.config\opencode\AGENTS.md`；源码编辑红线：`C:\Users\Administrator\.agents\GLOBAL-SOURCE-EDITING-RULES.md`。

## 本仓库定位

对外 API / 契约层，依赖 `spring-support-parent`。**只放契约与装配，不放业务实现。**

## 三条铁律（摘要，全文以 `规则.md` 为准）

1. **R1 禁止业务穿插**：A 依赖 B，A 里不得再实现 B 的业务。
2. **R2 禁止穿透持久层**：不得 `import` 其它业务模块的 `*.mapper`，不得直接读写别人的表。
3. **R3 搬接口 ≠ 搬业务**：业务 = 规则 + 约束 + 级联 + 事务 + 编排。

## 分层方向

`spring-support-api-*` → `spring-support-parent` → `utils-*`。本层只能向下依赖，能力优先取用底层已有工具。

## 渠道口径

渠道管理整体属于 `spring-support-account-starter`；`spring-support-ai-starter` 只是 `FreeChatClient` 消费方。本层只做装配，不实现渠道规则。

## 交付闸门

`grep` 跨模块持久层引用 = 0；`mvn -o -q compile -DskipTests` EXIT=0；编码 `BOM=0 / U+FFFD=0`。任一项不满足不得声称完成。

## 自动配置注册（易踩坑）

- 注册文件名必须是 **`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`**（Boot 4.2 `ImportCandidates.LOCATION = "META-INF/spring/%s.imports"`，注解参数固定为 `AutoConfiguration`）。写成 `EnableAutoConfiguration.imports` 整份文件无人读取，模块自动配置静默不装配（真实缺陷：`common-achievement-starter` / `common-signin-starter`）。
- 文件内容必须是**每行一个类 FQN**（`#` 可注释）；`spring.factories` 的 `Key=\` 续行格式被读取时会被当成类名，只改文件名不改内容等于把静默失效换成启动失败。
- 模块自足：`@ComponentScan(本模块包)` + `@MapperScan(本模块 mapper 包)` 写在本模块自动配置类里（`SystemAutoConfiguration` / `SsoAutoConfiguration` 口径），宿主不补扫描包。
- 改包名时同步 grep 注解里的字符串：`@ComponentScan`、`scanBasePackages`、`@MapperScan`、`@ConditionalOnClass(name=...)`、`@ImportResource`、切点表达式。包不存在时扫描为 0 候选、无任何告警。

## 端点鉴权口径（2026-11-27 定版）

- 平台**不默认拒绝**：端点靠方法上的 `@Permission` 保护，公开端点才显式 `@TokenForIgnore`；新模块新增端点必须选一边，不允许两边都不写（反例：`common-achievement-starter` / `common-signin-starter` 自建模块起两端点全裸，装配恢复后才暴露出来）。
- 管理类端点：`@Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})`；用户类端点：控制器内 `requireLogin()`（401）+ `requireSelfOrAdmin(userId)`（403）。校验用户身份**不能只判 `getCurrentUser() == null`**——兜底实现 `DefaultAuthService` 在匿名时也返回 `userId="0"` 的对象，必须显式判空串与 `"0"`。
- 拒绝用 `org.springframework.web.server.ResponseStatusException`（common-starter 的 `ApiExceptionAdvice` 按声明状态码返回）；`ReturnResult.error` 会得到 HTTP 200 的弱语义。
- 管理员判定用 `CurrentUser#hasRole(new String[]{PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})`——`CurrentUser#isAdmin()` 只 `contains("ADMIN")`，不含 SUPER_ADMIN。
- 契约取 `spring-support-common-starter` 的 `AuthService` / `CurrentUser` / `PermissionRules`，用 `ObjectProvider<AuthService>` 注入以便宿主未接鉴权时降级；不要为鉴权引入 `spring-support-oauth-client-starter`（`@UserValue` 是客户端实现，api 层不该绑死一种鉴权端）。
- 匿名探端点时：**匿名 POST 会先撞 `OauthCsrfFilter` 的 double-submit（403 CSRF校验失败），请求到不了控制器**；要断言控制器层的 401，需带一个非 Cookie 凭据头（如 `Authorization: Bearer <无效值>`）绕过 CSRF 再测。
- **`/v2/**` 上的「未知路由」可能不再回 404**：嗅探挑战（bot-sniff）在路由前拦受保护前缀，未持票据请求得到 `428` + `X-Bot-Sniff-Challenge: 1` + `application/javascript` 挑战体（豁免路径如 `/v2/setting/default`、`/v2/user/login` 不受影响）。断言「路由兜底仍在」要用**不带 `/v2` 前缀**的未知路径（如 `/nonexistent-xyz` → 404），`/v2/<不存在>` 应断言 `428`（挑战接管）；两条同时成立才排除「我方 catch-all 吞了路由」。

## 提交

只提交自己的文件，避开其它会话的在途改动。

## db/init 同表双份 DDL 铁律

- 公共表（如 `sys_menu`）在多个 starter 的 `db/init` 里都有 `CREATE TABLE IF NOT EXISTS`，**先执行者定形**（按文件名升序：monitor V1.0 先于 common-system V1.3）。
- 给公共表加列时，必须**同步所有副本 DDL**，否则先建出的旧形态让后续查询报 `Unknown column`（真实事故：2026-11-24 `/v2/user/menu` 500，`sys_menu` 缺 `sys_menu_remind` 等 6 列）。
- 当前约束：`spring-api-support-monitor-starter` V1.0__init_all_api_monitor.sql 的 `sys_menu` 与 `spring-api-support-common-system-starter` V1.3 的 `sys_menu` 列集必须同构（43 列）。
