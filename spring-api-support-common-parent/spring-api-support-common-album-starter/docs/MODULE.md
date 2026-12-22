
模块：spring-api-support-common-album-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-album-starter｜构建：pom.xml｜最后更新：2026-12-21

## 1. 模块说明

- 一句话定位：通用相册模块，提供用户图片相册（相册/照片元数据、按日期分组、手动标签与 AI 标注），供 system 等部署壳按需装配。
- 依赖方向：上游依赖 `spring-support-common-starter`（鉴权与权限契约）、`spring-support-mybatis-starter`（持久层）、`utils-support-common-starter`（`ChatClient`/`ChatClientCatalog` 契约 + `Json5`）；下游为部署壳与将来的 `pages/album` 前端包。
- 边界：本模块拥有 `sys_album`、`sys_album_photo` 两张表；**只持有相册/照片元数据与业务规则，文件本体由宿主既有 `/v2/file/upload`（filesystem 的 `FileStorage`）承载**，本模块只存 `fileKey/fileUrl` 引用，不建第二套上传通道。AI 标注不依赖 ai-starter：编译期只消费 utils 底层的 `ChatClient` 契约与 `ObjectProvider<ChatClientCatalog>`，宿主同时装配 ai-starter 即有 AI 标签能力（`ChatClientRegistry` 实现 `ChatClientCatalog`），未装配时标注明确降级（`503`「AI 标注未启用」），相册其它功能不受影响。
- 装配入口：`AlbumAutoConfiguration`（`@ComponentScan("com.chua.starter.album")` + `@MapperScan("com.chua.starter.album.mapper")`），经 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册。
- 协作契约：AI 取用遵循全局口径「可配置不写死」——`AlbumAiTagCapability.client()` 先取 `ChatClientCatalog#getDefault()`（宿主自定义更高优先级 Bean > ai-starter 聚合默认），其次目录第一个；都取不到返回 null 由调用方降级，与 `RegistryReleaseAiCapability` 一致。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 相册 CRUD（新建/更新/删除，owner 隔离 + 同名判重） | 支持 | `AlbumService` + `AlbumController`（`/album/**`） |
| 照片元数据批量登记（重复 fileKey 幂等跳过） | 支持 | `AlbumService.addPhotos`，唯一键 `(album_id, file_key)` |
| 删除相册级联删照片元数据（文件本体留宿主存储） | 支持 | `AlbumService.deleteAlbum` |
| 按日期分组（优先拍摄日期，缺失按上传日期） | 支持 | `AlbumService.groupByDate` + 索引 `(owner, shoot_time, upload_time)` |
| 照片列表按日期/标签关键字过滤 | 支持 | `AlbumService.listPhotos` |
| 手动标签（JSON 数组覆盖式写入） | 支持 | `AlbumService.setManualTags` |
| AI 标注（`ChatClient` 契约解耦，DONE/FAILED 状态回填） | 支持 | `AlbumAiTagCapability` / `AlbumService.aiTagPhoto` |
| AI 标注异步化（asynctask 后台批量） | 未实测 | 未实现，任务见 §6；当前为同步手动触发 |
| 经 `/v2/file/upload` 直传文件本体 | 未实测 | 属宿主 filesystem 能力，本模块只收引用；宿主装配后才成立 |
| 前端 `pages/album`（网格/瀑布流） | 未实测 | 未实现，任务见 §6 |
| 多实例 AI 标注并发去重 / 幂等 | 未实测 | 未实现，任务见 §6 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 本模块无 SPI 提供与消费 | — | — | — | — | 相册 AI 标注不经 SPI 索引：`ChatClient` 与 `ChatClientCatalog` 是 utils 契约，经容器 Bean / `ObjectProvider` 取用；无 `META-INF/extensions` 索引与 `@Spi` 类 |

## 4. 任务：已完成

- ~~相册模块骨架与核心业务落地~~（2026-12-21，证据：`mvn -o -q compile -DskipTests -pl spring-api-support-common-parent/spring-api-support-common-album-starter` EXIT=0、`mvn -o -q validate -pl spring-api-support-common-parent` EXIT=0、编码 BOM=0/NOT_UTF8=0/FFFD=0（24 文件）、跨模块持久层引用=0（仅自身 `album.*` + common 鉴权契约））：模块 pom / 自动配置 / `db/init` 两文件 / 实体与 Mapper / AI 标注门面 / DTO / Service / Controller 全部落盘，聚合 POM 已登记。

## 5. 任务：进行中

- 前端 `pages/album`（2026-12-21，代码已落盘）：API 封装（10 端点 + `/v2/file/upload` 上传契约）+ `AlbumView.vue`（按日期分组网格、标签 chips、上传、手动标签、AI 标注、删除）已写入 `spring-support-api-starter` 仓外的 `vue-support-parent-starter/pages/album`；monitor 宿主接线完成（`@pages/album` workspace 依赖、vite alias+`/album` 代理+`dropProxyOrigin` strip、tsconfig paths、router「文件服务」组）。下一步：部署 194 8082 后于共享 8848 真实验收。

## 6. 任务：未完成

- AI 标注异步化：上传后自动异步标注（走既有 asynctask 契约或独立有界队列 + `SseEmitter`/轮询反馈），当前为同步手动 `POST .../ai-tag`。
- 宿主部署与真实链路验收：jar 未上 194（`D:\monitor\upgrade-20261202\lib`），`/album/**` 未在 8082 暴露；须用户确认后停 8082 精确 PID → 换 jar → `schtasks /run /tn MonitorBackend` → 共享 8848 真点验收（写入还原、删除确认框取消路径）。
- 管理端视角：管理员查看/管理全部用户相册（管理端用户自主判断是否要做）。
- 多实例幂等：AI 标注等写路径接入 `IdempotentFlow`（走 `spring-support-common-starter` 的 `IdempotentProperties` + `IdempotentFlowSupport`），当前单实例可用。
- 文件本体清理：删除相册/照片时是否同步删除宿主存储中的文件本体（当前只删元数据，需与文件管理侧清理策略对齐）。

## 7. 上下文说明（大任务后必更新）

- 关键类与入口：`AlbumAutoConfiguration`（装配）→ `AlbumService`（业务）→ `AlbumAiTagCapability`（AI 门面，`ObjectProvider<ChatClientCatalog>` 注入，`getDefault` → 目录第一个）；`AlbumController` 全部端点按 `userId` 走 `requireSelfOrAdmin`（本人或 ADMIN/SUPER_ADMIN）。
- 当前有效口径：
  - 表结构两文件制：`V1.0__init_all_api_common_album.sql`（结构，可移植子集：`CREATE TABLE IF NOT EXISTS`、独立 `CREATE INDEX IF NOT EXISTS`、唯一约束 `CONSTRAINT uk_album_photo_album_key UNIQUE (album_id, file_key)`）+ `V1.0__initdata_all_api_common_album.sql`（占位，无种子）。
  - AI 取用顺序可配置不写死：目录默认优先、其次目录第一个；宿主自定义高优先级 Bean 时 ai-starter 的 `defaultChatClient` 因 `@ConditionalOnMissingBean` 自动让位。
  - `ai_status` 枚举 `NONE/PENDING/DONE/FAILED`；标注失败置 `FAILED` 可重试，不伪装成功。
- 易踩坑：
  - 重复照片登记者唯一键 `(album_id, file_key)` 幂等跳过（`addPhotos` 逐条 insert，`DuplicateKeyException` 跳过），已全部重复时返回「所选照片均已存在」。
  - 删除只删元数据，文件本体留在宿主存储，文档需明示（防止误以为文件被删）。
  - AI 标注为同步阻塞，未装配客户端时返回 503 明确降级，不返回假标签。
- 最近一次大任务结论：骨架与核心业务已完成并通过交付闸门（编译 EXIT=0、编码 0/0/0、跨模块引用=0，见 §4）；下一步任务见 §6（异步标注、前端 `pages/album`、管理端视角、多实例幂等、文件本体清理）。

<!-- 关联报告：AI 标注真实链路与前端 pages/album 验收落 `D:\ch\验收报告\<分组>\相册\`（未做） -->
