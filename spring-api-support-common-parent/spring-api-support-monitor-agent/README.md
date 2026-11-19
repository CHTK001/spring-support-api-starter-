# spring-api-support-monitor-agent

监控 Agent：一个钉在 Java 8 字节码上的单文件 fat jar（主类 `com.chua.agent.AgentMain`，需以 `-cp` 方式启动，见第 9 节），部署到被监控主机后仅靠 JDK 内置 `com.sun.net.httpserver` 对外提供**拉取式** HTTP 接口（默认 `0.0.0.0:19876`），平台侧按需拉取主机画像、文件与命令执行结果；Agent 不反向连平台，重装/升级/卸载以平台侧脚本为准。

在 spring-support-api 体系中，本模块挂靠在 `spring-api-support-common-parent` 聚合下，但**不是 Spring starter，不参与平台进程内基础层/核心层/应用层的容器装配链**。它的体系角色是「主机侧边缘采集层（探针）」：服务对象是平台应用层的主机管控与运维功能，二者只通过 HTTP 契约交互；运行时仅依赖 oshi-core、jackson-databind 与 JNA（随 oshi 传递），与 spring-support-* / utils-* 基础层代码零耦合。

## 1. 架构图

```mermaid
flowchart TB
    PLATFORM["平台侧（spring-support-api 应用层）<br/>主机画像 / 文件管控 / 远程命令"]
    subgraph AGENT["spring-api-support-monitor-agent（运行于被监控主机）"]
        direction TB
        BOOT["启动与配置层<br/>AgentMain · AgentConfig"]
        HTTP["HTTP 接口层<br/>AgentHttpHandlers（18 个端点）"]
        COLLECT["采集层<br/>AgentSystemInfo · NtfsMftReader"]
        BOOT --> HTTP --> COLLECT
    end
    JDK["JDK 内置 HttpServer<br/>com.sun.net.httpserver"]
    OSHI["oshi-core 6.8.0<br/>CPU/内存/磁盘/进程/服务/网络"]
    JNA["JNA（随 oshi 传递）<br/>NTFS MFT 直读"]
    JACKSON["jackson-databind<br/>JSON 序列化"]
    BOOT --> JDK
    COLLECT --> OSHI
    COLLECT --> JNA
    HTTP --> JACKSON
    PLATFORM -- "HTTP 拉取 :19876" --> HTTP
```

模块内部三层：`AgentMain` 负责启动与配置定位；`AgentHttpHandlers` 承载全部端点的参数解析与统一 JSON 响应；`AgentSystemInfo`（OSHI 采集）与 `NtfsMftReader`（Windows 卷 MFT 直读）提供数据。

## 2. 核心流程图（启动装配流程）

```mermaid
flowchart TB
    A["AgentMain.main(args)"] --> B{"-c/--config 指定且可读?"}
    B -- "是" --> C["使用指定配置文件"]
    B -- "否" --> D{"config/agent.yml 可读?"}
    D -- "是" --> C
    D -- "否" --> E{"agent.yml 可读?"}
    E -- "是" --> C
    E -- "否" --> F["cfgPath=null，走内置默认值"]
    C --> G["AgentConfig.load：<br/>loadYamlLike（按缩进拼层级键、剥首行 BOM）<br/>+ loadBuildInfo（jar 内 agent.properties）"]
    F --> G
    G --> H["new AgentSystemInfo（初始化 OSHI）"]
    H --> I["HttpServer.create(bind, port)"]
    I --> J["注册 18 个 createContext：<br/>/info /metrics /processes /files /exec /health 等"]
    J --> K["setExecutor(4 线程池) → start()"]
    K --> L["写 agent.pid → 打印启动横幅"]
```

## 3. 能力清单

| 能力域 | 关键类 | 入口/端点 |
|---|---|---|
| 主机画像（主机名/系统/CPU 核数/内存/IP/MAC/pid） | `AgentSystemInfo#info` | `GET /info` |
| 实时指标（CPU/内存/磁盘使用率、磁盘读写 KB/s） | `AgentSystemInfo#metrics` | `GET /metrics` |
| 进程列表（按 CPU 累计占用倒序，分页） | `AgentSystemInfo#processes` | `GET /processes?page&pageSize` |
| 服务列表（Windows 走 Win32_Service，失败回落 OSHI） | `AgentSystemInfo#services` | `GET /services?page&pageSize` |
| 磁盘/文件系统容量 | `AgentSystemInfo#disks` | `GET /disks` |
| 网卡列表（IPv4/IPv6/MAC/MTU/速率/状态归一） | `AgentSystemInfo#network` | `GET /network` |
| 本机监听端口（TCP LISTEN + UDP，带占用进程名） | `AgentSystemInfo#ports` | `GET /ports` |
| 全量网络连接及占用进程（管控端 /ms/system/netproc 数据源） | `AgentSystemInfo#netProc` | `GET /netproc` |
| 文件浏览（name/isDir/size/modified） | `AgentHttpHandlers#handleFiles` | `GET /files?path` |
| 目录占用树（WizTree 风格，Windows 盘根优先 MFT 直读） | `AgentHttpHandlers#handleFileUsage`、`NtfsMftReader` | `GET /files/usage?path&depth` |
| 目录创建/删除/重命名 | `handleFileMkdir`、`handleFileDelete`、`handleFileRename` | `GET /files/mkdir`、`/files/delete`、`/files/rename` |
| 文件上传/下载 | `handleUpload`、`handleDownload` | `/upload?path`、`/download?path` |
| 命令执行（默认 30s，上限 300s，超时 504 附输出尾部） | `AgentHttpHandlers#handleExec` | `GET /exec?cmd&timeout&token` |
| 进程环境变量 | `AgentHttpHandlers#handleEnv` | `GET /env` |
| 存活探针（status/version/buildTime/port） | `AgentHttpHandlers#handleHealth` | `GET /health` |
| 路由与线程模型（HttpServer + 4 线程池） | `AgentMain` | — |

响应约定：统一 `application/json; charset=utf-8`，带 `Access-Control-Allow-Origin: *` 与 `Cache-Control: no-store`；错误统一 `{"error":"..."}`，写操作成功返回 `{"ok":true}`。

## 4. Bean 能力矩阵

本模块不依赖 Spring，**没有任何 Spring Bean / @Configuration / @ConfigurationProperties / 自动装配**。运行期核心对象均由 `AgentMain.main` 手工构造，无容器、不可通过配置覆盖：

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| （无 Spring Bean） | — | 非 Spring 模块，不走容器装配 | — | — |
| config | `AgentConfig` | main() 启动时由 agent.yml + jar 内 agent.properties 装载 | 否（final 类，无 setter） | 端口/监听地址/令牌/版本号读取 |
| sysInfo | `AgentSystemInfo` | main() 启动时 new，内部初始化 OSHI | 否 | 全部采集端点的数据源 |
| server | `com.sun.net.httpserver.HttpServer` | `HttpServer.create(bind, port)`，端口取自 `agent.port` | 否（JDK 内置实现） | 承载 18 个 HTTP 端点 |

## 5. 完整配置

本模块没有 `application*.yml` 与 Spring 配置前缀；唯一运行期配置文件是 `agent.yml`（主键前缀 `agent.`，`server.*` 等其它键原样装入但不消费），由 `AgentMain#loadYamlLike` 手工解析（支持缩进层级、忽略注释/列表行、剥离首行 BOM）。配置定位顺序：命令行 `-c/--config` → 工作目录 `config/agent.yml` → 工作目录 `agent.yml` → 内置默认值。jar 内 `agent.properties` 为构建期 Maven filtering 注入的版本信息，不可运行期修改。

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `agent.port` | int | `19876`（`AgentMain.DEFAULT_PORT`，agent.yml 示例同值） | HTTP 监听端口，非法或越界时回落默认 |
| `agent.bind` | string | `0.0.0.0`（`AgentMain.DEFAULT_BIND`） | 监听地址 |
| `agent.token` | string | 空串（不校验；仓库示例 agent.yml 已配 `default-token`） | 仅 `/exec` 的访问令牌；配置后请求必须带同值 `token` 查询参数，否则 401 |
| `agent.agentKey` | string | 空串 | 平台下发的主机注册密钥；当前代码仅装载（见 `AgentConfig#agentKey`），供平台侧标识主机 |
| `server.url` | string | 无（仓库示例 agent.yml 为 `http://192.168.1.100:8081`） | 平台地址；Agent 代码未消费，仅随 yml 装入 runtime，可经 `AgentConfig#raw("server.url")` 读取 |
| `version`（jar 内 agent.properties） | string | 构建期注入 `@project.version@` | Agent 版本号，`/health`、`/info` 透出，用于升级比对 |
| `buildTime`（jar 内 agent.properties） | string | 构建期注入 `@maven.build.timestamp@` | 构建时间戳 |

端点查询参数默认值（来自 `AgentHttpHandlers`）：`page=1`；`pageSize=50`（上限 1000）；`/files/usage` 的 `depth=4`（上限 8，单次最多扫描 100000 个目录，Top 12 大文件独立成块）；`/exec` 的 `timeout=30` 秒（上限 300）。

## 6. 使用方式

Maven 坐标（用于构建；本模块设计为独立部署的 fat jar，不作为平台进程的运行期依赖）：

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-monitor-agent</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

接入步骤：

1. 在模块目录执行 `mvn package`，得到 `target/monitor-agent.jar`（maven-shade-plugin 单文件打包，已剔除 guava/reactor/sqlite/HikariCP/geoip 等无关依赖，内含 oshi + jackson + jna）。
2. 将 `monitor-agent.jar` 与 `agent.yml` 上传到目标主机同一目录（或放 `config/agent.yml` 子目录）。
3. 启动（JRE 8+ 即可，不要用 `-jar`，原因见第 9 节）：
   ```bash
   java -cp monitor-agent.jar com.chua.agent.AgentMain -c agent.yml
   ```
4. 进程启动后在工作目录写 `agent.pid`，供平台侧升级/卸载脚本精确停止进程。
5. 平台侧验证：`GET http://<主机>:19876/health`，比对返回的 `version`/`buildTime` 确认安装或升级生效；防火墙放行 `agent.port`。

依赖的数据库/中间件：**无**。不连数据库、不依赖消息队列/注册中心、不反向连平台；目标主机只需 JRE 8+。

调用示例：

```bash
curl http://127.0.0.1:19876/health
curl "http://127.0.0.1:19876/processes?page=1&pageSize=20"
curl "http://127.0.0.1:19876/files/usage?path=C:/&depth=4"
curl "http://127.0.0.1:19876/exec?cmd=systeminfo&timeout=60&token=default-token"
```

## 7. 使用场景

适用：

- 运维/管控平台需要对大量异构主机做画像采集（CPU/内存/磁盘/进程/服务/端口/网络连接）。
- 目标机环境受限：只有 JRE 8、不允许安装服务或数据库，需要单文件绿色部署。
- 需要远程文件管理（浏览/占用分析/上传/下载/改删）与命令执行通道，并与平台侧本机/SSH/WinRM 通道保持口径一致（见 `AgentHttpHandlers` 中关于「三套通道」的注释）。

不适用：

- 需要 Agent 主动上报、指标时序存储、告警计算的场景——本模块只提供被动 HTTP 拉取，无存储、无推送。
- 需要 Spring 生态集成（依赖注入/自动配置/Actuator）的场景——本模块不依赖 Spring。
- 直接暴露公网且未配置 `agent.token` 的环境——`agent.token` 只保护 `/exec`，`/files/delete`、`/files/mkdir`、`/files/rename`、`/upload` 等写操作端点当前无任何鉴权，等同于把主机操作面交给调用方，必须做网络隔离（不能只靠令牌）。

与相邻模块取舍：`spring-api-support-common-*` 系列 starter 在平台进程内装配、提供平台侧 API；本模块运行在目标主机，是它们的「数据源」之一（如 `/netproc` 供管控端 `/ms/system/netproc` 使用），代码上互不依赖。

## 8. 扩展点

本模块无 SPI、无 Spring 扩展点，既定扩展模式如下：

- **新增采集端点**：在 `AgentMain.main` 里 `server.createContext(...)` 注册路径，`AgentHttpHandlers` 增加静态 handler，`AgentSystemInfo` 增加采集方法（现有 18 个端点均为此模式）。
- **新增配置项**：`agent.yml` 中任意 `agent.*` 键都会进入 runtime 属性，代码经 `AgentConfig#raw(key)` 读取，无需改动解析器。
- **平台差异化采集**：Windows 专属逻辑用 PowerShell `-EncodedCommand`（见 `windowsServiceRows`）或 JNA 直读（见 `NtfsMftReader`）；失败必须回落通用路径（OSHI / 普通递归），这是本模块的固定降级模式。
- **`NtfsMftReader.scan` 契约**：任何一步失败（非 Windows/非 NTFS/权限不足/解析异常）返回 `null`，由 `/files/usage` 回退到 `walkUsageLocal` 递归遍历。
- **预留字段**：`agent.agentKey` 已装载未消费，可作为平台侧主机标识的扩展入口。

## 9. 常见问题

1. **改了 agent.yml 的端口/令牌不生效？** 依次检查：文件是否位于 `config/agent.yml` 或 `agent.yml`（`-c` 指定的文件必须可读）；yml 是否保持 `agent:` 换行两空格缩进的层级写法——`loadYamlLike` 按缩进拼层级键，写成顶层 `port:` 会读不到而静默回落默认值；首行 UTF-8 BOM 会被自动剥除，但缩进错误不会报错。
2. **`java -jar monitor-agent.jar` 起不来？** shade 打包未配 ManifestResourceTransformer，Main-Class 不会保留（见 pom 注释），请用 `java -cp monitor-agent.jar com.chua.agent.AgentMain` 显式指定主类。
3. **`/exec` 返回 401？** 配置了 `agent.token` 后必须在查询串携带同值 `token`；未配置时保持无校验行为，切勿暴露公网。
4. **`/ports`、`/netproc` 返回 `[]`？** 无权限或平台不支持时返回空表而不是 500，前端据此显示「不可用」；Windows 建议以管理员身份运行以拿到端口归属进程 pid。
