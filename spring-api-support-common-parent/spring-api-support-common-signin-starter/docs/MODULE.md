
模块：spring-api-support-common-signin-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-signin-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：通用签到业务模块，提供每日签到、连续天数、积分规则、经验等级换算与管理员配置端点，供 system 等部署壳按需装配。
- 依赖方向：上游依赖 `spring-support-common-starter` 鉴权契约、MyBatis-Plus 持久层、Redis 锁与 Socket 会话契约；下游为部署壳（当前前端临时接线在 system 壳，正式宿主接线另行定版）。
- 边界：本模块拥有 `sign_in_record`、`sign_in_points_record`、`sign_in_points_rule`、`sign_in_level_rule`、`sign_in_level_config` 五张签到表；不拥有用户主数据，用户名称仅经底层 `UserQuery` 契约读取，不直读 `sys_user`。签到不依赖排班与节假日：每日可签（不查排班、不跳过节假日），连续天数按自然日相邻计算；排班/节假日仅属独立打卡模块（`att_*`），签到不得反向依赖打卡模块。
- 装配入口：`SignInAutoConfiguration`（`@ComponentScan("com.chua.starter.signin")` + `@MapperScan("com.chua.starter.signin.mapper")`），经 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册。
- 协作契约：签到成功发布 `SignInSuccessEvent`；控制器 `SignInController` 提供 `/signin/**`，用户端做本人/管理员校验，管理端用 `@Permission(ADMIN, SUPER_ADMIN)`。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 每日签到、连续天数、积分发放、防重 | 支持 | `SignInService.signIn` + `SignInPointsService.calculatePoints`；后端编译通过，浏览器写入未实测 |
| 月度日历与统计 | 支持 | `SignInService.getCalendar/getStats` 与 `/signin/calendar/{userId}`、`/signin/stats/{userId}` |
| 经验等级换算（XP=累计积分） | 支持 | `SignInLevelService.getLevelState` 与 `/signin/level/{userId}`；含下一连续里程碑与预计天数 |
| 等级配置与积分规则管理 | 支持 | `SignInLevelService.saveLevelConfig/updatePointsRule` 与 `/signin/level-config`、`/signin/points-rules` |
| 积分流水分页查询 | 支持 | `SignInPointsService.pagePointsRecords` + `/signin/points-page/{userId}`，按创建时间倒序并回填累计余额 |
| 管理员汇总（含名称/等级补齐） | 降级 | `SignInLevelService.enrichSummary` 依赖宿主 `UserQuery`；未装配时名称降级为空，不直读用户表 |
| 生产级浏览器验收（签到成功链路） | 未实测 | 共享 8096 后端未装配当前签到 starter，登记卡与签到写入均未实测 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| `UserQuery`（消费） | - | 宿主实现（如 system `SystemUserQuery`） | 宿主 | 降级 | `SignInLevelService.loadUsers` 用 `ObjectProvider<UserQuery>` 延迟取；未装配时名称为空，不报错 |
| `ServiceProvider` 扩展 | - | - | - | 不支持 | 模块内 grep `META-INF/extensions` 与 `@Spi` 无命中；本模块不提供 SPI 实现 |

## 4. 任务：已完成

- ~~补齐签到等级后端闭环~~（2026-12-14，证据：`mvn -o -q clean compile -DskipTests -pl spring-api-support-common-signin-starter -am` EXIT=0；新增等级 DTO/实体/Mapper/服务与 V1.1 两文件制 DDL）
- ~~前端签到三态、积分明细、日历翻月与管理页逐条保存~~（2026-12-14，证据：定向 `vue-tsc` 签到文件无新增错误；浏览器链路未实测）
- ~~积分流水分页端点与下一里程碑快照~~（2026-12-14，证据：`SignInPointsService.pagePointsRecords` + `/signin/points-page/{userId}`；`SignInLevelDTO.nextStreak*`；后端编译 EXIT=0）

## 5. 任务：进行中

- 正式宿主接线与浏览器生产级复验（2026-12-14 开始）：当前阻塞为共享 8096 后端未装配当前签到 starter，不新启进程；前端流水与里程碑展示已源码接入，待后端同源发布后真点验收。

## 6. 任务：未完成

- 等级配置审计表待建（原因：现有配置表无修改人/前后值字段；前置：新增审计表与写入点设计）。
- 正式宿主接线待产品定版（原因：前端已临时挂 system 壳，后端 system 部署壳尚未声明 signin 依赖；前置：确认产品宿主与菜单/权限口径）。

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：`SignInController`（`/signin/**`）、`SignInService`（签到主链路）、`SignInLevelService`（等级换算与配置）、`SignInPointsService`（积分计算与流水分页）；入口为 `SignInAutoConfiguration`。
- 当前有效口径：XP=累计签到积分，不另建经验流水；等级规则与 XP 开关归签到模块；连续奖励仅在连续天数恰好等于 3/7/30 时发放。
- 易踩坑：`UserSignInSummaryDTO` 只能用规范构造器（记录映射禁止重载），汇总名称不得直查用户表；等级配置保存为全量替换，先删后插须在同一事务。
- 最近一次大任务结论：后端等级闭环与流水分页已源码补齐并通过编译；共享 8096 浏览器复验仍显示加载失败，原因是运行后端未装配当前 starter，不能据此判定生产验收通过。
