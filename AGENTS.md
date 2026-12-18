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
- 三方库按「谁直接用谁声明」归属：只被本模块使用的（如 `easy-captcha` 随 2026-12-18 迁出的 `spring-support-captcha-starter` 归 parent 仓）落在直接使用它的模块，不许塞进部署壳。

**部署壳（可执行 starter，如 `system-starter` / `tenanted-starter` / `scheduler-starter`）**：

- 只声明五类：①数据库驱动（`runtime`）；②web 容器 / health；③自己源码直接引用的业务 starter；④部署级实现选择（socket-io、sharding、osgi 等）与必需运行时；⑤**一个**聚合入口 `common-*-starter`。
- 不声明业务细节三方库、子模块已传递的重复声明、无引用依赖。
- **禁止用 `exclusions` / `optional` 掩盖冗余**：要删就回到声明该依赖的根/业务模块删；真正独立的可选能力按边界拆 starter 或 OSGi bundle（R6），已按用户最新要求合并核心的桥接能力不重新拆分。

现状口径（本轮定版）：

- `common-system-starter`：account / socket / redis / swagger / mybatis / oauth / oauth-third / common-service / common-configuration / oshi + datasource（compile）+ `spring-support-captcha-starter` + `utils-support-captcha-starter`（2026-12-18 起验证码模块独立为 parent 的 `spring-support-captcha-starter`，本模块不再直接声明 easy-captcha），`spring-web`/`spring-webmvc` 为 `provided`。
- `system-starter`（部署壳）：mysql 驱动、job、`common-system-starter`、common-service、oauth、common-tenant、socket-io、web、`spring-boot-health`，外加 `spring-support-filesystem-starter`（`FileStorage` SPI 的 FILESYSTEM 本地实现，是默认桶的唯一底座，`application.yml` 的 `plugin.filesystem.*` 与 `/manage/filestorage` 菜单都依赖它）——不再声明 easy-captcha / shardingv5 / datasource / redis。
- `common-tenant-starter`：`common-system-starter` 为唯一聚合入口 + mybatis / sync / 租户自身引用；`tenanted-starter` 只补驱动、web/health、聚合入口与部署级实现。
- `common-entity-starter`：**纯实体**，依赖只有 `spring-support-mybatis-starter`（`SysBase` 与映射注解的契约来源）与 `spring-support-swagger-starter`（`provided`，仅 `@Schema` 编译期需要，不把 knife4j 带进消费方）；不得出现 oauth / discovery / socket 等运行时能力。
- `common-service-starter` / `common-tenant-starter`：控制器与实体直接 `import io.swagger.annotations.*` / `io.swagger.v3.oas.annotations.*`，必须显式声明 `spring-support-swagger-starter`（`provided`）。`provided` 不传递给消费方，靠上层传递「蹭」注解只会在增量构建下假绿（陈旧 `target/classes` 掩盖缺包），`clean compile` 立刻暴露。

## 公共业务模块落点（2026-12-01 用户最新定版）

- **本条覆盖旧归属与拆分规则**：`spring-api-support-common-parent` 承载本次归口的 `eduai / monitor / server / device / account / message / payment / ai` 完整业务，对应 artifactId 为 `spring-api-support-common-<domain>-starter`；account、server 不再保留在 parent 仓。
- **docker 归属（2026-12-02 定版）**：`spring-support-docker-starter` 位于 `spring-support-parent-starter`，**不依赖本层任何模块**；本层以 **`provided`** 引用它（工作台 Docker 页签与上下文签发是必要功能，删掉就编译不过）。主机地址、SSH 端口与凭据由本层主机台账签发短时加密上下文（`POST /ms/server/host/{id}/docker-context`），Docker 接口经 `X-Docker-Host-Token` 携带并自行解密。签发器、`DockerHostLedger` 实现与签发端点都在 `DockerHostSupportConfiguration` 里按 `@ConditionalOnClass` 注册，宿主没装 Docker 时整体跳过，不影响启动。parent 不得新增 API 依赖。
- AI 完整业务随 account 同层迁入 common-ai；服务器 MCP 资产适配并入 `spring-api-support-common-server-starter`，消费 common-server。通用 `spring-support-mcp-starter` 仍留 parent，禁止 parent 反向依赖本层业务。
- 跨仓迁移不改 Java 包名与 SPI/自动配置 FQN，`com.chua.starter.<domain>.**` 保持稳定；只改 Maven 坐标、父 POM、模块清单与消费者依赖。
- server-job、ai-actuator、account-socket 的源码与装配分别并入 common-server、common-ai、common-account；socket-discovery 并入 parent 的 socket 核心。四者不保留独立模块坐标或安装说明。
- 删除 AI 独立应用壳 `spring-support-ai-application-starter`；monitor-core 已并入 common-monitor，不保留重复监控模块。`spring-support-datasearch-starter` 的公共数据 API 与 credit SPI 仍由 parent 提供，不因名称相近而删除。
- common-monitor 只保留监控业务，服务器资产/运维归 common-server，文件桶归 filesystem、Redis 数据源管理归 datapool、APM 日志归 apm；部署宿主只装配，不复制其它业务规则。

## 消息与实时传输边界（2026-12-01）

- utils 的 `Dispatcher` / `DispatcherProvider` 是后端消息分发契约，经 `ServiceProvider` 取实现；Bean 适配由 parent 的对应中间件 starter 提供（如 redis 的 `redis-bean` 复用容器 `RedissonClient`）。
- `spring-api-support-common-message-starter` 承载通知渠道、模板、站内消息与发送编排，消费 `MessagePush` 等契约；parent 的 `spring-support-socket-starter` 只提供前后端连接与订阅发布。通知业务可以调用 Socket 推送，不把两者或底层分发器混成同一模块。
- **短信两种发送方式，邮件只走模板（2026-12-17 定版）**：短信支持「自有内容」与「模板 ID」，两者都做 `${var}` / `{{var}}` 占位符渲染；`sendContent` 的 SMS 走 `MailboxService.smsPush(...)`（凭据在账号侧），EMAIL 直接返回可读原因。`MailboxSendRequest.mode` 为 `template|content`，留空按「有模板用模板、否则用内容」。**短信模板没有可枚举来源**（sms4j 只下发），`POST /v2/message/template/sync` 对 SMS 恒为 0，模板与运营商模板码（`sysMessageExternalCode`）在运营商控制台登记后手工录入。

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

## 内置角色 build 提示词（2026-12-07 定版：build = SCNet，buildx = Codex）

- **通用助手默认 build 提示词唯一来源是 classpath `characters-builtin/general-assistant/CHARACTER.md` 正文**（SCNet 系统提示词：把客户端 22 个分片里的**静态常驻**部分合并成一份）。`BuiltinRolePromptSeeder` 在 `ApplicationReadyEvent` 上把「仍是库存默认值」的通用助手升级成它；用户改过的不覆盖。
- **合并口径（逐字搬运，三类分片处理方式必须区分）**：① 常驻 system 分片（`model.base` / `platform.core` / `product.identity` / `product.model-identity` / `product.autonomy` / `product.progress-experience` / `tool.surface-control`）与常驻 developer 分片（`turn.execution-scope` / `turn.completion` / `turn.output.mermaid` / `turn.output.delivery` / `turn.output.document-review`）逐字保留；② 两处运行时占位消掉——`tool.surface-control` 的 `${u}` 取「无 tool_search」版，`product.model-identity` 去掉 `<configured_model_name>` 标签行；③ **运行时动态与按轮次条件注入的分片不得写进静态提示词**：`tool.catalog`（工具清单）、`tool.guidelines`、`model.append`、`runtime.execution-permissions`、`runtime.mcp-status`、`runtime.environment` 带 `${selectedTools}`/`${cwd}` 等变量；`turn.input.image-only`（断言本轮只有图片）、`turn.output.official-source`（断言本轮要官方来源）、`turn.output.file-artifact`（断言本轮要交付文件）写死会变成每轮都成立的错误断言。品牌名与 `scnet_` 工具名按用户口径原样保留。
- **第二个默认 build 形态 `buildx` 承载原 Codex CLI 系统提示词**：正文来自 `characters-builtin/general-assistant/buildx-prompt.md`，由 `BuiltinRolePromptSeeder` 写入 `sys_ai_role_prompt`（`prompt_mode = buildx`）。形态行与提示词正文都遵循「已存在即不覆盖」：`seedBuildxForm()` 用 `selectIncludingDeleted` 查到行（含逻辑删除）就跳过，`upsert` 只在缺失时插入。形态行播种进既有 `V1.0__initdata_all_ai.sql`（`INSERT IGNORE`，builtin=1、sort=3，唯一键 `(user_id, form_key)`），**不新增第二个 initdata 文件**（`db/init` 两文件制）；存量库靠 `seedBuildxForm()` 幂等补建。
- **形态 key 与 agent 能力是两件事**：`buildx` 通过 `SysAiPromptFormService.KEY_PATTERN`（`^[a-z0-9][a-z0-9-]{0,31}$`）校验，`SysAiRolePromptResolver.normalize` 对自定义形态原样透传；`request.mode`（agent 能力）仍只有 `plan` 走规划，其余形态（含 `buildx`）一律按 build。
- **升级判定是双条件**：`sys_ai_role.system_prompt` 与 `settings.systemPrompt` 两处 `isStockPrompt` 都为真才升级（用户改任一处即视为自定义，整体跳过）。
- **库存默认值认两种形态**：V7.0 initdata 播种正文（`LEGACY_GENERAL_ASSISTANT_PROMPT`，143 字符）与「添加内置模板」写入的 CHARACTER 正文（多一行 `# 通用助手`，`LEGACY_GENERAL_ASSISTANT_TEMPLATE_PROMPT`）。改 `V1.0__initdata_all_ai.sql` 里那段 `CONCAT` 播种正文时必须同步 `LEGACY_*` 常量，否则老环境将永远不被升级。
- **坑：`sys_ai_role_prompt` 的 `build` 行优先级高于 `sys_ai_role.system_prompt`**（`SysAiRolePromptResolver` 第 1 步命中即返回）。只升级历史列对「已有 build 分形态行」的环境无效——`upgradeStockBuildRow` 同轮升级该行正文；已逻辑删除的行不复活（用户主动放弃过该形态），`status` 也不碰（不重新打开用户停用过的配置）。
- **本脚本与前端口径**：build 形态不走分形态表保存接口（`flushFormPrompt` 跳过 `FORM_KEY_BUILD`），正文随角色主体写 `sys_ai_role.system_prompt`，因此升级只改列+settings 副本即可被编辑器回显；`buildx` 是普通形态，走 `PUT /v2/roles/{id}/prompts/buildx`。
- **前端兜底**：`CharacterSettingPanel.vue` 的 `FALLBACK_FORMS` 与 `ChatInput.vue` 的形态降级列表都含 build + buildx + plan，形态接口不可用时会话里仍能选到 buildx。
- **来源**：SCNet 客户端提示词提取见 `D:\ch\验收报告\SCNet客户端提示词提取.md` 与 `D:\ch\验收报告\SCNet技能提示词全文.md`。
- **校验脚本**：`temp/prompt-legacy-check/{check,frontmatter,logic}.mjs` 分别验证 SQL↔Java 常量一致、frontmatter 解析与 8 组升级判定矩阵（不入库）。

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

## 签到经验等级（2026-12-01 定版）

- **经验（XP）= 累计签到积分**：不新建经验流水表；等级由 `sign_in_level_rule` 的经验门槛对 `sign_in_record.points` 的累计值换算，签到积分规则（`sign_in_points_rule`）决定每次签到获得多少经验。
- **等级规则与开关属于签到业务**：`sign_in_level_rule`（等级序号 / 门槛 / 称号 / 状态）与 `sign_in_level_config`（`XP_ENABLED`）归 `spring-api-support-common-signin-starter`；管理端接口 `GET/PUT /signin/level-config`、`GET /signin/points-rules`、`PUT /signin/points-rules/{id}` 用 `@Permission(ADMIN, SUPER_ADMIN)` 保护，用户端 `GET /signin/level/{userId}` 走 `requireSelfOrAdmin`。
- **不得扩成成就或跨业务经验体系**：不接发帖 / 评论等其它业务的经验来源，不建成就表、不把等级写进 `sys_user`；经验等级关闭时签到积分照常发放，仅隐藏等级展示。
- **DDL 版本**：`db/init` 已由 V1.0 升为 V1.1（新增 `sign_in_level_rule` / `sign_in_level_config`），存量库按文件名补跑；全部 `CREATE TABLE IF NOT EXISTS` / `INSERT IGNORE`。
- **宿主接线口径（2026-12-02 用户明确）**：当前是通用模块开发、没有产品需求，签到模块保持自足，**不接 system 宿主**（不加 system 部署依赖、不挂 `@pages/signin`、不落 `sys_menu` 种子）；等有明确产品宿主和运营需求时再按宿主装配。

## 节假日库表与 API 依赖管理（2026-12-01）

- **`sys_holiday` 目前无产品读方**：`GET /v2/holiday-manage/sync` 只负责写入，`/v2/holiday/get` 由 datasearch 的 `HolidayProvider` 直出，不读该表；新增读接口或回落前不要假设 UI 会消费它。
- **API 根 `dependencyManagement` 手工维护**：新增 parent 模块被任一 API 模块引用时，必须同步补 API DM；缺版本会直接阻断 API reactor（实例：`spring-support-docker-starter`）。

## 登录账号与用户拆分（2026-12-02 用户定版）

- **`sys_user` 属于 system**（人/资料/角色/部门/租户），oauth 依赖 system；登录账号归 account。
- **账号模型**：`sys_login_account`（`sys_login_account_user_id` 外键到 `sys_user`，类型 `PASSWORD/PHONE/EMAIL/THIRD_PARTY`，一个用户 N 个账号）与 `sys_login_account_third_party`（`provider/open_id/union_id`，绑定挂在账号上，不直接绑用户）。
- **与程序凭据分表**：`sys_account` / `sys_account_ak_sk` / `sys_account_app_key` 继续承载 AK/SK、AppKey、邮件/SMS 等服务凭据；登录账号不混入。
- **口令摘要唯一实现**：`com.chua.starter.common.support.security.PasswordUtils`（`md5Hex(口令+盐)`），system 与 account 共用，禁止各自拼接。
- **兼容路径**：`LoginAccountBackfill` 启动回填存量用户默认账号（幂等、失败不阻断）；`UserLoginService` 优先按账号查用户与校验，账号不存在/服务异常回落 `sys_user` 旧字段并在成功后懒建账号；账号停用直接拒绝、不回退（防绕过）。开关 `plugin.login.account.enabled`（默认 true）可一键回退旧登录。
- **第三方登录（已接入）**：GitHub / Gitee / 钉钉 / Google / 企业微信登录优先按 `sys_login_account_third_party` 查账号 → 用户；旧 `sys_user_third_party` / `sys_user_tripartite_bind` 继续兼容，登录成功后懒补账号绑定。首次三方登录建 `user + account + 绑定`、pending-bind 改账号、页面多账号管理仍待做。
- **实时推送单一广播点、双通道（2026-12-11 定版）**：`AccountEventSseService.broadcast(event, data)` 是唯一广播入口，一次调用同时投 `SseEmitter`（`/api/accounts/events`）与 `SocketSessionTemplate.broadcast("message", json)`（`ObjectProvider` 延迟取用，未装配 socket 时静默降级），信封固定 `{module:"account", event, data, timestamp}`。**不能因为 SSE 无订阅者就提前 return**——否则 socket 通道整条失效。凭据变更/统计走 `CredentialRealtimeService`：`publishChangedAfterCommit(action)` 在**事务提交后**广播（提交前发会让前端回读到旧数据），5 秒轮询只在签名（total/enabled/expired/quotaExhausted/callCountSum/owners/activeOwners/lastUpdatedAt）变化时广播统计，实现「鉴权成功累加 callCount」的实时反映。**只广播数据事实，不做状态推导**（有效/即将到期等五态推导只在前端 `badgeOf` 一处）。
- **`MailboxCredentialResolverAdapter` / `MailboxAccountSelectionAdapter` 暂不装配（2026-12-11）**：二者 `implements` email-starter 的 `MailboxCredentialResolver` / `MailboxAccountSelection`，而 194 exploded 部署的 `lib` 里没有 `spring-support-email-starter`；若在 `AccountAutoConfiguration` 的 `includeFilters` 里列出，解析 ComponentScan 时直接 `NoClassDefFoundError` **导致整个宿主启动失败**（`Application run failed`，无 8082 监听）。已在 includeFilters 注释掉并留说明，源码与功能保留；宿主补齐 email jar 后取消注释即可恢复。给 account 调整 `includeFilters` 时必须核对「列出的每个类所需依赖是否都在部署产物里」。

## ColabBook 门户（`spring-api-support-common-colabbook-starter`，2026-12-07）

- **位置与职责**：完整业务落在 `spring-api-support-common-parent/spring-api-support-common-colabbook-starter`，包名 `com.chua.starter.colabbook`；只做 Colab 运行时，魔搭那一侧待接入，不要在这里实现魔搭业务。
- **上游走官方托管 MCP，不写 REST**：Google 的 Colab API 是 2026-11-17 发布的 `colaboratory.googleapis.com/mcp`（Streamable HTTP + JSON-RPC 2.0）。会话与执行只在这套 MCP 面里有，`create_session` / `execute_code` 的 REST 参考没有，所以客户端统一走 MCP，别去拼 `v1beta` 的 REST 路径。
- **10 个工具与实拉参数**（`tools/list` 实测，别凭印象改）：`get_subscription` / `list_runtime_specs` / `list_runtimes` / `get_runtime` / `create_runtime` / `delete_runtime` / `list_sessions` / `create_session` / `delete_session` / `execute_code`。参数口径：`create_runtime{requestId:UUID4, runtime:{runtimeSpec:{variant,accelerator,shape}, version?}, runtimeId?}`、`create_session{parent:"runtimes/{id}", sessionId?}`、`execute_code{code, session|runtime, executionId?}`。
- **鉴权是 OAuth 刷新令牌，不是账号密码**：模块只存 refresh token，不接收也不保存 Google 账号密码。首次授权用 `com.chua.starter.colabbook.tool.ColabOAuthTool`（本地 127.0.0.1:53682 回调，桌面应用客户端，scope `colaboratory` + `cloud-platform`）。
- **握手是公开能力**：`initialize` 与 `tools/list` **不带凭据也返回 200**（实测），未授权时只让写操作失败。客户端必须容忍缺凭据走握手，否则连「尚未授权」提示都看不到。`get_subscription` 这类业务调用无凭据时返回 401，按 401 明确报授权问题并清令牌缓存。
- **免费档并发只有 1**：`plugin.colabbook.maxRuntimes` 默认 1，创建前先数一遍，超限返回 409 中文提示，不要让上游报 `FAILED_PRECONDITION`。
- **错误映射**：`FAILED_PRECONDITION` → 409（额度/容量/运行时过多，需人处理）、`RESOURCE_EXHAUSTED` → 429、`NOT_FOUND` → 404（并清掉本地会话缓存）。映射错会让「需要人处理」显示成「重试就好」。
- **执行语义**：单次执行 600s 上限，必须传新 `executionId`，超时后用同 id 重放是续接不是重跑；执行结果只返回文本（stdout/stderr/result/executionError/outputTruncated），不含图片。
- **自动拉起默认关闭**：复用 utils 的 `Timer`（HashedWheelTimer），连续失败达到 `max-failures` 进入 BLOCKED 不再重试，避免把免费额度打成限流。时间轮是进程内的，**只按单实例设计**，多实例要先选主。
- **网络**：本机直连 Google 接口不通（`000`），必须走代理（实测 `127.0.0.1:7897` 可达）；`plugin.colabbook.proxy-host/proxy-port` 配了才启用。
- **验收状态**：编译 EXIT=0、`mvn validate` EXIT=0、编码 BOM=0/NOT_UTF8=0/FFFD=0、`ColabMcpProbe` 3/3（initialize / tools/list / 无凭据被 401）。**带真实凭据的 create/exec 链路未实测**，未配置时接口返回明确未授权提示，不返回假数据。

## 服务实例网关提示词（2026-12-09）

- **注入点只有一个**：`ServiceInstanceManager#buildRequest(...)`。5 条协议链路（OpenAI Chat Completions / Responses / Claude Messages / Gemini / System One）全部经它构造请求，`grep "buildRequest(inst"` 应恒为 5 处；WebSocket 的每轮 `response.create` 也走同一方法。**不要在过滤器或各 `handleXxx` 里各自拼提示词**——那会立刻分叉出「某条协议漏注入」。
- **合并语义（追加而非覆盖）**：已有 `system` 消息 → `原内容 + "\n\n" + 提示词`；无 `system` → 插入 `role=system` 置首；首条 system 内容空白 → 用提示词填充该条（不产生两条 system）；提示词为空 → 原列表原样返回（不注入空 system）。调用方自带的 system 是 Claude 的 `system` / Responses 的 `instructions` / Gemini 的 `systemInstruction` 的落点，吞掉它等于改客户端行为。
- **`request.setPrompt(...)` 的兜底语义不受影响**：仍只取最后一条 **user** 消息文本。若让拼进去的 system 顶替它，上游会把请求判成「输入为空」并回 502。
- **存储**：`sys_ai_global_setting`，`group=service`、`field=gateway_prompt`。**不加实例字段、不改 DDL**（提示词是网关级配置，不是单实例配置）。
- **读取走 `getValueDirect`（直读库、不读 Redis 缓存）**，与 `defaultModel()` 同口径：保存后**运行中实例下一次请求即生效，无需重启实例**；查询异常按「未配置」降级，不能把业务请求打挂。
- **管理端点**：`GET /v2/service/gateway-prompt`、`PUT /v2/service/gateway-prompt`（body `{prompt}`，空串 = 关闭注入）。两端都限管理员，非管理员返 `{ok:false, error:"无权限…"}`；前端必须按 `ok === false` 判失败（本控制器既有口径，返回 200 而非 4xx）。
- **前端入口**：服务管理页页头「网关提示词」按钮（`embedded` 模式也要有）→ `ReDialog` + `el-input type="textarea"`；说明文字按全局口径收进输入框 `#suffix` 的 tooltip，不在框下方另占一行。
- **验证口径（临时宿主起不来时的可行路径）**：`ServiceApiController` 依赖 `RuntimeLogService`，而 `/v2/service/**` 想要真跑起来要同时装 common-ai + common-system + account + oauth-third，这些模块的 `aiCacheManager` / `taskExecutor` / `SsoLoginBridge` 装配会互相冲突（临时宿主拼装问题，非产品缺陷）。此时用「真实 MySQL + 真实产品代码」的反射探针验注入语义：**动态代理实现 `SysAiGlobalSettingService` 时，`upsertValue` 必须真的写库**（只实现 `getValueDirect` 会让 `saveGatewayPrompt` 静默不落库，表现为「注入了但读不到」的假通过）。样例 `temp/gw-prompt-accept/probe/src/probe/gwprompt/PromptProbe.java`（17/17）。
- **探针坑**：`sys_ai_global_setting` 的时间列是 `create_time` / `update_time`（不是 `sys_ai_global_setting_update_time`）。PowerShell 里裸写 `-Dfile.encoding=UTF-8` 会被当成参数名，须用 `@(...)` 数组或加引号。中文结果控制台按 GBK 显示为乱码，判红只看 UTF-8 结果文件与 `==== RESULT` 行。
- **Boot 4 搭最小宿主的两个硬缺口**：①`spring-boot-starter-web` 已不再带 web 服务器实现，缺 `spring-boot-web-server` + `spring-boot-tomcat` 时 `WebApplicationType` 判不出 SERVLET，`HttpServletRequest`（请求作用域）注入直接 `required a bean ... could not be found`（表现为「明明加了 starter-web 还是报缺 HttpServletRequest」）；②classpath 换成「工作区 target/classes 优先 + 本地仓 jar」时，`com.chua` 业务 jar 必须整体剔除，否则同一类两份实现（旧 jar 缺新方法、或自动配置被装两遍）。
- **热补类必须带 `-parameters` 编译**（2026-12-10 再次踩）：Boot 4 + Spring 7 的 `@RequestParam` 参数名靠 `-parameters` 保留；漏加时所有带参端点报 `Name for argument of type [int] not specified, and parameter name information not available via reflection`（`C0400S0000 参数格式不正确`）。裸 `javac` 没有这个标志，热补必须显式加（与 194 fat jar 补丁同款口径）。
- **临时宿主补齐 SSO 桥**：只装 common-ai 时 oauth-third 的 `ThirdPartyLoginOrchestrator` 仍要求 `SsoLoginBridge` Bean（正常由 system 的 `SystemSsoLoginBridge` 提供）。最小宿主在探针包里补一个**空实现**即可让容器起来，与网关链路无关，不得写进产品源码。
- **登录后「停在登录中」多半不是真卡死**：框架 `ReLoginForm` 提交成功后 `URL` 其实已离开 `/login`（首屏冷编译慢），探针只等固定 5s 会误判失败；必须轮询 `location.href` 不含 `/login`（上限 60s）。登录成功标志是 `/chat/new-session`。
- **弹层 footer 按钮被行容器遮挡的排查法**：Playwright `click` 报 `subtree intercepts pointer events` + 定位到某行 `<label>` 时，先 `getBoundingClientRect` 比 footer 按钮 top 与该行 bottom——若行区高度无上限（本例 `.svc-eps` 缺 `max-height/overflow`）会把 footer 盖住，加 `max-height + overflow-y:auto` 即修。

## 支付域资金并发口径（2026-12-09 用户纠正后定版）

- **钱包动账规则已下沉 utils（2026-12-16，批次 1）**：`utils-support-pay-wallet-starter` 的 `WalletLedger` 持有余额增减/冻结/解冻/到账确认/失败退还的规则、金额精度、幂等键与流水口径；本模块将来只提供 `WalletStore`（MyBatis + `inTransaction`）、`WalletMerchantGate`、`WalletIdempotency` 三个实现。**当前迁移未完成**（`WalletAccountServiceImpl` 仍在执行动账），批次 2/3 见 `spring-support-parent-starter/spring-support-pay-starter/docs/WALLET-DOWN-MIGRATION.md`，半迁移期不得删除旧实现。

- 资金类操作（充值/支付/退款/转账/提现）遇到并发冲突，**不要靠加大乐观锁重试次数或加退避来掩盖**。用户明确要求复用本轮新增的幂等能力：
  - 同业务单号幂等走 `PaymentIdempotentSupport`（底层 utils-common `IdempotentFlow` + KvEngine），钱包与库存用不同键前缀（`payment:wallet:idempotent` / `payment:stock:idempotent`）；重复请求返回当前余额而不是重复记账。
  - 同一账户不同业务单号的并发，再叠加 `PaymentLockSupport` 按账户串行（如 `payment:wallet:account:<merchant>:<user>`）。
  - DB 业务日志保留为跨实例幂等兜底，余额 CAS 仅作跨实例并发保护。
- 实测口径：20 路不同充值单号并发必须 20/20 到账；同充值单号 20 路只加一次。修复前 10/20 失败属于真实缺陷，不是环境抖动。
- 并发测试清理必须按精确业务前缀删订单/流水/状态日志并回读余额与库存，禁止按 id 区间删除。

## 待支付订单二维码扫码支付（2026-12-11 真机验收定版）

- 统一能力：`PaymentChannel.qrcode(channel, PaymentRequest)` 契约 + `PaymentQrCodeService`（generate/confirmWallet/renderPng）+ 后端端点 `/qrcode/{generate,image,wallet/confirm}`（**不带 `/api`**：支付壳 vite 对 `/api` 做 `rewrite p.replace(/^\/api/,"")` 剥前缀，与 `/order`、`/wallet` 同约定；控制器若写 `/api/qrcode` 会被代理成 `/qrcode/...` → 404，浏览器真点才暴露，curl 直连 `/api/qrcode` 200 会掩盖）。前端 API 仍写 `/api/qrcode/...` 由 vite 剥前缀。支付宝走真实 `alipay.trade.precreate` 拿 code_url（底层 aliyun starter 的 `precreate`），微信 Native 复用 nativePay 的 payUrl，钱包生成一次性 HMAC 令牌（`WalletQrToken`，订单号+过期+nonce）。钱包确认端点 `@TokenForIgnore` + OAuth 白名单，安全由令牌保证。
- **二维码 PNG 用 `utils-support-zxing-starter` 的 `AbstractQrCode` SPI，不要直接依赖裸 `com.google.zxing:javase`**（用户定版）。API 根 POM 与 payment 模块已托管/声明 `utils-support-zxing-starter`。
- **SPI 取用两个必踩坑（真机验收才暴露，编译绿发现不了）**：① `ServiceProvider.of(AbstractQrCode.class).getNewExtension((String) null, setting)` 返回 **null**——扩展目录实测 `[DEFAULT, ZXING, DEFAULTQRCODE]`，必须显式 `getNewExtension("zxing", setting)`；② `QrSetting` 必填 `width/height/codeLevel/codePointSetting/codeEyeSetting` 缺一即 NPE（`DefaultQrCode.out` 内 `CodePointSetting.getCodePointColor()`），且 `CodeEyeStyle.NONE` 会让 `DrawEyeResolver` 为 null，须用 `CIRCLE`。可用配置：`RECTANGLE` 点 + `CIRCLE` 眼 + 高对比深墨色（如 `#102030`），实测出真实 PNG。
- 钱包确认业务链：`walletAccountService.pay` 真实扣余额 → `paymentOrderService.paySuccess` 置 PAID，外层 `PaymentIdempotentSupport`（scene `payment:qrcode:wallet`，key=订单号）防重放；订单状态守卫保证已 PAID 不可重复确认。真机验收 12 项全过，详见 `D:\ch\验收报告\05-支付钱包\待支付订单扫码支付验收.md`。
- 194 部署：`D:\payment\lib` 除替换 payment/aliyun 两个 jar，还须新增 6 个 zxing 相关依赖 jar（utils-support-zxing-starter / zxing core+javase / qrcode-plugin / base-plugin / qrcode-utils），否则运行期 SPI 落空；启动须 WMI 脱离会话执行 `start-payment.ps1`。

## 优惠券抵扣冻结与提现口径（2026-12-11 定版）

- **全局开关**：`pay_global_config.coupon_deduct_withdrawable`（DDL 默认 **0** = 券抵扣部分不可提现，对应用户要求的「券使用部分默认冻结」）。为 1 时不做冻结。提现没有「全部提现」模式，也没有全局提现额度配置；金额由用户自填，只受商户级 `pay_merchant_wallet_limit`（单笔/日累计）约束。
- **不可提现金额只能有一处推导**：`WalletAccountService#couponFrozenAmount(merchantId, userId)`（实现 `WalletAccountServiceImpl#couponFrozenByUser`）。账户列表「可提现余额」与提现校验必须共用它，禁止各自算一遍。
- **`pay_wallet_account.coupon_frozen_amount` 是死列**（全仓无写入点，只有读与展示）：999999 历史残留 30 让列表可提现显示 70（真实 100）。页面上的「券冻结」由订单实时推导后填充，不要再读该列。
- **统计口径与 `CouponServiceImpl#restoreByOrder` 对齐**：排除 `CANCELLED` / `TIMEOUT` / `FAILED`，排除「`REFUNDED` 且 `paid_amount>0` 且 `refund_amount>=paid_amount`」，只统计 `discount_amount>0`。旧实现不过滤状态，券已退回的订单仍永久占用额度，是真实缺陷（提交 `333995e94`）。
- **断言口径**：`ReturnResult.error` 返回 **HTTP 200** + `success=false`，负路径断言必须看 `success` 与文案，不能只看状态码。真机验收 6/6 与券规则 5/5 见 `D:\ch\验收报告\05-支付钱包\待支付订单扫码支付验收.md` §九。

## 提现全局配置（2026-12-11 定版）

- **三个全局配置项**（`pay_global_config`，V4.0 增量 DDL，默认值即现网口径）：`withdraw_mode`（`CUSTOM` 仅自定义额度 / `FULL` 仅全额 / `BOTH` 两者都可，**默认 BOTH**）、`withdraw_single_limit`（默认 50）、`withdraw_daily_limit`（默认 200）。`0` 表示该项不限制。
- **生效限额只有一个来源**：`WalletLimitService#resolveWithdrawLimits(merchantId)` —— 商户 `pay_merchant_wallet_limit` 优先，**商户未配置（NULL）的项才回落全局**；`validateWithdrawLimit` 与 `GET /account/wallet/withdraw-config` 共用它，禁止各算一套。
- **审批链必须校验限额（2026-12-11 修复的真实缺陷）**：`freezeForWithdraw` 原先完全不调 `validateWithdrawLimit`，自助提现可以绕开单笔/日累计（只有旧直扣 `withdraw` 校验）。现在申请即校验，两条链同口径。
- **当日累计按净额**：冻结记 `WITHDRAW`、取消/驳回记 `WITHDRAW_CANCEL`，`getTodayAmount` 对提现取差额并 `max(0)`，否则「申请后退款」会把当日额度占满（实测把 200 打满后 1 元都提不出）。
- **模式校验在控制器**：`FULL` 时金额必须等于可提现余额（`可用 - 券冻结`），否则回「全局配置为仅全额提现，请提取全部可提现金额：X」；超额回「优惠券抵扣部分不可提现…」或「提现金额超过可提现余额…」。
- **用户自助页 `/my-wallet`**（`pages/payment/src/views/MyWalletView.vue`，「我的资金」组置顶）：概览 + 提现表单 + 我的申请 + 取消本人 PENDING。**本人数据只能走自助端点**：`GET /account/wallet`（不含 userId）、`GET /account/wallet/withdraw/page`（`pageApprovalsOfUser` 强制 `eq(userId)`，userId 为空直接抛业务异常）、`POST /account/wallet/withdraw/{id}/cancel`（归属校验先于状态校验，非本人回「只能取消自己的提现申请」）。管理端 `/wallet/withdraw-approval/**` 仍是管理员口径，不要让用户端复用它（`denyIfNecessary` 会挡）。
- **坑**：`fetchWalletAccount(merchantId, userId)` 走的是管理端 `/api/wallet/account`（要 userId）；用户自助必须用 `fetchMyWallet(merchantId)` → `/api/account/wallet`（后端按 token 解析用户），传错会 404 或越权。
- **194 payment 宿主的匿名暴露已整改（2026-12-12 执行，见报告 §11.4）**：`D:\payment\config\application.yml` 现为 `local-admin-fallback: false` + `protocol: static` + `temp.user`（口令仍 `admin123`，存为空格分隔的加盐摘要）。整改前曾为 `true`，使**无令牌请求以 admin(1) 身份**通过，`curl` 直连 `/account/wallet`、`/account/wallet/withdraw-config`、`/account/wallet/withdraw/page` 均返回 admin 真实数据（含银行账号）；OAuth 客户端当时是装了的（`spring-support-oauth-starter` + `oauth2-oidc-sdk`），纯属兜底开关。静态协议在本进程内签发令牌（`admin` → SUPER_ADMIN+ADMIN），因为该宿主没有外部鉴权地址，远程协议登录只会回「鉴权服务器异常」。验收判据：匿名全部 403、日志无 fallback WARN、Principal 为 `OAUTH_STATIC`。
- **提现审核状态机别读错对象**：`POST /wallet/withdraw-approval/{orderNo}/withdrawal/success`（到账确认）只把**钱包订单**从 PROCESSING 置 SUCCESS 并写三方单号，**审批单状态恒为 APPROVED** 不再流转；重复确认回「仅处理中的订单可以确认到账」，是天然幂等。`WITHDRAW_CONFIRM` 流水的 before/after 按**冻结余额**记，与 `WITHDRAW/WITHDRAW_CANCEL` 的可用余额口径不同，对账时要分类型看。
- **到账失败必须退还已扣冻结（2026-12-12 修复，资金吞没）**：审批通过时 `confirmWithdraw` 已扣冻结、可用不变；管理员「提现失败」与**三方回调 FAILED** 两个入口必须给同一资金语义——标记失败时调 `refundWithdraw` 把金额加回可用并写 `WITHDRAW_REFUND`（按 bizNo 幂等，只退一次），且都先校验 `PROCESSING`（终态直接返回/拒绝）。此前回调只 `markFailed` 不退钱：同一笔提现换个入口失败结果就不同。类似地，退款/失败类端点在改状态前必须先想清楚资金是否已离开可用余额。
- **详情页别只查审批单**：手动到账/失败都会改钱包单终态，审批单状态恒为 APPROVED；`WithdrawalsView` 详情里除审批单外必须同时回读 `WalletOrderVO（fetchWalletOrder）` 的状态/三方单号/完成时间、本人当前余额、以及按 `bizNo` 过滤的资金流水三笔，终态才可信。列表 hover 的流程条不拉额外请求，只按审批状态推导第三步，终态文案在详情里核对。
- **payment dev 的 `/v2` 代理缺口（2026-12-12 修复）**：`apps/vue-support-payment-starter/vite.config.ts` 之前只代理 `/api`、`/v2/file`、`/sse`，`/v2/user/login` 在 dev 下 404；关兜底后必须有这条（已补 `"/v2"` 同 target 不剥前缀，与 `/v2/file` 合并）。登录滑块（`vue-sliding-puzzle`）判定要求拖拽时长 ≥1s、偏差 <8px，且滑块位移与拼图块位移不是 1:1（库内公式 `(canvasW-sliderW)/(canvasW-pieceW)`，`pinX` 随机在 `[pieceW+20, canvasW-pieceW-10]`，缺口左沿即 pinX）。
- **前端**：全局配置页「支付体验与提现规则」段新增提现模式（ReSegmented 三选一）与两个全局限额；钱包详情「提现」弹窗在模式非 CUSTOM 时显示「全部提现」快捷（填入可提现余额），`FULL` 下金额只读并预填。`withdraw-config` 端点给用户端渲染入口用（模式/生效限额/可提现余额）。
- **坑**：`MerchantWalletLimit` 的缓存是 5 分钟 TTL，**直改库不会立刻生效**（事务内读取绕过缓存所以校验用的是新值，但 `withdraw-config` 会读旧值）；验收要么走 `PUT /merchant/{id}/wallet-limit`（提交后失效缓存），要么接受首次读旧值。`saveOrUpdate` 用 `updateById`，**NULL 字段不会写库**——想清空商户提现限额只能删行后重新插入（插入同样跳过 NULL 列，落到 DDL 默认 NULL）。
- 真机验收 20/20（默认值/商户优先/FULL 拦截与全额通过/商户缺失回落全局/超全局单笔被拒）+ 前端 7/7（配置页三字段往返、提现弹窗「全部提现」填 96.00），见报告 §十。

## 服务实例网关：端点级开关与价格端点（2026-12-10）

- **开关粒度 = 一个接口一个开关**（`chat/responses/claude/systemone/gemini/models/pricing` 七个），不再是「协议族」整块开关；关掉的端点回 **404 `endpoint_disabled`**（不是 403——客户端把 403 当鉴权失败会死磕重试）。旧 `openai_enabled`/`cc_enabled` 已迁移删列（`V1.0__init_all_ai.sql`，幂等 `information_schema` 守卫；openai → chat+responses+models，cc → claude+models）。
- **开关必须在请求时读最新配置**（`AbstractServiceInstanceFilter#liveInstance()` 每请求查库）：过滤器构造时的 `instance` 是启动快照，用它判开关会让「保存后立即生效」变「必须重启实例」——这是真实踩过的缺陷。查不到时回落快照防 NPE。
- **`PUT /v2/service/instances/{id}` 只改传了的键**：请求体没出现的开关保持原值；不要改成整对象覆盖（会把别处刚改的开关打回默认）。
- **`/v1/pricing` 数据源是 `sys_ai_pricing`**（人工价/同步价），与用量页同一份，不二次估算；**缺价字段不写 0**（不把「未配置」说成「免费」）；读表失败返空清单不 500。
- **`/v1/models` 是 chat 与 claude 两过滤器共注册的路径**：models 开关对两者一致；`GET /v1beta/models`（清单）受 models 开关、POST 生成受 gemini 开关，同路径按方法分。
- **前端**：实例卡 chip 为端点名；「接口开关」弹层（`.svc-eps`）**必须 `max-height + overflow-y:auto`**——行是 `label`，无高度上限会盖住 footer 保存按钮（真实缺陷）。
- **194 网关验收宿主跑不起来就别硬上**：本机「聚焦宿主」（common-ai + entity/account/service/configuration + socket/cache/mybatis，SSO 桥补空实现）可真跑 `/v2/service/**` 与实例端口，见 `temp/gw-prompt-accept/` 全套脚本与报告 §13。

## 服务器画像：clean 编译与 194 运行时缺类的排查口径（2026-12-10 实证）- **`mvn compile` 绿 ≠ 可发布**：`spring-api-support-common-server-starter` 的工作区源码被清理事故删掉了 `enums/ProcessAction.java` 与 `service/NativeCapabilityService.java`（`SystemInfoProvider` / `HostProfileController` 仍在 import），`target/classes` 里的旧 class 让**增量编译**一路绿灯；`mvn clean compile` 立刻 `找不到符号`。发布前必须 `clean`，否则打进 jar 的会是陈旧 class。若 target 已被 clean 清空，可从已部署 jar `jar xf` 解回 `target/classes` 恢复增量基线（实测 593 个 class），再增量编译修复目标文件。
- **194 运行时 `NoClassDefFoundError: com/chua/common/support/nativeapi/SysInformerSpi`**：该接口属于 `utils-support-common-starter`。194 的 `D:\monitor\upgrade-20261202\lib\utils-support-common-starter-4.0.0.51.jar` 曾被其它会话替换成不含该类的版本（`LastWriteTime` 可定责），于是所有走 native sysinformer 的分区（`memory-modules` / `batteries` / `disk-io`）在 ~70ms 内统一返回 `S9999C0000 系统繁忙`——**秒级失败是同步类加载异常，不是超时**，别去调超时预算；走 PowerShell 的端点（如 `startup-items`）同时正常，正是「native 层单独挂」的判据。
- **最小修复**：只把缺失的 `SysInformerSpi.class` 用 `jar --update -C <stage>` 注入既有 utils jar（先停 8082 精确匹配 `monitor.args` 的 PID、备份 jar、注入后校验 `nativeapi` 条目 38→39 与总条目数），不要整包换 utils jar——整包会带上其它会话的在途改动。修复后 `memory-modules` 恢复真实 `ChannelA-DIMM0 8GB DDR4 2667 Samsung`。
- **`disk-io` 的 `未能打开任何 PhysicalDrive 查询性能`** 是真实权限降级（B 类），不是缺陷，界面要如实展示原因。
- **本机通道（OSHI）与 WMI 通道的硬件指标覆盖面不同**：`cpuFreqMhz` 用 `CentralProcessor.getMaxFreq()`（回落 `getVendorFreq()`）、`cpuTempC` 用 `Sensors.getCpuTemperature()`、`pagefileUsed/TotalMb` 用 `GlobalMemory.getVirtualMemory().getVirtualInUse()/getVirtualMax()`，这三项本机可取；**`cachedBytes`（系统缓存）与 `gpuPercent` OSHI 6.8 没有对应 API**，本机通道必须留 null 由界面显示「—」，**禁止拿 `getAvailable()`（可用内存）冒充缓存**。这些属于慢指标（Windows 上要走 WMI），只放在 `includePublicIp=true`（按需画像刷新）分支，周期推送不付这份开销。
- **`ServiceRowVO.description` 曾把描述当显示名回落（2026-12-10 修复）**：`RowNormalizer.serviceRow` 原来写 `first(text(row,"displayName",…,"description",…), name)`——没有显示名时把**描述**塞进显示名列，两列语义串味。定版：`description` 是独立字段（`Win32_Service.Description` / Agent 报文 `description`），显式缺失一律 null（空串折 null），显示名只回落到服务标识名。四个构造点（`WindowsWinrmProvider` / `WindowsSshDelegate` / `WindowsLocalProbe` / `PosixSshDelegate`）+ 本机 OSHI 分支同步补齐；`WindowsLocalProbe` 的制表符分隔脚本要把描述里的 `\t` 先替换成空格再拼，否则列会错位。

## 服务实例网关：AppKey 闸门与模型范围（2026-12-10 定版）

- **闸门只有一份实现**：`AppKeyQuotaGate`，网关与实例端口共用，判定顺序固定：停用 → 到期 → 次数 → Token → IP 白名单 → 余额。实例端口把它翻成 `401 appkey_disabled` / `401 token_expired` / `401 request_quota_exhausted` / `401 token_quota_exhausted` / `403 ip_not_allowed` / **`402 insufficient_balance`**（余额是计费口径不是身份问题，客户端据此充值而不是换 Key）。任何一处新增配额都要落在这个类里，别在调用方补分支。
- **`expire_datetime` 是权威到期列**：`expire_time` 只在它为 null 时回退，并兼容秒/毫秒（`1e11` 量级分界）；两列都空 = 永不过期。控制台只写 `expire_datetime`。
- **鉴权必须 `getByAppKeyLive`（直查库）**：走分钟缓存会让「停用/到期/超额」延迟生效，表现为「禁了还能用」。
- **模型范围 = 分组清单 ∩ Key 上 `model` CSV**（`AppKeyModelScope`）；越权回 **403 `model_not_allowed`**（凭证有效、模型没授权，401 会误导客户端换 Key），范围为空时也要 403 并明说「未分配任何模型」。`/v1/models` 必须按同一范围过滤，否则用户选到无权限模型再被拒。
- **`PUT /v2/app-keys/{id}` 是显式 set，不是部分更新**：`name/model/groupId/maxUse/maxTokens/ipWhitelist/remark/expireDatetime` 都会被写，未带的字段会被清空。要改单个属性用专用端点（`/toggle`、`/quota`、`/overdraft`、`/rate`、`/plan`、`/recharge`、`/deduct`）。**`useCount`/`totalTokens` 不可经 API 写**（只能由真实调用自增或 `/quota` 的 `resetUsed` 清零），验配额耗尽要直接改库。
- **实例删除有守卫**：`DELETE /v2/service/instances/{id}` 在 running 或 `enabled=1` 时返回 `{ok:false,error:"请先停止该服务实例，再删除"}`（HTTP 200），必须 stop 后再删。
- **管理端点响应被 advice 包成 `{code,data:{...}}`**：探针判 `ok`/`error` 必须读 `data`，读顶层 `ok`（恒 true = 请求成功）会把「守卫拒绝」误判成「删除成功」。
- **免费 reasoning 模型低 `max_tokens` 只出 reasoning、`content=""`**：`finish_reason=stop` 但正文空，CLI/对话断言给 **512** 才稳定出字；这不是协议解析缺陷。
- **端点开关的路径归属（复验 42/42 定版）**：`/v1/models` 与 `/v1/models/{id}` 由 `OpenAiChatCompletionsFilter` 与 `ClaudeMessagesFilter` **两个过滤器共注册**，都读 `models_enabled`；`/v1/messages/count_tokens` 与 `/v1/messages` 同读 `claude_enabled`；`/v1beta/models` **按方法拆**——GET 清单读 `models_enabled`、POST `:generateContent`/`streamGenerateContent` 读 `gemini_enabled`；`/responses` 别名与 `/v1/responses` 同读 `responses_enabled`。开关彼此独立，关一个不影响其它；全程请求时读库，**不需要重启实例**。
- **`enabled` 不是 `PUT /v2/service/instances/{id}` 的可写字段**：它只由 `/start`（置 1）与 `/stop`（置 0）维护，PUT 里传 `enabled` 会被忽略（返回 `ok:true` 但值不变）。要停服务用 stop，别指望 PUT。**PUT 是「只改传了的键」，但只覆盖 7 个端点开关。**
- **Responses 的 WS 升级：不能在 `supportsWebSocket()` 里判端点开关（2026-12-10 修复）**：`NioHttpServer` 是「先回 101、后找 `WebSocketUpgradeHandler`」，若 `supportsWebSocket` 因开关关闭返回 false，连接会落进通用 WS 循环（只回 pong），客户端升级成功却永远收不到事件——**静默挂死**。定版：`supportsWebSocket` 只判「实例启用 + 路径匹配」，开关判定放 `handleWebSocket` 里，关闭时先发 `{"type":"error","error":{"type":"endpoint_disabled",...}}` 文本帧再 `close("endpoint_disabled")`。要让 WS 也回 404，必须把 handler 查找提到握手之前（utils 层契约变更，未做）。

## 幂等口径：一律用 `IdempotentFlow`（2026-12-10 定版）

- **唯一入口**：`com.chua.common.support.task.idempotent.IdempotentFlow`（utils-common）。形态 `IdempotentFlow.of(scene).ttl(Duration).provider("kv"|"lock"|"memory").execute(businessKey, () -> doWrite())`；重复/处理中返回 `null`，`isProcessed(key)` 查完成态。**不要在业务里手写「先查后写」或 Redis `setNx`**。
- **三种提供者语义**：`memory` 仅单实例；`kv` 靠 `KvEngine.supportsCompareAndSet()` 原子抢占（JDBC 实现无 CAS，退化为非严格判定）；跨实例并发必须用 `lock`（`DefaultIdempotentProvider.lock("object"|"redis", waitMillis)`）。参考实现 `PaymentIdempotentSupport`（支付域门面，按场景缓存 provider）。
- **失败必须释放**：`execute` 内部在任务抛异常时 `release`，所以失败可重试；`complete` 才写 DONE。不要把业务异常在 action 里吞掉后正常返回——那会把失败记成完成。
- **真链路探针**：`temp/gw-prompt-accept/probe/src/probe/gwprompt/IdempotentFlowProbe.java` + `run-idempotent-probe.ps1`（11/11：memory 4、kv 真实 MySQL 4、lock 同键、lock 10 并发只执行一次、场景隔离）。kv 用 `sys_support_kv` 表，探针按前缀删键，表若本次创建则删。
- **签到与打卡已迁到本门户（2026-12-16）**：`SignInService.signIn` / `AttService.checkin` 改 `IdempotentFlow.of("signin"|"attendance").ttl(...).provider(...)`，返回 null 时回读库内记录作幂等响应；跨实例由 `sign_in_record(user_id,sign_date)` / `att_record(user_id,checkin_date,slot_no)` 唯一键兜底（捕获 `DuplicateKeyException` 回读）。
- **提供者与锁类型必须可配置（2026-12-16 用户纠正）**：**禁止在业务里写死 `.provider("lock")` 或锁类型 `object`**，否则分布式部署只能各节点加本地锁、幂等形同虚设。统一走 `spring-support-common-starter` 的 `IdempotentProperties` + `IdempotentFlowSupport.of(scene, props)`：配置项 `plugin.<模块>.idempotent.{enabled,provider,lockType,lockWaitMs,strictLock,kv,ttlSeconds}`（provider=lock/kv/memory/default，lockType=object/redis/filesystem/semaphore/circular）。装配期按 `ServiceProvider.getExtensions()` 校验名称（大小写无关），未注册即抛错并列出已注册名单；`strictLock=true`（默认）时锁实现缺失**拒绝回落本地对象锁**。**锁实现 SPI 必须齐全**：utils `LockProvider` 索引登记 `object/filesystem/semaphore/circular`，`spring-support-redis-starter` 登记 `redis`（`RedisLockProvider`，容器真有 `RedissonClient` 时才 `bind`，无则 `available()=false` 并显式报错）。`LockFlow` 新增 `strict(boolean)` 供幂等路径使用（默认 false 保留历史回落行为）。
- **禁止写死其它 SPI 名**：本轮把 `common-starter` 里策略文件的 `getNewExtension("file")` 抽成 `PolicyFileEngine`（系统属性 `plugin.common.file-policy.engine`，缺省 file，未注册则降级为不落盘并 WARN）。新增按名取 SPI 的代码一律「名称来自配置/常量单源 + 装配期校验 + 失败可读」，不得散落字面量。
- **同类型配置 Bean 必须用各业务自己的子类（2026-12-17 启动失败实证）**：签到与打卡都注册 `IdempotentProperties` 时，`AttService` 构造器按类型注入直接 `NoUniqueBeanDefinitionException`（`Parameter 4 of constructor in AttService required a single bean, but 2 were found`）。定版：每个模块声明 `SignInIdempotentProperties` / `AttendanceIdempotentProperties extends IdempotentProperties`，`@Bean` 返回子类、Service 字段按子类注入，配置前缀与绑定语义不变；`@Qualifier` 在 Lombok `@RequiredArgsConstructor` 下是否被复制到构造器参数不可靠，不要依赖。
- **MyBatis record 结果映射按构造器参数个数自动匹配（2026-12-17 线上 500 实证）**：11 参规范视图 record（`UserSignInSummaryDTO`）直接接 6 列聚合 SQL 会抛 `Constructor auto-mapping ... takes '11' arguments, but there are only '6' columns`，端点表现为 `S0512C0000 系统繁忙`。定版：聚合查询用「等列数的投影 record」承接（`SignInUserSummaryRow`），再由服务层映射到规范视图；不要给 record 加兼容构造器绕过，也不要让 SQL 补空列。
- **删业务行 ≠ 重置幂等（2026-12-17 实证）**：删掉 `sign_in_record` / `att_record` 当日行后 600 秒内再写，`IdempotentFlow` 的 DONE 标记仍在 TTL 内，接口直接回 `alreadySigned/alreadyCheckedIn=true`（「请勿重复签到」），看起来像「数据没删掉」。复测写入必须等 `plugin.<模块>.idempotent.ttlSeconds` 过期或重启宿主；不要在业务代码里加「按时间戳判过期」的第二套逻辑。
- **服务实例 / AppKey 管理写接口目前没有幂等键**：重复 `POST /v2/service/instances` 会建出两条同名实例（实测过）。要补就在控制器用 `IdempotentFlow.of("service-instance:create").execute(instanceName, ...)`；**验收脚本必须先按名称查存在即复用**，否则反复跑一定堆重复行。
- **扣费 SQL 的余额守卫必须判「扣减后」（2026-12-11 修复）**：`deductBalance` / `deductBalanceById` 原先写 `balance >= 0`，余额扣到 0 后 `0 >= 0` 仍成立会再放行一次、把余额扣成负数（实测余额 5、10 路并发各扣 1 → 成功 6 次、余额 -1）。定版：`COALESCE(balance,0) - #{amount} >= 0 OR overdraft_enabled = 1`；开了透支才不限。验证走 `temp/gw-prompt-accept/{run-deduct-probe.ps1,run-mapper-deduct.ps1}`（SQL A/B + 产品 mapper XML 真链路）。
- **Key 余额按用量自动扣费：已实现（2026-12-11），落点只有一个**——`AiChatFacadeServiceImpl#accumulateAppKeyTokens` 开头调 `chargeAppKeyByUsage`。`recordUsage` 的同步/流式两个重载都经它，所以一段代码覆盖网关与服务实例端口；**不要在过滤器或各协议处理器里各写一处**（必然漏协议）。
  - 只对 `AppKeyBilling.metered(key)` 为真的 Key 扣：余额 > 0、累计费用 > 0 或已开透支。历史 Key 余额默认 0、透支默认关，无条件扣会把第一句话就打成负数、被 402 全站锁死。
  - 金额：`chargeOf` **优先用用量自带 `totalCost`**（供应商回传），缺失才按 `sys_ai_pricing` 重算。币种折算走 `toCny`，汇率**复用已有 `global/usage_rate_usd` / `usage_rate_eur`**（用量设置页可编辑，默认 7.1 / 7.8，种子未落库时代码回退该默认）——不要另造 `billing` 分组，否则页面改了汇率而扣费读不到。
  - 扣费走 `sysAiAppKeyService.deduct`（原子扣减 + 记 CONSUME 流水）；失败只记 WARN，不影响已生成的回复。
  - **余额用尽即拒（2026-12-11 修复）**：`AppKeyQuotaGate#checkBillable` 现在**先判 `AppKeyBilling.metered`**（免计量 Key 余额恒 0 是正常态，直接按余额判会锁死全站免计量 Key），预付 Key 改判 `balance <= 0`（未开透支时）。旧实现只在 `< 0` 时拒，余额扣到 0 后还能白用一次。真链路 `gw-billguard.mjs` 7/7。
  - **`planId` 仍未参与计价**：按套餐打折/包量没有产品规格，未实现；扣费只看用量成本与价目表。
  - 真链路验收：`temp/gw-prompt-accept/gw-billing.mjs`（12/12）+ `gw-billguard.mjs`（7/7）+ `seed-pricing-for.ps1`；注意 PowerShell 参数别写 `-In/-Out`（自动变量会被覆盖成空值，导致 BigDecimal 构造失败）。
  - 门户单测 `AppKeyQuotaGateTest`（7 项）钉住守卫语义；改这段前先跑它。整模块 surefire 157/157、`@Test` 数与 `run` 数必须相等（不等即有用例被静默跳过）。
- **供应商余额端点/换算比例断言要跟随实证，不要写死旧值（2026-12-11）**：`ProviderCreditEndpoints` 的 mistral 条目已按真实 key 实测改为 `/v1/billing/budget`（`subscription` 只回 `plan_name`、没有 `credit_balance`，不能当余额源）；Moss 积分兜底是 `available_points / 20`（定价页实测 1 元 = 20 积分），不是 `/100`。`ProviderOfficialSiteTest` 与 `MossCreditQueryProviderTest` 都曾因此红；修法是让测试跟上实证并写明依据，**不是把实现改回旧值**。跑完贴 `Tests run/Failures/Errors/Skipped`，`Skipped` 必须能逐条解释（本仓 credit 用例用 `assumeTrue` 等真实凭据，属设计内跳过）。

## Agent 管理与运行时热重载（2026-12-10 定版）

- **「热重载 bean」的唯一实现是 `SysAiAgentServiceImpl.rebuildAgent(SysAiAgent)`**，不是 Spring 的 refresh：事务内 `stageManagedAgent()` 按库配置装配新实例（不发布）→ `afterCommit()` 才 `publishRuntime()`：名称注册（`AgentRegistry`，重名即整体失败）→ Agent-as-模型重注册（`ChatClientRegistry`）→ 旧名注销 → `AgentManager.register()` 换入新实例并释放旧实例。任一步失败逐项回滚，**旧实例保持可用**；事务回滚则 `PreparedAgent.close()` 释放新实例。触发点：新增/更新/子 Agent 增删改、`POST /api/agents/managed/{id}/rebuild`、启动恢复。
- **验收判据不看「接口 200」，看实例是否真被替换**：`GET /api/agents/runtime` 里同 `id` 的 `createdAt` 必须变化（新实例 `ManagedAgent.createdAt` 是纳管时刻），且 `GET /api/agents/runtime/names` 里旧名消失、新名出现。停用要看到运行时条目消失且名称注销；重新启用要看到恢复。
- **`DELETE /api/agents/runtime/{id}` 必须同时注销名称索引（2026-12-10 修复 D1）**：`AgentManager.destroy()` 只移除自己的托管 map，不动 `AgentRegistry` 的「名称→实例」映射；只销毁实例会让名称继续指向已 `close()` 的实例，此后任何重建都被 `publishRuntime` 判「Agent 名称已被运行时占用」拒绝，**重启前永久锁死**。修法：`ApiAgentRuntimeController.destroy` 先取 `agentManager.status(id).name`，销毁后补 `agentRegistry.unregister(name, false)`（`false`＝只摘索引，不二次 close）。`SysAiAgentServiceImpl.removeRuntime()`（停用/删除路径）本就两处都清，无此问题。
- **`POST /api/agents/managed` 的渠道字段是 `provider_id`（下划线）**，不是 `providerId`；传错会走不到绑定分支，返回「请选择渠道和模型」。
- **缺渠道/模型属调用方可修正的错误，必须 400 `INVALID_PARAM`**（`stageManagedAgent` 已包成 `ApiException(INVALID_PARAM, "启用 Agent 前请选择渠道和模型")`）；若线上回 `500 INTERNAL_ERROR`，先怀疑部署版落后于源码，不要改源码去迁就。
- **构建失败不得影响在跑的实例**：装配在事务内完成、提交后才切换，验收要断言失败前后 `createdAt` 未变。
- **Agent 管理页依赖 4 个较新的只读端点**：`/api/agents/runtime/providers|configured|baseline|names`。旧部署的 `ApiAgentRuntimeController` 只有 `list/status/create/interrupt/interruptAll/destroy`，页面会拿不到引擎目录与基线配置（404）——这不是前端缺陷，是部署版落后；验收前先确认这 4 个端点可用。
- **保存/注册走 `mode:SINGLE` 能力路由，后端瞬时不可用时会报成「能力缺失」（2026-12-11 实测，注意区分）**：`rebuildAgent`/`register` 调 `AgentProviderFactory.createAgent(preferred, required={mode:SINGLE}, allowFallback)`，候选来自 `capabilityCandidates()` → `providers()` **逐个实例化每个实现**并读 `supportedFeatures()`，实例化失败会被吞成「available=false + features=[]」。所以 194 出现瞬时不可用窗口（同轮读取接口还 502）时，保存会返回 `400 INVALID_PARAM`：显式引擎是「不满足所需能力 mode:SINGLE，且不允许切换实现」，自动模式是「…且没有其它可用实现」——**这不是真缺能力**：窗口恢复后同一 `PUT /managed/{id}` 与 `POST /register` 均 200。排查口径：连续采样 `GET /api/agents/runtime/providers`（`agentscope`/`opencode-server` 应恒为 `available=true` 且含 `mode:SINGLE`，只有 `router` 不含），再用 API 直接 `register` 对照；`serverReady` 不可作为判据（该端点走 `installationAvailability()`，`serverReady` 硬编码 false，会话级 server 由各 Agent 自启）；`POST /engine/prepare` 的 `started=true` 后 2 秒回落、`reason=null` 属可观测性缺口。
- 验收报告：`D:\ch\验收报告\Agent管理与AgentManager热重载验收.md`（热重载 8 场景 + 17 项真实链路断言 + §七 页面逐控件 97/97）；探针 `temp/agent-accept/matrix.ps1`、`temp/agent-accept/run-all-with-vite.ps1` 与 `test/ai-console/agent-accept.mjs`。

## 账号列表 500 / 空列表先查 config 字段 JSON（2026-12-18 实证）

- `GET /api/accounts` 报 `S0512C0000 INTERNAL_ERROR`、`error` 含 `Error attempting to get column 'sys_account_config' ... JsonParseException: Unexpected character 't' ... expecting double-quote to start field name` 时，**不是查询/SQL 错，是某行 `sys_account_config` 存了 JS 对象字面量**（如 `{tempProvider:mail-tm,tempAccountId:...,capabilities:[verify],secretId:null}`，键无引号）。MyBatis 反序列化整批账号时 Jackson 抛错，整条 list 失败；前端表现为「账号列表为空」或 500，极易误判成归属过滤（owner）问题。
- 判据 SQL：`select sys_account_id, sys_account_config from monitordb.sys_account where sys_account_deleted=0 and JSON_VALID(sys_account_config)=0`。`ManageAccountServiceImpl.applyOwnership` 的归属过滤（`owner IS NULL OR owner=currentUserId`）是另一条独立的空列表原因，两者要先分清：看接口是 200 空数组（归属）还是 500（非法 JSON）。
- 修法：备份原值后把该行 config 改成语义等价的合法 JSON（键加双引号、数组/值合法），`JSON_VALID` 应从 0 变 1；无需重启（每次请求实时查库）。本次备份在 194 `D:\monitor\tmp\bad-config-backup\`。

## 提交

只提交自己的文件，避开其它会话的在途改动。

## message-starter 源文件缺失（2026-12-09 实证，clean 构建必失败）

- `spring-api-support-common-message-starter` 的 `support/api`、`support/validation` 两个包**目录存在但为空**，另有 8 个源文件缺失，共 10 个：`api/MessageTemplateVO`、`controller/SysMessageAdminController`、`controller/SysMessageStationController`、`pojo/{MessageBroadcastRequest,SendByCodeRequest,SysMessageVO}`、`service/impl/MessageStationSenderAdapter`、`template/ChannelMessageTemplate`、`validation/{AddGroup,UpdateGroup}`。
- 这些文件**从未进 git**（`git ls-files` 为空，`git status` 也不显示删除），是 2026-12-08 `git clean` 事故的连带损失；`temp/migrate-message/backup-support` 里也没有。本地仓 `spring-api-support-common-message-starter-4.0.0.51.jar`（12-04 构建）里仍有编译产物。
- 因此 `mvn -o clean compile -pl ...` 一定失败（`SysMessageController` / `SysMessageService` 找不到 `support.api` / `support.validation` 包）。**不要用 clean 验证该模块**：先 `mvn -o dependency:build-classpath` 之外的常规 `compile`（增量）即可；若 target 已被清掉，用 `jar xf` 把本地仓 jar 解到 `target/classes` 恢复增量基线，再 `mvn -o compile`（实测只重编改动文件，BUILD SUCCESS）。
- 根治需要那 10 个文件的源码（向原会话/作者索取），不要用反编译产物冒充源码。

## 支付商品域用户身份解析（2026-12-08 实证）

- `plugin.oauth.local-admin-fallback` 下 `AuthService.getCurrentUser()` 可能返回 `userId="admin"`（非数字）而 `uid`/`ext.sysUserId` 才是真实 `1`。`PaymentAccountPrincipalResolver.parseUserId` 与 `ProductServiceImpl.parseUserId` 必须依次取 `userId → uid → ext.sysUserId → UserQuery.search(username)` 并排除 `"0"`，否则用户提交的商品 `creator_id` 落 NULL、「我的商品」恒空。管理端创建的商品有意不写 `creator_id`（`trackOwner=false`），不进「我的商品」。
- 商品写入侧：扩展信息只新增 `pay_product_ext` / `pay_product_discount_rule`，不改 `pay_product`；`create/update` 事务内 upsert 扩展表并全量覆盖折扣规则（启用时段不重叠、折扣率 0~1）。用户端 `/product/mine` 提交/修改后 `auditStatus=PENDING`，管理端 `/product/{id}/audit` 通过/驳回。

## db/init 同表双份 DDL 铁律
- 公共表（如 `sys_menu`）在多个 starter 的 `db/init` 里都有 `CREATE TABLE IF NOT EXISTS`，**先执行者定形**（按文件名升序：monitor V1.0 先于 common-system V1.3）。
- 给公共表加列时，必须**同步所有副本 DDL**，否则先建出的旧形态让后续查询报 `Unknown column`（真实事故：2026-11-24 `/v2/user/menu` 500，`sys_menu` 缺 `sys_menu_remind` 等 6 列）。
- 当前约束：monitor、oauth、tenanted 壳 V1.0 与 common-system V1.3 的全部 `sys_menu` 建表副本必须同构（41 列：`SysMenu` 自身 35 列 + `SysBase` 继承 6 列）。核对列名及类型、默认值、空值约束，主键与索引不能计作列；修改建表资源不等于已升级既有数据库。

## 网络测速门户（common-monitor，2026-12-09 定版）

- **门户端点**：`GET/POST /ms/monitor/speedtest/settings`（读写门户配置）、`GET /capability`、`GET /targets`、`POST /run`；前端在 `pages/speedtest` 的「设置」抽屉里一次读、一次写，后端 `saveSettings` 整体校验，任一不合法即整单拒绝（不做部分写入）。
- **目标源三档**：`speedtest.internet.source = builtin | url | file`。builtin 仍取 `spiritLHLS/speedtest.net-CN-ID`（国内直连 raw.githubusercontent.com 常 000，需镜像/代理），url 为自定义 CSV 地址（必须 http(s)），file 为本地 CSV 路径。CSV 表头按 `ip/port/city/supplier` 定位；缺 `port` 回落 8080；`speedtest.internet.limit` 控制条数上限（0=全部）。`file` 源不依赖外网，是本机与内网环境的推荐口径。
- **内网目标分隔符必须三处一致**：`saveSettings` 校验、`lanTargets()` 解析、前端提示都用「逗号 / 分号 / 换行」；曾出现校验接受换行但解析只按逗号切分，导致配置存得进、目标解析不到。
- **native 桥跨机卡死（2026-12-10 定案并修复）**：根因有两条，均已实证。① **`iperf_set_test_no_delay(test, 1)` 会让程序化客户端在控制握手阶段卡死**：本机回环复现「服务端 Nread 报 EBADF / 客户端永远等 PARAM_EXCHANGE」，去掉该调用（以及无副作用的 `set_omit`）后 rc=0、本机 10.9 Gbit/s；CLI 用 `-N` 不触发，属编程接口路径差异。② **`IperfBridge.extractResources` 曾按「大小一致就跳过解包」**：原生库升级常是同尺寸不同内容（多次构建均 363056 字节），会静默继续加载 `%TEMP%\chua-iperf` 里的陈旧 DLL，排查时极像「改了没生效」；已改为每次覆盖。另：Windows 腿不能设 `connect_timeout`——iperf 的 `timeout_connect` 走 `fcntl`，mingw 的 fcntl 不识别 socket 会立即失败（errno=ENOENT），连接阶段兜底交给 Java 侧硬超时。**Java 侧防护仍在**：`IperfBridge.LOCK` 用 `tryLock` 超时、`measure()` 用 `future.get(seconds+20s)`。**定位手法**：保留一份历史可用 DLL 做 A/B（`IperfDllProbe` 直载指定路径、带 20s 看门狗），能快速区分「环境问题」与「新构建回归」；二分 C 侧新增设置项即可锁定毒点。
- **实测口径与目标源真相（2026-12-10 实测）**：① **内置/CN.csv 是 Ookla 节点（`port=8080`、`ooklaserver.net`），不是 iperf3 端点**——用 iperf3 客户端必失败（电信·苏州 21.4s 连接超时、联通·上海 2.6s 失败），且该 CSV 里没有中国移动节点。要测三大运营商必须换成 iperf3 可达节点，或另做 Ookla 协议客户端；不要把它当「iperf3 互联网目标」。② **iperf3 单次服务端（`iperf3 -s`）会被失败握手污染**：一次失败的 cookie/参数交换后，后续客户端连上就报 `unable to receive cookie at server: Bad file descriptor`，表现为「客户端 MSS 警告后永久卡住」，与 native 库无关；每次复测前必须重启服务端。③ 可用基线：本机回环 `127.0.0.1:5201` = 10.9 Gbit/s；194 JVM → `192.168.50.101:5201`（WLAN 出口）= 62.0 Mbit/s、`rc=0`。④ `192.168.50.101` 是本机 Hyper-V `vEthernet (External-LAN)`，**本机回打自己的该地址要 ~90s 才通**（25s 探针必先超时），LAN 验收应从另一台主机发起。⑤ 194 部署：替换 `D:\monitor\upgrade-20261202\lib\utils-support-native-iperf-4.0.0.43.jar`，停 8082 按 `monitor.args` 精确匹配 PID，`schtasks /run /tn MonitorBackend`；注意 8082 在 194 低内存下可卡在「Tomcat initialized 但未 started」很久，判活以 `netstat :8082` + `/ms/server/host` 200 为准。独立验证可绕过 8082：`java --enable-native-access=ALL-UNNAMED -cp "<probe>;D:\monitor\upgrade-20261202\lib\*" ProbeBridge <host> <port> <seconds>`。
- **三大运营商 iperf3 节点搜索定论（2026-12-10，穷尽多源实测）**：**中国只有电信有公开 iperf3 节点，联通/移动不存在**，这不是搜索方法问题。① 权威源 `export.iperf3serverlist.net/listed_iperf3_servers.json`（145 台全球、每小时更新）里 CN 仅 5 台全为电信（成都/福州/南京/宁波/郑州，端口段 5201-5220），实测 4 城 5 组可用、267~340 Mbps。② 联通唯一候选（i-abc/speedtest 的宿迁 `103.239.244.210:22222` 与新域名 `3960x.mc5173.cn`）均已死：TCP 可连但服务端立刻断开控制连接。③ 移动为 0，所有「移动测速节点」都是 Ookla/HTTP 协议。④ 已排除的错误路径（勿重复尝试）：把 `CN.csv` 等 Ookla 节点 IP 直接喂 iperf3——9 个 Ookla IP 的 5201 端口 100% 不通，其中 2 个 8080 通但 iperf3 连上即卡死（服务端不是 iperf3）；itdog 三网监控 IP 是非标 TCP 端口（80/8080 等），5201 全关；GitHub Code Search API 需登录（401）；`pending/test.iperf3serverlist.net` 无 CN 条目；Redswitches LG 的 296 端点无公开 API。⑤ **正确替代方案是 Ookla/Speedtest HTTP 协议**（见下条），iperf3 只能覆盖电信+内网。
- **Speedtest 系 HTTP 协议的可行性（2026-12-10 实测+协议破解）**：speedtest.cn 的测速是**纯 HTTP**，且已逆向出完整参数：`GET /download?r=<随机浮点>&size=<字节数>`（**`size` 必须带**，不带只回 8 字节文本 `download`）、`POST /upload?r=<随机浮点>` + `Content-Type: application/octet-stream` + 二进制 body、`GET /hello`（延迟，回 `hello v3.5.5`）；WS（`wss://node-x:51090/ws`）只跑 `PING/PONG` 测延迟不测带宽。协议细节记录在 `docs/speedtest-cn-http-protocol.md`。节点来源：`spiritLHLS/speedtest.cn-CN-ID`（每日更新，三网 CSV 含 `downloadUrl/uploadUrl/pingUrl`）或 Playwright 打开 speedtest.cn 抓 `node-*` 域名。实测：电信节点 20MB/1.45s ≈ 115~187 Mbps、上传 ~14 Mbps 全链路通；但抓到的 10 个节点里仅 4 个能建连、1 个跑满，**存活率约 40%，必须运行期探测**。网页默认 6 并发连接对冲 TCP 慢启动。逆向手法：Playwright 监听 `page.on('websocket')` 拿节点清单 → 逐 chunk 下载前端 JS → grep `?size=` / `"POST"` / `download_base_url` 定位 `chunk/31.*.js` 里的拼装代码。iperf3 协议的联通/移动公共节点确认不存在（全球清单 145 台仅电信 5 台），三网互联网测速走本协议。
- **代码可直接对接的是标准 Ookla 协议，不是 speedtest.cn 私有 `?size=` 协议（2026-12-11 实证，更正上条口径）**：电信节点同时兼容标准 Ookla 端点——延迟 `GET /speedtest/latency.txt`、下载 `GET /speedtest/random4000x4000.jpg`（31.6 MB，另有 350/1000/2000/5000 各档）、上传 `POST /speedtest/upload.php`（`application/octet-stream`）。**无签名、无 `?size=`、无鉴权**，`curl` 与 Java `HttpClient` 直接可用。实测 `115.169.22.22:8080` 单线程 **452.5 Mbps**。Ookla 官方节点 API `https://www.speedtest.net/api/js/servers?engine=js&limit=100` 返回含 `url/host/sponsor/country/id/distance` 的 JSON，但 2026-12-11 实测中国只剩 2 个（电信上海 `speedtest1.online.sh.cn:8080` id=3633、昆山杜克 `speedtest.dukekunshan.edu.cn:8080`），**联通/移动已从公共列表下架**（`search=China Unicom/China Mobile` 全 0，按坐标搜也拿不到）。联通/移动的 Ookla 域名（`beijing.unicomtest.com`、`5g.shunicomtest.com`、`speedtest.jsqiuying.com`、`speedtest1.sc.chinamobile.com` 等 10 个）实测全部 `000`（TCP 不通）。**360 自带的三网节点抓得到 IP 但用不了**：它们按来源白名单放行，第三方 `curl` 一律 openresty 403（连 `/` 根路径都 403），裸 TCP 服务端不主动发数据，换 Host/UA 无效——别把 360 的 IP 当可用目标。
- **测速门户落地口径**：互联网目标按「标准 Ookla 协议」实现（比 speedtest.cn 私有协议更通用、无需签名），节点池从 Ookla API 拉取并**运行期探活**（`/speedtest/latency.txt` 200 才纳入）；电信可用，联通/移动无公开节点时明确显示「无可用端点」，不得伪造数据，也不得改用 360 的私有 IP。
- **Ookla 测速已实现并真实链路验收（2026-12-11，双协议 + 三网节点源）**：`com.chua.starter.monitor.support.speedtest.OoklaSpeedTestProvider`（`@Spi(value="ookla", order=-10)`，monitor 模块 `META-INF/extensions/com.chua.common.support.nativeapi.SpeedTestProvider`，别名 `ookla`）。**内网与互联网按目标类型分流**：`SpeedTestServiceImpl.run` 把目标拆成 LAN / INTERNET 两组，LAN 走 `namedProvider("native")`（iperf3），INTERNET 走 `namedProvider("ookla")`；`capability()` 也改成「任一实现可用即可用」。**不能只用 `NativeServices.get()`**——它返回优先级最高的单一实现（iperf3 order 0 > ookla -10），互联网目标会被错误地交给 iperf3。
  - **同一 provider 内自动识别两种协议 + http/https**：`detectEndpoint()` 按「https+speedtest.cn → http+Ookla → https+Ookla → http+speedtest.cn」顺序探测，命中即锁定 base（含 scheme）。电信公共节点是 `http://host:8080` + 标准 Ookla 端点（`/speedtest/latency.txt`、`/speedtest/random2000x2000.jpg`、`POST /speedtest/upload.php`）；联通/移动是 `https://node-x.speedtest.cn:51090` + speedtest.cn 私有端点（`/hello`、`/download?r=&size=`、`/upload?r=`）。**51090 是 HTTPS 端口，用 http 明文连必超时**。
  - **下载必须流式读取 + 硬超时**：`fetchBytes` 在 `fetchPool`（守护线程）里 `sendAsync(ofInputStream)` → 按心跳 `budgetMillis` 读循环累加字节；外层 `task.get(budget+3s)` 硬超时后 `cancel` 返回已累计字节。**不能 `ofByteArray` 等完整 body**：低速节点经常忽略 `size` 固定回 2MB+、且中途直接掐断 TLS 流（`BUFFER_UNDERFLOW`），等完整 body 会一直超时；curl 能测就是「读到超时即结算」。中途 `IOException`（掐断）把已读字节照算，不判整次失败。单次预算 = 剩余时长（下限 1.5s），不能强制 8s 否则一次请求吃掉整个测量窗口。
  - **节点源合并三网（两仓库七份 + 内置兜底，Ookla + 私有协议都在）**：默认 `speedtest.internet.source=ookla` 时 `loadOoklaCsv()` 合并——Ookla 公共 API（中国只剩 2 个电信节点）+ `spiritLHLS/speedtest.net-CN-ID/main/CN_Telecom|CN_Unicom|CN_Mobile.csv`（**Ookla 标准协议**，电信南京/苏州 jsinfo、联通 `beijing.unicomtest.com`/`mobile.shunicomtest.com`、移动 `speedtest.jsqiuying.com`，运营商取文件名）+ `spiritLHLS/speedtest.cn-CN-ID/main/telecom|unicom|mobile.csv`（私有协议，`:51090`，节点标签形如「杭州 · 联通」）+ cn 版合并表 `CN.csv`（运营商取行内 `operator` 列）+ 内置兜底 `BUILTIN_FALLBACK_NODES`（`node-111-20-163-124` 南通联通、`node-111-42-93-105/106` 无锡联通——上游清单删掉但节点实测仍活；注：`node-111-20-163-124` 已不在当前 `CN.csv`，靠兜底进池）。共 7 份清单 + 兜底按 `host:port` 去重进池，实测 58 个。**关键解析坑**：net 版 CSV 的 `host` 列**不带端口**（端口在独立 `port` 列），只认 `host:port` 形式会整批丢掉——现按 `host 自带端口 > host+port 列 > ip+port 列` 兜底（`appendCarrierNodes`）。
  - **联通/移动 Ookla 节点从电信机 TCP/DNS 不可达（根因定案 2026-12-12）**：`mobile.shunicomtest.com` 与 `.prod.hosts.ooklaserver.net` 变体都 **`DNS_FAIL`（无 A 记录）**；`beijing.unicomtest.com`（124.65.21.31）和 `speedtest.jsqiuying.com`（36.156.46.51）DNS 能解但 `TCP 8080` 全超时。同环境电信 jsinfo 南京（115.169.22.22）TCP OPEN、306 Mbps —— 不是协议慢，是这几个节点从电信侧根本连不上。**不要把这类节点误判为「代码慢」**。要从联通机房/线路测联通节点，代码零改动即可。
  - **按运营商选最低延迟 N 个再测（对齐 ecsspeed `select_nearest`）**：`SpeedTestServiceImpl.run` 在测互联网目标前调 `selectNearestForRun` → `selectNearestPerSupplier`：按标签「 · 」后的运营商分组，各组用**应用层 `/hello` 延迟**（`helloLatency`：https 优先回落 http，各 1.5s）排序，保留 `speedtest.internet.top-n` 个（**默认 2**，`<=0` 关闭）。**用 /hello 而不是裸 TCP**：很多节点能完成 TCP 握手但应用层不响应，按 TCP 排会挑到「假活」节点。**只在 `run()` 里选，不进 `capability()`/`targets()` 列表路径**——否则每开一次页面就全网探测一遍，UI 变慢。`resolveInternetTargets` 仍只做 CSV 解析 + `internet.limit` 截断。
  - **下载块必须够大（8MB）**：`CN_BLOCK_BYTES` 曾是 256KB，单次请求的握手/建连开销占比过高，会**严重低估带宽**——同一节点 256KB 只测出 5~15 Mbps，`size=8MB` 能测到 **~36 Mbps**（实测 `node-111` `/download?size=4MB` = 4.57 MB/s）。现为 `8 * 1024 * 1024`，读取仍按 `budgetMillis` 截止（慢节点读到预算用完即结算，块大不卡死）。同时电信 `jsinfo` 节点从「连不上」变 292 Mbps。
  - **门户级端到端实测（`SpeedTestServiceImpl.run`，真实路由非内部类）**：电信 Ookla `115.169.22.22:8080` 314~477 Mbps；电信 `5gnanjing.speedtest.jsinfo.net:8080` **292 Mbps**（加大块后）；联通 `node-111-20-163-124.speedtest.cn:51090` 1.8~15 Mbps（波动大）；移动 `node-27-185-69-133.speedtest.cn:51090` 0.02~0.14 Mbps —— **联通/移动低是跨网限速（本机在电信）+ 公开节点不稳定，不是代码缺陷**。三目标 `PORTAL_OK=3/3`；按运营商选的池跑 8 个目标 `POOL_OK=3/8`（联通/移动该批节点此刻全死）。
  - **联通/移动 `:8080` Ookla 节点从电信侧基本全 000**（`beijing.unicomtest.com`/`speedtest.jsqiuying.com`/`csfw.fj.chinamobile.com`/`5g.shunicomtest.com:8088` 等），`:51090` speedtest.cn 节点也从电信侧时通时断、存活率低——公开节点天然不稳定，代码如实返回 FAILED（不伪造）。
  - 门户测试 `OoklaSpeedTestProviderTest` **7/7**（本地 HttpServer 桩：下载/上传正吞吐、403 判失败不伪造、TOTAL 汇总、不可达不抛异常、空目标被契约拒绝、能力版本）+ `SpeedTestServiceTest` **8/8**，合计 **15/15**。跑法同既有口径，`-Dmaven.test.skip=false -DskipTests=false`；本机内存紧张时加 `-DargLine=-Xmx384m -XX:MaxMetaspaceSize=256m` 防 `Chunk::new` malloc 崩溃。**既有过期断言已修**：`SpeedTestServiceTest.runWithoutNativeProviderIsRejected` 原断言「未装配」，实现文案是「内网测速需要 …iperf 制品…请安装后重启」，改为语义匹配 `contains("iperf")`。
  - **前端设置抽屉互联网来源下拉已补 `ookla` 选项**（`pages/speedtest`：`speedtestApi.ts` 的 `internetSource` 联合类型加 `'ookla'`，`SpeedTestView.vue` 的 `internetSourceOptions` 首项「Ookla 官方节点（自动拉取，含三网）」）。
- **`SpeedTestResult` 紧凑构造器校验条件曾写反（2026-12-11 修复）**：原为 `if ((status != SUCCESS) != (error == null))`，导致 `SUCCESS + error=null`（合法）被拒、`SUCCESS + error!=null`（非法）放行——Ookla 成功路径必然抛 `IllegalArgumentException: status 与 error 必须一致`。正确写法 `if ((status == SUCCESS) != (error == null))`。改后 utils-common 需 `mvn -o install` 重装本地仓，monitor 才拿得到。
- **utils 仓 reactor 的模块缺失已恢复（2026-12-17 复核）**：历史上 `utils-support-parent-starter` 曾因 `git clean` 事故登记了不存在的子模块（`supabase-starter`、`agnes-starter`、`playwright-osgi-bundle`、`s3-starter`），当时全仓 `mvn` 直接 `Some problems were encountered while processing the POMs`；现上述目录均已回归、`mvn -o -N validate` 通过，`datasearch-sms-jiemahao` 则是 2026-12-17 按用户要求主动删除的可选接码模块（不是缺失）。单模块构建仍可用 `cd <module> && mvn -o -q install -f pom.xml "-Dmaven.test.skip=true" "-DskipTests=true"` 绕过；**不要**为了跑测试去改别人的模块清单。另注：该模块既有 `ServerFilterTest` 有 2 项失败（过滤器注册数 45→27 / 纯过滤器 8→7，属他会话在途改动），与本功能无关，不要顺手改。
- **工作区仓库目录已被重命名**：`spring-api-support-starter` → `spring-support-api-starter`（2026-12-10 23:53）。旧路径脚本/探针会报「路径不存在」，`target/` 也会被并发会话的 `clean` 清掉——编译与探针必须放在同一条命令里完成，中间不留窗口。
- **测试口径**：门户测试是 `SpeedTestServiceTest`（monitor，走 `SpeedTestService` 公共 API，配置用内存替身、Redis 传 null 走降级分支、本地 CSV 落 `@TempDir`）与 `SpeedTestProviderTest`（native，走 `SpeedTestProvider` 接口，验证「不可用时不伪造吞吐」与版本契约）。共 12 个 `@Test`，不测 private 解析方法。跑法：`mvn -o test -pl <模块> "-Dtest=<类>" "-DskipTests=false" "-Dmaven.test.skip=false"`（根 POM 默认 `skipTests=true`，必须显式打开）。native 模块父 POM 无 junit 版本管理，用本地仓成对的 `jupiter 6.0.3` + `junit-platform-launcher 6.0.3`。
- **monitor 模块曾缺 tshark 依赖**：`TsharkCaptureService`/`TsharkHttpStreamRestorer` 引用 `com.chua.network.support.tshark` 但 `pom.xml` 未声明 `utils-support-tshark-starter`，导致整模块编译失败；已补（版本由 parent 的 DM 管理）。同类「源码已入库、依赖漏声明」先查 DM 再补声明。
