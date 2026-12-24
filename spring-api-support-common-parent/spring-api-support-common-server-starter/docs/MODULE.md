模块：spring-api-support-common-server-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-server-starter｜构建：pom.xml｜最后更新：2026-12-24

## 1. 模块说明

- 一句话定位：服务器资产与主机运维模块，提供主机台账、身份与凭据、主机配置、远控、SFTP、命令执行、主机画像、采集调度和文件能力。
- 依赖方向：向下依赖 `spring-support-parent-starter` 与 `utils-*` 契约；ACME、发布/项目、消息、支付等业务通过独立 starter 与本模块提供的 `ServerHostService`、`ServerConfigService`、`ExecService`、`SftpService` 协作。
- 业务边界：主机资产、远控、主机执行、SFTP、主机配置和画像归本模块；ACME 归 `spring-api-support-common-acme-starter`，发布/项目/Arthas 归 `spring-api-support-common-release-starter`。邮箱工作台、SIP、串口 COM、nmap 端口扫描、服务节点网关与服务器 MCP 资产适配已删除或迁出，不在本模块实现。
- 装配入口：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `com.chua.starter.server.support.config.ServerAutoConfiguration`；SPI 索引位于 `src/main/resources/META-INF/extensions`。
- 协作契约：对外提供 `ServerHostService`、`ServerConfigService`、主机执行与 SFTP 契约；跨业务模块禁止穿透本模块 mapper。ACME 只通过 `ServerHostService` 解析主机和凭据。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 主机台账、分组、身份与凭据管理 | 支持 | `ServerHostController`、`ServerGroupController`、`ServerCredentialController`、`ServerHostService` |
| 主机配置与原始配置契约 | 支持 | `ServerConfigController`、`ServerConfigService#getRawString/putRaw/listRawByPrefix` |
| SSH/SFTP/RDP/VNC/Telnet 远控 | 支持 | `TerminalWebSocketConfig`、`TerminalController`、`SftpController`、`TerminalSessionChannel` SPI |
| 批量命令与主机文件操作 | 支持 | `ExecController`、`HostFileController`、`ExecService`、`SftpService` |
| 主机在线采集与画像 | 支持 | `HostProfileController`、`HostAssetsSseController`、`HostOnlineScheduler`、本机/SSH/WinRM/Agent 采集 SPI |
| Docker 主机上下文与工作台 | 支持 | `ServerHostDockerController`、`DockerHostSupportConfiguration`，按 Docker starter 存在性条件装配 |
| 主机 NTP 作业登记 | 未实测 | `scheduler/ServerNtpJobConfiguration` 使用 `JobOperator`；首登记按配置默认停用、已有台账不覆盖。门户影子测试与影子编译曾通过，但本轮未重跑完整 Maven 构建或真实调度执行；不会实际校时 |
| ACME 证书业务 | 不支持 | 已迁移到 `spring-api-support-common-acme-starter`，运行端点 `/v1/cert/**` |
| 发布、项目、Arthas 与发布排期 | 不支持 | 已迁移到 `spring-api-support-common-release-starter`，前端为 `@pages/release` |
| 邮箱工作台、SIP、串口 COM、nmap 扫描 | 不支持 | 按用户瘦身清单删除，源码与依赖不再提供这些业务 |
| 服务器 MCP 资产工具 | 不支持 | 资产适配已按模块边界删除；通用 MCP 传输契约仍由 parent 提供 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| `HostCollectProvider` | `agent/http/local/openssh/prometheus/scheduled` | 本模块对应实现类 | common-server | 支持 | `META-INF/extensions/com.chua.starter.server.support.spi.HostCollectProvider` |
| `HostDetectProvider` | `agent/aix/freebsd/linux/macos/solaris/windows` | 本模块对应平台实现类 | common-server | 支持 | `META-INF/extensions/com.chua.starter.server.support.spi.HostDetectProvider` |
| `HostOperationsProvider` | `macos/posix/windows` | 本模块对应实现类 | common-server | 支持 | `META-INF/extensions/com.chua.starter.server.support.spi.HostOperationsProvider` |
| `HostRemoteProvider` | `posix/windows-ssh` | 本模块对应实现类 | common-server | 支持 | `META-INF/extensions/com.chua.starter.server.support.spi.HostRemoteProvider` |
| `SystemInfoProvider` | `agent/local/ssh/winrm` | 本模块对应实现类 | common-server | 支持 | `META-INF/extensions/com.chua.starter.server.support.spi.SystemInfoProvider` |
| `TerminalSessionChannel` | `guacd/ssh-direct/vnc-direct/telnet-direct/rdp-direct` | 本模块对应实现类 | common-server | 支持 | `META-INF/extensions/com.chua.starter.server.support.spi.TerminalSessionChannel`；已移除不存在的 `serial-direct` |
| `HostPerfCollector` | 以索引为准 | 本模块性能采集实现 | common-server | 支持 | `META-INF/extensions/com.chua.starter.server.support.perf.spi.HostPerfCollector` |
| `ServiceDiscovery` | - | 消费 | parent discovery starter | 支持 | `ServerDiscoveryController` 经 `ServiceProvider` 查询 |
| `ServerFilter` / `Server` | - | 消费 | utils network server | 支持 | `ServerFilterFactory`、运行节点适配层 |
| `HostAgentHistoryWriter` / `LocalMetricProbe` | - | 消费 | 平台扩展 | 支持 | `HostAgentController`、`LocalMetricFacade` |

## 4. 任务：已完成

- ~~Perf 行解析器测试并入门户（删除 LinuxPerfParserTest / MacPerfParserTest）~~（2026-12-24，证据：新增 `HostPerfCollectorPortalTest` 10/10，经 SPI `HostPerfCollector` 的 `linux-shell` / `macos-shell` 采集器 + `SystemInfoProvider` 远端通道替身执行解析，覆盖 Linux CPU/内存/磁盘 NVMe SMART/lsblk 回退/GPU/电池/网卡、macOS CPU/内存/磁盘/GPU/电池/网卡、不完整探针输出被拒绝、shell 参数引号转义；`mvn -o -f spring-support-api-starter/pom.xml -pl spring-api-support-common-parent/spring-api-support-common-server-starter clean test -Dtest=HostPerfCollectorPortalTest -Dmaven.test.skip=false -DskipTests=false` → Tests run: 10, Failures: 0, Errors: 0, Skipped: 0；BOM=0 / U+FFFD=0）
- ~~服务节点工作台恢复 + UI 全控件真实浏览器验收~~（2026-12-23，证据：后端 65 文件与 `551dc6f8a^` 对齐、`mvn -o -q clean package` EXIT=0、194 `MonitorBackend` PID 35648 在 8082 在线且 `protocols/filters/host` 均 200；`seg-full-control.mjs` **78/78**、`seg-live-log.mjs` **13/13**；报告 `D:\ch\验收报告\08-网络与测速\服务目录工作台验收\服务目录工作台验收.md` §结论十二；`acc-*` 测试节点按 id 精确删除后回读 `total=0`）

- ~~ACME 业务迁出 common-server~~（2026-12-19，证据：ACME 源码、Mapper XML、DDL、自动配置迁入独立 starter；server 源码不再含 ACME 业务类；clean compile 通过）
- ~~发布/项目/Arthas 业务迁出 common-server~~（2026-12-21，证据：独立 `common-release` 与 `@pages/release` 已接线；server 不再装配发布业务）
- ~~server 瘦身：删除服务节点网关、邮箱、SIP、COM、nmap、服务器 MCP 资产适配~~（2026-12-21，证据：源码/依赖/路由/索引同步清理；本次补删未消费的 `SipConfigVO`、`SipDeployCmdsVO` 与不存在的 `serial-direct` SPI 索引）**→ 2026-12-22/23 用户要求「先从 git 恢复工作台，再补完验收」，服务节点网关（`ServerNodeRegistry` / `ServerManageController` / `NodeLogTapFilter` / SIP / COM）已按 `551dc6f8a^` 恢复，邮箱与 MCP 子目录暂存 `D:\ch\project\temp\svc-trim-mailbox-mcp\` 未回编译集；该条结论在当前工作区不再成立。**
- ~~194 server + ACME clean 构建、部署与真实页面验收~~（2026-12-21，证据：最终 clean package `BUILD SUCCESS` / `EXIT=0`；最终 server jar 1,344,112 字节、SHA256 `AA5BA8D6368F02876AC86EE48FDEED714287D3276F06C83E45029A83A00944DD`；最终 ACME jar 93,636 字节、SHA256 `D655FCC880D75BA3558DCA0E24D5DFC78C8560447F9D3B9BCFB881B90770FC79`；194 PID 4828 监听 8082；最终浏览器 13/13）

- ~~主机画像数据缺口补齐（防火墙 685 规则 / 设备安装时间 / 任务计划下次·上次运行）~~（2026-12-21，证据：`WindowsProfileScripts.FIREWALL` 增 `$ErrorActionPreference='SilentlyContinue'` + `try { Get-NetFirewallPortFilter } catch {}`（NETWORK SERVICE 下该 cmdlet 拒绝访问会让错误文本混入 stdout 顶掉 JSON → 规则 0 条），`GET /ms/system/firewall/rules?hostId=68` 恢复 **685 条**（入站401/出站284、启用469/停用216、协议609/本地端口224/远端端口81/作用域685）；`DEVICE` 脚本增批量 `DEVPKEY_Device_InstallDate`（约1s/179台）→ installed **173/179**；`scheduledTasks()` 循环补 `$t | Get-ScheduledTaskInfo`（约3s/299条）→ nextRun **28**、lastRun **115**，`WindowsProfileRows.scheduledTasks` 透传 `NextRun/LastRun`；`mvn -o -q clean package -f pom.xml -DskipTests` EXIT=0（jar 1,344,305 B SHA256 `23BC1D8E09546A5F…`），194 lib 备份 `.bak-gapfix-20261221-170500` 后替换、重启 8082 200。）

## 5. 任务：进行中

- 主机 NTP 校时作业登记与复验（2026-12-22 开始）：`ServerNtpJobConfiguration`、`ServerProperties.Ntp` 与 `AutoConfiguration.imports` 已接线；首次登记默认关闭，已有台账只注册 handler、不覆盖启停/频率/参数，执行调用 `TimeUtils.syncTime`。影子 javac `SHADOW_JAVAC_EXIT=0 CLASSES=12`、门户影子测试 `started=2 succeeded=2 failed=0 skipped=0 aborted=0` 曾通过，`spring-support-job-starter` 独立编译通过；这些不替代 common-server 完整 Maven 构建及真实调度运行。本轮未重跑这些命令、未查询生产台账、未触发系统校时。门户测试源码当前为 `ServerNtpJobConfigurationTest`，重跑时应确认影子类与脚本使用此类名。现有工作区编译阻断需按当前构建输出来复核，不得恢复用户明确删除的 server-mcp/邮箱/旧 socket 业务。

- Formatter 缓存 locale 保持（2026-12-22）：指定 formatter 调用已完成 locale 保持修正，Docker 仍每次读取 systemDefault zone，编译/编码已通过；部分长文件全文审阅输出曾截断，完整人工审阅状态见 `D:/ch/project/temp/efficiency-api-review.json`，运行态未实测。

- 三仓全生产源码逐文件效率复核（2026-12-22）：Docker CLI 日期、Mac/Linux 主机解析与性能解析的固定 Pattern/Formatter 已缓存；server 模块编译通过，待统一台账和编码复核。

- release jar 部署与 `/ms/server/release/**`、Arthas、发布文件分发和排期真实链路验收尚未开始。

## 6. 任务：未完成

- NTP 变更的完整 reactor/Maven 门禁与真实调度台账/执行日志复验；本轮仅静态核对并完成前端共享页冒烟，没有执行生产调度或系统校时。
- 发布模块的 194 部署与真实浏览器全控件验收。
- ACME 真实 CA 签发、CAS 签发和 SSH 验证文件部署未用真实测试数据执行。

## 7. 上下文说明（大任务后必更新）

- NTP 作业静态口径（2026-12-22）：`JOB_KEY=server.ntp.sync`，任务名「同步 NTP」；配置前缀 `plugin.server.support.ntp`，默认 `enabled=false`、`cron=0 0 * * * ?`、`address` 为空走底层默认池，首次登记后以 job 台账为准。实现与 imports 已存在；本轮没有构建或运行态通过证据，状态保持 §5/§6，不能把历史影子测试等同于线上可用。
- NTP 影子证据沿用先前执行记录：生产代码影子 javac 为 12 个 class，门户测试为 2/2，job-starter 编译通过；本轮没有重跑。全量源码编译与线上登记/执行仍未证明，且禁止为验收真实触发系统时钟校准。

- 2026-12-21 最终运行态：194 `MonitorBackend` PID `4828`，监听 `0.0.0.0:8082`，`GET /ms/server/host` 返回 200；`GET /v1/cert/page?pageNum=1&pageSize=10` 返回 200、真实空页 `total=0`。
- 浏览器证据：报告 `D:\ch\验收报告\02-监控\ACME证书与主机资产拆分部署验收\ACME证书与主机资产拆分部署验收.md`；Playwright 完整 Chromium `channel: chromium` 13/13，覆盖登录、ACME 证书空态、ACME 账户空态、主机真实列表、四枚快捷操作、删除菜单、确认框和取消还原。Obscura/agent-browser 在 Vite dev 页面命中 `#app` 不挂载判据，因此交互验收按仓库规则回退完整 Chromium；console/pageerror 均为 0。
- 部署备份：最终替换前 server/acme 旧包分别留在 `D:\monitor\upgrade-20261202\lib\*.bak-20261221-server-acme-clean2`。
- 编码限制：本模块本轮修改的 Java/资源索引/模块文档无 BOM、无 U+FFFD；存量资源 `perf/win-perf-agent.ps1` 与 `perf/win-perf-priv-agent.ps1` 带 BOM，第三方 `static/guacamole/guacamole-common.min.js` 含 2 个 U+FFFD，未在本任务中改写第三方/存量资源。
- 性能扩展（perf）解析测试结构（2026-12-24）：内部行解析器不再单独建测试类，统一经 `HostPerfCollector` 门户测试 `HostPerfCollectorPortalTest`（10/10）验证；`LinuxPerfParser` / `MacPerfParser` 仅作为采集器内部实现由 `linux-shell` / `macos-shell` 采集器消费，不再直接 new 测试。
- 易踩坑：部署前必须 clean 构建，增量 `target/classes` 会掩盖删除类；换包前按 `D:\monitor\monitor.args` 精确停旧 PID，部署后以 `netstat + /ms/server/host 200 + 当前 PID boot.log` 判活。跨业务模块只能使用 `ServerHostService`、`ServerConfigService`、`ExecService`、`SftpService` 等契约，不得重新引入 mapper 或已删除业务。
