# spring-api-support-geo-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 82 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 14"]
  L_Service["Service · 9"]
  L_ServiceImpl["ServiceImpl · 8"]
  L_Filter["Filter · 1"]
  L_Application["Application · 1"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Filter
  L_Filter -.-> L_Application
```

| 层 | 文件数 |
| --- | --- |
| Controller | 14 |
| Service | 9 |
| ServiceImpl | 8 |
| Filter | 1 |
| Application | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_geo_pojo["com.chua.starter.geo.pojo · 23"]
  P_com_chua_starter_geo_service["com.chua.starter.geo.service · 19"]
  P_com_chua_starter_geo_model["com.chua.starter.geo.model · 18"]
  P_com_chua_starter_geo_controller["com.chua.starter.geo.controller · 14"]
  P_com_chua_starter_geo_config["com.chua.starter.geo.config · 3"]
  P_com_chua_starter_geo_exception["com.chua.starter.geo.exception · 2"]
  P_com_chua_starter_geo_util["com.chua.starter.geo.util · 2"]
  P_com_chua_starter_geo["com.chua.starter.geo · 1"]
```

## 3. 入口与使用流程

- 启动类：`GeoApplication`（spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/GeoApplication.java）
- 流程：`main()` → Spring Boot 装配（`@SpringBootApplication`）→ 加载 `AutoConfiguration.imports` 与组件扫描 → 绑定 `plugin.*` 配置 → 数据源/迁移脚本执行 → Web 容器监听 → 控制器/SPI 对外提供能力。`

| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| AssistantController | `/v1/geo/assistant` | 3 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/AssistantController.java |
| DemController | `/v1/geo/dem` | 3 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/DemController.java |
| FrontendController | `/` | 1 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/FrontendController.java |
| HistoryController | `/v1/geo/history` | 6 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/HistoryController.java |
| OverpassController | `/v1/geo/osm` | 2 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/OverpassController.java |
| ProxyController | `/v1/geo/proxy` | 1 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/ProxyController.java |
| SettingsController | `/v1/geo/settings` | 2 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/SettingsController.java |
| SourceController | `/v1/geo/source` | 3 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/SourceController.java |
| TileDownloadController | `/v1/geo/tile` | 8 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/TileDownloadController.java |
| TileProxyController | `/v1/geo/tile-proxy` | 1 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/TileProxyController.java |
| Tiles3dController | `/v1/geo/3dtiles` | 2 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/Tiles3dController.java |
| TilesServeController | `/v1/geo/tiles` | 1 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/TilesServeController.java |
| UpdateController | `/v1/geo/update` | 2 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/UpdateController.java |
| WaybackController | `/v1/geo/wayback` | 4 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/WaybackController.java |
| GlobalExceptionHandler | `/` | 0 | spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/exception/GlobalExceptionHandler.java |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
