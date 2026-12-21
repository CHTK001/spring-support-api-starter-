模块：spring-api-support-common-meta2d-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-meta2d-starter｜构建：pom.xml｜最后更新：2026-12-21

# spring-api-support-common-meta2d-starter

## 1. 模块说明

Meta2D IoT 组态业务模块：承载画布工程、图元数据绑定与数据源台账，并把「取遥测 / 下发控制」抽象成可切换的数据面（本地设备台账 / ThingsBoard）。

- **上游**：`utils-support-common-starter`（`ReturnResult` / `Json` / `HttpClientFactory`）、`spring-support-common-starter`（`@Permission` / `PermissionRules`）、`spring-support-mybatis-starter`（`Query` / `SysBase` / `PageResultUtils`）、`spring-api-support-common-device-starter`（`DeviceMetricService` 查询契约）。
- **下游**：宿主（当前为 monitor 8082）经 `META-INF/spring/...AutoConfiguration.imports` 自动装配，模块自足（自带 `@ComponentScan` / `@MapperScan`），宿主无需补扫描包。
- **边界（归谁 / 不归谁）**：
  - **归本模块**：`meta2d_project` / `meta2d_binding` / `meta2d_datasource` 三张表及其 CRUD、发布快照、绑定全量替换、数据面 Provider 选择与调用编排、`/v2/meta2d/**` 全部端点。
  - **不归本模块**：设备台账本身（表与读写规则归 `common-device-starter`，本模块只调 `DeviceMetricService#listLatest` 查询契约）；ThingsBoard 侧不落任何本地业务数据；前端画布编辑内核归前端包 `@pages/meta2d`（本模块不感知图元语义，只把 `Meta2dData` 当 JSON 存取）。
- **装配入口**：`com.chua.starter.meta2d.support.config.Meta2dAutoConfiguration`，登记在 `src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（全点号路径）。
- **协作契约**：`Meta2dDataProvider`（`type()` / `telemetry()` / `rpc()`）+ `Meta2dDataProviderRegistry`（按类型名索引，未知类型明确报错不回落）；新增一种数据源 = 新增一个实现 + 在注册表构造器登记一行，控制器与前端绑定结构不变。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 画布工程分页 / 详情（列表不返回画布 JSON 与快照，减少体量） | 支持 | `Meta2dProjectService#page` 用 `select(...)` 排除 `meta2d_project_data` / `meta2d_project_published_data` |
| 画布工程保存（新建 / 更新，校验数据源类型已登记） | 支持 | `Meta2dProjectService#save` + `Meta2dDataProviderRegistry#supports` |
| 图元数回写（按画布 JSON 顶层 `pens` 长度） | 支持 | `Meta2dProjectService#countPens` |
| 画布体量上限 16 MiB（超限提示改用文件桶） | 支持 | `Meta2dProjectService#MAX_DATA_BYTES` |
| 发布（复制当前画布为线上快照 + 版本自增） | 支持 | `Meta2dProjectService#publish` |
| 删除工程并级联清理绑定 | 支持 | `Meta2dProjectService#remove`（同事务 `bindingMapper.delete`） |
| 图元绑定读写（全量替换，先清后写） | 支持 | `Meta2dProjectService#replaceBindings`，校验 `penId` / `key` / `mode` |
| 数据源台账 CRUD（令牌永不回传明文，回传掩码 = 不修改） | 支持 | `Meta2dDatasource#desensitized` + `Meta2dDatasourceService#save` |
| 数据源被画布引用时拒绝删除 | 支持 | `Meta2dDatasourceService#remove`（按 `meta2d_project_datasource_id` 计数） |
| 本地设备台账数据面（读指标快照） | 支持 | `LocalDeviceDataProvider#telemetry` → `DeviceMetricService#listLatest`；设备存在但无上报返回空列表 |
| 本地设备台账下发控制 | 不支持 | `LocalDeviceDataProvider#rpc` 抛「本地设备台账不支持下发控制命令」；台账是只读快照 |
| ThingsBoard 数据面读遥测 | 支持（编码完成，未对真实 ThingsBoard 实例实测） | `ThingsboardDataProvider#telemetry`（`GET /api/plugins/telemetry/DEVICE/{id}/values/timeseries`） |
| ThingsBoard 数据面下发 RPC | 支持（编码完成，未对真实 ThingsBoard 实例实测） | `ThingsboardDataProvider#rpc`（`POST /api/rpc/oneway/{id}`） |
| 数据面失败如实区分「连不上」与「没有数据」 | 支持 | `Meta2dDatasourceException` → 控制器 `ReturnResult.error`（HTTP 200 + `success=false`） |
| 数据面类型目录 | 支持 | `GET /v2/meta2d/datasources/types` → `Meta2dDataProviderRegistry#types` |
| 模块级开关（缺省开启） | 支持 | `Meta2dAutoConfiguration` 的 `@ConditionalOnProperty(prefix="plugin.meta2d", name="enabled", matchIfMissing=true)` |
| 画布设计器内核（图元拖拽 / 连线 / 撤销重做 / 导出 PNG·SVG） | 不支持（不属本模块） | 归前端 `@pages/meta2d` 与 `@meta2d/core`；本模块只把 `Meta2dData` 当 JSON 存取 |
| ThingsBoard 设备 access token 读取遥测 / 下发 RPC | 不支持 | ThingsBoard 该两端点只接受用户 JWT；`meta2d_datasource_token` 注释与 `requireToken` 提示均写明此约束 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 本模块无 SPI 提供与消费 | - | - | - | - | `rg "META-INF/extensions"` 本模块 0 命中；数据面抽象是**普通接口 + Bean 注册表**（`Meta2dDataProviderRegistry`），不走 `ServiceProvider` |

补充说明：数据面之所以不用 SPI，是因为 `telemetry/rpc` 需要注入宿主 Bean（如 `DeviceMetricService`），而 SPI 实例由 `ServiceProvider` 直接实例化、拿不到 Spring 上下文（`规则.md` §SPI 口径：实现有构造参数时 `getExtension` 恒 null 是设计而非缺陷）。因此这里用「接口 + 构造器登记」表达同一扩展点，新增实现只需改 `Meta2dDataProviderRegistry` 构造器一行。

## 4. 任务：已完成

- ~~建立模块骨架（pom / 自动配置 / imports / db-init 两文件制）~~（2026-12-21，证据：`mvn -o clean compile` BUILD SUCCESS，18 个源文件，`-parameters` 生效）
- ~~画布工程 / 图元绑定 / 数据源台账三表与实体、Mapper、Service、Controller~~（2026-12-21，证据：同上编译通过；DDL 见 `db/init/V1.0__init_all_meta2d.sql`）
- ~~数据面 Provider 抽象 + 注册表 + 本地设备台账实现~~（2026-12-21，证据：`LocalDeviceDataProvider` 走 `DeviceMetricService#listLatest`，不触碰设备表）
- ~~ThingsBoard 数据面实现（遥测 + RPC）~~（2026-12-21，证据：`ThingsboardDataProvider`；真实实例未实测，见 §6）
- ~~令牌脱敏（查询恒掩码、回传掩码视为不修改）~~（2026-12-21，证据：`Meta2dDatasource#desensitized` + `Meta2dDatasourceService#save` 的掩码判定）
- ~~前端包 `@pages/meta2d` 骨架 + 设计器/列表/数据源三页 + 宿主四处接线~~（2026-12-21，证据：定向 vue-tsc 我的文件 0 错误，仅剩 `packages/ui` 既有 TS7006 背景噪声；四个模块在共享 dev 实例经 `/@fs` 全部 200；`@meta2d/core` 在临时 vite 实例中冒烟通过：`createMeta2d` 定义成功、`ready` 解析、4 个 Worker 全部就绪、`setValue` 生效、`toPng` 产出 13285 字节 PNG）

## 5. 任务：进行中

（无）

## 6. 任务：未完成

- **页面级真点验收（被环境阻塞）**：`#app` 挂载依赖后端 Socket（`172.16.9.194:29612`）建连成功，当前该端口不通时业务壳在 `assembleCore OK` 之后停在 Socket watchdog 重建循环、`#app` 恒空，因此三个页面无法在浏览器里逐控件验收。模块与页面本身已编译通过、内核已独立冒烟通过；待后端 socket 恢复后重跑（判据：登录页 `.login-form` 渲染 → 进 `#/meta2d/projects` → 新建工程 → 设计器加图元 → 保存 → 回读 `meta2dProjectPenCount` 与画布 JSON 的 `pens` 数量一致）。
- **ThingsBoard 真实实例联调**：需要一台可达的 ThingsBoard（3.x/4.x）与用户 JWT，验证 `values/timeseries` 返回形状（`{key:[{ts,value}]}`）与 `rpc/oneway` 的 200 空体；当前仅按官方 REST 契约编码，未实测，不得在能力矩阵里升级为「已实测」。
- **画布在线预览端点**：目前「发布」只生成快照（`meta2d_project_published_data`），没有对外的只读渲染端点；若要给大屏/外部系统看，需要新增只读端点与鉴权策略（是否 `@TokenForIgnore` 取决于使用方）。
- **绑定驱动的服务端推送**：遥测目前由前端轮询 `GET /datasources/{id}/telemetry`；要做服务端推送需接 socket，且须先确认宿主是否装配 `spring-support-socket-starter`（monitor 已装配，可后续接）。
- **ThingsBoard WebSocket 订阅**：内核支持 mqtt/websocket 数据源，但服务端直连 TB WS 会与 REST 轮询形成两条实现，需先定「推还是拉」再落地，避免同一能力两份实现。
- **图元属性可写字段白名单**：`meta2d_binding_property` 目前是自由字符串（前端下拉给 5 个候选），服务端未校验；若出现写入任意属性的需求，需在 `replaceBindings` 里加白名单校验。

## 7. 上下文说明（大任务后必更新）

**关键类与入口**

- `Meta2dController`（`/v2/meta2d/**`）：工程 `/projects/**`、台账 `/datasources/**`、数据面 `/datasources/{id}/telemetry` 与 `/rpc`。数据面异常统一 `ReturnResult.error`（HTTP 200 + `success=false`），参数类错误 `ReturnResult.illegal`。
- `Meta2dProjectService`：保存时**必须**用 `meta2d.getData()`（前端）/ 服务端只读顶层 `pens`；发布复制快照；删除级联绑定。
- `Meta2dDatasourceService`：令牌掩码判定只在 `save` 里一处（`DESENSITIZED_TOKEN.equals(token)` → 不写库）。
- `Meta2dDataProviderRegistry`：构造器登记 `local` 与 `thingsboard`，`require(type)` 未命中直接抛错（**不回落默认实现**——回落会让「配错类型」表现为「读到别的设备的数据」）。
- `LocalDeviceDataProvider` 只依赖 `DeviceMetricService`（device 模块的查询契约），**不 import 设备 Mapper、不写设备表**（R2）。

**当前有效口径**

- DDL 走可移植子集：`CREATE TABLE IF NOT EXISTS` + 独立 `CREATE INDEX IF NOT EXISTS` + 标准 `CONSTRAINT pk_x PRIMARY KEY`，无 `ENGINE` / 反引号 / 内联 `KEY`。
- 两文件制：`V1.0__init_all_meta2d.sql`（结构）+ `V1.0__initdata_all_meta2d.sql`（纯注释占位，不播种演示画布——与「禁止 mock / 演示数据」冲突）。
- 模块级开关缺省开启（`matchIfMissing=true`），符合「依赖即开启」口径。
- `meta2d_datasource_token` 语义 = **ThingsBoard 用户 JWT**；设备 access token 不能读 `values/timeseries`、不能调 `/api/rpc/**`。令牌默认约 2.5 小时过期，过期时接口回「请重新获取用户 JWT」。
- 数据面 `rpc` 的 ThingsBoard 路径是 `POST /api/rpc/oneway/{deviceId}`（只发不等回执）；需要回执时可另加 `POST /api/rpc/{deviceId}` 的两段式实现，但会引入「等待设备上线」的超时语义，需先定策略。

**易踩坑**

- **`Meta2dData` 的 `pens` 不能直接序列化前端实例的 `data`**：`@meta2d/core` 在 `open()` 后 1 秒会把 `data.pens` 清空（`penMap` 才是实时数据），前端保存**必须**调 `getData()`，否则存出空图纸（2026-12-21 在临时 vite 实例中实测：`penMap.size=2` 而 `data.pens.length=0`）。
- **`@meta2d/core` 的两个 vite 前提**：① 必须 `optimizeDeps.exclude`（它用 `new Worker(new URL('./workers/*/index.js', import.meta.url))` 起 4 个 module Worker，预打包会改 URL 基准）；② 传递依赖 `@lvcabral/upng@2.4.0` 是 IIFE + `module.exports` 的 CJS（无 `exports` 字段），utility Worker 里 `import UPNG from '@lvcabral/upng'` 会报 `does not provide an export named 'default'`，必须 alias 到实体文件让它走 CJS→ESM 预构建（宿主 `vite.config.ts` 已按此配置）。
- `com.chua.starter.device.support.service.DeviceMetricService` 是**跨模块编译依赖**（本模块 pom 声明 `spring-api-support-common-device-starter`）。宿主若未装配 device 模块，Spring 会在创建 `Meta2dDataProviderRegistry` 时失败——这是刻意的（本地数据面没有指标来源就是不可用），不要改成反射或 `ObjectProvider` 把问题推迟到运行期。
- 前端 `@pages/meta2d` 的页面必须显式 `import` Re* 组件（`@repo/ui` 主入口只导出 install 与类型，组件走 `@repo/ui/re-xxx` 子路径）；靠全局注册在只装少量组件的宿主里会渲染成未知标签。
- `ReTable` 的 `loader` 泛型是 `ReTableLoader<T>`，返回值里的 `records` 要按**视图类型**声明（写成 `Record<string, unknown>[]` 会在模板的 `:data` 处报 TS2322）。

**前端包归属与划界**：`@pages/meta2d` 负责自由布局组态编辑（拖拽摆放 + 属性绑定 + 遥测回填）；`ReFlowGraph` 负责流程/拓扑展示；`@pages/lowcode` 低代码页面搭建、`@pages/control` WebRTC 远控、`@pages/screen` 可视化大屏，互不重叠。
