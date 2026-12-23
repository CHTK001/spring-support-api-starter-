# spring-api-support-common-service-starter

平台级通用服务 starter：提供系统设置/配置中心（含配置热更新）、数据字典、文件上传与分片文件系统、操作日志、节假日、行政区划、银行卡 BIN、天气、SPI 选项查询等基础能力。在 `spring-support-api-starter` 体系中属于**基础层（通用服务层）**：上承 `spring-support-parent` 公共层，下供 `common-system`、`monitor`、`system` 等上层 starter 复用；本模块只做「通用服务 + 装配」，不实现具体业务域规则。

## 1. 架构图

```mermaid
flowchart TB
    APP["宿主应用<br/>common-system / signin / video ..."]

    subgraph MOD["spring-api-support-common-service-starter"]
        CONF["装配入口（根包 com.chua.starter.service）<br/>ServiceConfiguration / CommonServiceSchemaInitializer"]
        PROPS["properties<br/>FileSystemProperties / SysFileUploadProperties"]
        CTRL["controller ×13<br/>/v2/setting /v2/dict /v2/file /v2/log /v1/option ..."]
        SVC["service + impl ×15<br/>SysSettingService / SysFileSystemService / SimpleSysUserService ..."]
        HR["hotreload + event<br/>@HotReloadConfig / Aspect / Service / Reader / EventBridge"]
        TASK["task / server / storage<br/>合并任务 / FileHttpServer / SysLocalFileStorage"]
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
        OAUTH["spring-support-oauth-starter<br/>@Permission / @TokenForIgnore"]
        REDIS["spring-support-redis-starter"]
        DS["spring-support-datasource-starter<br/>provided"]
        SEARCH["spring-support-datasearch-starter<br/>天气/定位/台风"]
        FSOPT["spring-support-filesystem-starter<br/>optional"]
        SOCK["spring-support-socket-io-starter<br/>optional"]
        IPR["utils-support-ip2region-starter<br/>IP 归属地默认实现"]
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
    SVC --> IPR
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
| Socket 实例注册与存活地址聚合 | `SocketInstanceRegistrar`、`SocketAddressUtils` | 无独立端点；启动注册/停机摘除，`/v2/setting` 下发 `SocketUrl` 时按存活实例聚合（详见第 9 节） |
| 设置分组 | `SysSettingGroupController`、`SysSettingGroupServiceImpl` | `GET /v2/setting/group/list`、`POST /saveOrUpdate`、`POST /batchUpdate` |
| 设置历史与回滚 | `SysSettingHistoryService`、`SysSettingHistoryServiceImpl` | `/v2/setting/history/page`、`/history/batch`、`/history/rollback/batch`、`/history/rollback/single` |
| 配置热更新 | `@HotReloadConfig`、`HotReloadConfigAspect`、`HotReloadConfigService`、`HotReloadConfigReader`、`HotReloadConfigEventBridge` | 无独立端点；经 `/v2/setting` 保存 `hot_reload` 分组后即时生效 |
| 数据字典 | `SysDictController`、`SysDictItemController`、`SysDictItemPropertyController` | `/v2/dict/page`、`/list`、`/save`、`/update`、`/delete`、`/update-sort`、`/cache/refresh`；`/v2/dict/item/**`；`/v2/dict/item/property/saveOrUpdate` |
| 行政区划 | `SysCityController`、`SysCityServiceImpl` | `GET /v2/city/children`、`GET /v2/city/childrenAll` |
| 银行卡 BIN | `SysBankBinsController`、`SysBankBinsServiceImpl` | `GET /v2/bank/bin`、`GET /v2/bank/all` |
| 节假日 | `SysHolidayController`、`SysHolidayServiceImpl` | `GET /v2/holiday-manage/sync`（公共查询 `/v2/holiday/get` 由 datasearch 提供） |
| 操作日志 | `SysLogController`、`SysLogServiceImpl` | `GET /v2/log/page`、`GET /v2/log/export` |
| 本地小文件上传/回显 | `SysFileUploadController`、`SysLocalFileStorage` | `PUT\|POST /v2/file/upload`；匿名 `GET /v2/file/view/{bucket}/{fileName}` |
| 分片文件系统 | `SysFileSystemController`、`SysFileSystemServiceImpl`、`SysFileSystemMergeTaskRegistration`、`FileStorageSupport` | `PUT /v2/file/upload`、`POST /instant-check`、`/task/create`、`/task/upload`、`GET /task/info/{taskId}`、`/task/resume`、`POST /merge/{fileId}`、`DELETE /{fileId}`、`GET /stats`、`/list`、`/group/**` |
| 文件系统设置 | `SysFileSystemSettingServiceImpl` | `GET/PUT /v2/file/setting` |
| 内嵌文件下载服务 | `FileHttpServer`（JDK HttpServer + 虚拟线程） | 管理：`POST /v2/file/server/start`、`/server/stop`、`GET /server/status`、`/server/check-port`；服务本体：`GET /file/{id}`、`GET /raw/**`、`GET /health` |
| 天气查询 | `WeatherController`（wttr.in，本地缓存 10 分钟） | `GET /v1/weather/address`、`GET /v1/weather/city` |
| SPI 选项查询 | `SpiOptionController` | `GET /v1/option/objects/get`、`/v1/option/get`、`/v1/option/list` |
| 三方登录回调安全 | `SystemCallbackPolicy`（工具类） | 供 `/v2/third/login/**` 链路做开放重定向校验 |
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
2. 准备关系型数据库（MySQL/H2）：建表与种子脚本位于本模块 `src/main/resources/db/init`——`V1.0__init_all_api_common_service.sql`（并入原 V1.0）创建 19 张表（`sys_dict`、`sys_dict_item`、`sys_dict_item_property`、`sys_setting`、`sys_setting_group`、`sys_setting_history`、`sys_log`、`sys_holiday`、`sys_city`、`sys_bank_bins`、`sys_file_system`、`sys_file_system_part`、`sys_file_system_group`、`sys_file_system_setting`、`sys_request_trace_raw`、`sys_request_trace_behavior`、`sys_request_statistics`、`sys_limit_configuration`、`sys_limit_record`），`V1.0__initdata_all_api_common_service.sql`（并入原 V1.0 initdata 与原 `V1.1__initdata_smtp_sms_account.sql`——smtp/sms 旧凭据行停用并补 `accountId` 行）幂等写入字典种子（厂家、模板类型等）；存量库由 `CommonServiceSchemaInitializer` 自动补列。
3. 配置数据源与 Redis：热更新配置（`sys:hot-reload:config`）、设置下发（`/v2/setting/default`）、SPI 选项等缓存均走 Redis CacheManager。
4. 认证：接口普遍依赖 `spring-support-oauth-starter` 的登录态与 `@Permission` 注解；`GET /v2/setting/default`、`GET /v2/setting/sso/providers`、`GET /v2/file/view/{bucket}/{fileName}` 已通过 `@TokenForIgnore` 匿名放行。
5. 可选集成：引入 `spring-support-filesystem-starter`、`spring-support-socket-io-starter` 分别启用对应能力；天气接口依赖外网 `wttr.in`（超时/离线返回降级数据）。IP 归属地由 `spring-support-ip-starter` 提供，内置 `ip2region.xdb` 离线库与 `utils-support-ip2region-starter` 解析器，开箱即用（`plugin.ip.enable=true`）；换用 `geoip2`（mmdb）时由宿主自行引入 `utils-support-geoip2-starter` 并设 `plugin.ip.ip-type=geoip2`。
6. 中间件清单：关系型数据库（必需）、Redis（必需）、可选 Socket.IO、外网 HTTP（天气）。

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
- `spring-api-support-common-account-starter`：邮件/短信等凭据已收口到账号管理（V1.1 起 `smtp`/`sms` 分组只存 `accountId`），本模块通过 `MailDeliveryCapability`/`SmsDeliveryCapability` 探测能力，不反向依赖账号模块。

## 8. 扩展点

- `@HotReloadConfig`：标注任意业务方法即可接入热更新配置，方法体只写兜底默认值，实际值由 `HotReloadConfigAspect` 从 `hot_reload` 分组读取并按返回类型转换（支持 String/基本类型/List/Map/JSON 对象）。
- `HotReloadRuntimeConsumer`：实现该接口并注册为 Bean，按 `consumerId()` 精准接收 `HotReloadChangedEvent`，用于限流参数、名单规则等运行期组件的即时联动。
- `MailDeliveryCapability` / `SmsDeliveryCapability`：结论型 SPI，缺省 `NONE`（返回 `false`）；引入账号模块的宿主（system）提供真实实现，供登录页探测邮件/短信能力。
- `FileStorage` 多存储类型：经 `FileStorageSupport` 按 `sys_file_system_setting` 动态创建本地或对象存储客户端，对接 common 层 storage SPI；本地类型无需密钥，远端类型校验 `accessKeyId/accessKeySecret`。
- SPI 选项别名：`plugin.api.spi.mapping` 支持把前端传入的别名映射到 SPI 类型名，供 `/v1/option/**` 查询实现列表。

## 9. Socket 实例注册（服务发现 Discovery）

开启 Socket（`plugin.socket.enable=true`）的实例启动时把自身对外地址注册进服务发现，停机时摘除；`/v2/setting` 下发 `SocketUrl` 时按「当前存活实例」聚合，多实例部署不再依赖数据库里的单个固定值（无存活实例时回落数据库兜底值）。

### 9.1 注册 key 与元数据

| 项 | 值 | 说明 |
|---|---|---|
| 服务路径 key | `/socket/instance` | 常量 `SocketInstanceRegistrar.SOCKET_SERVICE_PATH`，注册与存活查询共用 |
| Redis 存储键 | `discovery:/socket/instance`，记录键 `host:port` | Redisson `RMapCache`，带 90 秒 TTL，靠心跳续期 |
| 集群前缀 | 默认无 | 若服务发现实现启用集群隔离，存储 key 为 `/{cluster}/socket/instance`（本模块默认与 Redis 实现均不加前缀） |
| 实例 id | 应用 UUID（`Project.calcApplicationUuid()`） | 实例生命周期内稳定 |
| 实例 serverId | `md5(svcHost + svcPort)` | 地址指纹；聚合查询按它幂等去重、反注册按它匹配，缺失会被读取路径丢弃 |
| 元数据 `svcUrl` | 完整 origin（解析优先级见 9.3） | 聚合端优先使用 |
| 元数据 `svcHost` / `svcPort` | 对外发布主机 / 端口 | `svcUrl` 缺失时按 `http://svcHost:svcPort` 回退拼接 |
| 心跳续期 | 每 30 秒（`HEARTBEAT_INTERVAL_SECONDS`） | 先摘除再重注册：重置 TTL，也避免本地缓存反复追加；停机先停心跳再摘除 |

### 9.2 存活聚合与回落

- `/v2/setting` 返回前，`SocketUrl` 被替换为当前存活实例地址集合（`SocketInstanceRegistrar.resolveAliveSocketUrls()`）；
- 聚合优先取元数据 `svcUrl`，缺失时按 `http://svcHost:svcPort` 拼接；
- 服务发现中无存活实例（单机、`plugin.discovery.enable=false` 或实例全部下线）时，保留数据库 `SocketUrl` 兜底值——实例启动时由 `syncSocketConfig()` 按同一地址口径写入，停机只摘除自身、不覆盖他人。

### 9.3 对外地址解析与多 IP 机器配置

注册与写库兜底共用 `SocketAddressUtils`，对外地址解析优先级从高到低：

| 优先级 | 来源 | 说明 |
|---|---|---|
| 1 | `plugin.socket.public-url` | 完整 origin；HTTPS 反向代理 / NAT 场景直接给完整地址 |
| 2 | `plugin.socket.publish-host` + `plugin.socket.publish-port` | 显式指定对外 IP / 端口；`publish-port` ≤0 时沿用 `plugin.socket.room[0].port` |
| 3 | 网卡自动打分 | 仅当 `plugin.socket.host` 是本地地址（localhost / 0.0.0.0 / 本机名）时：遍历非回环 IPv4，排除 Docker 类虚拟网卡（`docker*`/`br-*`/`veth*`、172.17-31 网段），按 `192.168.* > 10.* > 172.16-31.* > 其它` 取最高分 |
| 4 | `plugin.socket.host` 原样 | 配置的不是本地地址时直接使用 |

> **多 IP / 多网卡机器必须显式配置 `plugin.socket.publish-host=<对外IP>`**：自动打分只按网段优先级猜测，机器同时挂多个业务网卡（或 VPN / 虚拟网卡）时可能选错，导致注册与下发的 Socket 地址前端连不上。

```yaml
plugin:
  socket:
    enable: true                 # 服务端握手开关（yaml 控制；前端展示开关是设置项 SocketOpen）
    host: 0.0.0.0                # Socket 监听地址
    publish-host: 192.168.1.10   # 对外发布 IP —— 多 IP 机器必配
    publish-port: 0              # ≤0 表示沿用 room[0].port
    room[0].port: 29181          # Socket 监听端口（也是默认发布端口）
    # public-url: https://socket.example.com   # 走 HTTPS 反代 / NAT 时给完整 origin，优先级最高
```

### 9.4 服务发现后端（plugin.discovery.*）

| 配置 | 默认 | 说明 |
|---|---|---|
| `plugin.discovery.enable` | `false` | 是否启用外部服务发现；`false` 用本地缓存实现（仅单机可见） |
| `plugin.discovery.properties[n].protocol` | - | 后端实现 SPI 名（如 `redis`，按 `serviceDiscovery#protocol` 选实现） |
| `plugin.discovery.properties[n].address` | - | 后端地址（如 `redis://172.16.9.194:6379`） |
| `plugin.discovery.properties[n].username` / `password` | - | 后端凭据 |
| `plugin.discovery.properties[n].node[n].namespace` 等 | - | 框架自节点注册（服务间调用发现），与 Socket 实例注册相互独立 |

> 多实例部署且需要跨实例聚合 `SocketUrl` 时，所有实例必须配置同一个外部服务发现后端（如 Redis）。保持默认 `plugin.discovery.enable=false` 时各实例只看得到自己，`SocketUrl` 始终走数据库兜底值。

## 10. 常见问题

1. **修改 `hot_reload` 配置后为什么不生效？** 必须走 `/v2/setting` 的保存链路（`SysSettingService.saveHotReload`）才会发布 `HotReloadChangedEvent` 并清理 `sys:hot-reload:config` 缓存；直接改库不会触发失效。配置行还需 `sys_setting_status=1`；读取侧 `unless="#result == null"` 不缓存 null，配置缺失时返回方法默认值。
2. **存量库启动报 `Column "sys_log_ua" not found`？** `CommonServiceSchemaInitializer` 会自动为 `sys_log`/`sys_setting` 补齐缺失列；若仍失败，检查数据库账号是否有 `ALTER TABLE` 权限——自愈失败只记录告警不阻断启动，但相关接口会 500。
3. **内嵌文件服务器端口被占用？** 端口来自 `sys_file_system_setting`（默认 `8888`），可先调 `GET /v2/file/server/check-port?port=xxx` 预检，必要时 `POST /v2/file/server/stop` 后改端口再启动。
4. **上传接口提示「仅支持图片文件」或「不支持的文件类型」？** `/v2/file/upload` 只放行 `image/*` 且扩展名必须在 `plugin.filesystem.upload.allowed-extensions` 白名单内，单文件不超过 `plugin.filesystem.upload.max-size-mb`；这是防止存储并回显可执行内容的安全约束，如需放开请同步评估风险。

## 11. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关（共 1 处 ConditionalOnProperty） | 支持 | `plugin.optional.enable=false`（`SpiOptionController` 类级，`havingValue="false"` + `matchIfMissing=true`，即缺省开启、显式 true 关闭，详见下开关表） |
| HTTP 端点 | 支持 | 设置/文件/日志等公共服务面（见 §3 端点表）；Socket 实例注册见 §9 |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.optional.enable` | `@ConditionalOnProperty(prefix="plugin.optional", name="enable", havingValue="false", matchIfMissing=true)`（`SpiOptionController` 类级，反向门控） | 开启（未配置此键即装配 SPI 选项端点；显式 `enable=true` 反而关闭） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["service"]
  UP0["configuration"] --> CUR
  UP1["entity"] --> CUR
  CUR --> DOWN0["system"]
  CUR --> DOWN1["oauth（壳）"]
  CUR --> DOWN2["system（壳）"]
```

- **上游（本模块依赖）**：`spring-api-support-common-configuration-starter`、`spring-api-support-common-entity-starter`
- **下游（依赖本模块）**：`spring-api-support-common-system-starter`、`spring-api-support-oauth-starter`、`spring-api-support-system-starter`
- **外部基础 starter（编译期）**：`spring-support-common-starter`、`spring-support-datasearch-starter`、`spring-support-oauth-starter`、`spring-support-oauth-third-starter`、`spring-support-redis-starter`、`spring-support-socket-starter`、`utils-support-ip2region-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

