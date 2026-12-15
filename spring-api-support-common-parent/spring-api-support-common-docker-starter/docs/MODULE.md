模块：spring-api-support-common-docker-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-docker-starter｜构建：无（POM 未入库）｜最后更新：2026-12-15

## 1. 模块说明

- 一句话定位：当前为无源码残留目录（仅 `target/` 构建残留），不可作为可依赖模块引用；Docker 现行能力在 parent 的 `spring-support-docker-starter` 与本仓 `spring-api-support-common-server-starter` 签发侧（见 README §1）。
- 依赖方向：无（坐标未登记 reactor、无 POM）。
- 边界：本目录不承载任何业务；恢复源码前不得在此新增实现（防双坐标同名实现，规则.md R4）。
- 装配入口：无（源码未入库，`git ls-files` 为空）。
- 协作契约：无。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 模块功能 | 未实测 | 无入库源码/POM（仅 `target` 残留），须按 README §1 现行落点复核 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 本模块无源码可扫 | - | - | spring-api-support-common-docker-starter | 未实测 | 无入库源码，无法核对索引/@Spi |

## 4. 任务：已完成

- ~~现状标注落盘（README + 本文档，声明无源码不可依赖、指向现行落点）~~（2026-12-15，证据：`git ls-files` 为空、目录仅 `target/` 残留实测；BOM=False/FFFD=False）

## 5. 任务：进行中

- 暂无

## 6. 任务：未完成

- 源码恢复与坐标登记（原因：源码与 POM 未入库，仅剩构建残留；前置：找回源码或确认永久废弃本目录并删除残留）

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：无（`target/classes` 残留 class 不可作恢复依据）。
- 当前有效口径：Docker 能力看 parent `spring-support-docker-starter` 与本仓 common-server 签发侧；本目录勿引用。
- 易踩坑：同名坐标在本地仓可能有旧 jar 残留，依赖解析时以 reactor 与 POM 为准，不要拿旧 jar 冒充本模块新版。
- 最近一次大任务结论：2026-12-15 现状标注收口（README + 本文档新建）。
