# spring-api-support-common-docker-starter

> **现状标注（2026-12-15）**：本目录当前**只有 `target/` 构建残留、无任何源码或 POM 入库**（`git ls-files` 为空），模块坐标未在 reactor 中登记。本 README 只记录这一现状：Docker 业务的现行落点在 parent 仓的 `spring-support-docker-starter`（主机上下文契约 + Docker 管理端点）与本仓 `spring-api-support-common-server-starter` 的签发侧，**不要**把本目录当作可依赖的 common 模块引用。

```xml
<!-- 不要依赖本坐标（无 POM 入库、坐标未登记）；Docker 能力见下两处现行落点 -->
```

## 1. 现行落点（替代本目录的口径）

- **Docker 引擎与管理端点**：`spring-support-parent-starter/spring-support-docker-starter`——容器/镜像/网络/卷/模板管理、SSH 执行 Docker CLI、主机短时加密令牌（`X-Docker-Host-Token`）拦截。
- **主机台账与令牌签发**：`spring-api-support-common-server-starter` 的 `DockerHostSupportConfiguration`（`@ConditionalOnClass` 注册，宿主没装 Docker 时整体跳过）。
- **本目录恢复条件**：重新入库源码与 POM、登记 reactor 并跑通编译后，须按当版代码重写本说明；在那之前本节即全部口径。

## 2. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 模块功能 | 未实测 | 无入库源码/POM（仅 `target` 残留 class），当前不可作为依赖引用 |
| 配置开关 | 未实测 | 无配置类可核对 |
| SPI 提供与消费 | 未实测 | 无源码可扫 |
| 模块文档 | 支持 | README.md（现状标注） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| （源码未入库，待恢复后回填） | 当前无法核对 | 当前无可装配行为 |

## HTTP 端点

| 控制器 | 路径 |
|---|---|
| （源码未入库） | 待源码恢复后按现行落点（parent docker-starter 三控制器）回填 |
