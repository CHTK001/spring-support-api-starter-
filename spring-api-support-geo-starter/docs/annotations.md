# spring-api-support-geo-starter · 注解说明与使用流程

> 从源码自动统计（2026-12-18）：只列本模块实际出现的注解。

| 注解 | 次数 | 示例位置 |
| --- | --- | --- |
| `@ConfigurationProperties` | 1 | `spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/config/GeoProperties.java:15` |
| `@RestController` | 13 | `spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/AssistantController.java:27`<br>`spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/DemController.java:32`<br>`spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/controller/HistoryController.java:22` |
| `@Component` | 3 | `spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/config/GeoCorsFilter.java:17`<br>`spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/config/GeoProperties.java:14`<br>`spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/config/GeoTileSources.java:16` |
| `@Service` | 10 | `spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/service/impl/DemDownloadServiceImpl.java:32`<br>`spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/service/impl/DownloadHistoryServiceImpl.java:26`<br>`spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/service/impl/GeoTiffExporterImpl.java:23` |
| `@EventListener` | 1 | `spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/service/TileCacheService.java:48` |

## 使用流程（按注解）

### `@ConfigurationProperties` 配置绑定

1. 前缀见 `docs/configuration.md`。
2. 在 `application.yml` 写同前缀键；字段名按 kebab-case 绑定。
3. 宿主需 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册该属性类（本模块已用 `@AutoConfiguration` 登记时由自动配置完成）。

### `@RestController` / `@RequestMapping`

1. 控制器自动扫描需宿主组件扫描到本模块包，或经本模块 `@AutoConfiguration` 的 `@ComponentScan` 注册。
2. 路由基础路径见 `docs/architecture.md` 的控制器表；鉴权用 `@Permission` / `@TokenForIgnore` 二选一，不留裸端点。

> 若本模块使用 `@AutoConfiguration`，其类必须同时登记在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（文件名本身就是契约，写错整份文件不被读取）。
