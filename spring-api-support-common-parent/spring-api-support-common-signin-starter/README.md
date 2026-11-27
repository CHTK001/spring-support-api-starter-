# spring-api-support-common-signin-starter

通用签到模块：提供每日签到、连续签到天数、积分发放与成就联动的开箱即用能力。本模块属于 `spring-support-api` 体系的**应用层通用业务模块**（`spring-api-support-common-parent` 聚合的 `common-*` 系列）：向下使用 `spring-support-redis-starter`、`spring-support-mybatis-starter`、`spring-support-socket-starter` 等基础层能力，向上为宿主应用提供 `/signin` 系列接口与 Socket 实时推送，自身不实现基础设施。

## 1. 架构图

```mermaid
flowchart TD
    HOST[宿主 Spring Boot 应用]
    subgraph MOD[spring-api-support-common-signin-starter]
        CFG[config 层<br/>SignInAutoConfiguration]
        CTRL[controller 层<br/>SignInController]
        SVC[service 层<br/>SignInService / SignInPointsService / SignInPushService]
        MPR[mapper 层<br/>SignInRecordMapper / SignInPointsRuleMapper / SignInPointsRecordMapper]
        RES[resources<br/>META-INF 自动装配 + db/init 建表与种子 SQL]
    end
    subgraph DEP[依赖的 spring-support-* 模块]
        REDIS[spring-support-redis-starter<br/>LockTemplate / KvEngine 实现]
        MB[spring-support-mybatis-starter<br/>MyBatis-Plus]
        SOCK[spring-support-socket-starter<br/>SocketSessionTemplate]
        SW[spring-support-swagger-starter<br/>OpenAPI 注解]
        UTIL[utils-support-common-starter<br/>ReturnResult / KvEngine 接口]
        ACH[spring-api-support-common-achievement-starter<br/>UserActionEvent / AchievementContextConstants / SocketPushSupport]
    end
    DB[(MySQL<br/>sign_in_record / sign_in_points_rule / sign_in_points_record)]
    R[(Redis<br/>防抖锁 + 成就上下文 KV)]
    FE[前端<br/>HTTP 调用 + Socket 订阅]

    HOST --> MOD
    CFG --> CTRL --> SVC --> MPR
    SVC --> REDIS
    SVC --> SOCK
    SVC --> ACH
    MPR --> MB
    CTRL --> SW
    MOD --> UTIL
    RES -.初始化.-> DB
    MPR --> DB
    REDIS --> R
    CTRL --> FE
    SOCK --> FE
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
    participant K as KvEngine(Redis)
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
            S->>K: 写 achievement:U:signInStreak 等上下文
            S->>E: publishEvent(UserActionEvent(U, "sign_in"))
            S->>PS: pushSignInDone(U, result)
            PS-->>C: Socket 推送 module=signin event=done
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
| 签到成功实时推送 | `SignInPushService`、`SocketPushSupport` | Socket 订阅 `module=signin, event=done` |
| 成就联动（事件 + KV 上下文） | `SignInService#writeAchievementContext`、`UserActionEvent` | Spring 事件 `sign_in` |
| 管理员签到汇总分页 | `SignInService#getUserSummaryPage` | `GET /signin/users/page?page=&pageSize=` |
| 自动装配入口 | `SignInAutoConfiguration` | `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` |
| 表结构与种子数据 | `V1.0__init_all_api_common_signin.sql`、`V1.0__initdata_all_api_common_signin.sql` | `src/main/resources/db/init/` |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `signInAutoConfiguration` | `@Configuration` | `.imports` 自动装配，无条件生效（自带组件与 Mapper 扫描） | 可（排除该自动配置类） | 模块装配入口，启动时输出初始化日志 |
| `signInController` | `@RestController` | 本模块自动配置的 `@ComponentScan(com.chua.starter.signin)` | 可（重新定义同路径 Bean） | 暴露 `/signin` REST 接口 |
| `signInService` | `@Service` | 同上 | 可（`@Primary` / `@Bean` 覆盖） | 签到、日历、统计核心业务 |
| `signInPointsService` | `@Service` | 同上 | 可 | 按规则计算积分并写流水 |
| `signInPushService` | `@Service` | 同上 | 可 | Socket 推送签到结果 |
| `signInRecordMapper` | `@Mapper`（继承 MyBatis-Plus `BaseMapper`） | 本模块自动配置的 `@MapperScan(com.chua.starter.signin.mapper)` | 不建议 | 签到记录 CRUD 与自定义查询（XML：`SignInRecordMapper.xml`） |
| `signInPointsRuleMapper` | `@Mapper`（同上） | 同上 | 不建议 | 积分规则 CRUD 与按状态查询（XML：`SignInPointsRuleMapper.xml`） |
| `signInPointsRecordMapper` | `@Mapper`（同上） | 同上 | 不建议 | 积分流水插入 |

模块未定义 `@ConfigurationProperties` Bean。`LockTemplate`、`KvEngine`、`SocketSessionTemplate`、`ApplicationEventPublisher` 为外部依赖 Bean：前两者由 `spring-support-redis-starter` 装配（`KvEngine` 接口本身来自 `utils-support-common-starter`），`SocketSessionTemplate` 由 `spring-support-socket-starter` 装配，本模块仅消费。

## 5. 完整配置

本模块为 library starter，**未内嵌 `application*.yml`，也未定义 `@ConfigurationProperties` 配置前缀**。运行所需的端口、数据源、Redis、Socket 配置均由宿主应用提供，配置键以底层 starter 的 `*Properties`（`@ConfigurationProperties`）与宿主 `application*.yml` 为准：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| （无）本模块无自有配置前缀 | — | — | 模块内不存在 `application*.yml` 与 `@ConfigurationProperties` |
| 数据源 / MyBatis-Plus 配置 | 宿主 `application*.yml` | — | 见 `spring-support-mybatis-starter`；承载 3 张签到表 |
| Redis 配置 | 宿主 `application*.yml` | — | 见 `spring-support-redis-starter`；`LockTemplate` 防抖锁、`KvEngine` 成就上下文 |
| Socket 推送配置 | 宿主 `application*.yml` + `SocketProperties` | `plugin.socket.enable=false`（布尔默认值） | 见 `spring-support-socket-starter`；该 starter 仅在 `plugin.socket.enable=true` 时装配 `SocketSessionTemplate`，签到结果推送依赖该 Bean |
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
4. 准备 Redis：防抖分布式锁与成就上下文 KV 依赖 `spring-support-redis-starter` 的 `LockTemplate` / `KvEngine`。
5. 接入 Socket 推送：`SignInPushService` 构造注入 `SocketSessionTemplate`，宿主需开启 `plugin.socket.enable=true` 由 `spring-support-socket-starter` 的 `SocketConfiguration` 装配（或自行提供该 Bean）；前端通过 `subscribe("signin", "done", handler)` 接收签到成功消息，推送异常仅记录告警，不影响签到。
6. 启动宿主应用：`POST /signin/do?userId=` 完成签到，`GET /signin/stats/{userId}` 查询统计，接口文档由 `spring-support-swagger-starter`（springdoc）自动暴露。

**依赖的数据库/中间件**

| 依赖 | 用途 |
|---|---|
| MySQL（InnoDB / utf8mb4） | `sign_in_record`、`sign_in_points_rule`、`sign_in_points_record` 三表 |
| Redis | 签到防抖分布式锁、成就上下文 KV 存储 |
| Socket 通道（WebSocket / Socket.IO / RSocket / SSE） | 签到成功消息实时推送 |

## 7. 使用场景

**适用**

- 需要每日签到打卡、连续签到天数展示与统计的业务系统。
- 需要按可配置规则发放积分并保留发放流水的运营场景。
- 已有成就体系（`spring-api-support-common-achievement-starter`），希望签到行为自动触发成就判定与前端实时提醒的系统。

**不适用**

- 非 Spring Boot 宿主，或无法提供 MySQL + Redis 的环境。
- 需要模块自建用户体系：本模块只使用宿主传入的 `userId`（`Long`），不管理用户数据。
- 需要强一致积分账户（钱包/支付级）：本模块积分仅写入 `sign_in_points_record` 流水，不对接账户余额。

**与相邻模块取舍**

- `spring-api-support-common-achievement-starter`：成就规则判定、事件消费、推送支撑属成就模块；签到模块只发布 `UserActionEvent` 并写入 KV 上下文，不实现成就业务。
- 其他 `common-*` 模块（`spring-api-support-common-system-starter`、`spring-api-support-common-tenant-starter`、`spring-api-support-common-video-starter` 等）：与本模块无依赖关系，按需组合引入。

## 8. 扩展点

- **积分规则表驱动**：`sign_in_points_rule` 表按 `type` 唯一，`SignInPointsService#calculatePoints` 每次签到读取 `status=1` 的规则；调整 `points` / `status` 无需改代码。**新增规则类型或里程碑阈值需扩展代码**：在 `SignInPointsService` 中添加规则类型常量并增加 `addStreakBonusIfMatch` 调用。
- **成就联动约定**：KV 键前缀与统计字段由 `AchievementContextConstants` 统一定义，签到模块写入 `achievement:{userId}:signInStreak`、`achievement:{userId}:signInTotalPoints`、`achievement:{userId}:signInMaxStreak`；`signInCount` 由成就模块监听事件后异步累加。行为事件为 `UserActionEvent(source, userId, "sign_in")`（`delta` 默认 1）。
- **前端推送协议**：经 `SocketPushSupport.push(...)` 发出，消息体为 `{"module":"signin","event":"done","data":{"event":"signin_done","result":{...}}}`，前端按 `subscribe("signin", "done", handler)` 对接。
- 本模块**未定义 SPI 接口或预留扩展接口**；如需替换签到行为，可在宿主中以更高优先级的 `@Bean` / `@Primary` 覆盖对应 `@Service`。

## 9. 常见问题

1. **重复签到如何防止？** 双层保障：Redis 分布式锁（键 `signin:lock:{userId}:{date}`，等待 0ms、持有 10s，获取失败直接返回「请勿重复签到」）+ 数据库唯一索引 `sign_in_record_uk_user_sign_date (user_id, sign_date)`；锁在 `finally` 中释放。
2. **积分规则能动态调整吗？** 能。积分值、描述、启停（`status`）均在 `sign_in_points_rule` 表中维护，签到时实时读取；但规则类型集合与里程碑阈值（3/7/30）是代码常量，新增类型需修改 `SignInPointsService`。
3. **成就写入或推送失败会影响签到吗？** 不会。`writeAchievementContext`、`UserActionEvent` 发布、`pushService.pushSignInDone` 均在独立 `try-catch` 中，失败仅 `log.warn`；签到主流程（签到记录 + 积分流水）在同一事务内提交。
4. **签到接口返回什么？** `ReturnResult<SignInResultDTO>`，字段包括 `success`、`alreadySigned`、`msg`、`todayPoints`、`streak`、`totalPoints`、`totalDays`、`pointsBreakdown`（每条规则的 `ruleType` / `points` / `description`）。
