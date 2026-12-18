# spring-api-support-common-signin-starter

通用签到模块：提供每日签到、连续签到天数、积分发放与签到成功事件（可选实时推送）的开箱即用能力。本模块属于 `spring-support-api` 体系的**应用层通用业务模块**（`spring-api-support-common-parent` 聚合的 `common-*` 系列）：向下使用 `spring-support-redis-starter`、`spring-support-mybatis-starter`、`spring-support-socket-starter` 等基础层能力，向上为宿主应用提供 `/signin` 系列接口、`SignInSuccessEvent` 事件与可配置协议的推送，自身不实现基础设施，也不承载任何成就/积分账户类业务。

## 1. 架构图

```mermaid
flowchart TD
    HOST[宿主 Spring Boot 应用]
    subgraph MOD[spring-api-support-common-signin-starter]
        CFG[config 层<br/>SignInAutoConfiguration / SignInPushProperties]
        CTRL[controller 层<br/>SignInController]
        SVC[service 层<br/>SignInService / SignInPointsService / SignInPushService]
        MPR[mapper 层<br/>SignInRecordMapper / SignInPointsRuleMapper / SignInPointsRecordMapper]
        RES[resources<br/>META-INF 自动装配 + db/init 建表与种子 SQL]
    end
    subgraph DEP[依赖的 spring-support-* 模块]
        REDIS[spring-support-redis-starter<br/>LockTemplate]
        MB[spring-support-mybatis-starter<br/>MyBatis-Plus]
        SOCK[spring-support-socket-starter<br/>SocketSessionTemplate 契约]
        SW[spring-support-swagger-starter<br/>OpenAPI 注解]
        UTIL[utils-support-common-starter<br/>ReturnResult / Json]
    end
    DB[(MySQL<br/>sign_in_record / sign_in_points_rule / sign_in_points_record)]
    R[(Redis<br/>签到防抖锁)]
    FE[前端<br/>HTTP 调用 + 可选 Socket 订阅]

    HOST --> MOD
    CFG --> CTRL --> SVC --> MPR
    SVC --> REDIS
    SVC --> SOCK
    MPR --> MB
    CTRL --> SW
    MOD --> UTIL
    RES -.初始化.-> DB
    MPR --> DB
    REDIS --> R
    CTRL --> FE
    SOCK -.protocol=socket.-> FE
```

## 2. 核心流程图

签到请求处理流程（`SignInService.signIn`，方法级事务 `@Transactional(rollbackFor = Exception.class)`）：

```mermaid
sequenceDiagram
    participant C as 客户端
    participant CT as SignInController
    participant S as SignInService
    participant L as LockTemplate(Redis)
    participant P as SignInPointsService
    participant DB as MySQL
    participant E as ApplicationEventPublisher
    participant PS as SignInPushService

    C->>CT: POST /signin/do?userId=U
    CT->>S: signIn(U)
    S->>L: tryLock("signin:lock:U:今日", 等待0ms, 持有10s)
    alt 未获取到锁
        L-->>S: false
        S-->>CT: success=false, alreadySigned=true「请勿重复签到」
    else 获取到锁
        S->>DB: selectByUserIdAndDate(U, today)
        alt 今日已签到
            S-->>CT: alreadySigned=true
        else 未签到
            S->>DB: 查昨日记录，计算连续天数 streak
            S->>DB: insert sign_in_record(points=0)
            S->>P: calculatePoints(U, streak, recordId)
            P->>DB: selectByStatus(1) 读取启用规则
            P->>DB: insert sign_in_points_record 积分流水
            P-->>S: List<SignInPointDTO>
            S->>DB: updateById 回填 points
            S->>E: publishEvent(SignInSuccessEvent(U, result))
            E-->>PS: 事件投递（@EventListener）
            opt plugin.signin.push.protocol=socket
                PS-->>C: Socket 推送 module=signin event=done
            end
            S-->>CT: SignInResultDTO(签到成功)
        end
        S->>L: release(lockKey)
    end
    CT-->>C: ReturnResult<SignInResultDTO>
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 每日签到（防抖 + 连续天数） | `SignInService`、`SignInController` | `POST /signin/do?userId=` |
| 今日签到状态查询 | `SignInService#isSignedToday` | `GET /signin/today/{userId}` |
| 月度签到日历 | `SignInService#getCalendar` | `GET /signin/calendar/{userId}?yearMonth=yyyy-MM` |
| 签到统计（总天数/当前连续/最高连续/总积分） | `SignInService#getStats` | `GET /signin/stats/{userId}` |
| 积分规则计算与流水 | `SignInPointsService` | 随 `POST /signin/do` 内部调用 |
| 签到成功实时推送（可选） | `SignInPushService`（`@EventListener`） | `plugin.signin.push.protocol=socket` 时经 `SocketSessionTemplate` 推送 `module=signin, event=done` |
| 签到成功事件 | `SignInSuccessEvent`（`SignInService` 发布） | Spring 事件，消费方自行 `@EventListener` 订阅 |
| 管理员签到汇总分页 | `SignInService#getUserSummaryPage` | `GET /signin/users/page?page=&pageSize=` |
| 自动装配入口 | `SignInAutoConfiguration` | `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` |
| 表结构与种子数据 | `V1.0__init_all_api_common_signin.sql`、`V1.0__initdata_all_api_common_signin.sql`（2026-12-17 由 V1.0 + V1.1 合并） | `src/main/resources/db/init/` |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `signInAutoConfiguration` | `@Configuration` | `.imports` 自动装配，无条件生效（自带组件与 Mapper 扫描） | 可（排除该自动配置类） | 模块装配入口，启动时输出初始化日志 |
| `signInController` | `@RestController` | 本模块自动配置的 `@ComponentScan(com.chua.starter.signin)` | 可（重新定义同路径 Bean） | 暴露 `/signin` REST 接口 |
| `signInService` | `@Service` | 同上 | 可（`@Primary` / `@Bean` 覆盖） | 签到、日历、统计核心业务 |
| `signInPointsService` | `@Service` | 同上 | 可 | 按规则计算积分并写流水 |
| `signInPushService` | `@Service` | 同上 | 可 | 按 `plugin.signin.push.*` 决定是否推送签到结果 |
| `signInRecordMapper` | `@Mapper`（继承 MyBatis-Plus `BaseMapper`） | 本模块自动配置的 `@MapperScan(com.chua.starter.signin.mapper)` | 不建议 | 签到记录 CRUD 与自定义查询（XML：`SignInRecordMapper.xml`） |
| `signInPointsRuleMapper` | `@Mapper`（同上） | 同上 | 不建议 | 积分规则 CRUD 与按状态查询（XML：`SignInPointsRuleMapper.xml`） |
| `signInPointsRecordMapper` | `@Mapper`（同上） | 同上 | 不建议 | 积分流水插入 |

模块唯一的配置前缀是 `plugin.signin.push`（`SignInPushProperties`，record）：`protocol`（`none` 默认 / `socket`）、`module`（默认 `signin`）、`event`（默认 `done`）。`LockTemplate`、`SocketSessionTemplate`、`ApplicationEventPublisher` 为外部依赖 Bean：`LockTemplate` 由 `spring-support-redis-starter` 装配，`SocketSessionTemplate` 由部署壳选择的实现装配（本模块只用其接口），本模块仅消费，未装配时推送按「跳过」处理而不是启动失败。

## 5. 完整配置

本模块为 library starter，**未内嵌 `application*.yml`**，除推送开关外无自有配置；运行所需的端口、数据源、Redis、Socket 配置均由宿主应用提供：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.signin.push.protocol` | 枚举 `none` / `socket` | `none` | 推送开关：`none` 只发事件，`socket` 经 `SocketSessionTemplate` 推送 |
| `plugin.signin.push.module` | String | `signin` | 前端订阅的模块名 |
| `plugin.signin.push.event` | String | `done` | 前端订阅的事件名 |
| 数据源 / MyBatis-Plus 配置 | 宿主 `application*.yml` | — | 见 `spring-support-mybatis-starter`；承载 3 张签到表 |
| Redis 配置 | 宿主 `application*.yml` | — | 见 `spring-support-redis-starter`；只承载签到防抖锁 `LockTemplate` |
| Socket 会话模板 | 部署壳选择的实现 | 未装配则不推送 | 本模块只用 `SocketSessionTemplate` 接口；实现在部署壳（如 socket-io），未装配时推送按「跳过」处理 |
| `server.port` | 宿主 `application*.yml` | — | 本模块不定义端口，由宿主应用决定 |

**代码内固定常量**（定义于 `SignInService` / `SignInPointsService`，不可经配置修改）：

| 常量 | 值 | 说明 |
|---|---|---|
| `LOCK_KEY_PREFIX` | `signin:lock:` | 防抖锁键前缀，完整键 `signin:lock:{userId}:{yyyy-MM-dd}` |
| `LOCK_WAIT_MILLIS` | `0` | 锁等待 0ms，获取不到立即返回「请勿重复签到」 |
| `LOCK_LEASE_SECONDS` | `10` | 锁自动持有 10s，防止未释放导致死锁 |
| 里程碑阈值 | `3` / `7` / `30` | 连续天数恰好等于阈值时发放 `STREAK_BONUS_3/7/30` 奖励 |

**数据库种子配置**（`sign_in_points_rule` 表，来自 `V1.0__initdata_all_api_common_signin.sql`，`INSERT IGNORE` 幂等写入）：

| type | points | status | 说明 |
|---|---|---|---|
| `DAILY_SIGN` | 10 | 1 | 每日签到基础积分 |
| `STREAK_BONUS_3` | 5 | 1 | 连续签到 3 天额外奖励 |
| `STREAK_BONUS_7` | 10 | 1 | 连续签到 7 天额外奖励 |
| `STREAK_BONUS_30` | 50 | 1 | 连续签到 30 天额外奖励 |

调整积分值或启停规则：直接修改 `sign_in_points_rule` 表的 `points` / `status` 字段，服务每次签到实时读取 `status=1` 的规则。

## 6. 使用方式

**Maven 坐标**

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-signin-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

**接入步骤**

1. 宿主 Spring Boot 应用引入上述依赖（版本随 `spring-support-api-parent` 统一管理）。
2. 无需宿主补扫描：`SignInAutoConfiguration` 自带 `@ComponentScan(com.chua.starter.signin)` 与 `@MapperScan(com.chua.starter.signin.mapper)`，控制器/服务/Mapper 随 `.imports` 一起装配。
3. 准备 MySQL：模块自带 DDL `src/main/resources/db/init/V1.0__init_all_api_common_signin.sql`（INIT 通道同步建表、幂等补齐）与种子数据 `V1.0__initdata_all_api_common_signin.sql`（INITDATA 通道异步执行、不阻塞启动），由底层脚本迁移机制执行（见 `spring-support-mybatis-starter`）。
4. 准备 Redis：签到防抖分布式锁依赖 `spring-support-redis-starter` 的 `LockTemplate`。
5. 需要实时推送时配置 `plugin.signin.push.protocol=socket`，并确保宿主装配了 `SocketSessionTemplate`（由部署壳选择的实现提供，如 socket-io）；前端通过 `subscribe("signin", "done", handler)` 接收签到成功消息。不配置则只发布 `SignInSuccessEvent`，推送异常仅记录告警，不影响签到。
6. 启动宿主应用：`POST /signin/do?userId=` 完成签到，`GET /signin/stats/{userId}` 查询统计，接口文档由 `spring-support-swagger-starter`（springdoc）自动暴露。

**依赖的数据库/中间件**

| 依赖 | 用途 |
|---|---|
| MySQL（InnoDB / utf8mb4） | `sign_in_record`、`sign_in_points_rule`、`sign_in_points_record` 三表 |
| Redis | 签到防抖分布式锁 |
| Socket 通道（WebSocket / Socket.IO / RSocket / SSE，可选） | `plugin.signin.push.protocol=socket` 时的签到成功消息推送 |

## 7. 使用场景

**适用**

- 需要每日签到打卡、连续签到天数展示与统计的业务系统。
- 需要按可配置规则发放积分并保留发放流水的运营场景。
- 已有其它业务（等级、任务、徽章等），希望签到行为自动触发下游判定的系统：订阅 `SignInSuccessEvent` 即可，无需本模块感知下游业务。

**不适用**

- 非 Spring Boot 宿主，或无法提供 MySQL + Redis 的环境。
- 需要模块自建用户体系：本模块只使用宿主传入的 `userId`（`Long`），不管理用户数据。
- 需要强一致积分账户（钱包/支付级）：本模块积分仅写入 `sign_in_points_record` 流水，不对接账户余额。

**与相邻模块取舍**

- 成就 / 等级 / 任务等下游业务：签到模块只发布 `SignInSuccessEvent`，不感知也不实现下游判定；下游自行订阅事件，不反向依赖本模块的具体实现。
- 其他 `common-*` 模块（`spring-api-support-common-system-starter`、`spring-api-support-common-tenant-starter` 等）：与本模块无依赖关系，按需组合引入。

## 8. 扩展点

- **积分规则表驱动**：`sign_in_points_rule` 表按 `type` 唯一，`SignInPointsService#calculatePoints` 每次签到读取 `status=1` 的规则；调整 `points` / `status` 无需改代码。**新增规则类型或里程碑阈值需扩展代码**：在 `SignInPointsService` 中添加规则类型常量并增加 `addStreakBonusIfMatch` 调用。
- **事件订阅约定**：签到成功后发布 `SignInSuccessEvent(Long userId, SignInResultDTO result)`；连续天数、本次积分、累计积分都在 `result` 里，消费方不需要再查库，也不依赖任何成就/等级上下文键。
- **前端推送协议**：`plugin.signin.push.protocol=socket` 时，经 `SocketSessionTemplate#sendToUser(userId, "message", body)` 发出，消息体为 `{"module":"signin","event":"done","data":{"event":"signin_done","result":{...}}}`（`module` / `event` 可配），前端按 `subscribe("signin", "done", handler)` 对接；具体传输协议（WebSocket / Socket.IO / SSE）由部署壳选择的 `SocketSessionTemplate` 实现决定。
- 本模块**未定义 SPI 接口或预留扩展接口**；如需替换签到行为，可在宿主中以更高优先级的 `@Bean` / `@Primary` 覆盖对应 `@Service`。

## 9. 常见问题

1. **重复签到如何防止？** 双层保障：Redis 分布式锁（键 `signin:lock:{userId}:{date}`，等待 0ms、持有 10s，获取失败直接返回「请勿重复签到」）+ 数据库唯一索引 `sign_in_record_uk_user_sign_date (user_id, sign_date)`；锁在 `finally` 中释放。
2. **积分规则能动态调整吗？** 能。积分值、描述、启停（`status`）均在 `sign_in_points_rule` 表中维护，签到时实时读取；但规则类型集合与里程碑阈值（3/7/30）是代码常量，新增类型需修改 `SignInPointsService`。
3. **事件发布或推送失败会影响签到吗？** 不会。`SignInSuccessEvent` 的发布与 `SignInPushService` 的推送都在独立 `try-catch` 中，失败仅 `log.warn`；签到主流程（签到记录 + 积分流水）在同一事务内提交。
4. **签到接口返回什么？** `ReturnResult<SignInResultDTO>`，字段包括 `success`、`alreadySigned`、`msg`、`todayPoints`、`streak`、`totalPoints`、`totalDays`、`pointsBreakdown`（每条规则的 `ruleType` / `points` / `description`）。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无装配门控开关（签到/等级/推送按业务表与 `plugin.signin.push.*` 字段口径生效；等级开关 `XP_ENABLED` 关时仍发放积分、仅隐藏展示，见 §8） |
| HTTP 端点 | 支持 | `/signin/**`（签到、日历、统计、等级读写与积分规则管理，见 §3 端点表） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3）；本模块未定义 SPI 接口，替换行为走宿主 `@Bean`/`@Primary` 覆盖 |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无装配总开关） | 签到自动配置无条件装配（类级无 `@ConditionalOnProperty`）；推送协议由 `plugin.signin.push.protocol`（缺省 `none`；`socket` 经 `ObjectProvider<SocketSessionTemplate>` 延迟取用）决定是否实时推送 | 签到与积分照常；等级展示由表内 `XP_ENABLED` 决定（关时 `enabled=false` 仅隐藏展示） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["signin"]
  CUR --> DOWN0["system（壳）"]
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：`spring-api-support-system-starter`
- **外部基础 starter（编译期）**：`spring-support-common-starter`、`spring-support-mybatis-starter`、`spring-support-socket-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

