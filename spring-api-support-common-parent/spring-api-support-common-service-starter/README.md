# spring-api-support-common-service-starter

平台级通用服务 starter：提供系统设置/配置中心（含配置热更新）、数据字典、文件上传与分片文件系统、操作日志、节假日、行政区划、银行卡 BIN、天气、SPI 选项查询等基础能力。在 `spring-support-api-starter` 体系中属于**基础层（通用服务层）**：上承 `spring-support-parent` 公共层，下供 `common-system`、`common-video`/`video`、`monitor`、`system` 等上层 starter 复用；本模块只做「通用服务 + 装配」，不实现具体业务域规则。

## 1. 架构图

```mermaid
flowchart TB
    APP["宿主应用<br/>common-system / signin / video / achievement ..."]

    subgraph MOD["spring-api-support-common-service-starter"]
        CONF["configuration<br/>ServiceConfiguration / CommonServiceSchemaInitializer"]
        PROPS["properties<br/>FileSystemProperties / SysFileUploadProperties"]
        CTRL["controller ×13<br/>/v2/setting /v2/dict /v2/file /v2/log /v1/option ..."]
        SVC["service + impl ×15<br/>SysSettingService / SysFileSystemService / SimpleSysUserService ..."]
        HR["hotreload + event<br/>@HotReloadConfig / Aspect / Service / Reader / EventBridge"]
        TASK["task / job / server / storage<br/>合并任务 / FileHttpServer / SysLocalFileStorage"]
        MAPPER["mapper ×17<br/>MyBatis-Plus"]
        CONF --> PROPS
        CONF --> CTRL
        CTRL --> SVC
        CTRL --> HR
        SVC --> MAPPER
        SVC --> TASK
        HR --> SVC
    end

    subgraph DEPS["依赖的 spring-support-* / utils-* 模块"]
        ENT["spring-api-support-common-entity-starter<br/>实体 + 表结构"]
        CFG["spring-api-support-common-configuration-starter<br/>配置定义"]
        COMMON["spring-support-common-starter<br/>ApiProperties / 缓存常量 / FileStorage / JdkHttpServer / SPI"]
        OAUTH["spring-support-oauth-client-starter<br/>@Permission / @TokenForIgnore"]
        REDIS["spring-support-redis-starter"]
        DS["spring-support-datasource-starter<br/>provided"]
        SEARCH["spring-support-datasearch-starter<br/>天气/定位/台风"]
        FSOPT["spring-support-filesystem-starter<br/>optional"]
        SOCK["spring-support-socket-io-starter<br/>optional"]
        JOBOPT["spring-support-job-starter<br/>optional"]
        SSH["utils-support-ssh-starter"]
    end

    APP -->|引入即装配| CONF
    MAPPER --> ENT
    CONF --> CFG
    SVC --> COMMON
    CTRL --> OAUTH
    HR --> REDIS
    SVC --> DS
    CTRL --> SEARCH
    TASK --> FSOPT
    TASK --> SOCK
    TASK --> JOBOPT
    TASK --> SSH
```

## 2. 核心流程图

以最能代表本模块的「启动装配 + 存量库自愈」流程为例：

```mermaid
flowchart TD
    A["宿主 Spring Boot 启动"] --> B["AutoConfiguration.imports<br/>加载 ServiceConfiguration"]
    B --> C["@MapperScan(com.chua.starter.service.mapper)<br/>注册 17 个 MyBatis-Plus Mapper"]
    B --> D["@ComponentScan(com.chua.starter.service)<br/>装配 Controller / Service / 热更新 / 文件组件"]
    B --> E["@EnableConfigurationProperties<br/>FileSystemProperties / SysFileUploadProperties / ApiProperties"]
    C --> F["CommonServiceSchemaInitializer<br/>ApplicationRunner · HIGHEST_PRECEDENCE"]
    D --> F
    E --> F
    F --> G{"检查 sys_log / sys_setting<br/>存量库是否缺列"}
    G -->|"缺列：sys_log_system / sys_log_ua /<br/>sys_log_fingerprint / sys_setting_default_value"| H["ALTER TABLE 补列<br/>单列失败仅告警不阻断"]
    G -->|结构完整| I["放行后续 ApplicationRunner"]
    H --> I
    I --> J["服务就绪<br/>FileHttpServer 按库内设置延迟启停（默认端口 8888）"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 系统设置/配置中心 | `SysSettingController`、`SysSettingServiceImpl` | `/v2/setting/page`、`/save`、`/update`、`/updateBatch`、`/delete`、`/list`、`/export`、`/import`、`/decrypt`；匿名：`GET /v2/setting/default`、`GET /v2/setting/sso/providers` |
| 设置分组 | `SysSettingGroupController`、`SysSettingGroupServiceImpl` | `GET /v2/setting/group/list`、`POST /saveOrUpdate`、`POST /batchUpdate` |
| 设置历史与回滚 | `SysSettingHistoryService`、`SysSettingHistoryServiceImpl` | `/v2/setting/history/page`、`/history/batch`、`/history/rollback/batch`、`/history/rollback/single` |
| 配置热更新 | `@HotReloadConfig`、`HotReloadConfigAspect`、`HotReloadConfigService`、`HotReloadConfigReader`、`HotReloadConfigEventBridge` | 无独立端点；经 `/v2/setting` 保存 `hot_reload` 分组后即时生效 |
| 数据字典 | `SysDictController`、`SysDictItemController`、`SysDictItemPropertyController` | `/v2/dict/page`、`/list`、`/save`、`/update`、`/delete`、`/update-sort`、`/cache/refresh`；`/v2/dict/item/**`；`/v2/dict/item/property/saveOrUpdate` |
| 行政区划 | `SysCityController`、`SysCityServiceImpl` | `GET /v2/city/children`、`GET /v2/city/childrenAll` |
| 银行卡 BIN | `SysBankBinsController`、`SysBankBinsServiceImpl` | `GET /v2/bank/bin`、`GET /v2/bank/all` |
| 节假日 | `SysHolidayController`、`SysHolidayServiceImpl` | `GET /v2/holiday/sync`、`GET /v2/holiday/get` |
| 操作日志 | `SysLogController`、`SysLogServiceImpl` | `GET /v2/log/page`、`GET /v2/log/export` |
| 本地小文件上传/回显 | `SysFileUploadController`、`SysLocalFileStorage` | `PUT\|POST /v2/file/upload`；匿名 `GET /v2/file/view/{bucket}/{fileName}` |
| 分片文件系统 | `SysFileSystemController`、`SysFileSystemServiceImpl`、`SysFileSystemMergeTaskRegistration`、`FileStorageSupport` | `PUT /v2/file/upload`、`POST /instant-check`、`/task/create`、`/task/upload`、`GET /task/info/{taskId}`、`/task/resume`、`POST /merge/{fileId}`、`DELETE /{fileId}`、`GET /stats`、`/list`、`/group/**` |
| 文件系统设置 | `SysFileSystemSettingServiceImpl` | `GET/PUT /v2/file/setting` |
| 内嵌文件下载服务 | `FileHttpServer`（JDK HttpServer + 虚拟线程） | 管理：`POST /v2/file/server/start`、`/server/stop`、`GET /server/status`、`/server/check-port`；服务本体：`GET /file/{id}`、`GET /raw/**`、`GET /health` |
| 天气查询 | `WeatherController`（wttr.in，本地缓存 10 分钟） | `GET /v1/weather/address`、`GET /v1/weather/city` |
| SPI 选项查询 | `SpiOptionController` | `GET /v1/option/objects/get`、`/v1/option/get`、`/v1/option/list` |
| 三方登录回调安全 | `SystemCallbackPolicy`（工具类） | 供 `/v2/third/login/**` 链路做开放重定向校验 |
| SSH 协议客户端 | `ProtocolClientSupport`（工具类） | 供宿主创建/销毁 `SshClient` |
| 用户 TOTP 契约 | `SimpleSysUserService`（接口，宿主实现） | `bind` / `unbind` / `status` / `generate` / `verify` / `generateUri` |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `ServiceConfiguration` | `@AutoConfiguration` | `AutoConfiguration.imports` 无条件注册 | 可用 `spring.autoconfigure.exclude` 排除 | 模块装配总入口 |
| `CommonServiceSchemaInitializer` | `@Component`，`ApplicationRunner`，最高优先级 | 组件扫描，无条件 | 可同类型覆盖 | 存量库补列自愈，先于其它 Runner 执行 |
| `SysLocalFileStorage` | `@Component` | 无条件 | 可同类型覆盖 | 本地磁盘存储，服务端生成文件名防穿越/覆盖 |
| `FileStorageSupport` | `@Component` | 无条件 | 可同类型覆盖 | 按 `sys_file_system_setting` 动态构造 `FileStorage` |
| `SysFileSystemMergeTaskRegistration` | `@Component` | 无条件 | 可同类型覆盖 | 分片合并线程池，核心数取 `plugin.filesystem.merge-task-pool-size` |
| `HotReloadConfigService` | `@Service` | 无条件 | 可同类型覆盖 | `hot_reload` 配置的 Redis `@Cacheable` 读取与 `@CacheEvict` 失效 |
| `HotReloadConfigAspect` | `@Aspect`、`@Component`、`@Order(-50)` | 无条件（aspectjweaver 已随 pom 引入） | 可同类型覆盖 | 拦截 `@HotReloadConfig` 方法并按返回类型转换配置值 |
| `HotReloadConfigReader` | `@Component` | 无条件 | 可同类型覆盖 | 业务侧读取 `policy.*` 热配置的默认入口 |
| `HotReloadConfigEventBridge` | `@Component` | 无条件 | 可同类型覆盖 | 监听 `HotReloadChangedEvent`，事务提交后清缓存 |
| `FileSystemCleanJobHandler` | `@Component("fileSystemCleanJobHandler")` | `@ConditionalOnClass(name="com.chua.starter.job.support.handler.JobHandler")` | 可覆盖 | 清理任务桩，宿主接入 job 调度后可替换 |
| `SpiOptionController` | `@RestController` | `@ConditionalOnProperty(prefix="plugin.optional", name="enable", havingValue="true", matchIfMissing=true)` | 可覆盖 | SPI 选项查询（缓存到 Redis） |
| 其余 12 个 Controller | `@RestController` | 组件扫描，无条件 | 可 `@Primary`/同类型覆盖 | 各能力域 HTTP 入口 |
| 其余 14 个 Service | `@Service` | 组件扫描，无条件 | 可 `@Primary`/同类型覆盖 | 业务实现（接口在 `com.chua.starter.service`） |
| 17 个 Mapper | `@MapperScan("com.chua.starter.service.mapper")` 注册 | 随自动配置扫描 | 一般不覆盖 | `sys_*` 表数据访问 |
| `FileSystemProperties` / `SysFileUploadProperties` / `ApiProperties` | `@ConfigurationProperties` | 由 `ServiceConfiguration` 的 `@EnableConfigurationProperties` 注册 | 可覆盖绑定值 | 配置绑定（见第 5 节） |

另：`SysFileSystemCleanTask` 提供 `@Scheduled` 清理逻辑（每天 4:00 清过期文件、4:30 清失败任务、5:00 处理待合并超时任务）与手动入口 `manualCleanExpiredFiles(days)`，但该类当前未标注 `@Component`，默认不参与调度，需宿主自行注册启用。

## 5. 完整配置

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.filesystem.merge-task-pool-size` | int | `10` | 分片合并线程池核心线程数 |
| `plugin.filesystem.temp-path` | String | `./temp/filesystem` | 分片上传临时目录 |
| `plugin.filesystem.upload.root-path` | String | `./oss/system` | 本地上传根目录（桶目录的父目录） |
| `plugin.filesystem.upload.max-size-mb` | long | `10` | 单文件大小上限（MB），超限拒绝 |
| `plugin.filesystem.upload.allowed-extensions` | List&lt;String&gt; | `jpg,jpeg,png,gif,bmp,webp` | 扩展名白名单（仅图片），非白名单一律拒绝 |
| `plugin.optional.enable` | boolean | `true` | 是否装配 `SpiOptionController`（`/v1/option/**`） |
| `plugin.api.*` | `ApiProperties` | 见 `ApiProperties` | API 统一配置；本模块读取 `plugin.api.spi.mapping` 作为 SPI 类型别名映射 |
| `sys_file_system_setting.sys_file_system_setting_http_server_port` | DB 配置 | `8888` | 内嵌 `FileHttpServer` 监听端口，存于 `sys_file_system_setting` 表（`SysFileSystemSetting.getDefaultSetting()`），非 yml |

> 说明：本模块 `src/main/resources` 下**没有 application\*.yml**，不声明服务端口、数据源、Redis 等连接配置；这些一律以宿主应用的配置为准。上表前 7 行来自 `@ConfigurationProperties` 代码默认值，末行来自实体默认值。

## 6. 使用方式

Maven 坐标（版本经父 POM `spring-api-support-common-parent` 管理）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-service-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

接入步骤：

1. 引入依赖，宿主应用自动装配（无需额外 `@ComponentScan`）。
2. 准备关系型数据库（MySQL/H2）：建表与种子脚本位于本模块 `src/main/resources/db/init`——`V1.2__init_all_api_common_service.sql`（并入原 V1.0）创建 19 张表（`sys_dict`、`sys_dict_item`、`sys_dict_item_property`、`sys_setting`、`sys_setting_group`、`sys_setting_history`、`sys_log`、`sys_holiday`、`sys_city`、`sys_bank_bins`、`sys_file_system`、`sys_file_system_part`、`sys_file_system_group`、`sys_file_system_setting`、`sys_request_trace_raw`、`sys_request_trace_behavior`、`sys_request_statistics`、`sys_limit_configuration`、`sys_limit_record`），`V1.2__initdata_all_api_common_service.sql`（并入原 V1.0 initdata 与原 `V1.1__initdata_smtp_sms_account.sql`——smtp/sms 旧凭据行停用并补 `accountId` 行）幂等写入字典种子（厂家、模板类型等）；存量库由 `CommonServiceSchemaInitializer` 自动补列。
3. 配置数据源与 Redis：热更新配置（`sys:hot-reload:config`）、设置下发（`/v2/setting/default`）、SPI 选项等缓存均走 Redis CacheManager。
4. 认证：接口普遍依赖 `spring-support-oauth-client-starter` 的登录态与 `@Permission` 注解；`GET /v2/setting/default`、`GET /v2/setting/sso/providers`、`GET /v2/file/view/{bucket}/{fileName}` 已通过 `@TokenForIgnore` 匿名放行。
5. 可选集成：引入 `spring-support-filesystem-starter`、`spring-support-socket-io-starter`、`spring-support-job-starter` 分别启用对应能力；天气接口依赖外网 `wttr.in`（超时/离线返回降级数据）。
6. 中间件清单：关系型数据库（必需）、Redis（必需）、可选 Socket.IO、可选任务调度、外网 HTTP（天气）。

## 7. 使用场景

**适用**

- 需要统一配置中心 + 运行期热更新能力的宿主服务；
- 需要字典、区划、银行卡 BIN、节假日、操作日志等平台通用能力的管理端/业务端；
- 需要文件分片上传、秒传、断点续传、分组管理与内嵌下载服务的文件场景；
- 需要向前端下发品牌/登录方式/文件服务器地址等「用户参数」的登录页与门户。

**不适用**

- 无数据源或无 Redis 的极简服务（表自愈与各类缓存会失效）；
- 需要完整用户/角色/租户管理时，应使用 `spring-api-support-common-system-starter`（本模块只提供 `SimpleSysUserService` 契约，不含用户管理实现）。

**与相邻模块取舍**

- `spring-api-support-common-entity-starter`：只给实体与表结构；需要服务与接口时引本模块。
- `spring-api-support-common-configuration-starter`：只给配置项定义；本模块在其上提供运行期 CRUD、历史回滚与热更新。
- `spring-support-account-starter`：邮件/短信等凭据已收口到账号管理（V1.1 起 `smtp`/`sms` 分组只存 `accountId`），本模块通过 `MailDeliveryCapability`/`SmsDeliveryCapability` 探测能力，不反向依赖账号模块。

## 8. 扩展点

- `@HotReloadConfig`：标注任意业务方法即可接入热更新配置，方法体只写兜底默认值，实际值由 `HotReloadConfigAspect` 从 `hot_reload` 分组读取并按返回类型转换（支持 String/基本类型/List/Map/JSON 对象）。
- `HotReloadRuntimeConsumer`：实现该接口并注册为 Bean，按 `consumerId()` 精准接收 `HotReloadChangedEvent`，用于限流参数、名单规则等运行期组件的即时联动。
- `MailDeliveryCapability` / `SmsDeliveryCapability`：结论型 SPI，缺省 `NONE`（返回 `false`）；引入账号模块的宿主（system）提供真实实现，供登录页探测邮件/短信能力。
- `FileStorage` 多存储类型：经 `FileStorageSupport` 按 `sys_file_system_setting` 动态创建本地或对象存储客户端，对接 common 层 storage SPI；本地类型无需密钥，远端类型校验 `accessKeyId/accessKeySecret`。
- `FileSystemCleanJobHandler`：`@ConditionalOnClass(JobHandler)` 的清理任务桩，宿主接入 job 调度体系后可替换为真实实现。
- SPI 选项别名：`plugin.api.spi.mapping` 支持把前端传入的别名映射到 SPI 类型名，供 `/v1/option/**` 查询实现列表。

## 9. 常见问题

1. **修改 `hot_reload` 配置后为什么不生效？** 必须走 `/v2/setting` 的保存链路（`SysSettingService.saveHotReload`）才会发布 `HotReloadChangedEvent` 并清理 `sys:hot-reload:config` 缓存；直接改库不会触发失效。配置行还需 `sys_setting_status=1`；读取侧 `unless="#result == null"` 不缓存 null，配置缺失时返回方法默认值。
2. **存量库启动报 `Column "sys_log_ua" not found`？** `CommonServiceSchemaInitializer` 会自动为 `sys_log`/`sys_setting` 补齐缺失列；若仍失败，检查数据库账号是否有 `ALTER TABLE` 权限——自愈失败只记录告警不阻断启动，但相关接口会 500。
3. **内嵌文件服务器端口被占用？** 端口来自 `sys_file_system_setting`（默认 `8888`），可先调 `GET /v2/file/server/check-port?port=xxx` 预检，必要时 `POST /v2/file/server/stop` 后改端口再启动。
4. **上传接口提示「仅支持图片文件」或「不支持的文件类型」？** `/v2/file/upload` 只放行 `image/*` 且扩展名必须在 `plugin.filesystem.upload.allowed-extensions` 白名单内，单文件不超过 `plugin.filesystem.upload.max-size-mb`；这是防止存储并回显可执行内容的安全约束，如需放开请同步评估风险。
