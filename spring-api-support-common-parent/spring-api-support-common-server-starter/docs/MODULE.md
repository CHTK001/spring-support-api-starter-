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

- ~~主机认证 SSH_AGENT：`AuthType.SSH_AGENT`、`SshCredential` 扩展 authType/agentSocket（保留三参兼容构造）、`resolveCredential/resolveCredentials/autoCreateIdentity` 接线、`SshClients` 透传到 utils SPI；`ServerIdentityServiceImpl` 校验用户名必填；旁路收口：地址账号合并保留类型、连接回退显式 NONE、两处 SftpClient 构建与 ACME 直连透传 agent~~（2026-12-14，证据：utils `install` EXIT=0、`compile` EXIT=0、SPI 探针 12/12；编码 BOM=0/NOT_UTF8=0/FFFD=0；浏览器与真实 agent 链路未实测）
- ~~串口增强：MCP 工具面（状态/票据）与多 Client 控制权~~（2026-12-14，证据：utils/server 双模块 `mvn -o -q compile` EXIT=0；控制权探针代理 9/9、本机 7/7；MCP 门户探针 8/8；回归代理全量 12/12、拓扑 A 10/10；契约 `docs/串口服务ComServer-ComProxyServer-ComClient契约.md` §1.10）

## 5. 任务：进行中

- 暂无（SSH_AGENT 已完成，见 §4；串口增强 MCP 工具面与控制权已完成，见 §4）

## 6. 任务：未完成

- 功能矩阵与 SPI 矩阵待扫描填充（原因：模块文档新建；前置：扫端点/入口与 SPI 索引后逐行填依据）

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：
- 当前有效口径：
- 易踩坑：
- 最近一次大任务结论：
