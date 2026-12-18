
模块：spring-api-support-common-attendance-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-attendance-starter｜构建：pom.xml｜最后更新：2026-12-17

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
| 打卡成功通知（message-starter，默认 station 事件） | 未实测 | 新增 `AttCheckinSuccessEvent` + `AttendanceNotifyProperties(plugin.attendance.notify)`（`enabled=true` / `provider=station` / `subject=打卡成功`）；`AttService.checkin` 仅在真实写入时于**事务提交后**发布事件，`AttNotifyService` 经 `MessagePush` 发送「打卡成功：第 N 次（日期）」；幂等重放不发；宿主未装配 message-starter 只记 debug；`mvn -o compile` EXIT=0，运行态投递待部署验证 |
| 幂等可配置（provider / 锁类型 / TTL） | 支持 | `plugin.attendance.idempotent.*` 经 `IdempotentFlowSupport` 装配（同签到口径）；跨实例由 `att_record(user_id,checkin_date,slot_no)` 唯一键兜底 |
| 今日状态（应打/已打/窗口明细/状态原因/节假日跳过） | 支持 | `GET /attendance/today/{userId}` 返回 `windows/statusReason/holidayProviderAvailable/locationRequired/serverTime`（`AttWindowDTO`）；2026-12-15 194 复验窗口 1 已错过、窗口 2 未开始、`statusReason=REQUIRED` |
| 按周排班生成（已有不覆盖） | 支持 | `POST /attendance/schedules/generate`；临时栈生成周一至周日 7 行（5 上班 + 2 休息）；按日期调整时校验无冲突行 |
| 逐条调整排班（含请假预留字段） | 支持 | `PUT /attendance/schedules/{id}`；改日期时校验该用户当日无冲突排班；字段未做浏览器实测 |
| 当日兜底排班 | 支持 | 打卡时无当日排班且规则开启自动排班时补一行，节假日跳过日生成休息行且不要求打卡 |
| 打卡统计（应打/实打/缺卡/请假，服务端分页） | 支持 | `GET /attendance/stats` 返回 `AttStatsPageDTO{records,total,page,pageSize}`（`AttService.statsPage`）；2026-12-15 194 复验分页信封正常（无排班时 total=0） |
| 考勤前端页（用户打卡 + 管理规则/排班/统计） | 支持 | `@pages/attendance` 的 `AttMine.vue`/`AttManage.vue`。**2026-12-17 生产级浏览器验收**：我的打卡 13/13（真实写入 `recordId=1/slotNo=2`、连点两次只发一次请求）、考勤管理 22/22（规则/排班/统计真实请求、弹窗取消零写入）；详见 `D:\ch\验收报告\04-系统\签到与打卡\签到与打卡.md` 与 `results-seg3/4.json` |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| `HolidayProvider`（消费） | - | datasearch 实现（宿主装配） | 宿主 | 降级 | `AttService.firstHolidayProvider` 经 `ServiceProvider.of(...).collectDistinct()` 取首个；无实现时按普通工作日降级，不直查节假日表 |
| `IdempotentFlow`（消费，非 SPI） | - | utils-common `IdempotentFlow` + `IdempotentFlowSupport` | utils / common-starter | 支持 | 打卡经 `IdempotentFlowSupport.of("attendance", props)` 装配（`plugin.attendance.idempotent.*`），provider/lockType 可配置、装配期校验 SPI 名；**不再使用 `IdempotentTemplate`**（2026-12-16 收敛口径） |

## 4. 任务：已完成

- ~~打卡成功通知接入 message-starter（默认 station 事件通知）~~（2026-12-17，证据：`AttCheckinSuccessEvent`（事务提交后发布，仅真实写入）+ `AttendanceNotifyProperties` + `AttNotifyService` 经 `MessagePush` 发送；`AttendanceAutoConfiguration` 启用属性；两模块 `mvn -o compile` EXIT=0；运行态投递待部署验证）

- ~~打卡后端闭环（规则/打卡/排班/统计）与幂等~~（2026-12-14，证据：临时栈 API 规则列表、按周生成、窗口拒绝、窗口内幂等双打、统计返回；双模块 `mvn -o clean compile` EXIT=0）
- ~~考勤前端页（用户打卡 + 管理规则/排班/统计）与宿主接线~~（2026-12-14，证据：`@pages/attendance` 路由/菜单 + system 壳展开 + vite/tsconfig 别名；定向 `vue-tsc` 考勤文件无新增错误）
- ~~P3C 逐文件深度审查修复 AttService 单语句大括号缺失~~（2026-12-14，证据：`updateSchedule` 5 处条件赋值与 `matchSlot` 1 处跳过循环共 6 处已补大括号，旧扫描命中清零；见全仓 P3C 报告五次增量）
- ~~今日窗口明细/状态原因、统计分页与排班日期冲突校验~~（2026-12-15，证据：`AttWindowDTO`/`AttStatsPageDTO` 新增；`GET /attendance/today/2` 194 复验含 `windows/statusReason/serverTime`；`GET /attendance/stats?page&pageSize` 返回分页信封；`mvn -o package` EXIT=0，新 jar 已发布 194）
- ~~打卡幂等迁到 `IdempotentFlow` 门户~~（2026-12-16，证据：`AttService.checkin` 改为 `IdempotentFlow.of("attendance").ttl(10m).provider("lock").execute(userId:date:slot, () -> doCheckin(...))`，重复/处理中返回 null 后回读记录；跨实例由 `att_record(user_id, checkin_date, slot_no)` 唯一键兜底（`DuplicateKeyException` 回读）；删除 `IdempotentTemplate` 依赖与 `AttendanceAutoConfiguration` 兜底 Bean；两模块 `mvn -o -q compile` EXIT=0）
- ~~README 从无到有补齐（公共模块口径：打卡/规则/排班/统计端点、装配与鉴权边界）~~（2026-12-15，证据：新建 README.md 与本模块矩阵同步，BOM=False/FFFD=False）
- ~~幂等配置 Bean 与签到模块同类型冲突导致宿主启动失败~~（2026-12-17，证据：新增 `AttendanceIdempotentProperties extends IdempotentProperties`，`AttendanceAutoConfiguration.attendanceIdempotentProperties()` 返回子类、`AttService` 按子类注入；194 启动日志无 `NoUniqueBeanDefinitionException`）
- ~~生产级浏览器逐控件验收（我的打卡 + 考勤管理）~~（2026-12-17，证据：13/13 + 22/22，`results-seg3/4.json`，截图 `P11`~`P16`；真实打卡写入 200、连点两次只发一次请求、规则/排班/统计真实请求、弹窗取消零写入）

## 5. 任务：进行中

- 无（2026-12-17 生产级浏览器验收 13/13 + 22/22 已完成，见 §4）

## 6. 任务：未完成

- 请假审批联动待接入（原因：仅预留 `leave_type/remark` 字段，上游无审批业务；前置：请假模块定版）。
- 区域打卡真实坐标链路未测（原因：2026-12-17 浏览器虽然注入了 geolocation 权限并真实点击，但当前规则 `是否区域关闭`，走的是无坐标分支；前置：把规则改为区域开启 + 真实坐标再复测距离校验）。

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：`AttController`（`/attendance/**`）、`AttService`（规则校验、窗口命中、幂等打卡、按周排班、当日兜底、统计）；入口为 `AttendanceAutoConfiguration`。
- 当前有效口径：次数只允许 2/4；幂等键 `att:{userId}:{date}:{slot}` 只防当前进程窗口内重复，唯一键 `(user_id, checkin_date, slot_no)` 兜底；节假日跳过开启时休息日生成 `isWorkday=0` 排班且不要求打卡。
- 易踩坑：打卡时间窗按服务端 `LocalDateTime.now()` 命中，前端不得自算窗口；今日窗口状态由服务端按当前时间逐窗计算（`DONE/OPEN/UPCOMING/MISSED`），前端只展示。**幂等走 `IdempotentFlow` 门户**（`plugin.attendance.idempotent.*` 配置 provider/lockType + `att_record` 唯一键兜底），`execute` 返回 null 表示重复/处理中，必须回读记录；**配置 Bean 必须用本模块子类** `AttendanceIdempotentProperties`——与签到模块都注册父类型 `IdempotentProperties` 时按类型注入会 `NoUniqueBeanDefinitionException`（2026-12-17 启动失败实证）。**新建规则走 `PUT /attendance/rules`（无尾斜杠）**，Spring 6 不再做尾斜杠匹配；该修复已随 12-17 部署的考勤 jar 生效。**删库不等于重置打卡**：`att_record` 删行后 600 秒内再打卡，幂等 DONE 标记仍在 TTL 内会直接回「已打卡」，要复测写入必须等 TTL 过期。
- 最近一次大任务结论：**2026-12-17 生产级浏览器验收**（194 system 宿主 18170 + system 壳构建产物 8096）：我的打卡 13/13、考勤管理 22/22（`results-seg3/4.json`、`P11`~`P16`）；同轮修掉宿主启动失败（两模块同类型幂等配置 Bean 冲突），前端另修「排班用户下拉恒空」（`/api/user/options` 只在支付宿主 → 回落 `/v2/user/page`）。
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
