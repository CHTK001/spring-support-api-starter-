模块：spring-api-support-common-release-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-release-starter｜构建：pom.xml｜最后更新：2026-12-22

## 1. 模块说明

- 一句话定位：发布与项目管理模块：项目台账、构建发布、文件分发、发布进度、项目操作日志、Arthas 诊断、项目类型/平台/包管理 SPI 与排期。
- 依赖方向：上游 `spring-api-support-common-server-starter` 的 `ServerHostService`、`ServerConfigService`、`ExecService`、`SftpService`、主机/执行契约；下游由部署壳按需装配。
- 边界：发布规则、项目规则、构建/部署编排、项目三表、发布日志、Arthas 归本模块；主机台账、通用命令执行、SFTP 与服务器配置归 common-server。
- 装配入口：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `com.chua.starter.release.support.config.ReleaseAutoConfiguration`；`@MapperScan` 只扫本模块 mapper。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 发布/项目 CRUD 与发布编排 | 支持 | `ReleaseController` / `ReleaseServiceImpl` |
| 项目类型与平台 SPI | 支持 | `ProjectTypeProvider`、`ProjectPlatformProvider` 及 `META-INF/extensions`；含 `streampark` 只读运行时类型 |
| 包管理 SPI | 支持 | `PackageManagerProvider` 及 apt/yum/dnf/winget/choco 实现 |
| 项目文件分发与构建 | 支持 | `ProjectTaskService`、`ReleaseHostFileController`、Git/Maven 客户端 |
| 发布 SSE / Socket 进度 | 支持 | `ReleaseSseHub`、`ServerPushService` |
| Arthas attach/命令/会话 | 支持 | `ArthasController`、`ArthasServiceImpl` |
| 发布排期 | 支持 | `ReleaseScheduleAutoConfiguration`、`ReleaseScheduleServiceImpl`、releasejob 适配器 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.starter.release.support.spi.ProjectPlatformProvider | linux/macos/windows | `PosixProjectPlatformProvider`、`MacosProjectPlatformProvider`、`WindowsProjectPlatformProvider` | 本模块 | 支持 | 源码实现 + extensions 索引 |
| com.chua.starter.release.support.spi.ProjectTypeProvider | springboot/fatjar/git/separated/static/nginx/model/docker/streampark | 对应 `provider.project.type.*` | 本模块 | 支持 | 源码实现 + extensions 索引；streampark 禁止本机发布写操作 |
| com.chua.starter.release.support.spi.PackageManagerProvider | apt/yum/dnf/winget/choco | 对应 `*PackageManagerProvider` | 本模块 | 支持 | 源码实现 + extensions 索引 |
| com.chua.starter.release.support.spi.SystemServiceProvider | systemd/launchd/windows | 对应 `provider.service.*` | 本模块 | 支持 | 源码实现 + extensions 索引 |
| 本模块消费 server 契约 | - | `ServerHostService` / `ExecService` / `SftpService` / `ServerConfigService` | common-server | 支持 | 构造器注入，无 mapper 穿透 |

## 4. 任务：已完成

- ~~发布/项目/Arthas 从 common-server 独立到 common-release，包名改为 `com.chua.starter.release.support`，server 契约保持通过 Bean 注入~~（2026-12-21，证据：80 个 Java 文件 / 18,311 行迁入；server 编译 EXIT=0；release reactor 编译 EXIT=0；release 源码 grep `MsServerHostMapper|MsServerConfigMapper|server.support.mapper` 命中 0）
- ~~项目/发布三表 DDL 从 server init 迁到 release init；server 保留 `server_exec_*` 与主机相关表~~（2026-12-21，证据：release `V1.0__init_all_release.sql`；server init 已删除三表段；两模块 initdata 文件均存在）
- ~~StreamPark 专用运行时接入：连接状态、Flink 列表真实代理与 `streampark` 项目类型~~（2026-12-22，证据：官方 `POST /flink/app/list` 契约；配置、权限、降级代码；SPI 索引与门户测试已更新）

## 5. 任务：进行中

- 194 部署与真实链路验收（2026-12-22）：文件段真实浏览器复验 21/21 通过，完成上传、投放、目标内容/MD5、删除取消/确认和精确清理。项目段最近尝试在 194 仅 128 MB 可用内存时于业务操作前中断，按 500 MB 门槛不计产品失败；待稳定窗口复验升级取消、文件管理和 Arthas 停止态。排期/job/git/maven 运行态仍未实测。
- 迁移后项目管理全功能验收（2026-12-21）：配合 194 Monitor 启动修复，复用 8848 验证 `/projects` 全部适用控件、真实请求与业务状态，并输出截图。
- StreamPark 真实上游链路：需在配置真实 StreamPark 地址、令牌和团队后验证应用列表；当前未配置时只验证明确降级文案。

## 6. 任务：未完成

- 前端发布页面已迁为 `@pages/release`，宿主通过 `createReleaseRoutes()` 挂载；后端端点路径保持不变。
- 生产宿主的 release 依赖组合与 job/git/maven 运行态尚未实测。
- StreamPark 生命周期写操作尚未接入；应用发布、启停、Savepoint 仍由 StreamPark 原生控制台负责。

## 7. 上下文说明（大任务后必更新）

- Java 包名已改为 `com.chua.starter.release.support.**`，避免与 common-server 形成 split-package；releasejob 适配包为 `com.chua.starter.releasejob`。
- 服务器侧通过 `ServerHostService.findById/resolveCredential`、`ServerConfigService` 原始配置契约、`ExecService`、`SftpService` 协作；release 不 import common-server mapper。
- 主机文件上传前端当前表格名称节点为 `.hfb-name-label`、传输行 `.hf-up`、完成态 `.hf-up.is-done`；旧验收脚本使用 `.hf-name-label` 会把真实已落盘文件误判为空。文件段已 21/21 通过。投放目标路径由项目地址拼接 `/uploads/<文件名>`，项目 `id=3` 是停止态专用夹具，禁止启动；项目段需等远端 free memory ≥500MB。
- `ServerPushService` 保留原有 `message` 事件信封（module/event/data/dataId/timestamp），不能改成自定义事件格式，否则前端订阅失效。
- 资源 DDL 是从 server 迁移的三张表：`server_project`、`server_project_op_log`、`server_release`。`server_exec_job`/`server_exec_log` 仍由 common-server 持有。
- StreamPark 连接配置前缀为 `plugin.release.streampark`；客户端直接传官方加密访问令牌，Flink 列表使用 `POST /flink/app/list` 的表单参数 `teamId/pageNum/pageSize/jobName`，失败时 `total=null`，避免把不可达误报为空列表。
