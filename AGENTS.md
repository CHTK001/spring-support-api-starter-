# AGENTS.md — spring-support-api-starter

> **模块边界与依赖铁律：[`../规则.md`](../规则.md)（`D:\ch\project\规则.md`），动手前必须先读并遵守。违反 R1/R2 = S0 严重 bug。**
> 全局规则：`C:\Users\Administrator\.config\opencode\AGENTS.md`；源码编辑红线：`C:\Users\Administrator\.agents\GLOBAL-SOURCE-EDITING-RULES.md`。

## 本仓库定位

对外 API / 部署层，依赖 `spring-support-parent`。`common-*-starter` 承载可复用的业务/契约实现；可执行 `spring-api-support-*-starter` 只做装配与打包，不放业务实现。

## 三条铁律（摘要，全文以 `规则.md` 为准）

1. **R1 禁止业务穿插**：A 依赖 B，A 里不得再实现 B 的业务。
2. **R2 禁止穿透持久层**：不得 `import` 其它业务模块的 `*.mapper`，不得直接读写别人的表。
3. **R3 搬接口 ≠ 搬业务**：业务 = 规则 + 约束 + 级联 + 事务 + 编排。

## 分层方向

`spring-support-api-*` → `spring-support-parent` → `utils-*`。本层只能向下依赖，能力优先取用底层已有工具。

## 依赖归属：公共模块 vs 部署壳（2026-11-28 定版）

**公共模块（`common-*-starter`）**——被多个宿主复用的业务/契约层：

- 声明**自己源码直接使用的全部依赖**（业务 starter、基础能力、三方库），不许把必需实现留给宿主拼装。
- **不声明**：数据库驱动（R7 归部署壳）、web 容器（`spring-boot-starter-web`）、health、实现选择（socket-io 等）。
- **不声明**其它 starter 已传递的重复依赖（例：声明了 `spring-support-datasource-starter` 就不再写 `utils-support-datasource-starter`）。
- **不声明源码零引用的依赖**：先 `grep` 再删，禁止「怕以后要用」留着。
- 三方库按「谁直接用谁声明」归属：只被本模块使用的（如 `easy-captcha`）落在本模块，不许塞进部署壳。

**部署壳（可执行 starter，如 `system-starter` / `tenanted-starter` / `collect-scheduler-starter`）**：

- 只声明五类：①数据库驱动（`runtime`）；②web 容器 / health；③自己源码直接引用的业务 starter；④部署级实现选择（socket-io、sharding、osgi 等）与必需运行时；⑤**一个**聚合入口 `common-*-starter`。
- 不声明业务细节三方库、子模块已传递的重复声明、无引用依赖。
- **禁止用 `exclusions` / `optional` 掩盖冗余**：要删就回到声明该依赖的根/业务模块删；真正独立的可选能力按边界拆 starter 或 OSGi bundle（R6），已按用户最新要求合并核心的桥接能力不重新拆分。

现状口径（本轮定版）：

- `common-system-starter`：account / socket / redis / swagger / mybatis / oauth / oauth-third / common-service / common-configuration / oshi + datasource（compile）+ easy-captcha，`spring-web`/`spring-webmvc` 为 `provided`。
- `system-starter`（部署壳）：mysql 驱动、job、`common-system-starter`、common-service、oauth、common-tenant、socket-io、web、`spring-boot-health`，外加 `spring-support-filesystem-starter`（`FileStorage` SPI 的 FILESYSTEM 本地实现，是默认桶的唯一底座，`application.yml` 的 `plugin.filesystem.*` 与 `/manage/filestorage` 菜单都依赖它）——不再声明 easy-captcha / shardingv5 / datasource / redis。
- `common-tenant-starter`：`common-system-starter` 为唯一聚合入口 + mybatis / sync / 租户自身引用；`tenanted-starter` 只补驱动、web/health、聚合入口与部署级实现。
- `common-entity-starter`：**纯实体**，依赖只有 `spring-support-mybatis-starter`（`SysBase` 与映射注解的契约来源）与 `spring-support-swagger-starter`（`provided`，仅 `@Schema` 编译期需要，不把 knife4j 带进消费方）；不得出现 oauth / discovery / socket 等运行时能力。
- `common-service-starter` / `common-tenant-starter`：控制器与实体直接 `import io.swagger.annotations.*` / `io.swagger.v3.oas.annotations.*`，必须显式声明 `spring-support-swagger-starter`（`provided`）。`provided` 不传递给消费方，靠上层传递「蹭」注解只会在增量构建下假绿（陈旧 `target/classes` 掩盖缺包），`clean compile` 立刻暴露。

## 公共业务模块落点（2026-12-01 用户最新定版）

- **本条覆盖旧归属与拆分规则**：`spring-api-support-common-parent` 承载本次归口的 `eduai / monitor / server / device / account / message / payment / docker / ai` 完整业务，对应 artifactId 为 `spring-api-support-common-<domain>-starter`；account、server 不再保留在 parent 仓。
- AI 完整业务随 account 同层迁入 common-ai；服务器 MCP 资产适配迁入 `spring-api-support-common-server-mcp-starter`，消费 common-server。通用 `spring-support-mcp-starter` 仍留 parent，禁止 parent 反向依赖本层业务。
- 跨仓迁移不改 Java 包名与 SPI/自动配置 FQN，`com.chua.starter.<domain>.**` 保持稳定；只改 Maven 坐标、父 POM、模块清单与消费者依赖。
- server-job、ai-actuator、account-socket 的源码与装配分别并入 common-server、common-ai、common-account；socket-discovery 并入 parent 的 socket 核心。四者不保留独立模块坐标或安装说明。
- 删除 AI 独立应用壳 `spring-support-ai-application-starter`；monitor-core 已并入 common-monitor，不保留重复监控模块。`spring-support-datasearch-starter` 的公共数据 API 与 credit SPI 仍由 parent 提供，不因名称相近而删除。
- common-monitor 只保留监控业务，服务器资产/运维归 common-server，文件桶归 filesystem、Redis 数据源管理归 datapool、APM 日志归 apm；部署宿主只装配，不复制其它业务规则。

## 消息与实时传输边界（2026-12-01）

- utils 的 `Dispatcher` / `DispatcherProvider` 是后端消息分发契约，经 `ServiceProvider` 取实现；Bean 适配由 parent 的对应中间件 starter 提供（如 redis 的 `redis-bean` 复用容器 `RedissonClient`）。
- `spring-api-support-common-message-starter` 承载通知渠道、模板、站内消息与发送编排，消费 `MessagePush` 等契约；parent 的 `spring-support-socket-starter` 只提供前后端连接与订阅发布。通知业务可以调用 Socket 推送，不把两者或底层分发器混成同一模块。

## 发现服务优先、oauth 优先（2026-11-28 定版）

- **凡「配置里要写对端地址」的能力，优先走服务发现**，不要写死地址：解析器只此一份，在 `spring-support-discovery-starter` 的 `DiscoveryAddressResolver`（`discovery://<服务名>` 或裸服务名 → 实例地址列表；解析不到回落配置值，5 秒缓存）。其它模块不得再实现第二套解析（R4）。
- **oauth**：`plugin.oauth.address` / `login-address` 支持 `discovery://<服务名>` 与裸服务名；未装配发现能力时行为与静态地址完全一致。oauth 服务端可以独立部署（静态地址仍受支持），但**能走 oauth 的能力尽量走 oauth**——鉴权、用户、权限、渠道 AppKey 统一由 `spring-support-common-starter` 的 oauth 契约提供，不要各模块自建鉴权端或自带用户表。
- **租户**：`plugin.mybatis-plus.tenant.client.discovery-name` 串联到 `plugin.sync.client.discovery-name`，同步客户端按发现中心寻址；`client.server-host` 也可写 `discovery://<服务名>`／裸服务名。`discovery-name` 优先级高于 `server-host`/`server-port`，后两者只作兜底。租户模块自身不依赖 discovery，寻址由 sync-starter 完成。

## 渠道口径

渠道管理整体属于 `spring-api-support-common-account-starter`；`spring-api-support-common-ai-starter` 只是 `FreeChatClient` 消费方。渠道规则只在 common-account 实现，common-ai 只消费契约，部署壳只做装配。

## Agent 业务持久化归属（2026-12-01 用户明确）

- Agent 底层核心只提供通用执行与存储契约、进程内默认状态；`pages/ai` 对应 AI 业务后端负责配置、会话、审批、挂起状态、运行记录、评测、长期记忆及 CLI 原生会话映射的持久化。
- 持久化实现通过底层契约注入，不让 utils 反向依赖业务模块；前端只经后端 API 读写，不直接实现数据库规则。
- 托管 Agent、会话 Agent 与独立子 Agent 共用业务装配器，先确定授权目录和权限，再注入记忆及原生运行时状态存储；默认核心运行不得自行建表或选择长期目录。

### OpenAI 双协议选择（2026-12-01 定版）

- 渠道协议持久化在 `extra.protocol`（创建/编辑都写入），历史数据仍可从模型能力节点回退；解析统一走 `ProviderProtocols`，混装协议不猜。
- `openai-response` 由 `utils-support-openai-starter` 的 `OpenAiResponsesChatClient` 承载（SPI 别名 `openai-response` / `openai-responses`），请求 `/v1/responses`；`openai` 仍走 `OpenAiChatClient` 的 Chat Completions。
- 客户端选择顺序：平台已有原生协议客户端（Claude/Gemini 等）优先；通用平台再按 `openai-response` → OpenAI Responses、`anthropic` → Claude；其它保持平台别名，未注册时由 `ChatClient.create` 回退 `openai`。自定义平台按通用规则处理，不做特殊分支。
- 协议端点在 `extra.endpoints[protocol]`（`openai-response` 兼容 `responses` 别名）优先，未配置再回落模型能力与渠道基础地址。
- 前端供应商表单已有 `OpenAI / OpenAI Response / Anthropic Claude / Gemini` 分段开关；创建与编辑都必须提交 `protocol`，编辑回显从 `extra.protocol` 优先读取。

## 交付闸门

`grep` 跨模块持久层引用 = 0；`mvn -o -q compile -DskipTests` EXIT=0；编码 `BOM=0 / U+FFFD=0`。任一项不满足不得声称完成。

## 自动配置注册（易踩坑）

- 注册文件名必须是 **`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`**（Boot 4.2 `ImportCandidates.LOCATION = "META-INF/spring/%s.imports"`，注解参数固定为 `AutoConfiguration`）。写成 `EnableAutoConfiguration.imports` 整份文件无人读取，模块自动配置静默不装配（真实缺陷：`common-signin-starter`；同病的 `common-achievement-starter` 已于 4.0.0.51 删除）。
- 文件内容必须是**每行一个类 FQN**（`#` 可注释）；`spring.factories` 的 `Key=\` 续行格式被读取时会被当成类名，只改文件名不改内容等于把静默失效换成启动失败。
- 模块自足：`@ComponentScan(本模块包)` + `@MapperScan(本模块 mapper 包)` 写在本模块自动配置类里（`SystemAutoConfiguration` / `SsoAutoConfiguration` 口径），宿主不补扫描包。
- 改包名时同步 grep 注解里的字符串：`@ComponentScan`、`scanBasePackages`、`@MapperScan`、`@ConditionalOnClass(name=...)`、`@ImportResource`、切点表达式。包不存在时扫描为 0 候选、无任何告警。

## 端点鉴权口径（2026-11-27 定版）

- 平台**不默认拒绝**：端点靠方法上的 `@Permission` 保护，公开端点才显式 `@TokenForIgnore`；新模块新增端点必须选一边，不允许两边都不写（反例：`common-achievement-starter` / `common-signin-starter` 自建模块起两端点全裸，装配恢复后才暴露出来）。
- 管理类端点：`@Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})`；用户类端点：控制器内 `requireLogin()`（401）+ `requireSelfOrAdmin(userId)`（403）。校验用户身份**不能只判 `getCurrentUser() == null`**——兜底实现 `DefaultAuthService` 在匿名时也返回 `userId="0"` 的对象，必须显式判空串与 `"0"`。
- 拒绝用 `org.springframework.web.server.ResponseStatusException`（common-starter 的 `ApiExceptionAdvice` 按声明状态码返回）；`ReturnResult.error` 会得到 HTTP 200 的弱语义。
- 管理员判定用 `CurrentUser#hasRole(new String[]{PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})`——`CurrentUser#isAdmin()` 只 `contains("ADMIN")`，不含 SUPER_ADMIN。
- 契约取 `spring-support-common-starter` 的 `AuthService` / `CurrentUser` / `PermissionRules`，用 `ObjectProvider<AuthService>` 注入以便宿主未接鉴权时降级；不要为鉴权引入 `spring-support-oauth-starter`（`@UserValue` 是客户端实现，api 层不该绑死一种鉴权端）。
- 匿名探端点时：**匿名 POST 会先撞 `OauthCsrfFilter` 的 double-submit（403 CSRF校验失败），请求到不了控制器**；要断言控制器层的 401，需带一个非 Cookie 凭据头（如 `Authorization: Bearer <无效值>`）绕过 CSRF 再测。
- **`/v2/**` 上的「未知路由」可能不再回 404**：嗅探挑战（bot-sniff）在路由前拦受保护前缀，未持票据请求得到 `428` + `X-Bot-Sniff-Challenge: 1` + `application/javascript` 挑战体（豁免路径如 `/v2/setting/default`、`/v2/user/login` 不受影响）。断言「路由兜底仍在」要用**不带 `/v2` 前缀**的未知路径（如 `/nonexistent-xyz` → 404），`/v2/<不存在>` 应断言 `428`（挑战接管）；两条同时成立才排除「我方 catch-all 吞了路由」。

## 提交

只提交自己的文件，避开其它会话的在途改动。

## db/init 同表双份 DDL 铁律

- 公共表（如 `sys_menu`）在多个 starter 的 `db/init` 里都有 `CREATE TABLE IF NOT EXISTS`，**先执行者定形**（按文件名升序：monitor V1.0 先于 common-system V1.3）。
- 给公共表加列时，必须**同步所有副本 DDL**，否则先建出的旧形态让后续查询报 `Unknown column`（真实事故：2026-11-24 `/v2/user/menu` 500，`sys_menu` 缺 `sys_menu_remind` 等 6 列）。
- 当前约束：monitor、oauth、tenanted 壳 V1.0 与 common-system V1.3 的全部 `sys_menu` 建表副本必须同构（41 列：`SysMenu` 自身 35 列 + `SysBase` 继承 6 列）。核对列名及类型、默认值、空值约束，主键与索引不能计作列；修改建表资源不等于已升级既有数据库。
