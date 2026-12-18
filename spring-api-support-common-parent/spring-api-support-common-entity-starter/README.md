# spring-api-support-common-entity-starter

统一实体契约模块：集中定义 spring-support-api 对外 API 体系使用的全部 MyBatis-Plus 实体与配套建表 SQL，自身不含业务逻辑、不含 Controller/Service、不向 Spring 容器注册任何 Bean。在 `spring-support-api` 体系中属于**基础层**：挂在 `spring-api-support-common-parent` 之下，是 `spring-api-support-common-system-starter`、`spring-api-support-common-service-starter` 等兄弟模块共同依赖的最底层实体契约，只负责「数据库表 ↔ Java 实体」的映射，不做任何业务编排。

## 1. 架构图

```mermaid
flowchart TD
    subgraph host["宿主 / 兄弟模块（依赖本模块）"]
        SYS["spring-api-support-common-system-starter"]
        SVC["spring-api-support-common-service-starter"]
        APP["其他业务宿主应用"]
    end

    subgraph self["spring-api-support-common-entity-starter（本模块，纯实体 jar）"]
        direction TB
        subgraph pkg["com.chua.starter.entity 按业务域分包"]
            SYSTEM["system（37 类）<br/>SysUser / SysRole / SysMenu / SysDept / SysAccount ..."]
            SERVICE["service（19 类）<br/>SysDict / SysFileSystem / SysMessage / SysSetting ..."]
            PROJECT["project（8 类）<br/>SysProject / SysEmailTemplate / SysSmsTemplate ..."]
            DEVICE["device（6 类）<br/>SysDevice / SysDeviceChannel / SysDeviceOrg ..."]
        end
        SQL["src/main/resources/db/init<br/>V1.0__init_all_api_common_entity.sql（22 张表）<br/>V1.0__initdata_all_api_common_entity.sql（空脚本）"]
    end

    MYBATIS["spring-support-mybatis-starter<br/>（SysBase 公共字段基类、字段自动填充）"]
    SWAGGER["spring-support-swagger-starter<br/>（springdoc @Schema 文档注解）"]
    UTILS["utils-support-common-starter<br/>（校验分组 AddGroup / UpdateGroup / IgnoreGroup）"]

    SYS --> self
    SVC --> self
    APP --> self
    pkg --> MYBATIS
    self --> SWAGGER
    self --> UTILS
    SQL -.表结构对应实体注解.-> pkg
```

## 2. 核心流程图

实体模块无请求处理流程，最贴切的是「建表 → 实体映射 → CRUD」的启动装配与数据访问流程：

```mermaid
flowchart TD
    A["宿主引入本模块依赖"] --> B["类路径获得 entity 实体与 db/init 建表脚本"]
    B --> C["宿主准备数据源<br/>（MySQL 8 或 H2 MySQL 模式）"]
    C --> D["执行 V1.0__init_all_api_common_entity.sql<br/>22 条 CREATE TABLE IF NOT EXISTS，可重复执行"]
    B --> E["MyBatis-Plus 解析实体注解<br/>@TableName / @TableId(AUTO) / @TableField / @TableLogic"]
    E --> F["SysBase 公共字段自动填充<br/>create_by/create_time（INSERT）、update_by/update_time（UPDATE）"]
    D --> G["业务模块 Mapper 基于实体 CRUD"]
    F --> G
    G --> H["逻辑删除：墓碑行<br/>如 sys_user.sys_user_delete = sys_user_id"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 系统管理实体（37 类） | `SysUser`、`SysRole`、`SysMenu`、`SysDept`、`SysUserRole`、`SysRoleMenu`、`SysPost`、`SysUserPost`、`SysAccount`（表 `sys_user_account`）、`SysAnnouncement`、`SysAnnouncementRead`、`SysPolicyConfig`（表 `sys_firewall_config`）、`SysOrnament`、`SysUserOrnament`、`SysAvatarFrame`、`SysWallpaper`、`SysWechatUser`、`SysErrorLog`、`SysFeedback`、`SysAppId`（表 `app_id`）、`SysAppKey` 等 | 无（纯实体契约，无 Controller） |
| 通用服务实体（19 类） | `SysDict`、`SysDictItem`、`SysDictItemProperty`、`SysCity`、`SysBankBins`、`SysFileSystem`、`SysFileSystemGroup`、`SysFileSystemPart`、`SysFileSystemSetting`、`SysMessage`、`SysMessageHistory`、`SysSetting`、`SysSettingGroup`、`SysSettingHistory`、`SysRequestTraceRaw`、`SysRequestTraceBehavior`、`SysRequestStatistics`、`SysLog`、`SysHoliday` | 无 |
| 项目与消息触达实体（8 类） | `SysProject`、`SysProjectDefault`、`SysDevopsProject`、`SysEmailTemplate`、`SysEmailLog`、`SysSmsTemplate`、`SysSmsLog`、`SysSecret` | 无 |
| 设备接入实体（6 类） | `SysDevice`、`SysDeviceChannel`、`SysDeviceOrg`、`SysDeviceCameraRecord`、`SysDeviceCardEvent`、`SysDeviceMessageEvent` | 无 |
| 策略/日志传输结构（无 `@TableName`） | `SysRateLimitRule`、`SysIpBlackwhite`、`SysAccountBlackwhite`、`SysUserLog` | 无 |
| 建表与初始化数据脚本 | `V1.0__init_all_api_common_entity.sql`（22 张表）、`V1.0__initdata_all_api_common_entity.sql`（暂无数据） | 无 |

## 4. Bean 能力矩阵

本模块**不注册任何 Spring Bean**：源码中无 `@Configuration`、`@Bean`、`@Component`、`@Service`，`src/main/resources` 下无 `META-INF` 装配文件。实体类由宿主侧的 MyBatis-Plus 按注解映射（Mapper 扫描、`SqlSessionFactory` 等由宿主与 `spring-support-mybatis-starter` 提供），不走 Bean 装配，因此也没有装配条件与覆盖语义。

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| 无 | — | — | — | 纯实体 jar；ORM 装配能力见 `spring-support-mybatis-starter` |

## 5. 完整配置

本模块**没有任何配置项**：无 `@ConfigurationProperties` 类，`src/main/resources` 下没有 `application*.yml`，因此没有端口、数据源、中间件等配置。数据源、MyBatis-Plus、接口文档等运行参数全部由宿主应用提供（见 `spring-support-mybatis-starter`、`spring-support-swagger-starter`）。本模块仅携带两个 SQL 资源：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| （无） | — | — | 无 `@ConfigurationProperties`、无 `application*.yml`、无端口 |
| `db/init/V1.0__init_all_api_common_entity.sql` | SQL 资源 | 22 条 `CREATE TABLE IF NOT EXISTS` | 表结构初始化；MySQL 8 / H2 MySQL 模式通用子集，可重复执行；列定义由实体注解生成 |
| `db/init/V1.0__initdata_all_api_common_entity.sql` | SQL 资源 | 空脚本 | 预留初始化数据通道，当前无数据 |

## 6. 使用方式

Maven 坐标（版本由父 POM `spring-api-support-common-parent` 管理，当前 `4.0.0.51`）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-entity-starter</artifactId>
</dependency>
```

接入步骤：

1. 宿主应用加入上述依赖（`spring-api-support-common-system-starter`、`spring-api-support-common-service-starter` 已传递引入，无需重复声明）。
2. 提供关系型数据库：MySQL 8 或 H2 MySQL 模式；建表脚本方言为两者通用子集。本模块不依赖 Redis、MQ 等任何中间件。
3. 由宿主的数据库初始化机制执行 `db/init/V1.0__init_all_api_common_entity.sql` 建表（全部为 `CREATE TABLE IF NOT EXISTS`，可重复执行）；该脚本覆盖本模块 22 张表，其余实体表（如 `sys_user`、`sys_role`、`sys_dict`）的 DDL 由兄弟模块脚本提供（`common-system-starter` 的 `V1.5__init_all_api_common_system.sql`、`common-service-starter` 的 `V1.0__init_all_api_common_service.sql`）。
4. 宿主启用 MyBatis-Plus 的 Mapper 扫描后，业务代码即可直接使用本模块实体进行 CRUD。

实体约定示例（均来自真实代码 `SysUser`）：

```java
// 类：@TableName(value = "sys_user") + @Schema(description = "用户表") + @Data
// 主键：@TableId(value = "sys_user_id", type = IdType.AUTO)
// 字段：@TableField(value = "sys_user_username") + jakarta validation（@NotEmpty(groups = {AddGroup.class}) 等）
// 逻辑删除：@TableLogic(value = "0", delval = "sys_user_id")，墓碑行取本行主键
// 公共字段：继承 com.chua.starter.mybatis.pojo.SysBase，
//          create_by/create_time（INSERT 填充）、update_by/update_time（UPDATE 填充）
```

## 7. 使用场景

适用：

- spring-support-api 体系内的宿主应用，需要与 `common-system-starter`、`common-service-starter` 等兄弟模块共享同一套表结构契约。
- 需要统一实体风格（`sys_user_id`、`sys_user_username` 式命名）、Swagger 文档注解与 `AddGroup`/`UpdateGroup` 校验分组的团队。

不适用：

- 非 spring-support-api 体系的项目单独复用：实体强绑定 `SysBase` 基类与全模块统一命名规范，剥离成本高。
- 需要业务规则、事务编排、接口实现的场景：本模块只有实体，没有任何业务代码。

与相邻模块取舍：

- 要「表 ↔ 实体」映射与建表 SQL → 用本模块；要业务服务实现 → 用 `common-service-starter` 等兄弟模块。
- 实体字段变更必须同步修改对应的建表脚本（本模块脚本覆盖的 22 张表改 `db/init`，其余表改所属兄弟模块的脚本），避免出现「实体有列、库里无列」。

## 8. 扩展点

- 新增实体：按业务域放入 `system` / `service` / `project` / `device` 包；继承 `com.chua.starter.mybatis.pojo.SysBase`；类上加 `@TableName` + `@Schema`，主键用 `@TableId(type = IdType.AUTO)`，字段用 `@TableField`，删除标记用 `@TableLogic`（参考 `SysUser.sysUserDelete` 的墓碑行写法），并同步更新建表脚本。
- 校验分组：复用 `com.chua.common.support.base.validator.group` 下的 `AddGroup` / `UpdateGroup` / `IgnoreGroup`（来自 `utils-support-common-starter`）。
- 内嵌常量类/枚举：部分实体以内嵌静态常量类约束取值，如 `SysFileSystem.Status`、`SysFileSystemPart.Status`、`SysFileSystemGroup.Status` / `SysFileSystemGroup.DefaultGroupType`；`SysUserThirdParty.Type` 是内嵌枚举。`SysMessage` 的消息类型/级别/渠道是字符串字段，取值靠 `@Schema` 说明约束（如 `system` / `notice`、`low` / `urgent`、`PLATFORM` / `EMAIL` / `SMS`），不提供内嵌枚举。
- 无 SPI、无预留扩展接口：本模块不定义任何接口或抽象扩展点；扩展方式就是「新增实体类 + 同步建表 SQL」。

## 9. 常见问题

- 为什么这个 starter 里没有 Controller、Service，也没有 `application.yml`？——它是纯实体契约模块，只提供「表 ↔ 实体」映射和建表脚本；接口、编排、运行配置都在上层模块与宿主应用。
- 新加了实体字段，数据库里为什么没有这一列？——建表脚本与实体注解需同步维护（脚本注释明确「列定义由实体注解生成」）；注意 `V1.0__init_all_api_common_entity.sql` 只覆盖 22 张表，其余表的 DDL 在兄弟模块脚本里，改实体后必须改对应脚本并重放初始化。
- `SysRateLimitRule`、`SysIpBlackwhite`、`SysAccountBlackwhite` 为什么没有 `@TableName`？——它们不再是数据库实体：对应能力已并入统一策略配置表 `sys_firewall_config`（如 `type='RATE_LIMIT'`、`type='IP'`），这些类仅作为策略接口的传输结构，由 `com.chua.starter.system.support.PolicyConfigConverter` 与统一表行互转。
- 删除数据是物理删除吗？——带 `@TableLogic` 的实体（如 `SysUser`）为逻辑删除：未删除标记为 `0`，删除后该列写入本行主键（墓碑行），保证墓碑行之间不互相冲突；未标注 `@TableLogic` 的实体由各自业务决定删除语义。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无任何配置项与装配开关：无 `@ConfigurationProperties`、无 `application*.yml`、无自动配置类（纯实体 jar，见 §5） |
| HTTP 端点 | 不支持 | 无 Controller、无 Bean 注册（Bean 矩阵见 §4：仅“无”一行） |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3）；实体仅消费 utils 校验分组与 mybatis 基类契约 |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无） | 无 `@ConfigurationProperties`、无自动配置类、无 yml | 纯依赖 jar：宿主引入即得实体类；建表脚本由宿主初始化机制按需执行（见 §5/§6） |

## HTTP 端点

| 控制器 | 路径 |
|---|---|
| （无） | 无自有控制器 |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["entity"]
  CUR --> DOWN0["message"]
  CUR --> DOWN1["service"]
  CUR --> DOWN2["system"]
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：`spring-api-support-common-message-starter`、`spring-api-support-common-service-starter`、`spring-api-support-common-system-starter`
- **外部基础 starter（编译期）**：`spring-support-mybatis-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

