
模块：spring-api-support-common-attendance-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-attendance-starter｜构建：pom.xml｜最后更新：2026-12-15

## 1. 模块说明

- 一句话定位：通用打卡考勤模块，提供区域/次数窗口打卡、排班生成与逐条调整、节假日跳过与打卡统计，供 system 等部署壳按需装配。
- 依赖方向：上游依赖 `spring-support-common-starter` 鉴权与 `IdempotentTemplate`、MyBatis-Plus 持久层；通过 datasearch 的 `HolidayProvider` SPI 判定节假日（消费）；下游为部署壳与 `@pages/attendance` 前端包。
- 边界：本模块拥有 `att_rule`、`att_record`、`att_schedule` 三张考勤表；与签到（`sign_in_*`）是两套独立业务，不共用表、不互为依赖。排班请假字段仅预留，不在本模块做审批流。
- 装配入口：`AttendanceAutoConfiguration`（`@ComponentScan("com.chua.starter.attendance")` + `@MapperScan("com.chua.starter.attendance.mapper")`），经 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册；幂等模板缺失时补建单例。
- 协作契约：控制器 `AttController` 提供 `/attendance/**`；用户端本人/管理员校验，管理端用 `@Permission(ADMIN, SUPER_ADMIN)`。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 打卡规则（次数 2/4、时间窗、区域开关/半径、节假日跳过） | 支持 | `AttService.saveRule/listRules` 与 `/attendance/rules`；临时栈 API 已验规则列表与改窗保存 |
| 用户打卡（窗口命中、区域距离、幂等去重） | 支持 | `POST /attendance/checkin/{userId}`；临时改窗双打同一 `recordId` 且 `alreadyCheckedIn=true`，窗口外明确拒绝 |
| 幂等可配置（provider / 锁类型 / TTL） | 支持 | `plugin.attendance.idempotent.*` 经 `IdempotentFlowSupport` 装配（同签到口径）；跨实例由 `att_record(user_id,checkin_date,slot_no)` 唯一键兜底 |
| 今日状态（应打/已打/窗口明细/状态原因/节假日跳过） | 支持 | `GET /attendance/today/{userId}` 返回 `windows/statusReason/holidayProviderAvailable/locationRequired/serverTime`（`AttWindowDTO`）；2026-12-15 194 复验窗口 1 已错过、窗口 2 未开始、`statusReason=REQUIRED` |
| 按周排班生成（已有不覆盖） | 支持 | `POST /attendance/schedules/generate`；临时栈生成周一至周日 7 行（5 上班 + 2 休息）；按日期调整时校验无冲突行 |
| 逐条调整排班（含请假预留字段） | 支持 | `PUT /attendance/schedules/{id}`；改日期时校验该用户当日无冲突排班；字段未做浏览器实测 |
| 当日兜底排班 | 支持 | 打卡时无当日排班且规则开启自动排班时补一行，节假日跳过日生成休息行且不要求打卡 |
| 打卡统计（应打/实打/缺卡/请假，服务端分页） | 支持 | `GET /attendance/stats` 返回 `AttStatsPageDTO{records,total,page,pageSize}`（`AttService.statsPage`）；2026-12-15 194 复验分页信封正常（无排班时 total=0） |
| 考勤前端页（用户打卡 + 管理规则/排班/统计） | 支持 | `@pages/attendance` 的 `AttMine.vue`/`AttManage.vue`；定向类型检查无新增错误，浏览器未实测 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| `HolidayProvider`（消费） | - | datasearch 实现（宿主装配） | 宿主 | 降级 | `AttService.firstHolidayProvider` 经 `ServiceProvider.of(...).collectDistinct()` 取首个；无实现时按普通工作日降级，不直查节假日表 |
| `IdempotentTemplate`（消费） | - | common-starter `IdempotentTemplate` | spring-support-common-starter | 支持 | 打卡与签到均经 `tryAcquire/complete/release`；宿主未扫到时本模块自动配置 `@ConditionalOnMissingBean` 补建单例 |

## 4. 任务：已完成

- ~~打卡后端闭环（规则/打卡/排班/统计）与幂等~~（2026-12-14，证据：临时栈 API 规则列表、按周生成、窗口拒绝、窗口内幂等双打、统计返回；双模块 `mvn -o clean compile` EXIT=0）
- ~~考勤前端页（用户打卡 + 管理规则/排班/统计）与宿主接线~~（2026-12-14，证据：`@pages/attendance` 路由/菜单 + system 壳展开 + vite/tsconfig 别名；定向 `vue-tsc` 考勤文件无新增错误）
- ~~P3C 逐文件深度审查修复 AttService 单语句大括号缺失~~（2026-12-14，证据：`updateSchedule` 5 处条件赋值与 `matchSlot` 1 处跳过循环共 6 处已补大括号，旧扫描命中清零；见全仓 P3C 报告五次增量）
- ~~今日窗口明细/状态原因、统计分页与排班日期冲突校验~~（2026-12-15，证据：`AttWindowDTO`/`AttStatsPageDTO` 新增；`GET /attendance/today/2` 194 复验含 `windows/statusReason/serverTime`；`GET /attendance/stats?page&pageSize` 返回分页信封；`mvn -o package` EXIT=0，新 jar 已发布 194）
- ~~打卡幂等迁到 `IdempotentFlow` 门户~~（2026-12-16，证据：`AttService.checkin` 改为 `IdempotentFlow.of("attendance").ttl(10m).provider("lock").execute(userId:date:slot, () -> doCheckin(...))`，重复/处理中返回 null 后回读记录；跨实例由 `att_record(user_id, checkin_date, slot_no)` 唯一键兜底（`DuplicateKeyException` 回读）；删除 `IdempotentTemplate` 依赖与 `AttendanceAutoConfiguration` 兜底 Bean；两模块 `mvn -o -q compile` EXIT=0）
- ~~README 从无到有补齐（公共模块口径：打卡/规则/排班/统计端点、装配与鉴权边界）~~（2026-12-15，证据：新建 README.md 与本模块矩阵同步，BOM=False/FFFD=False）

## 5. 任务：进行中

- 浏览器登录后真点复验（2026-12-16 结论）：194 增强版已发布并直连复验（今日窗口/规则/统计分页均 200）；打卡前端真点被 Obscura `blob:` wasm Worker 失败挡住（vite dev 与生产产物两路径均失败），探针 `temp/signin-194-accept/browser-accept2.cjs` 与起停脚本已就绪。

## 6. 任务：未完成

- 请假审批联动待接入（原因：仅预留 `leave_type/remark` 字段，上游无审批业务；前置：请假模块定版）。
- 区域打卡真实坐标链路未测（原因：临时栈区域关闭，真机定位未验；前置：开启区域规则并用真实坐标复测）。

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：`AttController`（`/attendance/**`）、`AttService`（规则校验、窗口命中、幂等打卡、按周排班、当日兜底、统计）；入口为 `AttendanceAutoConfiguration`。
- 当前有效口径：次数只允许 2/4；幂等键 `att:{userId}:{date}:{slot}` 只防当前进程窗口内重复，唯一键 `(user_id, checkin_date, slot_no)` 兜底；节假日跳过开启时休息日生成 `isWorkday=0` 排班且不要求打卡。
- 易踩坑：`IdempotentTemplate` 在 `strategy.template` 包，common 配置只扫 `support.service`，宿主未扫到时必须补 Bean；打卡时间窗按服务端 `LocalDateTime.now()` 命中，前端不得自算窗口；今日窗口状态由服务端按当前时间逐窗计算（`DONE/OPEN/UPCOMING/MISSED`），前端只展示。**幂等已改为 `IdempotentFlow` 门户**（`provider("lock")` 单实例串行 + `att_record` 唯一键兜底），不再需要 `IdempotentTemplate` 兜底 Bean；`execute` 返回 null 表示重复/处理中，必须回读记录。
- 最近一次大任务结论：后端与前端源码均已落地并通过编译/定向类型检查；194 已再次发布增强版（考勤 jar `00ABF37A...F85686F`）并直连复验（今日窗口明细、规则、统计分页均通）；浏览器打卡链路因 9222 无监听仍为未实测。
