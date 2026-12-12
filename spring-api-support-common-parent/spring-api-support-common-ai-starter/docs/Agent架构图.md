# Agent 架构图

> 本文描述 AI 控制台 Agent 集成的**分层结构**与**决策链路**，内容全部取自当前源码，每节附证据位置（`文件:行号`）。
> 未经运行期验证的项单独标注，不把「代码存在」写成「已上线可用」。

---

## 1. 一句话结论

平台做三段决策——**用哪个模型**（复杂度路由）、**用哪个 Agent 实现**（能力路由）、**由谁维护会话**（业务后端）；
Agent 只负责**把一轮任务跑完**（含目标循环、规划、工具调用），不碰消息表、不选模型、不自己做持久化。

---

## 2. 总体分层

```mermaid
flowchart TB
    subgraph FE["前端 pages/ai"]
        UI["会话界面 / SSE 渲染"]
    end

    subgraph BE["业务后端 · spring-api-support-common-ai-starter"]
        C["AIChatController<br/>POST /provider/ai/chat/{dialogId}"]
        F["AiChatFacadeServiceImpl<br/>编排 / 模型解析 / 压缩"]
        QR["QueryComplexityRouter<br/>简单↔复杂模型"]
        CR["ChatClientRegistry<br/>模型→ChatClient"]
        AC["AgentChatClient<br/>implements ChatClient"]
        PF["AgentProviderFactory<br/>能力路由入口"]
        DAL["会话 / 消息 / 压缩 / 运行记录<br/>（业务持久化）"]
    end

    subgraph CORE["Agent 核心 · utils-support-common-starter"]
        AG["Agent 契约<br/>run / supportedFeatures / available"]
        RT["CapabilityAgentRouter<br/>能力选择内核"]
        GOAL["GoalLoop / GoalTracker / GoalRegistry<br/>进程内目标状态"]
    end

    subgraph IMPL["Agent SPI 实现 · deeplearning 系"]
        AS["agentscope"]
        LC["langchain4j"]
        OC["opencode-server"]
        CX["codex-cli"]
        CC["claude-code"]
    end

    subgraph SIDE["横切能力"]
        PG["ToolOutputImageHandler<br/>工具结果图片门户"]
        PLAN["SDK plan mode<br/>模型产出计划"]
        MCP["MCP / Skills / Memory"]
        DB["AgentToolMcpServer<br/>决策 MCP 桥（§8.1）"]
    end

    UI -->|SSE| C
    C --> DAL
    C --> F
    F --> QR
    F --> CR
    CR --> AC
    AC --> AG
    F --> PF
    PF --> RT
    RT --> AG
    AG --> GOAL
    AG --> IMPL
    AG --> PLAN
    AG --> MCP
    AG --> PG
    AG --> DB
```

**分层职责**

| 层 | 负责 | 不负责 |
|---|---|---|
| 前端 `pages/ai` | 渲染、SSE 订阅、交互 | 任何业务规则与持久化 |
| 业务后端 `common-ai` | 端点、会话与消息落库、模型解析、上下文压缩、Agent 实例装配、运行记录 | Agent 内部执行编排 |
| Agent 核心 `utils common` | 执行契约、能力声明、事件、存储契约、进程内状态 | 建表、选长期目录、业务持久化 |
| SPI 实现 | 具体运行时（SDK / CLI / 服务） | 跨实现的一致性承诺 |

---

## 3. 一次 `/chat` 的完整时序

```mermaid
sequenceDiagram
    autonumber
    participant U as 前端
    participant C as AIChatController
    participant Facade as AiChatFacadeServiceImpl
    participant QR as QueryComplexityRouter
    participant Reg as ChatClientRegistry
    participant A as AgentChatClient
    participant Ag as Agent 实现

    U->>C: POST /provider/ai/chat/{dialogId} (SSE)
    C->>C: 逐条 addMessage 落用户消息
    C->>C: resolveChatModel(model)
    alt 命中压缩上下文
        C->>C: 用「摘要 + 本轮最后一条」替代全量历史
    end
    C->>C: 注入 _appKey / _groupId
    C->>Facade: stream(request, onChunk, onComplete)
    Facade->>QR: route(模型, prompt, messages, tools, images)
    QR-->>Facade: 选中模型（或 null 表示不接管）
    Facade->>Reg: getByModel → getByProvider → getDefault
    Reg-->>Facade: ChatClient（可能是 AgentChatClient）
    Facade->>A: chat(prompt, consumer, ...)
    A->>Ag: agent.run(prompt)
    Ag-->>A: AgentResponse
    A-->>Facade: ChatResponse 流
    Facade-->>C: SSE 分片
    C->>C: 助手消息落库 + compressAndSaveContext
    C-->>U: 流结束
```

**证据**

| 步骤 | 位置 |
|---|---|
| 端点与 SSE | `AIChatController.java:180` |
| 用户消息落库 | `AIChatController.java:190` |
| 模型解析 | `AIChatController.java:197` |
| 压缩上下文替换 | `AIChatController.java:201-230` |
| appKey / groupId 注入 | `AIChatController.java:240`、`:243` |
| 门面编排 + 回写 | `AIChatController.java:248-258` |
| 复杂度路由接线 | `AiChatFacadeServiceImpl.java:987-989`、`:958` |
| 客户端解析顺序 | `AiChatFacadeServiceImpl.java:1062`、`:1068`、`:1073` |
| Agent 单轮执行 | `AgentChatClient.java:171`、`:183` |

---

## 4. 决策一：用哪个模型（复杂度路由）

只在**请求未指定模型**或**指定的是平台默认模型**时接管；`resume` 续跑不重路由；选中模型不可用时保持原模型降级。

```mermaid
flowchart TB
    S["进入 resolveChatClient"] --> A{"agent_complexity_routing 开启?"}
    A -->|否| N["不接管，用请求原模型"]
    A -->|是| B{"simple / complex 都已配置<br/>且两者不同?"}
    B -->|否| N
    B -->|是| C{"请求指定了非默认模型?"}
    C -->|是| N
    C -->|否| D{"isComplex?"}
    D -->|是| E["使用 agent_complex_model"]
    D -->|否| F["使用 agent_simple_model"]
    E --> G{"模型可用?"}
    F --> G
    G -->|否| N
    G -->|是| H["覆盖本轮 providerId + model"]
```

**「复杂」判定**（任一命中即复杂）

| 条件 | 阈值 | 位置 |
|---|---|---|
| 带图片 | — | `QueryComplexityRouter.java:124` |
| 带工具定义 | — | 同上 |
| 历史消息条数 | ≥ 8 | `:47`、`:127` |
| prompt 长度 | ≥ 200 字 | `:42`、`:131` |
| 复杂关键词 | 见 `COMPLEX_KEYWORDS` | `:34`、`:137` |

**配置项**：`agent_complexity_routing` / `agent_simple_model` / `agent_complex_model`（`AgentGlobalSettingProvider`）。
模型值支持 `providerId:model` 形式，按首个冒号拆分（`QueryComplexityRouter.java:105-110`）；选中的模型与请求模型相同时不做覆盖（`:98-100`），模型不可用时记 WARN 并沿用请求模型（`:101-104`）。

---

## 5. 决策二：用哪个 Agent 实现（能力路由）

```mermaid
flowchart TB
    S["createAgent(preferred, required, allowFallback)"] --> A{"preferred 为空?"}
    A -->|是 自动模式| B["锚点 = 平台当前生效实现<br/>allowFallback 视为 true"]
    A -->|否 显式选择| C["锚点 = 指定实现<br/>allowFallback 按调用方传入"]
    B --> D["CapabilityAgentRouter.select"]
    C --> D
    D --> E{"锚点可用且覆盖全部必需能力?"}
    E -->|是| F["选中锚点"]
    E -->|否| G{"显式 且 allowFallback=false?"}
    G -->|是| H["返回 null → 抛 IllegalArgumentException 拒绝"]
    G -->|否| I["按目录顺序取第一个可用的候选"]
    I --> J{"找到?"}
    J -->|是| K["选中该实现"]
    J -->|否| H
```

**必需能力集怎么算**（不是按模型名猜）

`AgentRuntimeProfile.requiredFeatures(effectiveMode, mcpEnabled)`（`:224-244`）+ `AgentExecutionSettings.requiredFeatures(mode)`（`:146-160`）：

| 触发条件 | 要求能力 |
|---|---|
| 恒需 | `mode:<MODE>` |
| `mcpEnabled` | `mcp` |
| 配了默认技能 | `skills` |
| `planning` 开启 | `planning` |
| `planMaxTask > 0` | `planning` + `plan-task-limit` |
| **显式关闭记忆** | `memory`（要求实现支持记忆控制） |
| `maxToolIterations > 0` | `tool-iterations` |
| `maxTotalTokens > 0` | `budget` |
| `shellTool = false` | `shell-control` |
| 重试开启 | `retry` |
| 压缩开启 | `compression` |
| 决策开启 | `decision-risk`（风险裁决）/ `decision-tool`（决策工具），按 `AgentDecisionConfig` 分别判定 |

**路由内核**：`CapabilityAgentRouter.select`（`:21-40`），`usable()` 判定 = 候选存在 && `available()` && `features ⊇ needed`（`:66-68`）。内核本身**零副作用**：不实例化 Agent、不调 `available()`，只读调用方投影的候选。

**性能**：能力目录 30 秒 TTL 缓存（`AgentProviderFactory.java:101`、`:191`）；构建需实例化全部实现，实测约 360ms，缓存后带路由创建平均约 60ms。

**已接线的创建路径**（全部 `allowFallback=false`，显式选择不满足即拒绝）

| 路径 | 位置 | 锚点 |
|---|---|---|
| 主聊天 | `AiChatFacadeServiceImpl.java:1619` | 本轮 mode + mcp + profile 全量 |
| 会话 / 托管 Agent | `SysAiAgentServiceImpl.java:886` | 同上 |
| 托管子 Agent | `ManagedAgentRuntimeFactory.java:68` | 固定 `SINGLE` + mcp |
| 临时 Bot Agent | `AiBotChatService.java:1823` | `mode:SINGLE` + `mcp` |
| 主 Agent 引导 | `AiConfiguration.java:331` | `mode:AUTO` |
| 注册中心默认 | `AgentManager.java:82`、`AgentRegistry.java:148` | 平台当前生效实现 |

---

## 6. Agent SPI 与能力矩阵

注册项 5 个，索引文件 `META-INF/extensions/com.chua.common.support.ai.agent.Agent`：

| SPI 名 | 实现类 | 索引所在模块 |
|---|---|---|
| `agentscope` | `AgentScopeAgent` | `utils-support-deeplearning-agentscope-starter` |
| `langchain4j` | `LangChain4jAgent` | `utils-support-deeplearning-langchain4j-starter` |
| `opencode-server` | `OpencodeServerAgent` | `utils-support-deeplearning-starter` |
| `codex-cli` | `CodexCliAgent` | 同上 |
| `claude-code` | `ClaudeCodeAgent` | 同上 |

**能力矩阵**（取自各自 `supportedFeatures()`，非推测）

| 能力 | agentscope | langchain4j | opencode-server | codex-cli | claude-code |
|---|:--:|:--:|:--:|:--:|:--:|
| `mode:SINGLE` | ✓ | ✓ | ✓ | ✓ | ✓ |
| `mode:AUTO` | ✓ | ✓ | ✓ | — | — |
| `mode:ROUTER` | ✓ | ✓ | ✓ | — | — |
| `mode:PIPELINE` | ✓ | ✓ | — | — | — |
| `mode:FAN_OUT` | ✓ | ✓ | — | — | — |
| `mode:PLAN_AND_EXECUTE` | ✓ | ✓ | ✓ | — | — |
| `mcp` | ✓ | ✓ | ✓ | — | — |
| `skills` | ✓ | ✓ | ✓ | — | — |
| `memory` | ✓ | ✓ | — | — | — |
| `planning` | ✓ | ✓ | ✓ | — | — |
| `plan-task-limit` | ✓ | ✓ | — | — | — |
| `tool-iterations` | ✓ | ✓ | ✓ | — | — |
| `shell-control` | ✓ | ✓ | ✓ | ✓ | ✓ |
| `decision-risk` | ✓ | ✓ | ✓ | — | ✓ |
| `decision-tool` | ✓ | ✓ | ✓ | ✓ | ✓ |
| `retry` | ✓ | ✓ | — | — | — |
| `compression` | ✓ | ✓ | ✓ | — | — |
| `budget` | ✓ | ✓ | ✓ | — | — |
| `stream` | ✓ | ✓ | ✓ | ✓ | ✓ |
| `resume` | ✓ | ✓ | ✓ | — | — |
| `runtime-state` | ✓ | — | ✓ | — | — |
| `native-session` | — | — | — | ✓ | ✓ |
| `native-read-only` | — | — | — | ✓ | ✓ |

证据：`AgentScopeAgent.java`（`supportedFeatures()`）、`LangChain4jAgent.java`（同）、`OpencodeServerAgent.java:908`、`AbstractCliAgent.java:148`、`ClaudeCodeAgent.java:106`、`CodexCliAgent.java:48`。

**决策能力三实现全接（2026-12-03）**

| 实现 | `decision-tool` | `decision-risk` | 接线方式 |
|---|:--:|:--:|---|
| `opencode-server` | ✓ | ✓ | `OpencodeProjectConfig` 写入 `type=remote` 的 MCP 条目（url + `Authorization: Bearer`） |
| `claude-code` | ✓ | ✓ | `--mcp-config` 挂 MCP 工具；`--permission-prompt-tool mcp__chua_decision__ai_permission_decision` + `--permission-mode auto` + `--permission-prompts host` 承载风险审批 |
| `codex-cli` | ✓ | — | `-c mcp_servers.<name>.url` + `-c mcp_servers.<name>.bearer_token_env_var`，令牌经子进程环境注入 |

`codex-cli` **故意不声明** `decision-risk`：`codex exec` 是非交互单轮，原生侧没有把风险判定回调给宿主的通道；改成 `--ask-for-approval` 会让每轮卡在无人应答的提示上，破坏现有非交互语义。显式要求 `decision-risk` 时能力路由会拒绝，而不是给一个接不上线的能力位。

**口径**：CLI 只有单轮 + 流式 + 原生会话 + 原生只读 + 命令控制，决策能力经 MCP 桥接入（见 §8.1），**不补假能力位**。需要 MCP 管理、技能、规划、预算、重试、压缩，就选 `agentscope` 或 `langchain4j`；能力路由会直接拒绝，而不是假装支持。

`AgentMode` 六个取值：`SINGLE` / `PIPELINE` / `FAN_OUT` / `ROUTER` / `PLAN_AND_EXECUTE` / `AUTO`（`AgentMode.java:21-77`）。

---

## 7. 决策三：执行与规划

`AgentChatClient` 是 Agent 运行时到 `ChatClient` 的适配层（`implements ChatClient`，`:32`），只做三件事：把 prompt 交给 `agent.run(prompt)`（`:171`）、把事件推成流、把结果包成 `ChatResponse`。

轮内控制全部在 Agent 实现侧：

| 能力 | 实现位置 | 说明 |
|---|---|---|
| 目标循环 | `GoalLoop` / `AgentGoalSupport` / `GoalTracker` / `GoalRegistry` | DONE/FAIL marker + 有界轮次；进程内 500 容量，满则拒绝新建 |
| 输入优化 | `InputOptimizer` | 发送前结合上下文改写输入，失败回落原输入 |
| 规划 | SDK plan mode | 见下 |
| 工具结果图片 | `ToolOutputImageHandler` | 见 §8 |

### 规划链路（plan）

```mermaid
flowchart LR
    A["effectivePlan = planEnabled<br/>|| planStartActive<br/>|| mode==PLAN_AND_EXECUTE<br/>|| definition.isPlanning()"] --> B["builder.enablePlanMode(true)"]
    B --> C["首轮 enterPlanMode(ctx)"]
    C --> D["模型在 SDK plan mode 内<br/>调 plan_enter / plan_exit"]
    D --> E["plan_exit 的 input.summary = 计划摘要"]
    B --> F["进入模型循环前<br/>reviewPlan(用户请求原文)"]
    F --> G{"审批结论"}
    G -->|PROCEED| D
    G -->|REVISE / REJECT| H["收尾，不执行"]
```

关键口径：**计划正文由模型产出，平台不预生成**。`reviewPlan` 在进入模型循环前只持有「要做什么」（用户请求原文），步骤清单留空（`AgentScopeAgent.java:1633-1647`）；审批器异常按拒绝兜底（`:1650-1652`）；`planHook.onPlan(type=PLAN_CONFIG)` 只上报配置（`:3199-3203`）；`AgentStepType.PLAN` 仅用于运行时间线记录。

证据：`:2759`（`effectivePlan`）、`:3154`（`enablePlanMode`）、`:1474` / `:2355`（`enterPlanMode`）、`:1641`（`reviewPlan`）。

---

## 8. 工具结果图片门户

`function_call_output` 里的 `input_image` 一律经 `ToolOutputImageHandler`（utils common，SPI）决定投递方式，不在客户端写死某家网关的限制。

| 实现 | 行为 | 适用 |
|---|---|---|
| `text`（默认，`@SpiDefault`） | 图片改写成文字占位 | 只收文本的网关（如 aidock） |
| `follow-up-user` | 工具结果只留文字，图片移到紧随的 user 消息 | 支持多模态但工具结果不收图 |
| `inline` | 保留 `input_image` parts | 确认上游支持内联的模型 |

配置 `-Dplugin.ai.tool-output-image.handler=<name>`；未配置或名称未注册回落 `text`。

接线三处共用同一门户：`OpenAiResponsesChatClient`（`function_call_output` 归一化）、`ServiceInstanceManager#responsesContentText`、agentscope `ChatClientModelAdapter.blocksToText`。

---

## 8.1 决策 MCP 桥（`decision-tool` / `decision-risk` 的唯一通道）

外部运行时（opencode 服务进程、`codex` / `claude` 子进程）无法回调宿主 JVM 里的对象，所以决策工具只能经 **MCP** 暴露。桥刻意做成「进程内 streamable-HTTP MCP 服务」而不是 stdio 子进程：

| 取舍 | 结论 | 理由 |
|---|---|---|
| 传输 | 进程内 `com.sun.net.httpserver` + JSON-RPC | 零新依赖；不必解决 fat jar 的 classpath 启动问题；`type=remote` / `--url` / `http` 三个运行时都原生支持 |
| 监听 | 仅 `127.0.0.1` + 随机端口 | 不出主机 |
| 鉴权 | 每实例随机 Bearer 令牌，常数时间比较 | 决策客户端与凭据不出 JVM；子进程只拿到一次性令牌 |
| 生命周期 | 回合开始起、`finally` 关；opencode 按 Agent 实例复用同端口同令牌 | opencode 每轮重建项目配置，重复换端口会让原生侧反复重载 MCP |
| 工具执行 | 仍在宿主 JVM 内执行 `AgentTool` | 决策模型调用走宿主既有 `DecisionsClient`，不把模型凭据下发给子进程 |

```mermaid
flowchart LR
    subgraph JVM["宿主 JVM"]
        BR["AgentToolMcpServer<br/>127.0.0.1:&lt;random&gt;/&lt;server&gt;"]
        DT["DecisionsAgentTool<br/>ai_decision"]
        PT["AgentPermissionPromptTool<br/>ai_permission_decision"]
        CL["DecisionsClient<br/>决策模型"]
    end
    subgraph NATIVE["原生运行时"]
        OC["opencode serve<br/>type=remote"]
        CX["codex exec<br/>mcp_servers.*.url"]
        CC["claude --mcp-config<br/>--permission-prompt-tool"]
    end
    OC -->|"POST /mcp + Bearer"| BR
    CX -->|"POST /mcp + Bearer"| BR
    CC -->|"POST /mcp + Bearer"| BR
    BR --> DT
    BR --> PT
    DT --> CL
    PT --> RA["AgentRiskAdjudicator"]
```

| 组件 | 位置 | 职责 |
|---|---|---|
| `AgentToolMcpServer` | utils common `ai/mcp` | MCP 协议面：`initialize` / `ping` / `tools/list` / `tools/call`，通知回 202，未知方法 `-32601`，非 POST/GET 回 405 + `Allow`，`tools/call` 业务异常转 `isError=true`（HTTP 仍 200） |
| `AgentPermissionPromptTool` | utils common `ai/agent` | 把 `AgentRiskAdjudicator` 翻译成 Claude 权限提示协议 `{behavior: allow|deny, message}`；`CONFIRM_REQUIRED`、异常、空裁决器一律失败关闭为 `deny` |
| `AgentDecisionMcp` | deeplearning `agent` | 三处原生配置形态的单一来源：服务名 `chua_decision`、令牌环境变量 `CHUA_AGENT_DECISION_TOKEN`、工具引用 `mcp__chua_decision__<tool>` |
| `AbstractCliAgent` | deeplearning `agent/cli` | 回合级起停桥；`decisionTools()` 钩子供子类追加工具 |

**`decision-risk` 在 claude 上的语义**：`--permission-mode auto` 只在原生判定为有风险时升级到 `--permission-prompt-tool`，普通读取仍走原生快速路径，不会为每次 `Read` 都产生一次审批请求；未启用审批桥时回落 `--permission-mode dontAsk --permission-prompts none`（非交互、全部自动拒绝），避免出现无人应答的提示。

**离线证据**：`temp/agent-decision-bridge`（`DecisionBridgeProbe` 65/65 + `OpencodeBridgeProbe` 10/10，覆盖协议、令牌校验、工具异常、端口释放、claude/codex argv、opencode 配置渲染，以及桥上真实调用权限工具）；真实 `codex mcp list` 已把该条目识别为 `enabled / Bearer token`。**未实测**：真实 `codex exec` / `claude --print` 进程内的工具调用（需启动原生 CLI 与真实上游模型）。

---

## 9. 持久化边界

**Agent 核心不落库**。核心只提供执行、配置、事件、存储契约与进程内默认状态。

| 数据 | 归属 |
|---|---|
| 会话、消息、上下文压缩 | 业务后端（`common-ai`） |
| 审批、挂起状态、运行记录 | 业务后端 |
| 评测、长期记忆 | 业务后端 |
| CLI 原生会话映射 | 业务后端经 `AgentRuntimeStateProvider` 决定目录与保留策略 |
| 目标循环状态 | Agent 核心进程内（`GoalRegistry`） |

默认记忆与压缩基线**不得隐式选择文件或数据库存储**；宿主显式注入 `MemoryStore` 后才使用该存储。

---

## 10. 边界与已知限制

| 项 | 现状 | 性质 |
|---|---|---|
| CLI 与全能力实现不一致 | 仅 `SINGLE/stream/native-session/native-read-only/shell-control` + 决策两项；无 MCP 管理/技能/规划/预算/重试/压缩 | 设计边界，不补假能力位 |
| `codex-cli` 无 `decision-risk` | `codex exec` 非交互，无宿主审批回调通道 | 设计边界；显式要求时能力路由拒绝 |
| Codex 主机技能目录 | `~/.agents/skills` 无法关闭（`skills={}` / `enabled=false` / `skip_host_skill_discovery=true` / 改 `HOME` 均无效） | 需 OS 级隔离或上游开关 |
| Codex Windows 沙箱 | `elevated` 缺 provisioning 报 runner pipe-out；默认 `exec_command` 被策略拒绝；须显式 `unelevated` | 平台已在 Windows 显式设置 |
| Codex 只读沙箱 | 只拒绝写：可读工作区外文件，回环可达、外网阻断 | 不得当成工作区隔离 |
| Codex 协议 | 0.172 已移除 `wire_api="chat"`，只支持 `responses` | chat-only 网关需补 Responses 端点 |
| 决策桥真实链路 | 离线探针 75/75；真实 `codex mcp list` 识别条目 | 真实 `codex exec` / `claude --print` 内工具调用**未实测** |
| 8787 部署 | 现役仍为 11/27 的 AI jar 历史组合 | 工具图片门户与决策链路**未在 aidock 上游真实复验**；端到端验证需 AI/account/utils 整栈升级 |

**未实测声明**：本文全部结论来自源码静态核对与既有探针记录；§8 的门户默认路径与 §8.1 的决策桥在真实 aidock 上游、真实原生 CLI 进程内的请求级验证尚未完成，不得据此声称线上可用。

---

## 11. 证据索引

| 主题 | 文件 |
|---|---|
| `/chat` 端点与落库 | `spring-api-support-common-ai-starter/.../controller/AIChatController.java` |
| 编排与模型解析 | `.../service/impl/AiChatFacadeServiceImpl.java` |
| Agent → ChatClient 适配 | `.../chat/AgentChatClient.java` |
| 能力路由入口 | `.../configuration/runtime/AgentProviderFactory.java` |
| 必需能力计算 | `.../configuration/agent/AgentRuntimeProfile.java`、`AgentExecutionSettings.java` |
| 复杂度路由 | `.../configuration/agent/QueryComplexityRouter.java` |
| 路由内核 | `utils-support-common-starter/.../ai/agent/CapabilityAgentRouter.java`、`AgentRouter.java` |
| 执行模式 | `utils-support-common-starter/.../ai/agent/AgentMode.java` |
| 目标循环 | `utils-support-common-starter/.../ai/agent/goal/` |
| 实现能力声明 | `AgentScopeAgent.java` / `LangChain4jAgent.java` / `OpencodeServerAgent.java:908` / `AbstractCliAgent.java:148` / `ClaudeCodeAgent.java:106` / `CodexCliAgent.java:48` |
| 规划链路 | `AgentScopeAgent.java:2759/3154/1474/2355/1641/3199` |
| 工具结果图片门户 | `utils-support-common-starter/.../ai/chat/ToolOutputImageHandler.java` |
| 决策 MCP 桥 | `utils-support-common-starter/.../ai/mcp/AgentToolMcpServer.java`、`.../ai/agent/AgentPermissionPromptTool.java`、`deeplearning-starter/.../agent/AgentDecisionMcp.java` |
| 决策桥离线探针 | `temp/agent-decision-bridge`（`DecisionBridgeProbe`、`OpencodeBridgeProbe`、`run.ps1`） |
