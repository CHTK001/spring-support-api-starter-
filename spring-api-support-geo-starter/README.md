# spring-api-support-geo-starter

Geo 地理空间数据下载服务：基于 Spring Boot（Java 25 + 虚拟线程）的可独立运行 HTTP 服务，提供影像瓦片、DEM 高程、3D Tiles、Overpass OSM 矢量、Esri Wayback 历史影像的下载、拼接与 GeoTIFF 导出能力。在 spring-support-api 体系中属于**应用层**模块：它是 `spring-support-api-starter` 仓库内以 `com.chua.starter.geo.GeoApplication` 启动的完整服务（非 auto-configuration starter），向下依赖 `spring-support-common-starter`、`spring-support-swagger-starter`、`utils-support-common-starter`、`utils-support-image-starter` 等底层模块。

## 1. 架构图

```mermaid
flowchart TB
    subgraph EXT["外部服务"]
        TS["瓦片图源：Google / OSM / Esri / 高德 / 天地图"]
        AZ["AWS Terrain DEM（Terrarium）"]
        CB["Cesium Ion / 自定义 3D Tiles"]
        OV["Overpass API"]
        WB["Esri Wayback"]
    end

    subgraph APP["spring-api-support-geo-starter"]
        FE["FrontendController（SPA 前端路由）"]
        CT["Controller 层：13 个 Controller / 38 个端点"]
        SV["Service 层：9 个 Service 接口 + impl"]
        CF["装配与横切：GeoProperties / GeoTileSources / GeoCorsFilter"]
        UT["工具层：TileMathUtils / TerrariumDecoder"]
    end

    subgraph DEP["spring-support-* 依赖"]
        SW["spring-support-swagger-starter"]
        SC["spring-support-common-starter"]
        UI["utils-support-image-starter"]
        UC["utils-support-common-starter"]
    end

    FE --> CT
    CT --> SV
    CT --> CF
    SV --> UT
    SV --> TS
    SV --> AZ
    SV --> CB
    SV --> OV
    SV --> WB
    APP --> DEP
```

## 2. 核心流程图

以瓦片下载为例（`POST /v1/geo/tile/download`）：

```mermaid
flowchart TD
    A["POST /v1/geo/tile/download（DownloadRequest）"] --> B["参数校验：@NotNull / @Min"]
    B --> C["GeoTileSources 解析图源与天地图令牌"]
    C --> D["TaskManagerServiceImpl 创建任务（PENDING，UUID）"]
    D --> E["TileDownloaderServiceImpl：虚拟线程 + Semaphore 并发下载"]
    E --> F{"TileCacheService 缓存命中？"}
    F -->|是| G["读取 Caffeine 缓存"]
    F -->|否| H["java.net.http.HttpClient 拉取瓦片并写回缓存"]
    G --> I["TileMergerServiceImpl 按行列拼接图像"]
    H --> I
    I --> J["GeoTiffExporterImpl 导出 geotiff / png / jpeg / tiles / pbf（含 .prj）"]
    J --> K["TaskManagerServiceImpl 更新进度与状态"]
    K --> L["前端轮询 GET /v1/geo/tile/task/{taskId}"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 影像瓦片下载/估算/任务 | TileDownloadController、TileDownloaderServiceImpl、TaskManagerServiceImpl | `POST /v1/geo/tile/download`、`/estimate`；`GET /sources`、`/tasks`、`/task/{taskId}`；`POST /task/{taskId}/cancel`、`/task/{taskId}/export`；`DELETE /task/{taskId}` |
| 图源管理 | GeoTileSources、SourceController | `GET /v1/geo/source/all`；`POST /analyze`、`/custom` |
| DEM 高程 | DemController、DemDownloadServiceImpl、TerrariumDecoder | `POST /v1/geo/dem/estimate`、`/download`；`GET /sources` |
| 3D Tiles | Tiles3dController、Tiles3dServiceImpl | `POST /v1/geo/3dtiles/analyze`、`/download` |
| OSM 矢量 | OverpassController、OverpassServiceImpl | `POST /v1/geo/osm/query`、`/download` |
| Wayback 历史影像 | WaybackController、WaybackServiceImpl | `GET /v1/geo/wayback/versions`；`POST /download`、`/probe`、`/scan` |
| 瓦片合并与导出 | TileMergerServiceImpl、GeoTiffExporterImpl | `POST /v1/geo/tile/task/{taskId}/export`（导出嵌入下载流程） |
| 本地瓦片服务 | TilesServeController | `POST /v1/geo/tiles/serve` |
| 下载代理 | ProxyController | `POST /v1/geo/proxy/start` |
| AI 助手 | AssistantController | `GET /v1/geo/assistant/status`；`POST /chat`（SSE）、`/cancel` |
| 应用更新 | UpdateController | `GET /v1/geo/update/info`；`POST /install` |
| 全局设置 | SettingsController、GeoProperties | `GET/POST /v1/geo/settings` |
| 下载历史 | HistoryController、DownloadHistoryServiceImpl | `GET/POST /v1/geo/history`；`GET /page`；`DELETE /{id}`、`/clear`；`POST /{id}/pyramid` |
| 前端路由 | FrontendController | `GET /` → `forward:/index.html` |
| 跨域 / API 文档 | GeoCorsFilter、spring-support-swagger-starter | `swagger-ui.html`（Swagger/OpenAPI） |

## 4. Bean 能力矩阵

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| GeoApplication | `@SpringBootApplication` 启动类 | `scanBasePackages="com.chua.starter.geo"` | — | 应用入口（main）、开启 `@EnableAsync`/`@EnableScheduling` |
| GeoProperties | `@Component` + `@ConfigurationProperties(prefix = "geo")` | 组件扫描，无条件 | 默认否¹ | 承载 `geo.*` 全部配置项 |
| GeoTileSources | `@Component` | 组件扫描，无条件 | 默认否¹ | 内置 12 图源 + 按令牌动态生成天地图图源 |
| GeoCorsFilter | `@Component`、`@Order(1)`，实现 `jakarta.servlet.Filter` | 组件扫描，无条件 | 默认否¹ | CORS 放行、OPTIONS 预检短路 |
| TileCacheService | `@Service`，`@EventListener(ApplicationStartedEvent)` 初始化 | 组件扫描，无条件 | 默认否¹ | Caffeine LRU 瓦片缓存（24h 过期） |
| TileDownloaderServiceImpl | `@Service`，实现 TileDownloaderService | 组件扫描，无条件 | 默认否¹ | 虚拟线程 + Semaphore 并发下载瓦片 |
| TileMergerServiceImpl | `@Service`，实现 TileMergerService | 组件扫描，无条件 | 默认否¹ | 瓦片按坐标拼接为整幅图像 |
| GeoTiffExporterImpl | `@Service`，实现 GeoTiffExporter | 组件扫描，无条件 | 默认否¹ | geotiff/png/jpeg/tiles/pbf 导出，写 EPSG:3857 `.prj` |
| DemDownloadServiceImpl | `@Service`，实现 DemDownloadService | 组件扫描，无条件 | 默认否¹ | Terrarium DEM 下载、解码与拼接 |
| TaskManagerServiceImpl | `@Service`，实现 TaskManagerService | 组件扫描，无条件 | 默认否¹ | 内存任务状态机（ConcurrentHashMap） |
| DownloadHistoryServiceImpl | `@Service`，实现 DownloadHistoryService | 组件扫描，无条件 | 默认否¹ | 下载历史 JSON 文件持久化、分页 |
| OverpassServiceImpl | `@Service`，实现 OverpassService | 组件扫描，无条件 | 默认否¹ | Overpass 查询执行与下载任务 |
| WaybackServiceImpl | `@Service`，实现 WaybackService | 组件扫描，无条件 | 默认否¹ | Esri Wayback 版本列表/探测/扫描 |
| Tiles3dServiceImpl | `@Service`，实现 Tiles3dService | 组件扫描，无条件 | 默认否¹ | 3D Tiles tileset 解析与递归下载 |

> ¹ 本模块无 `@ConditionalOnXxx` 条件装配，也没有 META-INF 自动装配文件；Spring Boot 默认禁止同名 Bean 覆盖（`spring.main.allow-bean-definition-overriding=false`），如需替换实现，应在 `@ComponentScan` 中 `excludeFilters` 排除后注册自定义 Bean。

## 5. 完整配置

以下配置逐项核对自 `GeoProperties`（`@ConfigurationProperties(prefix = "geo")`）与 `src/main/resources/application.yml`、`src/main/resources/config/application-geo.yml`（后者随包复制到 `target/config/`，属 `geo` profile 专属文件）：

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `server.port` | int | 18171 | 服务端口（application.yml） |
| `server.servlet.context-path` | String | /geo/api | 上下文路径，所有接口前缀 |
| `spring.application.name` | String | geo | 应用名 |
| `profiles.active` | String | dev | application.yml 中写在顶层（不在 `spring:` 下），实际不会作为 `spring.profiles.active` 生效 |
| `spring.autoconfigure.exclude` | List | MongoAutoConfiguration、AiConfiguration | 排除 Mongo 与 AI 自动装配 |
| `management.endpoints.web.exposure.include` | String | health,info | Actuator 暴露端点 |
| `plugin.mybatis.data.scope.enable` | boolean | false | 关闭 mybatis 数据权限插件 |
| `geo.tile.size` | int | 256 | 瓦片像素大小 |
| `geo.tile.max-concurrency` | int | 50 | 最大并发下载数 |
| `geo.tile.retry-times` | int | 2 | 失败重试次数 |
| `geo.tile.timeout-seconds` | int | 15 | 单瓦片请求超时（秒） |
| `geo.tile.delay-ms` | int | 20 | 请求间隔（毫秒），用于限流 |
| `geo.tile.cache-enabled` | boolean | true | 是否启用本地瓦片缓存 |
| `geo.tile.cache-max-size-mb` | int | 2048 | 缓存容量上限（MB） |
| `geo.tile.default-zoom` | int | 15 | 默认缩放级别（仅代码默认，yml 未配置） |
| `geo.export.compression` | String | lzw | TIFF 压缩：none/lzw/deflate |
| `geo.export.build-pyramid` | boolean | true | 是否构建影像金字塔 |
| `geo.export.generate-sidecars` | boolean | true | 是否生成 `.prj` 投影侧面文件 |
| `geo.proxy.enabled` | boolean | false | 下载是否走代理 |
| `geo.proxy.url` | String | "" | 代理地址，如 `http://127.0.0.1:7890` |
| `geo.tianditu-token` | String | 无 | 天地图令牌（仅代码字段，yml 未配置；也可请求级传入） |
| `geo.allow-invalid-certs` | boolean | false | 允许无效 HTTPS 证书（有安全风险，生产禁用） |

## 6. 使用方式

Maven 坐标（父 POM：`com.chua:spring-support-api-parent:4.0.0.51`）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-geo-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

> 注意：本模块是**可运行应用**而非可复用 starter，推荐按下方步骤打包启动，而不是引入到其它业务工程。

启动/接入步骤：

1. **构建**：在本模块目录执行 `mvn clean package`，产出 `target/spring-api-support-geo-starter-4.0.0.51.jar`，依赖复制到 `target/lib/`、配置复制到 `target/config/`（manifest 含 `Main-Class: com.chua.starter.geo.GeoApplication` 与 `Class-Path: config/`）。
2. **启动**：`java -jar target/spring-api-support-geo-starter-4.0.0.51.jar`（保持 `config/` 与 jar 同级）；开发期可用 `mvn spring-boot:run`。
3. **验证**：浏览器打开 `http://localhost:18171/geo/api/swagger-ui.html`；健康检查 `http://localhost:18171/geo/api/actuator/health`。
4. **覆盖配置**：修改 `config/application-geo.yml`（该文件属 `geo` profile 专属配置，需以 `--spring.profiles.active=geo` 启动才会加载），或以启动参数覆盖，如 `--geo.tile.max-concurrency=80 --geo.tianditu-token=xxx`。

依赖的数据库/中间件：**无**。无 JDBC/Redis/MQ 依赖——任务状态存内存（`TaskManagerServiceImpl`），下载历史为 JSON 文件（`DownloadHistoryServiceImpl`），瓦片缓存为进程内 Caffeine。仅需能访问外网图源与 Overpass API、Cesium Ion、AWS Terrain 等 HTTP 服务。前端配套工程为 `vue-support-parent-starter/apps/vue-support-geo-starter`。

## 7. 使用场景

**适用：**

- 需要自托管的地理数据下载后端：批量抓取影像瓦片、DEM 高程、3D Tiles、OSM 矢量，并导出 GeoTIFF/PNG/JPEG。
- 作为 `vue-support-geo-starter` 前端的配套 API 服务（跨域已由 `GeoCorsFilter` 放行）。
- 桌面端 geo-downloader（Rust + Tauri）的服务器化替代部署。

**不适用：**

- 作为依赖引入其它 Spring Boot 应用复用其端点/Bean：本模块没有 META-INF 自动装配文件，是完整应用，引入即把整套地理下载端点带入宿主（违反 api 层「只放契约与装配」的定位）。
- 专业 GIS 空间分析（投影变换、拓扑运算、大场景金字塔）等依赖 GDAL/PostGIS 的场景；本模块为轻量 ImageIO 实现。

**与相邻模块取舍：**

- API 文档统一走 `spring-support-swagger-starter`，不要在本模块重复引入 springdoc。
- 图像编解码复用 `utils-support-image-starter`，不在本模块另造轮子。
- AI 能力已被 `application.yml` 显式排除（`AiConfiguration`）：本模块不依赖 `spring-api-support-common-ai-starter`；如需真实 AI 助手应另行接入，而非在本模块内实现。

## 8. 扩展点

- **Service 接口族可替换**：`TileDownloaderService`、`TileMergerService`、`GeoTiffExporter`、`DemDownloadService`、`TaskManagerService`、`DownloadHistoryService`、`OverpassService`、`WaybackService`、`Tiles3dService` 均为接口（`service/`）+ 默认实现（`service/impl/`），可注册自定义实现替换。
- **自定义图源**：`POST /v1/geo/source/custom` 注册 `CustomTileSource`；`POST /v1/geo/source/analyze` 解析任意瓦片 URL 模板；`GeoTileSources.getAllSources(token)` 按令牌动态生成天地图 img/cia/vec/cva 4 个图源。
- **下载请求预留能力**：`DownloadRequest` 支持 `zoomMax`/`zoomLevels` 多级下载、`polygon`/`cropToShape` 多边形裁剪、`overlaySources` 叠加图源。
- **输出格式**：`OutputFormat` 枚举（geotiff/png/jpeg/tiles/pbf）可扩展新格式。
- **无 META-INF SPI**：无 `spring.factories`、无 `AutoConfiguration.imports`；AI 助手为预留能力，未配置外部 LLM 时 `AssistantController` 返回模拟响应。

## 9. 常见问题

1. **天地图图源拿不到 / 403**：未配置令牌时 `GeoTileSources` 不会生成 `tianditu_*` 图源。在 `config/application-geo.yml` 配置 `geo.tianditu-token`，或在下载请求中传 `tiandituToken`。
2. **服务重启后任务消失**：`TaskManagerServiceImpl` 将任务状态存于内存 `ConcurrentHashMap`，重启即清空；仅「下载历史」通过 `DownloadHistoryServiceImpl` 以 JSON 文件持久化。
3. **下载慢、403 或被限流**：调低 `geo.tile.max-concurrency`、调大 `geo.tile.delay-ms` 与 `geo.tile.retry-times`；商业图源（Google/高德等）存在反爬与配额，必要时配置 `geo.proxy.url` 走代理。
4. **接口 404**：所有接口挂在 `server.servlet.context-path=/geo/api` 下，完整地址形如 `http://localhost:18171/geo/api/v1/geo/tile/sources`；自签名证书报错可用 `geo.allow-invalid-certs=true` 临时放开（生产禁用）。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无 `@ConditionalOnProperty` 总开关（GeoProperties 组件扫描无条件装配）；`geo.proxy.enabled` 为字段开关、缺省 false，详见 §5 配置总表 |
| HTTP 端点 | 支持 | `/v1/geo/**`（瓦片/下载/历史/导出/任务，见 §3 表）+ `GET /` 前端转发与 Swagger |
| SPI 提供与消费 | 不支持 | 无 `META-INF` SPI 索引、无 `@Spi` 登记（模块为完整应用而非可复用 starter，见 §8） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无总开关） | 组件扫描无条件装配（无 `@ConditionalOnProperty`、无自动配置 imports） | 随应用启动生效；`geo.proxy.enabled` 字段缺省 false、开启才走代理下载 |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["geo（壳）"]
  EXT0["spring-support-common-starter"] --> CUR
  EXT1["spring-support-swagger-starter"] --> CUR
  EXT2["utils-support-image-starter"] --> CUR
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：无
- **外部基础 starter（编译期）**：`spring-support-common-starter`、`spring-support-swagger-starter`、`utils-support-image-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

