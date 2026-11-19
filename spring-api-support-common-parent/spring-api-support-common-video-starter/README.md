# spring-api-support-common-video-starter

通用视频服务 starter：为前端 [`vue-support-video-starter`](../../../vue-support-parent-starter/apps/vue-support-video-starter) 提供点播聚合检索、分类浏览、视频详情与电视直播（HLS 反向代理）的完整 REST 能力。在 `spring-support-api` 体系中属于**应用层 common 能力模块**（`spring-api-support-common-parent` 之下）：向下依赖 `utils-support-*` 基础层与 `spring-support-*` 中间件层，自身不实现数据源，只做编排与装配。

## 1. 架构图

```mermaid
flowchart TB
    HOST["宿主应用"]

    subgraph MOD["spring-api-support-common-video-starter"]
        direction TB
        CT["Controller 层<br/>VideoSearchController / LiveChannelController / VideoConfigController"]
        SV["Service 层<br/>VideoPlatformService / LiveChannelService / HlsProxyService<br/>VideoSettingService / VideoCatalogSyncService / VideoConfigSyncService"]
        DA["数据访问层<br/>VideoCatalogRepository（video_info）<br/>SysSettingStore（sys_setting, group=video）"]
        CT --> SV --> DA
    end

    subgraph CORE["必选依赖"]
        WEB["spring-boot-starter-web"]
        SWG["spring-support-swagger-starter"]
        USC["utils-support-common-starter"]
    end

    subgraph OPT["可选依赖（按 classpath 条件装配）"]
        CSS["spring-api-support-common-service-starter<br/>SysSettingService / MyBatis-Plus / 视频 SPI"]
        JOB["spring-support-job-starter（@Job 调度）"]
    end

    subgraph EXT["外部资源"]
        MYSQL[("MySQL<br/>video_info / sys_setting")]
        SPI["视频 SPI（utils-support-datasearch-starter）<br/>VideoSearchService + ResourceProvider"]
        MAC["MacCMS 资源站（catalog-url）"]
        LIVE["直播源 HLS / m3u8"]
        CLIENT["MacCmsCatalogClient"]
    end

    HOST --> MOD
    MOD --> CORE
    MOD -.-> OPT
    DA --> MYSQL
    SV --> SPI
    SV --> CLIENT --> MAC
    SV --> LIVE
```

## 2. 核心流程图

以最核心的列表检索 `GET /video/api/video/list` 为例（详情走「缓存 → 本地索引 → 资源站 → 聚合兜底」的同类降级链）：

```mermaid
flowchart TD
    A["GET /video/api/video/list<br/>keyword / videoType / year / district / tag / page / pageSize"] --> B["VideoSearchController.list()"]
    B --> C["VideoPlatformService.list()"]
    C --> D{"本地索引可用且库中有数据？<br/>VideoCatalogRepository"}
    D -- "是" --> E["本地库过滤 + 排序 + 分页后直接返回<br/>（纯筛选查空即为空，不回落）"]
    D -- "否（库空 / 未装配 / 查询异常）" --> F{"携带 keyword？"}
    F -- "是" --> G["VideoSearchService SPI 多源聚合检索<br/>（MacCMS / 豆瓣 / B站 / 网盘…并发）"]
    F -- "否" --> H["分类浏览：browse-keywords 命中 → SPI 检索<br/>否则 MacCmsCatalogClient 拉最新资源"]
    G --> I["按 originId 去重 → 分类/年份/地区/标签过滤<br/>→ max-results 截断 → 顺手回写本地索引"]
    H --> I
    I --> J["ReturnResult.ok(列表)"]
    E --> J
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
| --- | --- | --- |
| 视频列表与多源检索 | `VideoSearchController`、`VideoPlatformService` | `GET /video/api/video/list` |
| 视频详情（含播放线路） | `VideoPlatformService`、`MacCmsCatalogClient` | `GET /video/api/video/{id}` |
| 已注册数据源查询 | `VideoPlatformService` | `GET /video/api/video/sources` |
| 直播分组 / 频道目录 | `LiveChannelController`、`LiveChannelService`、`LiveCatalogLoader` | `GET /video/api/live/groups`、`/channels`、`/channel/{id}` |
| HLS 反向代理 | `HlsProxyService` | `GET /video/api/live/{id}/play.m3u8`、`GET /video/api/live/{id}/resource` |
| 配置读取 / 热加载 / 迁移 | `VideoConfigController`、`VideoSettingService`、`VideoConfigSyncService` | `GET /video/api/config`、`/config/export`、`POST /config/import`、`/config/sync`、`/config/reload` |
| 目录同步（资源站 → 本地索引） | `VideoCatalogSyncService`、`VideoCatalogSyncJob` | `POST /video/api/config/catalog/sync`、`POST /config/catalog/detail/refresh`；@Job `video.catalog.sync`、`video.catalog.detail` |
| 配置定时同步 | `VideoConfigSyncJob` | @Job `video.config.sync`（默认每 10 分钟） |

所有接口统一返回 `ReturnResult` 信封（成功码 `00000`），并带 Swagger 注解（`@Tag` / `@Operation`）。

## 4. Bean 能力矩阵

自动装配入口：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `com.chua.starter.video.config.VideoAutoConfiguration`。模块总开关 `spring.video.enabled`（默认 `true`）。

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
| --- | --- | --- | --- | --- |
| `videoSettingService` | `VideoSettingService` | 模块启用 | 可（`@ConditionalOnMissingBean`） | video 分组配置快照的播种、解析与热加载 |
| `videoPlatformService` | `VideoPlatformService` | 模块启用 | 可 | 列表/详情编排：本地索引 → SPI 聚合 → MacCMS |
| `videoConfigSyncService` | `VideoConfigSyncService` | 模块启用 | 可 | 拉取远程配置快照并热加载 |
| `videoSearchController` | `VideoSearchController` | 模块启用 | 可 | `/video/api/video/**` |
| `liveCatalogLoader` | `LiveCatalogLoader` | 模块启用 | 可 | 加载内置/外部直播目录（JSON / m3u） |
| `liveChannelService` | `LiveChannelService` | 模块启用且 `live-enabled=true` | 可 | 直播分组/频道目录，启动播种与热加载 |
| `hlsProxyService` | `HlsProxyService` | 同上 | 可 | m3u8 重写、分片代理、同根域白名单防 SSRF |
| `liveChannelController` | `LiveChannelController` | 同上 | 可 | `/video/api/live/**` |
| `videoConfigController` | `VideoConfigController` | 模块启用 | 可 | `/video/api/config/**` |
| `sysSettingStore` | `SysSettingStore`（实现 `VideoSettingStore`） | classpath 存在 `com.chua.starter.service.SysSettingService` | 可 | 配置落库到 `sys_setting`（缺失时回退 `Noop` + 内置 JSON） |
| `videoConfigSyncJob` | `VideoConfigSyncJob` | classpath 存在 job-starter `@Job` 且 `config-sync-enabled=true` | 可 | 注册 `video.config.sync` 定时任务 |
| `videoCatalogRepository` | `VideoCatalogRepository`（实现 `VideoIndex`） | classpath 存在 MyBatis-Plus `BaseMapper` 且 `catalog-store-enabled=true` | 可 | `video_info` 本地索引读写（`@MapperScan` 扫描 `repository.mapper`） |
| `videoCatalogSyncService` | `VideoCatalogSyncService` | 同 `videoCatalogRepository` | 可 | 目录增量同步与连载详情刷新 |
| `videoCatalogSyncJob` | `VideoCatalogSyncJob` | `videoCatalogRepository` 条件 + job-starter + `catalog-sync-enabled=true` | 可 | 注册 `video.catalog.sync` / `video.catalog.detail` 任务 |

## 5. 完整配置

本模块是库（starter），`src/main/resources` 下**没有 `application*.yml`**：服务端口、数据源连接、中间件地址均由宿主应用的配置决定。模块自身只绑定前缀 `spring.video`（`VideoProperties`），全部字段如下，均有默认值、可零配置启动：

| 配置路径 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `spring.video.enabled` | boolean | `true` | 模块总开关 |
| `spring.video.catalog-url` | String | `https://cj.lziapi.com/api.php/provide/vod/` | MacCMS 兼容采集地址，置空关闭分类浏览 |
| `spring.video.default-keyword` | String | 空 | 分类浏览不可用时的兜底检索词 |
| `spring.video.max-results` | int | `60` | 单次聚合返回上限 |
| `spring.video.detail-cache-size` | int | `500` | 详情 LRU 缓存容量（按 originId） |
| `spring.video.connect-timeout` | int | `8000` | 上游连接超时（毫秒） |
| `spring.video.read-timeout` | int | `15000` | 上游读取超时（毫秒） |
| `spring.video.browse-keywords` | Map&lt;String,String&gt; | 空 | 分类码 → 检索词映射，如 `movie: 电影` |
| `spring.video.live-enabled` | boolean | `true` | 直播模块开关 |
| `spring.video.live-channel-file` | String | 空 | 外部直播目录：`.json` / `.m3u` / `.m3u8`；置空用内置 `video/live-channels.json` |
| `spring.video.live-allowed-hosts` | List&lt;String&gt; | 空 | HLS 代理额外允许的主机后缀白名单 |
| `spring.video.live-proxy-max-bytes` | int | `8388608` | 代理单次响应最大字节数（8MB） |
| `spring.video.config-sync-enabled` | boolean | `true` | 配置同步任务开关（需 job-starter） |
| `spring.video.config-sync-url` | String | 空 | 远程配置快照（`VideoConfigSnapshot` JSON）地址 |
| `spring.video.config-sync-overwrite` | boolean | `true` | 同步是否覆盖已存在配置项 |
| `spring.video.catalog-store-enabled` | boolean | `true` | 本地索引开关（需 MyBatis-Plus） |
| `spring.video.catalog-sync-enabled` | boolean | `true` | 目录同步任务开关（需 job-starter） |
| `spring.video.catalog-sync-pages` | int | `3` | 每轮目录同步拉取页数 |
| `spring.video.catalog-detail-refresh-limit` | int | `20` | 每轮连载详情刷新条数上限 |

**配置数据库存储**（宿主引入 `spring-api-support-common-service-starter` 时启用）：视频/直播配置持久化在通用配置表 `sys_setting` 的 `video` 分组，可通过 `/v2/setting/list?sysSettingGroup=video` 维护：

| 配置名称 | 类型 | 说明 |
| --- | --- | --- |
| `catalogUrl` | String | 采集地址（优先于 `spring.video.catalog-url`） |
| `defaultKeyword` | String | 兜底检索词 |
| `browseKeywords` | JSON | 分类码 → 检索词映射 |
| `liveCatalog` | JSON | 直播目录整段（分组 + 频道 + 候选源） |

> 兼容早期按行存储的 `liveGroup.* / liveChannel.* / liveSource.*`（读取时优先整段 JSON）。
> 存量库若 `sys_setting_value` 不是 `TEXT`，超长直播目录会被拒绝写入（模块自动回退内置 JSON），需手动执行：
> `ALTER TABLE sys_setting MODIFY COLUMN sys_setting_value TEXT NULL COMMENT '配置值 - 配置项的值';`

## 6. 使用方式

Maven 坐标（版本随 `spring-api-support-common-parent`，当前 `4.0.0.51`）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-video-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

接入步骤：

1. 引入依赖后即自动装配（`AutoConfiguration.imports`），无需手工注册 Bean。
2. 可选引入 `spring-api-support-common-service-starter`：启用 `sys_setting` 配置落库，并传递引入 MyBatis-Plus 与 `utils-support-datasearch-starter` 视频 SPI（MacCMS / 豆瓣 / B 站 / 网盘等多源实现）。
3. 可选引入 `spring-support-job-starter`：启用 `video.config.sync`、`video.catalog.sync`、`video.catalog.detail` 三个 `@Job` 定时任务（多实例由 leader election 保证单节点执行）。
4. 数据库：MySQL。`video_info` 建表脚本随模块交付：`src/main/resources/db/init/V1.0__init_all_api_common_video.sql`（脚本模式 `ONCE`，空库自动执行）；`sys_setting` 由通用配置服务建表。
5. 按需覆盖 `spring.video.*`；不配置时走默认值与内置直播目录。
6. 前端对接 `vue-support-video-starter`，开发环境经 Vite 代理 `/video/api` → 宿主端口。

依赖的数据库 / 中间件：MySQL（启用本地索引或配置落库时必需）；无 Redis、MQ、Nacos 强依赖；运行期需能访问 MacCMS 资源站与直播源（出站 HTTP）。

## 7. 使用场景

- **适用**：宿主应用需要「视频资源中心」——点播聚合检索、分类浏览、详情播放、电视直播，且前端使用 `vue-support-video-starter`。
- **不适用**：与视频/直播无关的纯业务服务。依赖即带入：引入后会装配 3 个 Controller 与（可选）定时任务，无视频诉求的宿主不要引入。
- **与相邻模块取舍**：
  - 只需要视频检索 SPI（不要 REST / 直播 / 落库）→ 直接依赖 `utils-support-datasearch-starter`；
  - 需要独立部署的视频平台应用（含 H2 profile 脚本）→ 同仓应用层模块 `spring-api-support-video-starter`（与 `spring-api-support-common-parent` 同级目录）；
  - 通用系统配置管理 → `spring-api-support-common-service-starter` 的 `/v2/setting`，本模块只是其 `video` 分组的一个使用方。

## 8. 扩展点

- **视频数据源 SPI**：`com.chua.common.support.datasearch.video.spi.VideoSearchService` + `ResourceProvider`（`ServiceProvider` SPI）。新增数据源实现后，聚合检索自动纳入，并出现在 `GET /video/api/video/sources`。
- **配置存储 SPI**：`VideoSettingStore` 接口（默认实现 `SysSettingStore` 与降级 `Noop`），可实现自定义配置存储并注册为 Bean。
- **本地索引 SPI**：`VideoIndex` 接口（刻意不引用 MyBatis-Plus 类型；默认实现为 MyBatis-Plus 的 `VideoCatalogRepository`），可替换为其他持久化方案。
- **Bean 级覆盖**：全部 14 个 Bean 均标注 `@ConditionalOnMissingBean`，可按类型/名称覆盖。
- **直播目录外置**：`spring.video.live-channel-file` 支持外部 `.json` 目录或 `.m3u/.m3u8` 播放列表。
- 除此之外无其他预留 SPI。

## 9. 常见问题

1. **列表接口查不到数据？** 本地索引「纯筛选查空即为空」，不跨条件回落；带关键词时本地未命中才回落上游。请确认 `video_info` 已有数据（可 `POST /video/api/config/catalog/sync` 手动同步）、`spring.video.catalog-url` 是否可达。
2. **直播 m3u8 代理 403 / 播放失败？** 代理仅允许与频道源同根域的地址（防 SSRF）；跨 CDN 分片需把域名后缀加入 `spring.video.live-allowed-hosts`；响应超过 `spring.video.live-proxy-max-bytes` 会被拒绝。
3. **改了配置不生效？** 配置数据库优先于 yml：在 `/v2/setting` 修改后调用 `POST /video/api/config/reload` 热加载，或等待 `video.config.sync` 任务（默认每 10 分钟）自动收敛；多实例经共享配置库收敛。
4. **未引入数据库 / MyBatis-Plus 会怎样？** `CatalogStoreConfiguration` 不装配，列表与详情自动直连资源站（行为与旧版一致），配置回退内置 `video/live-channels.json` 与 `spring.video.*`，模块仍可正常启动。
