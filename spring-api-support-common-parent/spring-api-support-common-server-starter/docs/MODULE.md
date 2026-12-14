模块：spring-api-support-common-server-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-server-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 待扫描填充 | 未实测 | 待扫端点/入口后填真实功能行 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 待扫描填充 | - | - | spring-api-support-common-server-starter | 未实测 | 待扫 `META-INF/extensions` 索引与 `@Spi` 后填 |

## 4. 任务：已完成

- 暂无

## 5. 任务：进行中

- 主机认证 SSH_AGENT：后端枚举/凭据解析/自动建身份接线（2026-12-14 开始；下一步：补 `AuthType.SSH_AGENT`、`SshCredential` 运行时标记与 utils SPI 对接后编译复验）
- 串口增强：MCP 工具面（状态/信号/发送/wait_for）与多 Client 控制权（2026-12-14 开始，下一步：核 ServerManageService/ComServer/ComProxyServer 公开面后落工具与控制权并复验探针）。

## 6. 任务：未完成

- 功能矩阵与 SPI 矩阵待扫描填充（原因：模块文档新建；前置：扫端点/入口与 SPI 索引后逐行填依据）

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：
- 当前有效口径：
- 易踩坑：
- 最近一次大任务结论：
