# spring-api-support-video-starter

视频平台应用（视频检索 + 电视直播 + 配置数据库），面向前端 `vue-support-video-starter`。在 `spring-support-api` 体系中属于**应用层**：本模块不沉淀业务规则，而是把 `spring-api-support-common-video-starter`（视频检索、直播、配置数据库能力）与 `spring-api-support-common-service-starter`（通用配置服务）装配成一个可独立运行的 Spring Boot 应用，默认 H2 自包含、零外部中间件启动。

## 1. 架构图

```mermaid
flowchart TB
    FE["前端 vue-support-video-starter<br/>Vite 代理 /video/api → localhost:18172"]

    subgraph APP["spring-api-support-video-starter（应用层）"]
        MAIN["VideoApplication<br/>@SpringBootApplication + @EnableScheduling<br/>@MapperScan(com.chua.starter.job.support.store)"]
        H2INIT["H2SchemaConfiguration（h2 profile）<br/>videoH2SchemaInitializer 建表"]
    end

    subgraph CAP["能力装配层"]
        VID["spring-api-support-common-video-starter<br/>检索 / 直播 / 配置数据库"]
        SVC["spring-api-support-common-service-starter<br/>SysSettingService + /v2/setting 管理端"]
    end

    subgraph BASE["基础层 spring-support-*"]
        MYB["spring-support-mybatis-starter"]
        DS["spring-support-datasource-starter"]
        JOB["spring-support-job-starter"]
        SW["spring-support-swagger-starter"]
        COMMON["spring-support-common-starter<br/>utils-support-common-starter"]
    end

    EXT["MacCMS 资源站<br/>spring.video.catalog-url"]
    CDN["直播 CDN（HLS）"]
    DB[("H2 文件库 ./data/video_h2<br/>生产可换 MySQL")]

    FE -->|"HTTP /video/api"| MAIN
    MAIN --> H2INIT
    MAIN --> VID
    MAIN --> SVC
    MAIN --> SW
    MAIN --> COMMON
    VID --> MYB
    VID --> JOB
    SVC --> DS
    VID -->|"采集目录"| EXT
    VID -->|"HLS 反向代理"| CDN
    MYB --> DB
    DS --> DB
    JOB --> DB
```

## 2. 核心流程图（启动装配流程）

```mermaid
flowchart TB
    A["SpringApplication.run(VideoApplication)"] --> B["装配 common-video / common-service<br/>AutoConfiguration.imports"]
    B --> C{"spring.video.enabled=true ?"}
    C -->|"false"| Z["视频模块不装配"]
    C -->|"true"| D["注册 VideoProperties（spring.video）<br/>videoSettingService / videoPlatformService<br/>videoSearchController / videoConfigController"]
    D --> E{"spring.video.live-enabled=true ?"}
    E -->|"true"| F["liveCatalogLoader / liveChannelService<br/>hlsProxyService / liveChannelController"]
    E -->|"false"| G["跳过直播 Bean"]
    F --> H{"classpath 存在 SysSettingService ?"}
    G --> H
    H -->|"是"| I["sysSettingStore：配置落 sys_setting<br/>复用 /v2/setting 管理端"]
    H -->|"否"| J["VideoSettingStore.Noop 兜底"]
    I --> K{"MyBatis-Plus 在 classpath 且<br/>catalog-store-enabled=true ?"}
    J --> K
    K -->|"是"| L["videoCatalogRepository / videoCatalogSyncService<br/>@MapperScan(video.repository.mapper)"]
    K -->|"否"| M["无本地索引，列表/详情直连资源站"]
    L --> N{"job-starter 在 classpath ?"}
    M --> N
    N -->|"是"| O["videoConfigSyncJob：video.config.sync 每10分钟<br/>videoCatalogSyncJob：video.catalog.sync 每5分钟<br/>video.catalog.detail 每6小时"]
    N -->|"否"| P["不注册定时任务"]
    O --> Q["h2 profile：videoH2SchemaInitializer<br/>执行 db/h2/V1.0__init_video_h2.sql<br/>建 sys_setting / video_info / sys_job* 表"]
    P --> Q
    Q --> R["配置播种 + 热加载，对外提供 /video/api"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
| --- | --- | --- |
| 视频聚合检索 | `VideoSearchController`、`VideoPlatformService`、`MacCmsCatalogClient` | `GET /video/api/video/list`、`GET /video/api/video/sources`、`GET /video/api/video/{id}` |
| 本地索引与目录同步 | `VideoCatalogSyncService`、`VideoCatalogRepository`、`VideoInfoEntity`、`VideoCatalogSyncJob` | `POST /video/api/config/catalog/sync`、`POST /video/api/config/catalog/detail/refresh`；任务 `video.catalog.sync` / `video.catalog.detail` |
| 电视直播与 HLS 代理 | `LiveChannelController`、`LiveChannelService`、`LiveCatalogLoader`、`HlsProxyService` | `GET /video/api/live/groups`、`/video/api/live/channels`、`/video/api/live/channel/{id}`、`/video/api/live/{id}/play.m3u8`、`/video/api/live/{id}/resource` |
| 视频/直播配置管理 | `VideoConfigController`、`VideoSettingService`、`VideoConfigSyncService`、`VideoConfigSyncJob` | `GET /video/api/config`、`POST /video/api/config/sync`、`GET /video/api/config/export`、`POST /video/api/config/import`、`POST /video/api/config/reload`；任务 `video.config.sync` |
| 通用配置服务 | `SysSettingController`、`SysSettingService`（common-service-starter） | `/v2/setting` 管理端 |
| API 文档 | `VideoApplication`（`@OpenAPIDefinition`）+ `spring-support-swagger-starter` | `/swagger-ui.html` |
| H2 配置库初始化 | `H2SchemaConfiguration` | h2 profile 启动期执行 `db/h2/V1.0__init_video_h2.sql` |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
| --- | --- | --- | --- | --- |
| `videoH2SchemaInitializer` | `ApplicationRunner` | `@Profile("h2")`（本模块 `H2SchemaConfiguration`） | 同名覆盖需开启 `spring.main.allow-bean-definition-overriding` | h2 下执行 H2 方言 DDL 建表 |
| `videoSettingService` | `VideoSettingService` | `spring.video.enabled=true` + `@ConditionalOnMissingBean` | 可 | 视频/直播配置读写、热加载、导入导出 |
| `sysSettingStore` | `VideoSettingStore` | classpath 存在 `com.chua.starter.service.SysSettingService` + `@ConditionalOnMissingBean` | 可 | 配置落 `sys_setting` 表 |
| `videoPlatformService` | `VideoPlatformService` | `spring.video.enabled=true` + `@ConditionalOnMissingBean` | 可 | 检索/详情/分类浏览编排 |
| `videoConfigSyncService` | `VideoConfigSyncService` | `spring.video.enabled=true` + `@ConditionalOnMissingBean` | 可 | 拉取远程配置快照并热加载 |
| `videoSearchController` | `VideoSearchController` | `spring.video.enabled=true` + `@ConditionalOnMissingBean` | 可 | `/video/api/video/*` 端点 |
| `videoConfigController` | `VideoConfigController` | `spring.video.enabled=true` + `@ConditionalOnMissingBean` | 可 | `/video/api/config/*` 端点 |
| `liveCatalogLoader` | `LiveCatalogLoader` | `spring.video.enabled=true` + `@ConditionalOnMissingBean` | 可 | 加载直播目录（内置 JSON 或外部文件） |
| `liveChannelService` | `LiveChannelService` | `spring.video.live-enabled=true` + `@ConditionalOnMissingBean` | 可 | 直播频道目录（央视/卫视/特色） |
| `hlsProxyService` | `HlsProxyService` | `spring.video.live-enabled=true` + `@ConditionalOnMissingBean` | 可 | m3u8 清单与分片反向代理 |
| `liveChannelController` | `LiveChannelController` | `spring.video.live-enabled=true` + `@ConditionalOnMissingBean` | 可 | `/video/api/live/*` 端点 |
| `videoCatalogRepository` | `VideoCatalogRepository` | MyBatis-Plus 在 classpath 且 `catalog-store-enabled=true` | 可 | `video_info` 本地索引读写 |
| `videoCatalogSyncService` | `VideoCatalogSyncService` | 同 `videoCatalogRepository` | 可 | 资源站目录 → 本地索引增量同步 |
| `videoConfigSyncJob` | `VideoConfigSyncJob` | job-starter 在 classpath 且 `config-sync-enabled=true` | 可 | `video.config.sync` 每 10 分钟 |
| `videoCatalogSyncJob` | `VideoCatalogSyncJob` | job-starter 在 classpath、`catalog-store-enabled=true` 且 `catalog-sync-enabled=true` | 可 | `video.catalog.sync` 每 5 分钟、`video.catalog.detail` 每 6 小时 |

## 5. 完整配置

配置前缀 `spring.video`（`VideoProperties`），其余取自 `application.yml` / `application-h2.yml`。

| 配置路径 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `server.port` | int | `18172` | 服务端口，无 context-path；前端 Vite 代理 `/video/api` 指向此端口 |
| `spring.application.name` | string | `video` | 应用名 |
| `spring.profiles.active` | string | `h2` | 默认 H2 自包含；接 MySQL 时切到自备的 mysql profile |
| `spring.video.enabled` | boolean | `true` | 视频模块总开关（`VideoAutoConfiguration` 装配条件） |
| `spring.video.catalog-url` | string | `https://cj.lziapi.com/api.php/provide/vod/` | MacCMS 兼容资源站采集接口；置空关闭分类浏览 |
| `spring.video.default-keyword` | string | `""` | 无关键词且分类浏览不可用时的兜底检索词 |
| `spring.video.max-results` | int | `60` | 单次聚合返回最大条目数 |
| `spring.video.detail-cache-size` | int | `500` | 详情内存缓存容量（按 originId） |
| `spring.video.connect-timeout` | int | `8000` | 连接超时（毫秒） |
| `spring.video.read-timeout` | int | `15000` | 读取超时（毫秒） |
| `spring.video.browse-keywords` | Map<String,String> | `{}` | 分类码（movie/tv/anime/variety/documentary）→ 资源站检索词映射 |
| `spring.video.live-enabled` | boolean | `true` | 电视直播开关（直播三 Bean 的装配条件） |
| `spring.video.live-channel-file` | string | `""` | 外部直播目录（.json / .m3u），空用内置 `video/live-channels.json` |
| `spring.video.live-allowed-hosts` | List<String> | `[]` | HLS 代理额外允许的主机后缀白名单 |
| `spring.video.live-proxy-max-bytes` | int | `8388608`（8MB） | HLS 代理单次响应最大字节数 |
| `spring.video.config-sync-enabled` | boolean | `true` | 配置同步任务注册开关 |
| `spring.video.config-sync-url` | string | `""` | 远程配置快照地址（`VideoConfigSnapshot` JSON），空则仅本地重载 |
| `spring.video.config-sync-overwrite` | boolean | `true` | 同步/导入是否覆盖已存在配置项 |
| `spring.video.catalog-store-enabled` | boolean | `true` | 本地索引 `video_info` 开关（需 MyBatis-Plus） |
| `spring.video.catalog-sync-enabled` | boolean | `true` | 目录同步任务注册开关 |
| `spring.video.catalog-sync-pages` | int | `3` | 每次增量同步拉取的资源站页数 |
| `spring.video.catalog-detail-refresh-limit` | int | `20` | 每轮连载详情刷新条数 |
| `spring.datasource.url`（h2 profile） | string | `jdbc:h2:file:./data/video_h2;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE` | H2 文件库，MODE=MySQL 兼容 |
| `spring.datasource.username` / `password`（h2） | string | `sa` / 空 | H2 凭据 |
| `spring.h2.console.enabled`（h2） | boolean | `true` | 开放 `/h2-console` 查看配置库 |
| `spring.sql.init.mode`（h2） | string | `never` | H2 建表由 `H2SchemaConfiguration` 显式执行 |
| `mybatis-plus.mapper-locations` | string | `classpath*:mapper/**/*.xml` | Mapper XML 扫描路径 |
| `plugin.cors.enable` / `plugin.log.enable` / `plugin.mybatis.enable` | boolean | `true` | 基础插件开启 |
| `plugin.oauth.enable` | boolean | `false` | 单机演示关闭认证过滤（开放 `/video/api`） |
| `plugin.redis.server.enable` | boolean | `false` | 自包含运行不启 Redis |
| `plugin.job.enable` / `plugin.job.role` | boolean / string | `true` / `SINGLE` | 启用 job-starter，单机自闭环（内置 Leader + 执行器） |
| `plugin.job.sync.in-memory` / `plugin.job.log.enabled` | boolean | `true` / `false` | job 同步模式与日志开关 |
| `plugin.sync.server.enable` / `plugin.sync.client.enable` | boolean | `false` / `false` | 关闭分布式同步 |
| `plugin.datasource.script.*`（h2） | - | `enable=true`、`scan-mode=ONCE`、`data-scan-mode=ONCE`、`migration-scan-mode=ALWAYS`、`continue-on-error=true`、`verbose=true` | 扫描 `classpath*:db/init/*.sql`（含各 starter 自带脚本） |

## 6. 使用方式

Maven 坐标（通常作为独立应用运行，而非被依赖）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-video-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

打包并启动（在 `spring-support-api-starter` 仓库根目录执行）：

```bash
# 1) 安装视频能力模块到本地仓库
mvn -pl spring-api-support-common-parent/spring-api-support-common-video-starter -am install -DskipTests
# 2) 打包应用（lib/ 与 config/ 随包输出）
mvn -pl spring-api-support-video-starter -am package -DskipTests
# 3) 启动（默认 h2 profile，端口 18172）
java -jar spring-api-support-video-starter/target/spring-api-support-video-starter-4.0.0.51.jar
```

启动后验证：`GET http://localhost:18172/video/api/video/sources`；Swagger UI `/swagger-ui.html`；H2 控制台 `/h2-console`（`jdbc:h2:file:./data/video_h2`，用户 `sa` 空密码）。前端开发时 `vue-support-video-starter` 的 Vite 代理 `/video/api` 已指向 `http://localhost:18172`。

依赖的数据库/中间件：

- **数据库**：默认 H2 文件库（./data/video_h2），建表由 `H2SchemaConfiguration` + `plugin.datasource.script` 完成；生产可切 MySQL（`mysql-connector-j` 已随包，需自备 mysql profile 数据源配置，本模块未内置 application-mysql.yml）。
- **中间件**：无强制外部中间件。Redis、OAuth 客户端、分布式同步默认全部关闭；job-starter 以 `SINGLE` 角色内嵌运行。

## 7. 使用场景

- **适用**：为 `vue-support-video-starter` 提供开箱即用的后端；单机/演示/内网自包含部署的视频资源站 + 电视直播；作为 `spring-api-support-common-video-starter` 能力的参考宿主。
- **不适用**：直接承载多租户、高并发生产媒资平台（默认关闭认证、job 为单机模式）；需要复杂媒资审核/版权/转码流程的场景。
- **与相邻模块取舍**：只想把视频检索/直播能力嵌入已有应用 → 直接依赖 `spring-api-support-common-video-starter` 自行装配；只需要通用配置中心能力 → 用 `spring-api-support-common-service-starter`；要一个能直接跑起来的成品 → 用本模块。

## 8. 扩展点

- **`VideoSettingStore`（接口）**：视频/直播配置的存储 SPI。默认装配 `SysSettingStore`（落 `sys_setting`）；无配置服务时降级 `VideoSettingStore.Noop`。可实现自定义存储并注册同名 Bean 覆盖。
- **`VideoIndex`（接口）**：视频本地索引抽象，默认实现 `VideoCatalogRepository`（MyBatis-Plus + `video_info`）。可在 `CatalogStoreConfiguration` 条件之外提供自定义实现。
- **全线 `@ConditionalOnMissingBean`**：`VideoPlatformService`、`LiveChannelService`、`HlsProxyService`、`VideoConfigSyncService` 等均可通过定义同名 Bean 替换。
- **数据源与直播目录外置**：`spring.video.catalog-url` 指向任意 MacCMS 兼容接口；`spring.video.live-channel-file` 或配置库 `video` 分组下的 `liveCatalog` 项可替换内置 `video/live-channels.json`。
- **job-starter `@Job` 注册**：本模块的三个任务均由 job-starter 扫描注册，可在治理端调整 cron 或按 `spring.video.*-enabled` 开关注册。
- 本模块自身无 Java SPI 文件（无 `META-INF/extensions`）；能力模块经 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册 `VideoAutoConfiguration`。

## 9. 常见问题

- **启动后配置接口报 `sys_setting` 不存在？** h2 profile 下由 `videoH2SchemaInitializer` 建表；确认 `spring.profiles.active=h2` 且 `db/h2/V1.0__init_video_h2.sql` 在 classpath。生产 MySQL 环境使用 `spring-api-support-common-service-starter` 自带的 `db/init/*.sql`（MySQL 方言），不要把 H2 脚本放进 `db/init/`（会被 flyway 合并 mojo 误并入 MySQL 脚本）。
- **直播频道播放不了或跨域失败？** 内置直播源为公开/官方 CDN，存在地区限制（央视官方源在中国大陆以外通常不可播）；可用 `spring.video.live-channel-file` 或配置库 `video` 分组下的 `liveCatalog` 项换成自有源。HLS 代理响应已带 `Access-Control-Allow-Origin: *`，额外 CDN 域名需加入 `spring.video.live-allowed-hosts`。
- **如何接入 MySQL？** 本模块未内置 mysql profile 文件；新增 `application-mysql.yml` 配置 `spring.datasource.*`（MySQL 方言建表脚本由 common-service-starter 提供），启动时 `--spring.profiles.active=mysql`。
- **`/video/api` 需要登录吗？** 默认 `plugin.oauth.enable=false`，接口开放（演示/内网定位）；接入 oauth 客户端后按其过滤规则携带凭据即可，视频接口本身无额外鉴权逻辑。
