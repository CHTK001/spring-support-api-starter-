模块：spring-api-support-geo-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-geo-starter｜构建：pom.xml｜最后更新：2026-12-16

## 1. 模块说明

- 一句话定位：Geo 地理空间数据下载服务（spring-api-support-geo-starter，spring-support-api-starter/spring-api-support-geo-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：@SpringBootApplication GeoApplication
- 协作契约：提供 SPI：无；消费 SPI：无（ServiceProvider.of 命中 0 处）
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 AssistantController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/AssistantController.java；端点 /cancel、/chat、/status 等 4 项 |
| 控制器 DemController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/DemController.java；端点 /download、/estimate、/sources 等 4 项 |
| 控制器 FrontendController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/FrontendController.java；端点 / |
| 控制器 HistoryController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/HistoryController.java；端点 /{id}、/{id}/pyramid、/clear 等 5 项 |
| 控制器 OverpassController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/OverpassController.java；端点 /download、/query、/v1/geo/osm |
| 控制器 ProxyController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/ProxyController.java；端点 /start、/v1/geo/proxy |
| 控制器 SettingsController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/SettingsController.java；端点 /v1/geo/settings |
| 控制器 SourceController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/SourceController.java；端点 /all、/analyze、/custom 等 4 项 |
| 控制器 TileDownloadController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/TileDownloadController.java；端点 /download、/estimate、/sources 等 8 项 |
| 控制器 Tiles3dController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/Tiles3dController.java；端点 /analyze、/download、/v1/geo/3dtiles |
| 控制器 TilesServeController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/TilesServeController.java；端点 /serve、/v1/geo/tiles |
| 控制器 UpdateController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/UpdateController.java；端点 /info、/install、/v1/geo/update |
| 控制器 WaybackController | 支持 | spring-support-api-starter/spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/WaybackController.java；端点 /download、/probe、/scan 等 5 项 |
| 前端瓦片代理（`GET /v1/geo/tile-proxy/{source}/{z}/{x}/{y}`） | 支持 | `TileProxyController` + `GeoTileSources` + `TileDownloaderServiceImpl`；2026-12-16 实测天地图四层真实出图：`tianditu_vec` 200 png 28470、`tianditu_cva` 200 png 4118、`tianditu_img` 200 jpeg 22704、`tianditu_cia` 200 png 16639；tk 只在服务端，URL 不含 tk（报告 `06-设计系统与组件/ReMap二维地图`） |
| 瓦片代理越界与白名单校验 | 支持 | 未知图源 → 404、`z>22`/负数 → 400、`z>source.maxZoom` → 400；2026-12-16 实测 `unknown_src`=404、`z=99`=400 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-geo-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（无总开关口径 + `geo.proxy.enabled` 字段开关）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）
- ~~天地图瓦片 URL 子域拼错导致代理恒 502 修复~~（2026-12-16，证据：`GeoTileSources.makeTianditu` 原按图层名首字母拼 `https://tv.tianditu.gov.cn`（NXDOMAIN）→ 改为 `https://t{s}.tianditu.gov.cn/{layer}_w/wmts` + 子域 `t0~t7`、WMTS 参数改回官方大写键与 `STYLE=default`；`mvn -o package` EXIT=0；四层瓦片实测 200，浏览器 36 张瓦片真实解码 256×256）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：AssistantController、DemController、FrontendController、GeoApplication、HistoryController、OverpassController、ProxyController；瓦片链路 `TileProxyController`（端点）→ `GeoTileSources`（URL 模板）→ `TileDownloaderServiceImpl`（下载 + 浏览器 UA/Referer + 可选代理）。
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 3 个内部模块；天地图 tk 只从 `geo.tianditu-token`（yml 已暴露 `GEO_TIANDITU_TOKEN` 环境变量占位）取，前端 URL 不拼 tk。
- 易踩坑：①天地图只有 `t0~t7` 数字子域，**没有** `tv/ti/tc/tt` 字母子域（NXDOMAIN 会被 Java 包装成 `ConnectException`，表象极像"网络不通"）；②WMTS 参数是 `SERVICE/REQUEST/VERSION/LAYER/STYLE/TILEMATRIXSET/FORMAT/TILEMATRIX/TILEROW/TILECOL` 大写键，写成小写键或 `styles=default` 会与官方不匹配；③天地图 tk 是浏览器端类型，服务端取图必须带浏览器 UA 与 `Referer: https://www.tianditu.gov.cn/`，否则 403 `301012 Key权限类型错误`；④`target/config/` 经 jar manifest `Class-Path: config/` 进入 classpath，改 `src/main/resources` 后必须重新 `package` 才会生效（只改源码重启会继续读旧配置）。
- 最近一次大任务结论：2026-12-16 修复天地图子域拼错（代理恒 502）并完成四层真实出图 + 浏览器 36 张瓦片解码取证；报告 `06-设计系统与组件/ReMap二维地图/ReMap二维地图.md` §2.1/§3-7。
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
