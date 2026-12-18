# spring-api-support-common-monitor-starter

监控公共业务模块：监控目标、采集任务、指标时序、小时聚合、告警、布局、AI 诊断与 Agent 心跳。它产出供宿主引入的普通业务 jar；可执行监控台由 `spring-api-support-monitor-starter` 装配。Java 包名保持 `com.chua.starter.monitor.**`。网络抓包整体由 `spring-support-tshark-starter` 独立提供，本模块不传递抓包依赖。

> 版本 `4.0.0.51` ｜ 父模块 `spring-api-support-common-parent` ｜ Java 25

## 1. 架构图

```mermaid
flowchart TB
    subgraph HOST["宿主应用：spring-api-support-monitor-starter 等"]
        MON["spring-api-support-common-monitor-starter"]
    end
    subgraph BIZ["依赖的兄弟 starter（依赖即带入）"]
        B1["server-starter：主机台账 / HostOnlineScheduler<br/>ai-starter：AiChatFacadeService<br/>account-starter：账号资产 / 渠道"]
        B2["datapool / sync / cache / mybatis<br/>socket-queue（广播桥）/ socket-sse（provided）<br/>Web 容器、驱动与 Socket 协议由宿主提供"]
    end
    subgraph UTILS["底层 utils 支撑"]
        U["metrics / ssh / prometheus<br/>时序实现通过 SeriesEngine 发现"]
    end
    subgraph INNER["模块内部分层"]
        L1["装配层：AutoConfiguration.imports<br/>@ComponentScan + @EnableScheduling + @EnableTransactionManagement"]
        L2["接入层：监控业务 @RestController<br/>服务层：MonitorServiceImpl / MetricServiceImpl /<br/>AlarmEngineServiceImpl / MonitorScheduler 等 @Service"]
        L3["SPI 层：ProviderRegistry（双键路由）+ META-INF/extensions<br/>数据层：MyBatis-Plus Mapper → ms_* 表 + SeriesEngine 时序"]
        L1 --> L2 --> L3
    end
    BIZ --> MON
    UTILS --> MON
    MON --> MYSQL[("宿主数据源：监控业务表")]
    MON --> REDIS[("Redis：缓存 / 告警静默期 / 可选时序")]
    MON -.->|"engine=influxdb"| INFLUX[("InfluxDB（可选）")]
```

## 2. 核心流程图（采集数据流）

```mermaid
flowchart LR
    TICK["MonitorScheduler#tick<br/>@Scheduled(fixedRate=10s)"] --> TASKS["MonitorTaskService#listEnabled<br/>读 ms_monitor_task"]
    TASKS --> TRIG["isTriggered：CronTrigger 到期判定<br/>节奏受 ms_monitor_config 的<br/>monitor.collect.interval.ms（默认 10000）控制"]
    TRIG --> RESOLVE["ProviderRegistry#resolveMetric<br/>按 (ServiceType, ProviderType) 双键路由"]
    RESOLVE --> COLLECT["MetricProvider#collect(CollectContext)<br/>ServerLocal / ServerTerminal / ServerHttp /<br/>RedisLocal / Prometheus"]
    COLLECT --> RESULT["CollectResult：addPoint(...) / fail(...)"]
    RESULT --> PARSE["applyParseRules<br/>按 ms_monitor_metric_config 解析规则提取指标"]
    PARSE --> WRITE["MetricService#writeCollectResult"]
    WRITE --> DB["MySQL 明细表：ms_monitor_metric_cpu / memory /<br/>disk / network / jvm / ms_monitor_metric"] --> AGG["aggregateHourly 整点聚合<br/>→ ms_monitor_metric_statistics"]
    WRITE --> TS["MetricTimeSeriesWriter → SeriesEngine<br/>时序双写（engine=none 可关）"] --> ALARM["AlarmEngineServiceImpl 规则评估<br/>命中 → ms_monitor_alarm_event"] --> NOTIFY["NotifySender SPI：Log / Webhook"]
    WRITE --> CACHE["monitor:metric:latest 快照缓存"] --> PUSH["MonitorPushService → queue(socket:push)<br/>→ SocketQueueBridge → 前端 subscribe"]
```

> 手动触发走同一链路：`POST /ms/monitor/task/{id}/trigger` → `MonitorScheduler#triggerNow`，忽略 cron 与启用状态异步执行一次。

## 3. 能力清单

| 能力域 | 关键类 | 入口/触发方式 |
|---|---|---|
| 自动装配 | `MonitorAutoConfiguration`（`@ComponentScan com.chua.starter.monitor.support`、`@EnableScheduling`、`@EnableTransactionManagement`） | `META-INF/spring/...AutoConfiguration.imports` |
| 资产主数据 | `MonitorService` / `MonitorServiceImpl` | `ms_monitor`，`/ms/monitor` |
| 采集任务 | `MonitorTaskService`、`MonitorScheduler` | `ms_monitor_task`，`/ms/monitor/task` |
| 采集路由 | `MetricProvider` + `ProviderRegistry`（ServiceType × ProviderType 双键） | SPI `META-INF/extensions/...MetricProvider` |
| 指标时序 | `MetricService` / `MetricServiceImpl`、`MetricTimeSeriesWriter` | `/ms/monitor/metric`；5 张明细表 + SeriesEngine |
| 时序引擎 | `SeriesEngineConfiguration#seriesEngine` | `plugin.monitor.timeseries.engine` |
| 聚合/清理 | `MonitorScheduler#aggregateHourly` / `#cleanupOldData` | `@Scheduled(cron="0 0 * * * ?")` / `monitor.cleanup.cron` |
| 告警 | `AlarmController`、`AlarmEngineServiceImpl`、`NotifySender` SPI | `/ms/monitor/alarm` |
| Redis 运维（由 datapool-starter 提供） | `RedisManageService` | `/ms/monitor/redis-manage`；monitor 只保留 Redis 指标采集与历史 |
| 主机运维（由 server-starter 提供） | `HostOperations` + `HostOperationsProvider` SPI（Posix/Windows/Mac） | `/ms/server/host/**`、`/ms/system` |
| 网络抓包（部署壳另行装配） | `spring-support-tshark-starter` 独占会话、报文、安装与保留清理 | 保持 `/ms/monitor/tshark`；本模块不实现或传递 |
| 数据同步（由 datapool-starter 提供） | `SyncTaskService`、`JdbcCsvLoader` SPI（mysql/postgresql） | `ms_sync_task`，`/ms/monitor/datasync` |
| Agent 接入 | `AgentEndpointController`、`AgentTcpServerConfiguration`、`AgentOfflineChecker`；HTTP 客户端由 server-starter 提供 | agent 侧上报端点 `/ms/monitor/agent`；TCP 上报端口 `plugin.monitor.agent.tcp-port`（默认 `19390`） |
| Agent 客户端模式 | `MetricPushClient`、`MonitorCapabilityDetector`、`OshiMetricCollector`（协议 record 与 `MetricPoint` 也在本模块） | `plugin.monitor.mode=client` 时向服务端周期推送心跳与 cpu/memory/disk 指标；探测不支持或 OSHI 缺失时静默降级 |
| 数据库备份（由 datapool-starter 提供） | `DatabaseBackupController`、`DatabaseBackupService`、`DatabaseBackupProperties` | `/ms/datasource/database-backup`，兼容 `/ms/monitor/database-backup`；配置键仍为 `plugin.monitor.database-backup.enabled`（缺省开） |
| AI 诊断 / 大屏 | `MonitorController` 注入 `ObjectProvider<AiChatFacadeService>`；`#dashboardOverview` | `/ms/monitor/ai/status`、`/ai/analyze`、`/ai/host/{id}/analyze`、`/ms/monitor/dashboard/overview` |
| 端口映射（宿主另行装配） | tunnel-starter 统一编排（ngrok/cloudflared/tailscale 为 SPI 实现） | `/ms/tunnel` |
| 服务发现查询（由 server-starter 提供） | `ServerDiscoveryController` / `DiscoveryFallbackController` | `/ms/monitor/discovery` |
| 文件资产/网关（由 filesystem-starter 提供） | `FileAssetServiceImpl` / `FileSystemAutoConfiguration` | `/ms/monitor/file-assets`、`/fs/default` |
| 实时推送 | `MonitorPushService` → socket-queue 的 `SocketQueueBridge`；本模块声明 `PASSTHROUGH` 载荷协议 | 宿主选择 Socket 协议，前端 `subscribe("monitor", ...)` |

核心数据表 14 张：`ms_monitor` / `_config` / `_task` / `_metric_config` / `_gateway` / `_metric` / `_metric_statistics` / `_metric_cpu|memory|disk|network|jvm` / `_redis_metric` / `_redis_metric_statistics`；DDL 见 `src/main/resources/db/init/V5.4__init_all_monitor.sql`，另含告警；维护计划、服务节点和节点操作日志统一归 server-starter 的 `V3.4__init_all_server.sql`。抓包两表唯一建表入口为 tshark-starter 的 `V1.0__init_all_tshark.sql`；备份历史表 `ms_backup_history` 与同步任务表 `ms_sync_task*` 的唯一建表入口在 datapool-starter 的 `V3.2__init_all_datapool.sql`；monitor 不重复定义。

主机文件、网卡、画像、系统运维、维护计划、服务节点与发现由 server 提供；文件桶资产和网关由 filesystem 提供；Redis 数据源管理由 datapool 提供。APM 模块已整体移除（2026-12-11）：操作日志与 `/api/apm/**` 系统指标不再提供，链路追踪走 Logger 的两个桥接模块。本模块通过服务契约使用这些能力，不重复实现其业务。

依赖边界的现存例外：AI 诊断仍直接消费 `AiChatFacadeService`，因此声明 ai-starter 并承接其传递依赖。抓包报文库登记和 SQLite 存储已整体归 tshark-starter；本模块不再保留抓包的实体、Mapper、服务、定时任务或事件发布方法。

## 4. Bean 能力矩阵

均来自真实源码；除标注外由 `MonitorAutoConfiguration` 的 `@ComponentScan` 或模块内 `@Configuration` 注册。表中「可覆盖」表示宿主可配置替换，不表示模块会自动退避；只有标注 `@ConditionalOnMissingBean` 的定义具备相应退避条件。其余同名替换须核对 Bean 覆盖策略，按类型注入的多实现还须指定候选。

| Bean 名 | 类型 | 装配条件（含默认值） | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `monitorSchemaInitializer` | `ApplicationDataSourceScriptDatabaseInitializer` | 无条件（需容器存在 `DataSource`） | 可 | 让 `spring.sql.init` 脚本真正执行 |
| `monitorServiceInfoContributor` | `ServiceInfoContributor` | 无条件 | 可 | 服务信息面板展示「监控 [Influx: 开/关]」 |
| `seriesEngine` | `SeriesEngine` | 按 `plugin.monitor.timeseries.engine`（属性默认 `influxdb`，样例 yml 用 `datasource`）；`none`/扩展缺失 → `NoopSeriesEngine`，永不为 null | 可（无 `@ConditionalOnMissingBean`，覆盖需开 `spring.main.allow-bean-definition-overriding`） | 时序读写唯一出口 |
| `agentTcpSyncServer` | `SyncServer`（`TcpSyncServer`） | 无条件；端口 `plugin.monitor.agent.tcp-port`（默认 19390），`initMethod=start` | 可（同上） | Agent TCP 长连接上报 |
| `sseSocketSessionTemplate` | `SseSocketSessionTemplate` | `@ConditionalOnClass` + `plugin.socket.enable=true`（无 matchIfMissing，须显式开） | 可 | socketio 单协议下兜底空实现，保 mailbox SSE 构造注入 |
| `hostRealtimePushBinder` | `ApplicationRunner` | 无条件；`HostOnlineScheduler` 缺失时运行期跳过 | 可 | 向 server-starter 调度器注册延迟/在线/采集钩子 |
| `monitorSocketPushPayloadMode` | `SocketQueueBridge.PayloadMode` | `@ConditionalOnMissingBean(PayloadMode)` | 可 | 声明 `PASSTHROUGH`，保留监控生产者已封装的 JSON；订阅、广播与确认归 socket-queue 扩展 |
| `productionAuthGuard` | `ProductionAuthGuard` | `@ConditionalOnProperty plugin.oauth.require-auth=true` | 可 | 生产启动期鉴权校验 |
| `debugBeanTrace` | `DebugBeanTrace`（`BeanPostProcessor`） | 无条件 | 可 | Bean 装配追踪（排障） |
| `monitorScheduler` / `providerRegistry` | `MonitorScheduler` / `ProviderRegistry` | `@Component`，无条件 | 可 | 调度入口 / SPI 双键索引 |
| `alarmEngineServiceImpl` 等业务服务 | `AlarmEngineServiceImpl`、`MetricServiceImpl`、`MonitorServiceImpl`、`MonitorTaskServiceImpl`、`MonitorConfigServiceImpl`、`MonitorMetricConfigServiceImpl`、`MonitorGatewayServiceImpl`、`HostMetricHistoryServiceImpl`、`TsharkCaptureService` | `@Service`，无条件 | 可（须处理同名定义或多候选注入） | 各自接口的构造注入 |

> 本模块没有 `spring.factories`，自动配置只经 `AutoConfiguration.imports` 注册（Spring Boot 4 口径）。

## 5. 完整配置

### 5.1 `plugin.monitor.influx` / `plugin.monitor.timeseries`（`MonitorInfluxProperties` / `MonitorTimeseriesProperties`，均经 `@EnableConfigurationProperties` 注册）

时序读写由 `SeriesEngineConfiguration` 读取 `plugin.monitor.timeseries.*` 选择与配置。`plugin.monitor.influx.enabled` 当前仅用于服务信息中的 `[Influx: 开/关]` 展示，不参与该引擎的装配或写入门控；本模块时序连接也不读取 `plugin.monitor.influx.url/database`。

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.monitor.influx.enabled` | `boolean` | `false` | 服务信息中 Influx 状态的展示标志 |
| `plugin.monitor.influx.url` | `String` | `http://127.0.0.1:8086` | 已绑定属性；当前时序连接读取 `plugin.monitor.timeseries.url` |
| `plugin.monitor.influx.database` | `String` | `monitor` | 已绑定属性；当前时序连接读取 `plugin.monitor.timeseries.database` |

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.monitor.timeseries.engine` | `String` | `influxdb` | `influxdb` / `redis` / `datasource` / `none` |
| `plugin.monitor.timeseries.url` | `String` | `http://127.0.0.1:8086` | redis 引擎下配成 `redis://`（或 `host:port`）时覆盖 `spring.data.redis.*` |
| `plugin.monitor.timeseries.database` | `String` | `monitor` | 库名（redis 引擎下为逻辑库下标） |

逐项 YAML 示例（值均为默认值，按需修改）：

```yaml
plugin:
  monitor:
    influx:                     # 服务信息展示配置，不控制时序读写
      enabled: false
      url: http://127.0.0.1:8086        # 已绑定属性；实际连接用 timeseries.url
      database: monitor                 # 已绑定属性；实际库名用 timeseries.database
    timeseries:                 # 时序双写引擎选择
      engine: influxdb          # influxdb / redis / datasource / none
      url: http://127.0.0.1:8086        # redis 引擎时可写 redis://host:port
      database: monitor                 # redis 引擎下为逻辑库下标
```

### 5.2 `plugin.monitor.ssh`（`MonitorSshProperties`，由 server-starter 注册）

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.monitor.ssh.connect-timeout-seconds` | `int` | `15` | SSH 建连 + 握手超时 |
| `plugin.monitor.ssh.session-timeout-seconds` | `int` | `30` | 认证（session.auth）超时 |
| `plugin.monitor.ssh.exec-timeout-seconds` | `int` | `60` | 命令执行/读取超时 |

### 5.3 `plugin.monitor.agent`（HTTP 接入参数由 server-starter 注册；`tcp-port` 为本模块的 `@Value`）

下表列出平台访问 Agent 所需的 HTTP 运行参数与监控 TCP 上报端口。

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.monitor.agent.port` | `int` | `19876` | agent 默认 HTTP 端口（主机未单独配置时使用） |
| `plugin.monitor.agent.token` | `String` | `""` | 访问 agent /exec 等端点的接口令牌；空=不启用令牌校验，平台侧访问时自动带上同值 |
| `plugin.monitor.agent.request-timeout-seconds` | `int` | `8` | 单次 agent HTTP 请求超时 |
| `plugin.monitor.agent.tcp-port` | `int` | `19390` | Agent TCP 上报端口（`@Value` 注入 `AgentTcpServerConfiguration`） |

逐项 YAML 示例（token 为示例值，其余为默认值；生产 token 使用长随机串）：

```yaml
plugin:
  monitor:
    agent:
      port: 19876                  # agent 默认 HTTP 端口
      token: change-me             # 访问 agent 端点的接口令牌；留空则不启用校验
      request-timeout-seconds: 8   # 单次 agent HTTP 请求超时
      tcp-port: 19390              # Agent TCP 上报端口（@Value 注入）
```

### 5.4 `plugin.monitor.tshark`（外置抓包模块的兼容配置参考）

以下安装与保留配置属于 `spring-support-tshark-starter`，仅供部署宿主组合时参考。本模块不消费这些键，也不注册对应 Bean；权威配置见[抓包模块说明](../../../spring-support-parent-starter/spring-support-tshark-starter/README.md#安装与保留配置)。

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.monitor.tshark.bin` | `String` | `""` | 显式指定 tshark；空按 `TSHARK_BIN` → 本项 → 自动安装目录 → 系统路径 → PATH 探测 |
| `plugin.monitor.tshark.auto-install` | `boolean` | `true` | 探测不到时下载便携包（不装 Npcap 驱动） |
| `plugin.monitor.tshark.install-dir` | `String` | `""`（回退 `~/spring-support/tshark`） | 便携版解压目录 |
| `plugin.monitor.tshark.package-url`（`-windows` / `-linux` 后缀优先） | `String` | `""` | 便携包下载地址（zip；Linux 为 tar.gz/tar.xz/deb） |
| `plugin.monitor.tshark.package-path`（`-windows` / `-linux` 后缀优先） | `String` | `""` | 本地便携包路径（离线部署） |
| `plugin.monitor.tshark.timeout-seconds` | `int` | `600` | 下载 + 解压 + 自检总超时 |
| `plugin.monitor.tshark.tls-keylog-file` | `String` | `""` | TLS keylog 文件，配置后带 `-o tls.keylog_file:` 解密 |
| `plugin.monitor.tshark.json-restore` | `boolean` | `true` | 解析 pcap 时回填 `rawData` / `restoredText`（协议还原） |

逐项 YAML 示例（值均为默认值，内网离线部署用 `package-path`，有内网文件服务用 `package-url`）：

```yaml
plugin:
  monitor:
    tshark:
      bin: ""                        # 显式指定 tshark 路径；空则按 TSHARK_BIN → 本项 → 自动安装目录 → 系统路径 → PATH 探测
      auto-install: true             # 探测不到时自动下载便携包（不装 Npcap 驱动）
      install-dir: ""                # 便携版解压目录；空回退 ~/spring-support/tshark
      package-url: ""                # 便携包下载地址（zip；Linux 支持 tar.gz/tar.xz/deb）
      package-url-windows: ""        # Windows 专用地址，优先于 package-url
      package-url-linux: ""          # Linux 专用地址，优先于 package-url
      package-path: ""               # 本地便携包路径（离线部署），优先于 package-url
      package-path-windows: ""       # Windows 专用本地包路径
      package-path-linux: ""         # Linux 专用本地包路径
      timeout-seconds: 600           # 下载 + 解压 + 自检总超时
      tls-keylog-file: ""            # TLS keylog 文件；仅自有环境排障短期使用，勿与抓包文件同放
      json-restore: true             # 解析 pcap 时回填 rawData / restoredText（协议还原）
```

### 5.5 `plugin.monitor.tshark.retention`（外置抓包模块的兼容配置参考）

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.monitor.tshark.retention.days` | `int` | `7` | 抓包文件保留天数上限 |
| `plugin.monitor.tshark.retention.size-mb` | `int` | `512` | 抓包目录空间上限（MB），任一规则满足即清理 |
| `plugin.monitor.tshark.retention.enabled` | `boolean` | `true` | 是否自动清理（关闭只统计不删） |

逐项 YAML 示例（值均为默认值；过期清理与空间清理各成一条独立规则，任一满足即删）：

```yaml
plugin:
  monitor:
    tshark:
      retention:
        days: 7        # 抓包文件保留天数上限
        size-mb: 512   # 抓包目录空间上限（MB）
        enabled: true  # 关闭后只统计空间、不删文件
```

### 5.6 `plugin.monitor.database-backup`（datapool-starter 的兼容配置）

数据库备份中心的配置类、服务、接口、历史记录与 SSE 心跳全部属于 datapool-starter，见[数据源中心配置](../../../spring-support-parent-starter/spring-support-datapool-starter/README.md#54-数据库备份兼容配置)。这里展示宿主配置示例；`plugin.monitor.database-backup` 前缀与端点契约保持不变。当前库的连接参数从宿主 `DataSourceProperties` / `DataSource` / `spring.datasource.*` 解析，外部数据源从 datapool 台账解析。

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.monitor.database-backup.enabled` | `boolean` | `true` | 是否启用备份中心（关闭后 Controller 返回 HTTP 200 与业务错误码「备份中心未启用」，由前端提示未装配） |
| `plugin.monitor.database-backup.backup-dir` | `String` | 空（回退 `{user.home}/monitor-backup/database`） | 备份根目录 |
| `plugin.monitor.database-backup.retention-days` | `int` | `30` | 备份保留天数，超过则清理历史备份 |
| `plugin.monitor.database-backup.max-backup-count` | `int` | `0` | 最大备份份数（按 `database-*` 脚本计数，超出从最旧清理）；`0`=不按份数清理 |
| `plugin.monitor.database-backup.consistent-snapshot` | `boolean` | `true` | 备份期间用单连接事务包住全表导出，保证多表数据取自同一快照 |
| `plugin.monitor.database-backup.write-manifest` | `boolean` | `true` | 在备份目录写入 `manifest.json`（每脚本字节数与 SHA-256 校验和），供恢复前校验 |

逐项 YAML 示例（值均为默认值）：

```yaml
plugin:
  monitor:
    database-backup:
      enabled: true                  # 关闭后备份接口返回「备份中心未启用」业务错误码
      backup-dir: ""                 # 备份根目录；空回退 {user.home}/monitor-backup/database
      retention-days: 30             # 备份保留天数
      max-backup-count: 0            # 最大份数；0 表示不按份数清理
      consistent-snapshot: true      # 单连接事务一致性快照导出
      write-manifest: true           # 写 manifest.json（字节数 + SHA-256）
```

### 5.7 其它键（`@Value` / 运行时表）

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `monitor.cleanup.cron` | `String` | `0 0 * * * ?` | 指标保留清理调度（`@Scheduled(cron="${monitor.cleanup.cron:0 0 * * * ?}")`） |
| `monitor.collect.interval.ms` / `monitor.data.retention.days` | `long` / `int` | `10000` / `30` | **运行时配置**，存 `ms_monitor_config` 表（页面可改）：采集节奏 / 指标保留天数 |
| `monitor.history.retention-days` | `int` | `7` | 主机历史指标时序保留天数（`HostMetricHistoryServiceImpl` 的 `@Value`，写入/清理走 SeriesEngine） |
| `spring.sql.init.*` | — | — | `SqlInitializationProperties` 随自动配置启用；本模块不附带应用级 yml，宿主使用 `plugin.datasource.script` 时应避免重复执行建表脚本 |
| `plugin.filesystem.*` | — | — | 文件网关启用 filesystem-starter 的 `FileStorageProperties` / `FileStorageServerProperties`，字段定义属该模块，此处不罗列 |

### 5.8 完整配置示例（可直接粘贴后按需裁剪）

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/monitor?useUnicode=true&characterEncoding=utf8
    username: root
    password: your-password        # 占位符，请替换为真实口令
  sql:
    init:
      mode: never                  # 建表统一走 plugin.datasource.script（FlywayLike），勿重复执行脚本

plugin:
  monitor:
    influx:                        # 服务信息展示配置；时序读写由下方 timeseries 控制
      enabled: false
      url: http://127.0.0.1:8086
      database: monitor
    timeseries:                    # 时序引擎：datasource 复用宿主数据源，无需额外时序服务
      engine: datasource           # influxdb / redis / datasource / none
      url: http://127.0.0.1:8086
      database: monitor
    ssh:                           # SSH/终端采集通道超时（慢链路调大）
      connect-timeout-seconds: 15
      session-timeout-seconds: 30
      exec-timeout-seconds: 60
    agent:                         # 已部署 Agent 的运行时接入参数
      port: 19876
      token: change-me             # 留空则不启用令牌校验
      request-timeout-seconds: 8
      tcp-port: 19390              # Agent TCP 上报端口
    tshark:                        # 仅宿主另行引入 tshark-starter 后生效，本模块不提供抓包
      auto-install: true
      install-dir: ""              # 空回退 ~/spring-support/tshark
      package-url: ""              # 内网文件服务地址；离线用 package-path
      timeout-seconds: 600
      json-restore: true
      retention:                   # 抓包数据保留策略
        days: 7
        size-mb: 512
        enabled: true
    database-backup:               # 数据库备份中心
      enabled: true
      backup-dir: ""               # 空回退 {user.home}/monitor-backup/database
      retention-days: 30
      max-backup-count: 0
      consistent-snapshot: true
      write-manifest: true

monitor:                           # 模块内 @Value / 运行时键
  cleanup:
    cron: "0 0 * * * ?"            # 指标保留清理调度
  history:
    retention-days: 7              # 主机历史指标时序保留天数
  # collect.interval.ms / data.retention.days 存 ms_monitor_config 表，页面可改，无需写死在 yml
```

生产注意事项：

1. **数据库与缓存先就位**：MySQL（`ms_*` 表由 `plugin.datasource.script` 启动建表）必备；Redis 用于缓存 / 告警静默期 / 可选时序引擎。`@Cacheable` 缓存名（`monitorTask` 等）依赖 cache-starter 多级缓存管理器，保持 `plugin.cache.enabled=true` 且 `levels` 含 `caffeine`。
2. **时序引擎选型**：默认 `influxdb` 需要对应 SPI 实现及可达的 InfluxDB，连接参数取 `plugin.monitor.timeseries.url/database`；只装了 MySQL 用 `datasource`；小规模可用 `redis`；只要明细表不要时序用 `none`。`none`/引擎类缺失时回落 `NoopSeriesEngine`；`plugin.monitor.influx.enabled` 不控制这条读写链。
3. **Agent 通道**：`token` 生产环境务必配置为长随机串并同步到 agent 侧；`tcp-port`（默认 19390）需在防火墙放行 agent → 平台方向的上报连接。
4. **抓包装配边界**：需要抓包的宿主单独引入 `spring-support-tshark-starter` 并选择 SQLite 驱动；本模块不提供抓包。安装、保留与 TLS 密钥日志安全说明见抓包模块 README。
5. **备份目录**：`database-backup.backup-dir` 指到有足够磁盘空间的盘，并配合 `retention-days` / `max-backup-count` 防止写满；`write-manifest` 生成的 `manifest.json` 在恢复前先校验 SHA-256。
6. **覆盖模块 Bean 需开开关**：`seriesEngine`、`agentTcpSyncServer` 等没有 `@ConditionalOnMissingBean`，Boot 4 默认禁止覆盖，替换需 `spring.main.allow-bean-definition-overriding=true`。
7. **监控部署壳**：使用 `spring-api-support-monitor-starter`。其构建配置产出应用薄 jar、`lib/` 和 `config/`；启动类为 `com.chua.starter.monitor.MonitorServerApplication`。本模块只有业务库，不提供启动入口。

## 6. 使用方式

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-monitor-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

最小启用（数据库必备，时序引擎用 datasource 复用宿主数据源）：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/monitor?useUnicode=true&characterEncoding=utf8
    username: root
    password: root
plugin:
  monitor:
    influx.enabled: false
    timeseries.engine: datasource   # 也支持 redis / influxdb / none
```

启动后：`POST /ms/monitor` 建资产 → `POST /ms/monitor/task` 建任务（`provider` 取 `LOCAL`/`TERMINAL`/`HTTP`/`PROMETHEUS`）→ `POST /ms/monitor/task/{id}/trigger` 手动触发验证 `points > 0` → `GET /ms/monitor/metric/cpu/{id}`、`/ms/monitor/dashboard/overview` 读数。

宿主组合与依赖说明：

- `spring-support-control-starter`：由需要远控的宿主另行声明，控制器和 WebRTC 运行时由 control 自行装配。
- `spring-support-tshark-starter`：由需要抓包的宿主另行声明；本模块不会把抓包接口、安装任务、SQLite 报文库或清理任务带给普通监控消费方。
- `spring-support-filesystem-starter`：由 server-starter 直接依赖并传递到 monitor；文件存储只保留 `FileSystemAutoConfiguration` 一个装配入口，`plugin.filesystem.enable=true` 时提供文件资产与 `/fs` 网关。
- 短信通道（`utils-support-alibaba/tencentcloud/baidu-starter`）：不引则发送时明确报「未安装短信通道」。
- 打包：本模块设置 `spring-boot.repackage.skip=true`，只产出普通业务 jar。Web 容器、数据库驱动、Actuator 与 Socket.IO 等部署选择由宿主声明。

## 7. 使用场景

适用：

- 要「资产台账 + 定时采集 + 时序存储 + 告警 + 运维操作」一体化监控台，且希望只靠 MySQL 跑通（InfluxDB/Redis 可选）。
- 要采集异构目标：本机（OSHI）、SSH 终端、HTTP exporter、Prometheus，以及 Redis / MySQL / PostgreSQL / Oracle / SQL Server / MQ 七类服务。
- 需要 AI 诊断；网络抓包、WebRTC 远控、端口映射等由宿主组合对应完整模块。

不适用 / 慎用：

- 只想要轻量指标埋点：本模块偏平台型，依赖面大（20+ starter）；埋点场景用 Micrometer，链路追踪用 Logger 的 OTel/SkyWalking 桥接。
- `LOCAL` 采集只在服务器本机可用（走 metrics-starter / OSHI），非 SERVER 类型不适用，macOS 跳过；`TERMINAL`/`HTTP`/`PROMETHEUS` 依赖外部环境可达，失败表现为 `CollectResult.fail(...)`（日志 `reason=`），不是异常。

与相邻模块的取舍：

- vs `spring-support-apm-*`：APM 面向「接入该体系的应用」的调用链/指标（`/api/apm/v1`）；monitor 面向「主机与中间件」的资产化运维。
- vs `spring-api-support-common-server-starter`：server 管主机台账与探活调度；monitor 消费其 `HostOnlineScheduler` 钩子做实时推送与告警评估（`HostPushBridgeConfiguration` / `HostRealtimePushConfiguration`），并只保留 `HostAgentHistoryWriter` 的 monitor 适配；主机运行时与采集/探测 SPI 已归 server-starter。
- vs `spring-api-support-common-ai-starter`：monitor 是 AI 能力的消费方（智能分析），不是提供方。
- vs `spring-support-datasearch-starter`：公共数据查询由 datasearch 提供，端点去重由各业务所有者处理；monitor 不移除其它模块的 Bean。

## 8. 扩展点

本模块的扩展点登记在 `META-INF/extensions/`，实现类全限定名一行一个；关联模块的 SPI 在各自模块登记。运行时由 `ServiceProvider.of(Xxx.class)` 发现，`ProviderRegistry` / `AlarmEngineServiceImpl` 首次解析时建索引。

| 扩展点接口 | 已内置实现 | 用途 |
|---|---|---|
| `...monitor.support.spi.MetricProvider` | `ServerLocalProvider`、`ServerTerminalProvider`、`ServerHttpProvider`、`RedisLocalProvider`、`PrometheusProvider` | 新增采集方式/服务类型 |
| `...server.support.spi.SystemInfoProvider` | `LocalOshiProvider`、`AgentProvider`、`SshProvider`、`WindowsWinrmProvider` | 系统信息分区采集（server-starter） |
| `...server.support.spi.HostOperationsProvider` | `PosixHostOperationsProvider`、`WindowsHostOperationsProvider`、`MacHostOperationsProvider` | 主机运维动作（server-starter） |
| `...monitor.support.service.alarm.NotifySender` | `LogNotifySender`、`WebhookNotifySender` | 告警通知渠道 |
| `...datapool.support.nginx.spi.NginxExecutor`（属 datapool-starter，`@Spi("nginx-ssh")` / `@Spi("nginx-local")` 自动注册） | `SshNginxExecutor`、`LocalNginxExecutor` | Nginx 配置执行通道 |
| `...datapool.support.nginx.spi.NginxCommandProvider`（同上，`@Spi("nginx-posix")` / `@Spi("nginx-windows")`） | `PosixNginxCommandProvider`、`WindowsNginxCommandProvider` | Nginx 管理命令集 |
| `...datapool.support.datasync.loader.JdbcCsvLoader`（属 datapool-starter） | `mysql=MysqlCsvLoader`、`postgresql=PostgresqlCsvLoader` | CSV 批量导入方言 |

Nginx 与 CSV loader 的实现、注册资源均归 datapool；monitor 不保存这些实现的重复索引。

本模块只保留 `HostAgentHistoryWriter`（`AgentHostHistoryWriter`）的监控历史适配；`HostCollectProvider` 与 `HostDetectProvider` 的实现已归 server-starter。

自定义示例（新增「HTTP exporter 采集 MQ」）：实现 `MetricProvider` 的两个键方法 `providerType()` 与 `supportServiceTypes()`，再在自有 jar 下新建 `META-INF/extensions/com.chua.starter.monitor.support.spi.MetricProvider` 追加一行实现类名即可被路由，无需改本模块代码。失败时用 `CollectResult#fail("原因")` 而不是抛异常，否则页面只能看到「采集异常」。

## 9. 常见问题

1. **自动配置没生效**：确认业务 jar 在宿主 classpath 内，且包含 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`。应用入口与运行配置属于部署壳。
2. **`@Scheduled` 不跑 / 报 `Cannot find cache named 'monitorTask'`**：本模块已带 `@EnableScheduling`；但 `@Cacheable` 的缓存名（`monitorTask` 等）需由 cache-starter 的多级缓存管理器按需创建——若被换成 `setDynamic=false` 的 CaffeineCacheManager，每次调用抛错、调度全部失败。保持 `plugin.cache.enabled=true` 且 `levels` 含 `caffeine`。
3. **运行组件缺失**：Actuator 与 health 由部署壳提供。`MonitorSseCompatibilityConfiguration` 按其条件补充 SSE 会话模板；替换无 `@ConditionalOnMissingBean` 的 Bean（如 `seriesEngine`、`agentTcpSyncServer`）时需核对宿主的 Bean 覆盖策略。
4. **端口与开关**：本模块的 Agent TCP 端口由 `plugin.monitor.agent.tcp-port` 控制，默认 `19390`；时序读写由 `plugin.monitor.timeseries.engine` 及所选引擎的可用性决定，`plugin.monitor.influx.enabled` 仅影响服务信息展示。应用 HTTP、Socket、文件网关、远控和隧道监听配置以部署壳及对应业务模块为准。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关（多处 ConditionalOnProperty） | 支持 | `plugin.monitor.mode=client`（`MonitorClientAutoConfiguration` 取值门控）、`plugin.socket.enable`（`MonitorSseCompatibilityConfiguration`，无 matchIfMissing）、`plugin.oauth.require-auth`（`ProductionAuthGuard`，无 matchIfMissing），另有 `plugin.cache.enabled` 前提（见 §9 第 2 条），详见下开关表 |
| HTTP 端点 | 支持 | `/ms/monitor/**` 监控面（见 §3 端点表） |
| SPI 提供（Spi 注解） | 支持 | `MetricProvider` 等按 `providerType()`/`supportServiceTypes()` 路由（见 §8） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.monitor.mode` | `@ConditionalOnProperty(prefix="plugin.monitor", name="mode", havingValue="client")`（`MonitorClientAutoConfiguration` 取值门控） | 非 client（按服务端/宿主模式装配） |
| `plugin.socket.enable` | `@ConditionalOnProperty(prefix="plugin.socket", name="enable", havingValue="true")`（`MonitorSseCompatibilityConfiguration`，无 matchIfMissing） | 关闭（不补 SSE 会话模板） |
| `plugin.oauth.require-auth` | `@ConditionalOnProperty(prefix="plugin.oauth", name="require-auth", havingValue="true")`（`ProductionAuthGuard`，无 matchIfMissing） | 关闭（不装生产鉴权守卫） |
| `plugin.monitor.agent.tcp-port` | 字段项（缺省 `19390`），非装配门控 | `19390` |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["monitor"]
  UP0["ai"] --> CUR
  UP1["server"] --> CUR
  CUR --> DOWN0["monitor"]
```

- **上游（本模块依赖）**：`spring-api-support-common-ai-starter`、`spring-api-support-common-server-starter`
- **下游（依赖本模块）**：`spring-api-support-monitor-starter`
- **外部基础 starter（编译期）**：`spring-support-cache-starter`、`spring-support-common-starter`、`spring-support-datapool-starter`、`spring-support-dispatcher-starter`、`spring-support-mybatis-starter`、`spring-support-sync-starter`、`utils-support-metrics-starter`、`utils-support-prometheus-starter`、`utils-support-ssh-starter`、`utils-support-tshark-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名，不再展开。
<!-- api-deps-graph:end -->
