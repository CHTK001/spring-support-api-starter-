# spring-api-support-common-album-starter

通用相册模块：用户图片相册的元数据业务（相册、照片元数据、按日期分组、手动标签与 AI 标注），复用既有文件存储，不另建上传通道。

## 定位与边界

- **存储复用**：文件本体由宿主既有 `/v2/file/upload`（`spring-support-filesystem-starter` 的 `FileStorage`）承载，本模块只存 `fileKey` / `fileUrl` 引用，属于「文件管理之上的业务视图」，不重复实现存储。
- **AI 解耦**：AI 标注只消费 utils 底层的 `ChatClient` 契约与只读目录 `ChatClientCatalog`（`spring-api-support-common-album-starter` 编译期不依赖 ai-starter）。宿主装配 ai-starter 即有 AI 标签能力；未装配时标注明确降级（`503`「AI 标注未启用」），相册其它功能不受影响。取用顺序「可配置不写死」：目录默认客户端优先，其次目录第一个。
- **owner 隔离**：所有端点按 `userId` 校验本人或管理员（`requireSelfOrAdmin`），业务数据按 `owner` 隔离。

## 表结构（`db/init` 两文件制）

- `sys_album`：相册（id / owner / album_name / cover_key / cover_url / remark / status / create_time / update_time）
- `sys_album_photo`：照片元数据（id / album_id / owner / file_key / file_url / shoot_time / upload_time / tags / ai_tags / ai_status / ai_model / create_time），唯一键 `(album_id, file_key)` 防重，索引 `(owner, shoot_time, upload_time)` 支撑按日期分组。

## 端点（前缀 `/album`）

- 相册：`GET /list/{userId}`、`POST /{userId}`、`PUT /{userId}`、`DELETE /{userId}/{albumId}`
- 照片：`GET /{userId}/{albumId}/photos?date=&tag=`、`GET /{userId}/{albumId}/by-date`、`POST /{userId}/{albumId}/photos`、`DELETE /{userId}/photo/{photoId}`
- 标签：`PUT /{userId}/photo/{photoId}/tags`（手动）、`POST /{userId}/photo/{photoId}/ai-tag`（AI）

## 使用

引入依赖后由自动配置随宿主装配，无需额外 Java 配置；配置与鉴权走宿主既有体系（koi 宿主）。AI 标注需宿主装配 ai-starter（或任意提供 `ChatClientCatalog` Bean 的模块），否则对应端点返回明确的「AI 标注未启用」。

详细设计、边界与任务进度见 `docs/MODULE.md`。
