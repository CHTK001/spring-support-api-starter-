模块：spring-api-support-common-release-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-release-starter｜构建：pom.xml｜最后更新：2026-12-21

## 1. 模块说明

- 一句话定位：发布与项目管理模块：项目台账、构建发布、文件分发、发布进度、项目操作日志、Arthas 诊断、项目类型/平台/包管理 SPI 与排期。
- 依赖方向：上游 `spring-api-support-common-server-starter` 的 `ServerHostService`、`ServerConfigService`、`ExecService`、`SftpService`、主机/执行契约；下游由部署壳按需装配。
- 边界：发布规则、项目规则、构建/部署编排、项目三表、发布日志、Arthas 归本模块；主机台账、通用命令执行、SFTP 与服务器配置归 common-server。
- 装配入口：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `com.chua.starter.release.support.config.ReleaseAutoConfiguration`；`@MapperScan` 只扫本模块 mapper。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 发布/项目 CRUD 与发布编排 | 支持 | `ReleaseController` / `ReleaseServiceImpl` |
| 项目类型与平台 SPI | 支持 | `ProjectTypeProvider`、`ProjectPlatformProvider` 及 `META-INF/extensions` |
| 包管理 SPI | 支持 | `PackageManagerProvider` 及 apt/yum/dnf/winget/choco 实现 |
| 项目文件分发与构建 | 支持 | `ProjectTaskService`、`ReleaseHostFileController`、Git/Maven 客户端 |
| 发布 SSE / Socket 进度 | 支持 | `ReleaseSseHub`、`ServerPushService` |
| Arthas attach/命令/会话 | 支持 | `ArthasController`、`ArthasServiceImpl` |
| 发布排期 | 支持 | `ReleaseScheduleAutoConfiguration`、`ReleaseScheduleServiceImpl`、releasejob 适配器 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.starter.release.support.spi.ProjectPlatformProvider | linux/macos/windows | `PosixProjectPlatformProvider`、`MacosProjectPlatformProvider`、`WindowsProjectPlatformProvider` | 本模块 | 支持 | 源码实现 + extensions 索引 |
| com.chua.starter.release.support.spi.ProjectTypeProvider | springboot/fatjar/git/separated/static/nginx/model/docker | 对应 `provider.project.type.*` | 本模块 | 支持 | 源码实现 + extensions 索引 |
| com.chua.starter.release.support.spi.PackageManagerProvider | apt/yum/dnf/winget/choco | 对应 `*PackageManagerProvider` | 本模块 | 支持 | 源码实现 + extensions 索引 |
| com.chua.starter.release.support.spi.SystemServiceProvider | systemd/launchd/windows | 对应 `provider.service.*` | 本模块 | 支持 | 源码实现 + extensions 索引 |
| 本模块消费 server 契约 | - | `ServerHostService` / `ExecService` / `SftpService` / `ServerConfigService` | common-server | 支持 | 构造器注入，无 mapper 穿透 |

## 4. 任务：已完成

- ~~发布/项目/Arthas 从 common-server 独立到 common-release，包名改为 `com.chua.starter.release.support`，server 契约保持通过 Bean 注入~~（2026-12-21，证据：80 个 Java 文件 / 18,311 行迁入；server 编译 EXIT=0；release reactor 编译 EXIT=0；release 源码 grep `MsServerHostMapper|MsServerConfigMapper|server.support.mapper` 命中 0）
- ~~项目/发布三表 DDL 从 server init 迁到 release init；server 保留 `server_exec_*` 与主机相关表~~（2026-12-21，证据：release `V1.0__init_all_release.sql`；server init 已删除三表段；两模块 initdata 文件均存在）

## 5. 任务：进行中

- 194 部署与真实链路验收：需分别构建/部署 server 与 release，验证 `/ms/server/release/**`、`/ms/server/arthas/**`、项目文件分发和排期真实链路。
- 迁移后项目管理全功能验收（2026-12-21）：配合 194 Monitor 启动修复，复用 8848 验证 `/projects` 全部适用控件、真实请求与业务状态，并输出截图。

## 6. 任务：未完成

- 前端发布页面已迁为 `@pages/release`，宿主通过 `createReleaseRoutes()` 挂载；后端端点路径保持不变。
- 生产宿主的 release 依赖组合与 job/git/maven 运行态尚未实测。

## 7. 上下文说明

- Java 包名已改为 `com.chua.starter.release.support.**`，避免与 common-server 形成 split-package；releasejob 适配包为 `com.chua.starter.releasejob`。
- 服务器侧通过 `ServerHostService.findById/resolveCredential`、`ServerConfigService` 原始配置契约、`ExecService`、`SftpService` 协作；release 不 import common-server mapper。
- `ServerPushService` 保留原有 `message` 事件信封（module/event/data/dataId/timestamp），不能改成自定义事件格式，否则前端订阅失效。
- 资源 DDL 是从 server 迁移的三张表：`server_project`、`server_project_op_log`、`server_release`。`server_exec_job`/`server_exec_log` 仍由 common-server 持有。
