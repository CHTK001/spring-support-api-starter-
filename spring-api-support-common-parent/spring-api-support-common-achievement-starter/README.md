# spring-api-support-common-achievement-starter

通用成就系统 Starter：基于 `KvEngine` 统计 + `CircuitBreaker` 规则判定 + `SocketSessionTemplate` 实时推送，为宿主应用提供「用户行为 → 统计累计 → 段位解锁 → 前端推送」的完整成就闭环。在 spring-support-api 体系中属于 `spring-api-support-common-parent` 聚合下的 API 通用业务模块（common-* 系列），位于基础层（`spring-support-*` / `utils-support-*`）之上，是可直接依赖接入的应用层通用能力。

## 1. 架构图

```mermaid
flowchart TB
    APP[宿主业务模块<br/>签到 / 登录 / 消息 / 菜单等]

    subgraph MOD[spring-api-support-common-achievement-starter]
        CFG[AchievementAutoConfiguration<br/>自动装配入口]
        LSTN[AchievementEventListener<br/>@Async @EventListener]
        CTLR[AchievementController<br/>/achievement/**]
        SVC[AchievementService<br/>统计 + 判定 + 落库]
        PUSH[AchievementPushService<br/>成就推送]
        SUP[SocketPushSupport<br/>推送模板]
        TM[AchievementTierMapper]
        UM[UserAchievementMapper]
    end

    subgraph BASE[依赖的基础能力模块]
        UTILS[utils-support-common-starter<br/>CircuitBreaker / BreakerJudge / Json / ReturnResult]
        REDIS[spring-support-redis-starter<br/>KvEngine]
        DATA[spring-boot-starter-data-redis + jedis]
        MB[spring-support-mybatis-starter]
        SK[spring-support-socket-starter<br/>SocketSessionTemplate]
        SW[spring-support-swagger-starter]
        WEB[spring-boot-starter-web]
    end

    DB[(MySQL<br/>achievement_tier / user_achievement)]
    RD[(Redis)]

    APP -- publishEvent(UserActionEvent) --> LSTN
    APP -- POST /achievement/report --> CTLR
    CTLR --> SVC
    CTLR --> TM
    CTLR --> UM
    LSTN --> SVC
    SVC --> TM
    SVC --> UM
    SVC --> PUSH
    PUSH --> SUP --> SK
    CFG --> SVC
    SVC -- 规则表达式判定 --> UTILS
    SVC -- 统计读写 --> REDIS --> RD
    TM --> MB --> DB
    UM --> MB
    CTLR --> WEB
    CTLR --> SW
```

模块内部分层：`controller`（REST 入口）→ `listener`（事件入口）→ `service`（核心业务）→ `mapper`（MySQL 持久层）+ `KvEngine`（Redis 统计层）；`service.support` 提供推送模板，`config` 提供自动装配，`model` / `dto` / `event` / `constant` 为契约与常量。

## 2. 核心流程图

```mermaid
flowchart TD
    A[业务行为发生<br/>登录 / 签到 / 发消息 / 浏览菜单] --> B[业务模块发布 UserActionEvent<br/>userId + action + delta]
    A2[前端批量上报<br/>POST /achievement/report] --> B2[ReportStatsDTO<br/>userId + stats]
    B --> C[AchievementEventListener<br/>@Async 异步消费]
    B2 --> D[AchievementService.reportStats]
    C --> E[mapActionToStatKey<br/>action → 统计字段]
    E --> F[AchievementService.onUserAction<br/>delta&gt;=1 incr / 否则递减]
    F --> G[KvEngine 写统计<br/>键 achievement:{userId}:{statKey}]
    D --> G2[KvEngine.put 批量写统计]
    G --> H[findAllByPrefix 拉取全部统计<br/>convertToBreakerContext 去前缀 + 数值转换]
    G2 --> H
    H --> I[judgeAll：按 type 分组<br/>sort + level 升序遍历 achievement_tier]
    I --> J{level &gt; 该组当前 maxLevel?}
    J -- 否 --> I
    J -- 是 --> K[CircuitBreaker.evaluate rule 表达式]
    K -- true --> L[saveUnlocked 写 user_achievement<br/>记录该组最高等级 + 解锁时间]
    L --> M[AchievementPushService.pushAchievements<br/>module=achievement event=unlock]
    M --> N[SocketSessionTemplate.sendToUser<br/>协议事件 message → 前端 subscribe 分发]
    K -- false --> I
    L --> O[返回 List&lt;UnlockedAchievementDTO&gt;]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 成就统计与判定 | `AchievementService`（`onUserAction` / `setStatAndJudge` / `reportStats` / `judgeAll`） | 内部服务；`POST /achievement/report` |
| 用户成就查询 | `AchievementController` | `GET /achievement/my/{userId}`、`GET /achievement/stats/{userId}`、`GET /achievement/uncompleted/{userId}/{type}` |
| 段位定义查询 | `AchievementController` | `GET /achievement/tiers/{type}`、`GET /achievement/tiers/types` |
| 段位定义管理（管理员） | `AchievementController` | `GET /achievement/tiers/page`、`POST /achievement/tiers/save`、`PUT /achievement/tiers/update`、`DELETE /achievement/tiers/delete` |
| 用户成就记录管理（管理员） | `AchievementController` | `GET /achievement/records/page` |
| 行为事件接入 | `UserActionEvent` + `AchievementEventListener` | 宿主 `ApplicationEventPublisher.publishEvent(new UserActionEvent(...))` |
| 实时推送 | `AchievementPushService` + `SocketPushSupport` | `SocketSessionTemplate.sendToUser`，前端 `subscribe("achievement", "unlock", handler)` |
| 自动装配 | `AchievementAutoConfiguration` | `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` |
| 数据表初始化 | `db/init/V1.0__init_all_api_common_achievement.sql`（DDL 同步）、`V1.0__initdata_all_api_common_achievement.sql`（种子异步） | 启动时由底层脚本迁移机制执行 |

行为类型 → 统计字段映射（`AchievementEventListener` 内置）：`sign_in→signInCount`、`login→loginCount`、`menu_visit→menuVisitedCount`、`message_sent→messageSentCount`、`frame_owned→frameOwnedCount`、`rogue_play→rogueCounter`；签到侧扩展字段见 `AchievementContextConstants`（`signInStreak` / `signInTotalPoints` / `signInMaxStreak`）。

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `achievementService` | `AchievementService` | `AchievementAutoConfiguration` 的 `@Bean`；需 `KvEngine`、`AchievementTierMapper`、`UserAchievementMapper`、`AchievementPushService` 就绪 | 可（宿主定义同类型 `@Bean`；本模块未加 `@ConditionalOnMissingBean`） | 统计累计、规则判定、解锁落库 |
| `achievementPushService` | `AchievementPushService` | `@Service` + 本模块自动配置的 `@ComponentScan(com.chua.starter.achievement)` + 容器存在 `SocketSessionTemplate` | 可（同上） | 解锁成就实时推送 |
| `achievementEventListener` | `AchievementEventListener` | `@Component` + 同上组件扫描 + 宿主启用 `@Async` / `@EventListener` | 可（同上） | 异步消费 `UserActionEvent` |
| `achievementController` | `AchievementController` | `@RestController` + 同上组件扫描 + Web 环境 + `spring-support-swagger-starter` 生效 | 可（同上） | 成就查询与管理 REST 端点 |
| `achievementTierMapper` / `userAchievementMapper` | MyBatis `@Mapper` 接口 | 本模块自动配置的 `@MapperScan(com.chua.starter.achievement.mapper)` 注册 | 可（MyBatis 常规方式） | `achievement_tier` / `user_achievement` 读写 |

除上述 Bean 外，模块内 `SocketPushSupport` 为静态工具类、`AchievementContextConstants` 为常量类，均不注册为 Bean。

## 5. 完整配置

本模块**未定义任何 `@ConfigurationProperties` 配置前缀，也未内置 `application*.yml`**（`src/main/resources` 仅含 META-INF 装配文件与 `db/init` 脚本）。端口、数据源、Redis 连接、WebSocket 通道等均由宿主应用提供，见宿主 `application.yml` 及 `spring-support-redis-starter` / `spring-support-mybatis-starter` / `spring-support-socket-starter` 的对应配置文件。

模块内以**代码常量**形式固定的约定如下（非可配置项）：

| 常量 | 值 | 定义位置 | 说明 |
|---|---|---|---|
| KV 键前缀 | `achievement:` | `AchievementContextConstants.KEY_PREFIX` | 完整键：`achievement:{userId}:{statKey}` |
| 推送 module | `achievement` | `AchievementPushService`（私有常量 `MODULE`） | 前端订阅模块名 |
| 推送 event | `unlock` | `AchievementPushService`（私有常量 `EVENT`） | 前端订阅事件名 |
| 推送协议事件 | `message` | `SocketPushSupport`（私有常量 `PROTOCOL_EVENT`） | 底层 socket 协议事件名，固定 |
| 推送消息体 | `{"module":"achievement","event":"unlock","data":{"event":"achievement_unlocked","list":[...]}}` | `AchievementPushService` | JSON 结构 |
| 统计字段 | `signInCount` / `signInStreak` / `signInTotalPoints` / `signInMaxStreak` | `AchievementContextConstants` | 与签到模块共享的键名约定 |

## 6. 使用方式

Maven 坐标：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-achievement-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

接入步骤：

1. 宿主应用引入上述依赖（建议经 `spring-api-support-common-parent` 统一管理版本）。**无需宿主补 `@ComponentScan` / `@MapperScan`**：`AchievementAutoConfiguration` 自带 `@ComponentScan(com.chua.starter.achievement)` 与 `@MapperScan(com.chua.starter.achievement.mapper)`，随 `.imports` 一起装配。
2. 确保 MySQL 可用：首次启动由 `db/init/V1.0__init_all_api_common_achievement.sql` 同步建表（`achievement_tier`、`user_achievement`），种子段位由 `V1.0__initdata_all_api_common_achievement.sql` 异步幂等写入。
3. 确保 Redis 可用：`spring-support-redis-starter` 注册 `KvEngine`（底层 `spring-boot-starter-data-redis` + `jedis`），成就统计数据全部存于 Redis。
4. 确保 `spring-support-socket-starter` 的 socket 会话通道可用，前端与用户建立连接后 `subscribe("achievement", "unlock", handler)` 接收解锁弹窗。
5. 业务代码接入（二选一或并用）：
   - 事件方式：行为成功后 `eventPublisher.publishEvent(new UserActionEvent(this, userId, "login"))`（可选自定义 `delta`），监听器异步判定；
   - 接口方式：前端 `POST /achievement/report`，body 为 `ReportStatsDTO`（`userId` + `stats` 映射），同步返回新解锁列表。
6. 管理端通过 `/achievement/tiers/*` 维护段位定义；`rule` 字段使用 `CircuitBreaker` 表达式语法（支持 `> >= < <= == != AND OR NOT LIKE IN BETWEEN`），如 `loginCount >= 7`。

依赖的数据库/中间件：**MySQL**（两张成就表）、**Redis**（KvEngine 统计存储）、**WebSocket/SSE 等 socket 通道**（推送，由 `spring-support-socket-starter` 决定实际协议）。

## 7. 使用场景

**适用**：

- 中后台/运营系统需要游戏化激励：登录天数、连续签到、菜单探索、消息活跃、头像框收集等段位型成就；
- 行为数据可增量累计（计数型），且希望规则（表达式）由数据驱动、运营可自行增删段位；
- 需要解锁瞬间实时弹窗/角标通知前端的场景。

**不适用**：

- 需要积分账户、积分兑换、排行榜等复杂玩法——本模块只做「统计 + 段位解锁」，不含积分账本与榜单；
- 对统计与解锁记录的强事务一致性要求极高的场景——Redis 统计写入与 MySQL `user_achievement` 落库不在同一事务内，且解锁判定为「每组只记最高等级」的简化模型。

**与相邻模块取舍**：

- 与 `spring-api-support-common-signin-starter`（签到）：签到产生 `signInCount` 等统计并发布 `UserActionEvent`，成就模块只消费事件，二者通过 `AchievementContextConstants` 共享键名；需要签到玩法本身时引入签到模块，成就能力独立可用。
- 与 `spring-support-socket-starter`：推送通道、会话管理、协议适配全部由其提供，本模块只通过 `SocketSessionTemplate` 发送，不关心 WebSocket/Socket.IO/SSE 差异。
- 与 `spring-support-ai-starter` 等业务 Starter：无依赖关系，可独立组合。

## 8. 扩展点

- **`BreakerJudge`**（`utils-support-common-starter`）：段位规则的叶子节点求值器，`CircuitBreaker` 默认使用 `DefaultBreakerJudge`；自定义判断器需自行构建 `CircuitBreaker` 并通过 `.judge(...)` 注入（本模块调用静态 `CircuitBreaker.evaluate`，固定走默认实现）。`rule` 字段的表达式语法由 `ExpressionParser` SPI 解析后交由该判断器求值。
- **`KvEngine` SPI**：统计存储后端可替换（本仓库已有 Redis / ChronicleMap / RocksDB 实现，经 `META-INF/extensions` 按别名注册）；本模块只依赖接口，默认由 `spring-support-redis-starter` 提供 Redis 实现。
- **数据驱动的段位扩展**：新增成就/段位无需改代码，向 `achievement_tier` 插入记录（或调 `POST /achievement/tiers/save`）即可，`(type, level)` 唯一。
- **`UserActionEvent` 行为接入**：任意业务模块发布该事件即可参与成就统计；但 `action → statKey` 映射目前硬编码在 `AchievementEventListener.mapActionToStatKey` 的 switch 中，新行为类型需扩展该处（暂未提供配置化映射）。
- **`SocketPushSupport` 复用**：推送模板为公共静态工具，签到等其他模块可复用同一 `module/event/data` 消息协议。

## 9. 常见问题

1. **成就一直没有解锁？** 依次检查：`achievement_tier.rule` 中的统计字段名是否与 KvEngine 实际键一致（判定上下文会去掉 `achievement:{userId}:` 前缀）；该段位 `level` 是否大于该用户当前 `maxLevel`（已解锁等级之下的段位直接跳过）；是否真的有事件或 `/achievement/report` 上报写入了统计。
2. **前端收不到解锁推送？** 推送走 `SocketSessionTemplate.sendToUser`，需先建立 socket 连接并 `subscribe("achievement", "unlock", handler)`；协议事件名固定为 `message`，消息体为 `module/event/data` 三段结构。
3. **统计数据存在哪里、会丢吗？** 统计值存 Redis（KvEngine，键 `achievement:{userId}:{statKey}`，永久有效）；MySQL 的 `user_achievement` 只存每个用户每组的最高解锁等级与最近解锁时间，不存明细统计。
4. **想自定义判定逻辑怎么办？** 轻量方式：修改/新增 `rule` 表达式（数据驱动）；深度方式：自行构建 `CircuitBreaker` 并以 `.judge(...)` 注入自定义 `BreakerJudge`（需扩展本模块对静态 `CircuitBreaker.evaluate` 的调用）；若要更换统计后端，替换 `KvEngine` 实现即可，业务代码无需改动。
