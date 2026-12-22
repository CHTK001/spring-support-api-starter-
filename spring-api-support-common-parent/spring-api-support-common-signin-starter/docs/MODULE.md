
模块：spring-api-support-common-signin-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-signin-starter｜构建：pom.xml｜最后更新：2026-12-17

## 1. 模块说明

- 一句话定位：通用签到业务模块，提供每日签到、连续天数、积分规则、经验等级换算与管理员配置端点，供 system 等部署壳按需装配。
- 依赖方向：上游依赖 `spring-support-common-starter` 鉴权契约、MyBatis-Plus 持久层、Redis 锁与 Socket 会话契约；下游为部署壳（当前前端临时接线在 system 壳，正式宿主接线另行定版）。
- 边界：本模块拥有 `sign_in_record`、`sign_in_points_record`、`sign_in_points_rule`、`sign_in_level_rule`、`sign_in_level_config`、`sign_in_config_audit` 六张签到表；不拥有用户主数据，用户名称仅经底层 `UserQuery` 契约读取，不直读 `sys_user`。签到不依赖排班与节假日：每日可签（不查排班、不跳过节假日），连续天数按自然日相邻计算；排班/节假日仅属独立打卡模块（`att_*`），签到不得反向依赖打卡模块。
- 装配入口：`SignInAutoConfiguration`（`@ComponentScan("com.chua.starter.signin")` + `@MapperScan("com.chua.starter.signin.mapper")`），经 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册。
- 协作契约：签到成功发布 `SignInSuccessEvent`；控制器 `SignInController` 提供 `/signin/**`，用户端做本人/管理员校验，管理端用 `@Permission(ADMIN, SUPER_ADMIN)`。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 每日签到、连续天数、积分发放、防重 | 支持 | `SignInService.signIn` + `SignInPointsService.calculatePoints`；后端编译通过，浏览器写入未实测 |
| 幂等可配置（provider / 锁类型 / TTL） | 支持 | `plugin.signin.idempotent.{provider,lockType,lockWaitMs,strictLock,ttlSeconds}` 经 `IdempotentFlowSupport` 装配；装配期校验 SPI 名（未注册即报错并列出名单），`strictLock` 默认 true；跨实例由 `sign_in_record` 唯一键兜底 |
| 月度日历与统计 | 支持 | `SignInService.getCalendar/getStats` 与 `/signin/calendar/{userId}`、`/signin/stats/{userId}` |
| 经验等级换算（XP=累计积分） | 支持 | `SignInLevelService.getLevelState` 与 `/signin/level/{userId}`；含下一连续里程碑与预计天数 |
| 等级配置与积分规则管理 | 支持 | `SignInLevelService.saveLevelConfig/updatePointsRule` 与 `/signin/level-config`、`/signin/points-rules` |
| 积分流水分页查询 | 支持 | `SignInPointsService.pagePointsRecords` + `/signin/points-page/{userId}`，按创建时间倒序并回填累计余额 |
| 签到成功通知（message-starter，默认 station 事件） | 未实测 | 新增 `SignInNotifyProperties(plugin.signin.notify)`（`enabled=true` / `provider=station` / `subject=签到成功`）；`SignInPushService.onSignInSuccessNotify` 监听 `SignInSuccessEvent`，经 `ServiceProvider.of(MessagePush).getExtension(provider)` 发送「签到成功：+N 积分，连续 N 天，累计 N 积分」，`alreadySigned` 不发；宿主未装配 message-starter 只记 debug、不阻断签到；`mvn -o compile` EXIT=0，运行态投递需部署含 message-starter+socket 的宿主后补验 |
| 配置审计分页查询 | 支持 | `SignInLevelService.pageConfigAudit` + `GET /signin/config-audit/page`（`SignInConfigAuditPageDTO`），194 只读复验返回 2 条（动作过滤 `LEVEL_CONFIG` 返回 1 条） |
| 周期排行榜本人排名补行 | 支持 | `SignInLevelService.getRank(period,limit,currentUserId)`：本人不在前 limit 名时按同一聚合 SQL 追加真实排名；2026-12-15 194 空榜返回空数组自洽 |
| 管理员汇总（含名称/等级补齐） | 支持（名称列降级） | `SignInLevelService.enrichSummary` 依赖宿主 `UserQuery`；system 宿主未装配该实现时名称降级为「用户信息不可用」，不直读用户表。**2026-12-17 修复 500**：`GET /signin/users/page` 原用 11 参 record `UserSignInSummaryDTO` 直接接 6 列聚合 SQL，MyBatis 构造映射必然失败（`S0512C0000`）；现改用 6 参投影 `SignInUserSummaryRow` 承接 SQL，再由服务层映射到规范 DTO。194 复验 200 且汇总表出真实行 |
| 生产级浏览器验收（签到成功链路） | 支持 | **2026-12-17 生产级浏览器逐控件验收**（194 system 宿主 18170 + system 壳构建产物）：段1 签到页 24/24、段2 签到管理 20/20、段5 写路径 10/10（真实写入 200、盖章瞬间采到 Web Animation `waapi:1`、连点只发一次请求、终态与 reduced-motion 均正确），详见 `D:\ch\验收报告\04-系统\签到与打卡\签到与打卡.md` 与 `results-seg1/2/5.json` |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| `UserQuery`（消费） | - | 宿主实现（如 system `SystemUserQuery`） | 宿主 | 降级 | `SignInLevelService.loadUsers` 用 `ObjectProvider<UserQuery>` 延迟取；未装配时名称为空，不报错 |
| `ServiceProvider` 扩展 | - | - | - | 不支持 | 模块内 grep `META-INF/extensions` 与 `@Spi` 无命中；本模块不提供 SPI 实现 |

## 4. 任务：已完成

- ~~签到月历固定年月 formatter 复用~~（2026-12-22，证据：`SignInController#getCalendar` 的固定 `yyyy-MM` formatter 提升为类级 `Locale.ROOT` 不可变常量；与 SQL `DATE_FORMAT(..., '%Y-%m')` 的数据键语义一致，避免每个缺省月份请求重复解析 formatter；效率扫描 `repeated-formatter` 38→37；signin 模块 `mvn -o -q -pl spring-api-support-common-parent/spring-api-support-common-signin-starter -am compile -DskipTests -Dmaven.test.skip=true` BUILD SUCCESS / EXIT=0；`SignInController.java`/`MODULE.md` BOM=0/NOT_UTF8=0/U+FFFD=0）

- ~~补齐签到等级后端闭环~~（2026-12-14，证据：`mvn -o -q clean compile -DskipTests -pl spring-api-support-common-signin-starter -am` EXIT=0；新增等级 DTO/实体/Mapper/服务与 V1.1 两文件制 DDL）
- ~~README 尾部能力矩阵与开关小节补齐（无装配门控 + 推送协议与等级展示口径）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）
- ~~签到配置审计表与同事务写入~~（2026-12-14，证据：`sign_in_config_audit` 并入 V1.1 DDL；`SignInLevelService.writeAudit` 在等级配置/积分规则保存同事务落修改人+前后快照；194 直连同值保存后回读审计行 2 条（`LEVEL_CONFIG`/`POINTS_RULE`，操作人 `admin`））
- ~~前端签到三态、积分明细、日历翻月与管理页逐条保存~~（2026-12-14，证据：定向 `vue-tsc` 签到文件无新增错误；浏览器链路未实测）
- ~~积分流水分页端点与下一里程碑快照~~（2026-12-14，证据：`SignInPointsService.pagePointsRecords` + `/signin/points-page/{userId}`；`SignInLevelDTO.nextStreak*`；后端编译 EXIT=0）
- ~~签到成功通知接入 message-starter（默认 station 事件通知）~~（2026-12-17，证据：`SignInNotifyProperties` + `SignInPushService.onSignInSuccessNotify` 经 `MessagePush` 发送，默认 `provider=station`（message-starter 站内事件推送，socket `message`/`push`）；两模块 `mvn -o compile` EXIT=0；运行态投递待部署验证）
- ~~配置审计分页、排行榜本人排名、日历/统计聚合与事件提交后发布~~（2026-12-15，证据：`GET /signin/config-audit/page` 194 只读复验 `records=2,total=2`；`getRank` 本人补行；日历 `selectByUserIdAndMonth` 一次查全月；统计 `selectTotalDaysByUserId`；`SignInSuccessEvent` 改 `afterCommit`；`mvn -o package` 两模块 EXIT=0，新 jar 已发布 194 并直连复验通过）
- ~~修复 `/signin/users/page` 恒 500（构造映射列数不匹配）~~（2026-12-17，证据：新增 `SignInUserSummaryRow`（6 参）承接聚合 SQL，`SignInService.getUserSummaryPage` 映射到 `UserSignInSummaryDTO`；194 复验 200、汇总表出真实行）
- ~~幂等配置 Bean 与打卡模块同类型冲突导致宿主启动失败~~（2026-12-17，证据：新增 `SignInIdempotentProperties extends IdempotentProperties`，`SignInAutoConfiguration.signinIdempotentProperties()` 返回子类、`SignInService` 按子类注入；194 启动日志无 `NoUniqueBeanDefinitionException`，签到写路径浏览器 200）
- ~~签到幂等迁到 `IdempotentFlow` 门户~~（2026-12-16，证据：`SignInService.signIn` 改为 `IdempotentFlow.of("signin").ttl(10m).provider("lock").execute(userId:date, () -> doSignIn(...))`，重复/处理中返回 null 后回读库内记录；跨实例由 `sign_in_record(user_id, sign_date)` 唯一键兜底（`DuplicateKeyException` 回读）；删除 `IdempotentTemplate`/`LockTemplate` 与 `SignInAutoConfiguration` 兜底 Bean，并删除零引用依赖 `spring-support-redis-starter`；`mvn -o -q compile` EXIT=0）

## 5. 任务：进行中

- 浏览器登录后真点复验（2026-12-16 结论）：194 增强版已发布并直连复验（审计分页/等级/统计/排行榜均 200）；签到页已在 vite dev 下真实渲染一次（六个 `/signin/**` 请求 + 统计卡截图），其余控件真点被 Obscura `blob:` wasm Worker 失败挡住，生产产物路径同样失败；探针 `temp/signin-194-accept/browser-accept2.cjs` 就绪。

## 6. 任务：未完成

- 浏览器内保存回读待验（原因：194 直连同值保存已回读审计行，浏览器登录拼图未完成；前置：拼图底图可正常加载时真点保存并回读）。

- 正式宿主接线已落地（2026-12-14，证据：部署壳显式声明签到/考勤并已发布 194，路由与 9 表均已就位；产品菜单定版另行确认）。

- 积分规则负值 400 已直连复验（证据：`PUT /signin/points-rules/1 {points:-5}` 返回 `400 积分规则值不能为负数`；浏览器内改负值复测待拼图可用时补）。

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：`SignInController`（`/signin/**`）、`SignInService`（签到主链路）、`SignInLevelService`（等级换算与配置）、`SignInPointsService`（积分计算与流水分页）；入口为 `SignInAutoConfiguration`。
- 当前有效口径：XP=累计签到积分，不另建经验流水；等级规则与 XP 开关归签到模块；连续奖励仅在连续天数恰好等于 3/7/30 时发放。
- 易踩坑：`UserSignInSummaryDTO` 只能用规范构造器（记录映射禁止重载），汇总名称不得直查用户表；**聚合 SQL 绝不能用规范视图直接接**——11 参 record 对 6 列结果会抛 `Constructor auto-mapping`（2026-12-17 线上 500 的真实原因），必须先落到等列数的投影 record（`SignInUserSummaryRow`）再映射；等级配置保存为全量替换，先删后插须在同一事务；事件必须提交后发布（回滚时推送会与库内状态不一致）；日历逐日单查会被放大为 N+1，必须一次查全月再映射。**幂等只有一套**：`IdempotentFlow` 门户（`provider`/`lockType` 由 `plugin.signin.idempotent.*` 配置）+ 数据库唯一键兜底，不要再引入 `IdempotentTemplate` 或第二套 Redis 锁；`execute` 返回 null 表示重复/处理中，必须回读库内记录而不是直接报错。**配置 Bean 必须用本模块子类**：签到与打卡都在容器里注册 `IdempotentProperties` 时按类型注入会 `NoUniqueBeanDefinitionException`（2026-12-17 启动失败实证），各自持有 `SignInIdempotentProperties` / `AttendanceIdempotentProperties` 后互不干扰。**删库不等于重置签到**：删掉 `sign_in_record` 行后 600 秒内再签到，后端按幂等 DONE 标记返回 `alreadySigned=true`，要复测写入必须等 TTL（`ttlSeconds` 默认 600）或重启宿主。
- 最近一次大任务结论：**2026-12-17 生产级浏览器逐控件验收**（194 system 宿主 18170 + system 壳构建产物，Playwright 自带 Chromium）：签到页 24/24、签到管理 20/20、签到写路径 **10/10**（`results-seg1/2/5.json`，截图 `P01`~`P20` 在 `D:\ch\验收报告\04-系统\签到与打卡\`）。同轮修掉两处线上真缺陷（`users/page` 构造映射 500、两模块同类型幂等配置 Bean 冲突），并确认两条口径：删行后 600s 幂等窗口、集章动效是 Web Animations（探针不能用 `animation-name` 判定）。
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
