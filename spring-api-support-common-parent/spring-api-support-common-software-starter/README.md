# spring-api-support-common-software-starter

软件资源维护：软件目录扫描、提供商 SPI、版本检查/下载任务与运行事件全量 SSE。本模块是 UpdateProvider 的服务端面（目录/提供商/版本/任务/事件/设置六组管理端点），全部需管理员权限。

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-parent</artifactId>
    <version>4.0.0.51</version>
</dependency>
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-software-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

## 1. 架构与边界

- **装配入口**：`SoftwareAutoConfiguration`（`@Configuration` + `@ComponentScan("com.chua.starter.software")` + `@MapperScan("com.chua.starter.software.mapper")`，类级无开关）。构造时调 `importBuiltinIfAbsent()` 把内置提供商模板幂等导入（失败只 warn 且不阻断启动，可在提供商页手动再导）。
- **全部管理端点管理员门控**：六个控制器类级均 `@Permission(role={"ADMIN","SUPER_ADMIN"})`，且本模块对普通用户无公开面。
- **职责切分**：目录（`directories`）管扫描根与探测；提供商（`providers`）管软件源与版本检查/批量检查；软件（`softwares`）管目录条目与版本聚合；版本文件（`versions`）管文件下载/删除；任务（`jobs`）管检查/下载任务生命周期（取消/重试）；事件（`events`）管任务事件的列表与追加；设置（`settings`）管全局设置读写。底层下载/版本目录能力在 utils `UpdateProvider`，本模块只做服务端编排与持久化（R3）。

```mermaid
flowchart LR
    ui["管理页（管理员）"] --> dirs["directories<br/>扫描/探测"]
    ui --> prov["providers<br/>源/检查/批量检查"]
    ui --> soft["softwares<br/>目录条目/版本聚合"]
    ui --> ver["versions<br/>文件下载/删除"]
    ui --> job["jobs<br/>任务取消/重试"]
    ui --> evt["events<br/>事件追加 + SSE 推送面"]
    dirs --> up["utils UpdateProvider<br/>版本目录/下载"]
    prov --> up
    soft --> up
```

## 2. HTTP 端点

| 控制器 | 路径 | 端点 |
|---|---|---|
| `SoftwareDirectoryController` | `/ms/software/directories` | 列表/详情/新增/更新/删除、`GET /{id}/probe` 探测、`POST /{id}/scan` 与 `POST /scan-all` 扫描 |
| `SoftwareProviderController` | `/ms/software/providers` | `GET /page`、`GET /options`、`GET /categories`、`GET/POST/PUT/DELETE /{id}`（含 `POST` 新增）、`POST /import-builtin` 导内置模板、`POST /{id}/check` 单查、`POST /check-all` 全查、`GET /{id}/logo` 徽标 |
| `SoftwareController` | `/ms/software/softwares` | `GET /page`、`GET /tags`、`GET /platforms`、`GET /architectures`、`GET /options`、`GET /{id}`、`PUT/DELETE /{id}`、`GET /{id}/versions`、`POST /{id}/check`、`POST /check-batch`、`POST /{id}/download-latest` |
| `SoftwareVersionController` | `/ms/software/versions` | `GET /page`、`POST /download`、`DELETE /{id}/file`、`POST /batch-delete-files`、`POST /batch-delete`、`DELETE /{id}` |
| `SoftwareJobController` | `/ms/software/jobs` | `GET /page`、`GET /{id}`、`POST /{id}/cancel`、`POST /{id}/retry`、`DELETE /{id}` |
| `SoftwareEventController` | `/ms/software/events` | `GET` 事件列表、`POST` 追加事件（SSE 推送面供前端订阅） |
| `SoftwareSettingController` | `/ms/software/settings` | `GET` 读设置、`PUT` 全量写设置 |

## 3. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关 | 支持 | 无门控开关、类级无条件装配（`SoftwareAutoConfiguration` 仅组件/Mapper 扫描；构造期内置模板导入失败只 warn） |
| HTTP 端点 | 支持 | `/ms/software/**` 六组控制器全集（见 §2），类级 `@Permission(ADMIN, SUPER_ADMIN)` |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3）；消费面是 utils `UpdateProvider` 门面，非本模块索引 |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （无总开关） | `SoftwareAutoConfiguration` 无条件 `@Configuration` + 组件/Mapper 扫描（类级无 `@ConditionalOnProperty`） | 随宿主装配生效；内置模板导入在构造期幂等执行，失败可在提供商页手动重导 |

## HTTP 端点

| 控制器 | 路径 |
|---|---|
| SoftwareController,SoftwareDirectoryController,SoftwareProviderController,SoftwareProviderLogoController,SoftwareVersionController,SoftwareJobController,SoftwareEventController,SoftwareSettingController | /ms/software/** |

## SPI

| SPI 接口 | 别名 | 实现类 | 状态 |
| --- | --- | --- | --- |
| 本模块无 SPI 提供与消费 | - | - | 未实测 |

模块级上下文见 [docs/MODULE.md](docs/MODULE.md)。

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["software"]
  CUR --> DOWN0["monitor（壳）"]
```

- **上游（本模块依赖）**：无内部 `spring-api-support-*` 模块
- **下游（依赖本模块）**：`spring-api-support-monitor-starter`
- **外部基础 starter（编译期）**：`spring-support-asynctask-starter`、`spring-support-common-starter`、`spring-support-mybatis-starter`、`utils-support-common-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名。

<!-- api-deps-graph:end -->

