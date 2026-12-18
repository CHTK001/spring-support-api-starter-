# spring-api-support-common-attendance-starter

通用打卡考勤模块：打卡/补卡、考勤规则、排班生成与统计。与签到是两套独立业务（打卡有次数窗、区域/排班/节假日判据，不共享签到表）。

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-parent</artifactId>
    <version>4.0.0.51</version>
</dependency>
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-attendance-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

## 1. 架构与边界

- **装配入口**：`AttendanceAutoConfiguration`（`@Configuration` + `@ComponentScan("com.chua.starter.attendance")` + `@MapperScan("com.chua.starter.attendance.mapper")`），经 `AutoConfiguration.imports` 注册。宿主依赖本 starter 即得全部端点，不需要宿主补扫描包（模块自足口径）。类级无开关，缺省整套装配。
- **幂等单例补建**：`idempotentTemplate` Bean 带 `@ConditionalOnMissingBean(IdempotentTemplate)`——common-starter 的幂等模板自动配置只扫 `support.service`，宿主未必扫到同包；缺失时本模块补建单例，已存在则复用，避免同一幂等键在两实例间失效。
- **不归属本模块**：签到业务（归 signin 模块，不共享签到表）、用户/部门台账（归 system，本模块只经契约读用户）、前端页面。

```mermaid
flowchart LR
    ctrl["AttController<br/>/attendance/**"] --> svc["打卡 / 规则 / 排班 / 统计服务"]
    svc --> mapper["Mapper（本模块）"]
    svc --> idem["IdempotentTemplate<br/>（缺失时本模块补建）"]
    ctrl -->|"requireSelfOrAdmin / @Permission"| auth["common OAuth 契约"]
```

## 2. HTTP 端点

类级路径 `/attendance`（`AttController`）：

| 端点 | 鉴权 | 说明 |
|---|---|---|
| `POST /checkin/{userId}` | `requireSelfOrAdmin` | 打卡（本人或管理员） |
| `GET /today/{userId}` | `requireSelfOrAdmin` | 今日窗口（次数窗/已打卡状态） |
| `GET /rules` | 管理员（`@Permission(ADMIN, SUPER_ADMIN)`） | 考勤规则列表 |
| `PUT /rules/{id}` | 管理员 | 更新规则 |
| `POST /schedules/generate` | 管理员 | 按规则批量生成排班 |
| `GET /schedules/{userId}` | `requireSelfOrAdmin` | 本人排班 |
| `PUT /schedules/{id}` | 管理员 | 更新排班 |
| `GET /stats` | 管理员 | 考勤统计（分页） |

> 身份校验走 common 契约（`AuthService`/`CurrentUser`/`PermissionRules`，经 `ObjectProvider` 取用），不自建用户体系；匿名判定显式处理空串与 `"0"`，不要只判 `getCurrentUser() == null`（兜底实现匿名也返回 `userId="0"` 对象）。

## 3. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无门控开关、类级无条件装配（`AttendanceAutoConfiguration` 仅组件/Mapper 扫描 + 幂等补建 Bean 的 `@ConditionalOnMissingBean`） |
| HTTP 端点 | 支持 | `/attendance` 全集（`AttController` 8 端点，见 §2） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无总开关） | `AttendanceAutoConfiguration` 无条件 `@Configuration` + 组件/Mapper 扫描（类级无 `@ConditionalOnProperty`） | 随宿主装配生效；`idempotentTemplate` 为 `@ConditionalOnMissingBean` 补建，宿主已有则复用 |

## HTTP 端点

| 控制器 | 路径 |
|---|---|
| AttController | /attendance |

## SPI

| SPI 接口 | 别名 | 实现类 | 状态 |
| --- | --- | --- | --- |
| 本模块无 SPI 提供与消费 | - | - | 未实测 |

模块级上下文见 [docs/MODULE.md](docs/MODULE.md)。

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["attendance"]
  CUR --> DOWN0["system（壳）"]
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：`spring-api-support-system-starter`
- **外部基础 starter（编译期）**：`spring-support-common-starter`、`spring-support-mybatis-starter`、`utils-support-datasearch-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

