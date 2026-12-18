# spring-api-support-common-message-starter

统一消息业务 Starter：**消息业务完整归本模块**——模板（`sys_message_template`）、邮件/短信发送编排、站内消息与收件箱、推送日志、模板管理 API 均由 `spring-api-support-common-message-starter` 持有；system 侧不再保留消息实现。渠道能力经 utils 侧 `MessagePush` SPI 在运行期发现，邮件/短信账号凭据经 `MailboxService` 从 account 模块读取；业务侧只调 `/v2/message/**` 或注入 `SysMessageService`，不直接对接各渠道 SDK。

- 包名：`com.chua.starter.message.support`；版本 `4.0.0.51`（继承父 POM `spring-api-support-common-parent:4.0.0.51`，Java 25）
- 自动装配入口：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `MessageAutoConfiguration`（**无 `spring.factories`**）

## 1. 架构图

```mermaid
flowchart TB
    subgraph HOST["宿主应用（Spring Boot 4.1.2 / Java 25）"]
        APP["业务代码"]
        DS["spring-support-datasource-starter（可选：自动执行 db/init 建表）"]
    end

    subgraph MSG["spring-api-support-common-message-starter 内部分层"]
        direction TB
        CFG["装配层：MessageAutoConfiguration / MessageTrackProperties / stationMessagePusherInitializer"]
        CTRL["接入层：SysMessageController + SysMessageStationController + SysMessageAdminController（/v2/message/**，管理接口带 @Permission）"]
        SVC["服务层：SysMessageService/SysMessageServiceImpl（统一编排）+ MessageTemplateService（模板唯一规则）+ SysMessageStationService（站内消息）"]
        TPL["模板同步层：MessageTemplateSyncer / MessageTemplateController（/api/channels/templates）"]
        DAL["持久层：SysMessageProviderMapper / SysMessageTemplateMapper / SysMessageLogMapper / SysMessageStationMapper / SysMessageRecipientMapper"]
        TBL[("sys_message_provider / sys_message_template / sys_message_log / sys_message / sys_message_recipient")]
        SPI["SPI 层：MessagePush.create(channel)（按内容直发）+ MailboxService.mailPush/smsPush（模板发送取凭据）"]
        STA["StationMessagePush（@Spi station）+ MessageStationSenderAdapter（平台站内投递契约）"]
    end

    subgraph SIB["依赖的兄弟 starter"]
        ACC["spring-api-support-common-account-starter：MailboxService（账号凭据）"]
        SOCK["spring-support-socket-starter：SocketSessionTemplate"]
        MB["spring-support-mybatis-starter：SysBase / PageResultUtils / 分页"]
        USR["spring-support-common-starter：UserQuery / UserContact（用户与角色联系人）"]
    end

    subgraph UT["底层 utils（可选渠道实现，按需引入）"]
        MPU["MessagePush SPI 与 ServiceProvider（utils-support-common-starter）"]
        CH["utils-support-email / alibaba / tencentcloud / baidu / dingding / hunyuan(飞书) / wechat / webhook / desktop / otp"]
    end

    APP -->|"HTTP /v2/message/** 或注入 SysMessageService"| CTRL
    CFG --> CTRL
    CFG --> TPL
    CFG -->|"条件装配推送执行器"| STA
    CTRL --> SVC
    SVC --> DAL
    DAL --> TBL
    SVC -->|"渠道发现与发送"| SPI
    SPI -.->|"运行期发现"| CH
    STA -.->|"未带 extensions 索引，需宿主补登记"| MPU
    SVC -->|"按渠道取邮箱/短信凭据"| ACC
    SVC -->|"按角色解析接收人（不穿透用户表）"| USR
    STA -->|"setPusher 接 SocketSessionTemplate"| SOCK
    CFG -->|"跨 Bean 异步写日志"| MB
    DS -->|"V1.0__init_all_message.sql"| TBL
```

依赖方向：本模块依赖 common / mybatis / common-account / socket / dispatcher 等 spring 侧能力；渠道 `utils-support-*` 是可选实现，由 SPI 容器运行期发现，本模块不直接依赖任何渠道包（`email` 例外，经 account 的邮件编排传递带入）。`spring-support-dispatcher-starter` 提供 `MessageTemplate`/`DispatcherTemplate` 与死信门户，`dispatcher` 渠道据此异步投递；`spring-support-common-starter` 提供 `ReturnResult`、`@Permission`、`ServiceInfoContributor`、`Constant`、`UserQuery` 等基础契约。用户与角色数据只经 `UserQuery` 契约读取，system 模块提供实现。

## 2. 核心流程图

```mermaid
sequenceDiagram
    autonumber
    participant C as 调用方（HTTP 或注入 SysMessageService）
    participant S as SysMessageServiceImpl（编排）
    participant T as MessageTemplateService（模板唯一规则）
    participant M as MailboxService（account 凭据）
    participant U as SysMessageStationService（站内消息）
    participant P as MessagePush 渠道实现（SPI）

    C->>S: send / sendByCode / sendVerification / sendContent
    S->>T: 按 ID 或模板编码读取模板，渲染 ${var}/{{var}}（内置 date/time）
    S->>M: mailPush(null) / smsPush(null) 取默认账号凭据（EMAIL/SMS）
    S->>U: 留一条 EMAIL/SMS 站内消息，供接收人逐条记录送达/已读
    loop 每个接收人（角色接收人经 UserQuery 解析并去重）
        S->>P: MessagePush.send(MessageRequest)
        S->>S: 异步写 sys_message_log（同请求共享 batch_id，SUCCESS/FAILURE）
        S->>U: 写 sys_message_recipient 送达记录
    end
    S-->>C: ReturnResult，携带每个接收人的 MessageResponse（单个失败不抛异常）
```

> 按内容直发（`sendContent`）必须带 `sysMessageProviderId`：`SMS` 走账号侧凭据（`MailboxService.smsPush`）支持自有内容，`EMAIL` 返回「必须通过模板发送」，其它渠道按提供商行解析 `vender`/`type` 后交给 `MessagePush.create`。模板发送与按内容直发是同一服务的两条编排，不再有第二份模板业务实现。

## 3. 能力清单

| 能力域 | 关键类 | 入口/触发方式 |
|---|---|---|
| 自动装配 | `MessageAutoConfiguration` | `AutoConfiguration.imports` |
| 提供商管理（判重/逻辑删除） | `SysMessageProvider`、`SysMessageProviderMapper`、`SysMessageService#saveProvider` 等 | `/v2/message/provider/**` |
| 模板管理（唯一业务实现） | `MessageTemplateService`、`MessageTemplateVO`（字符串 ID）、`MessageTemplateController` | `/v2/message/template/**`、`/api/channels/templates` |
| 统一发送编排 | `SysMessageServiceImpl`、`MailboxService`、`UserQuery` | `/v2/message/send`、`/send/by-code`、`/send/content` |
| 站内消息 | `SysMessageStationService(+Impl)`、`MessageStationSenderAdapter` | `/v2/message/sys-message/**`、`/v2/message/admin/**` |
| 推送日志与清理 | `SysMessageLog`、`SysMessageLogMapper`、`#pageForLog`、`#cleanLog` | `/v2/message/log/**` |
| 邮件阅读追踪 | `MessageTrackProperties`、`#markLogRead`、日志行 `sysMessageTrackToken` | `GET /v2/message/track/{token}`（1x1 透明 GIF） |
| 渠道发现 | `ChannelInfo`、`#listChannels` | `GET /v2/message/channel/list` |
| 服务信息登记 | `messageServiceInfoContributor` | 启动横幅 `message` 标志 + `/v2/message/**` 端点登记 |

### 3.1 对外暴露的接口

所有 `/v2/message/**` 端点现在**只由本模块暴露**（system 侧同名控制器已删除，避免 Ambiguous mapping）。管理端点带 `@Permission(value="sys:message:*", role={ADMIN, SUPER_ADMIN})`；`GET /v2/message/track/{token}` 为公开回执端点；站内消息当前用户端点依赖登录态。

**消息与模板（控制器 `messagePushController`，`@RequestMapping("/v2/message")`）**

| 方法 | 路径 | 请求/响应 | 说明 |
|---|---|---|---|
| GET | `/v2/message/provider/page` | `SysMessageProvider` 查询 + `page/pageSize` → `ReturnPageResult` | 提供商分页 |
| GET | `/v2/message/provider/list` | → `List<SysMessageProvider>` | 启用提供商列表 |
| GET | `/v2/message/channel/list` | → `List<ChannelInfo>` | SPI 已注册渠道 |
| POST | `/v2/message/provider/save` | `SysMessageProvider` → `SysMessageProvider` | 新增（编码唯一） |
| PUT | `/v2/message/provider/update` | `SysMessageProvider` → `Boolean` | 更新 |
| DELETE | `/v2/message/provider/delete?providerId=` | → `Boolean` | 逻辑删除 |
| GET | `/v2/message/template/page` | `Query<MessageTemplateVO>` + `MessageTemplateVO` 条件 → `ReturnPageResult<MessageTemplateVO>` | 模板分页 |
| GET | `/v2/message/template/list` | → `List<MessageTemplateVO>` | 启用模板列表 |
| POST | `/v2/message/template/save` | `MessageTemplateVO` → `MessageTemplateVO` | 新增（带模板 ID 会按更新处理） |
| PUT | `/v2/message/template/update` | `MessageTemplateVO` → `Boolean` | 更新（ID 非法不回退新增） |
| DELETE | `/v2/message/template/delete?sysMessageTemplateId=` | 支持逗号批量 → `Boolean` | 删除并自动补位默认模板 |
| POST | `/v2/message/template/preview` | `TemplatePreviewRequest{target?, sysMessageTemplateId, params}` → `TemplatePreviewResponse{sysMessageTemplateId,title,content,unresolvedParams,complete,builtInVars}` | 渲染预览（不落库） |
| POST | `/v2/message/template/sync?channel=` | `channel=EMAIL/SMS`，空默认 SMS → `Integer` | 同步运营商模板（短信受厂商限制：sms4j 无模板枚举，SMS 恒返回 0，模板需在运营商控制台登记后手工新增） |
| POST | `/v2/message/send` | `MessageSendRequest{target:string[], sysMessageTemplateId:string, subject?, params?}` → `List<MessageResponse>` | 按模板 ID 发送（也兼容模板编码） |
| POST | `/v2/message/send/by-code` | `SendByCodeRequest{templateCode, target?, roleKeys?, targets?, params?}` → `List<MessageResponse>` | 按模板编码 + 角色接收人发送 |
| POST | `/v2/message/send/content` | `MessageContentSendRequest{sysMessageProviderId?, channel?, target?, subject?, content?, params?}` → `List<MessageResponse>` | 按内容直发（providerId 路径；SMS 支持自有内容并渲染 `${var}`/`{{var}}`，EMAIL 必须走模板） |
| POST | `/v2/message/recipient/stats?sysMessageId=` | → `MessageRecipientStatsVO` | 送达/已读统计 |
| GET | `/v2/message/log/page` | `SysMessageLog` 条件 + `page/pageSize` → `ReturnPageResult<SysMessageLog>` | 推送日志 |
| POST | `/v2/message/log/clean?beforeTime=` | `yyyy-MM-dd` 或 ISO → `Integer` | 清理日志 |
| GET | `/v2/message/track/{token}` | → 1x1 GIF | 邮件阅读回执（公开） |

**站内消息（控制器 `messageStationController` / `messageStationAdminController`）**

| 方法 | 路径 | 请求/响应 | 说明 |
|---|---|---|---|
| GET | `/v2/message/sys-message/page?page=&pageSize=` | → `ReturnPageResult<SysMessageVO>` | 当前用户消息（广播按接收人已读） |
| GET | `/v2/message/sys-message/unread-count` | → `Long` | 未读数 |
| PUT | `/v2/message/sys-message/read?lastId=` | → `Boolean` | 标记已读 |
| GET | `/v2/message/sys-message/admin/page` | `Query<SysMessage>` + 条件 → `ReturnPageResult<SysMessage>` | 管理端分页 |
| POST | `/v2/message/sys-message/admin/send?templateCode=` | `SysMessage` → `SysMessage` | 管理端发送（可按模板编码渲染） |
| PUT | `/v2/message/sys-message/admin/recall?sysMessageId=` | → `Boolean` | 撤回 |
| DELETE | `/v2/message/sys-message/admin/delete?sysMessageId=` | 逗号批量 → `Boolean` | 删除 |
| GET | `/v2/message/admin/page` | `Query<SysMessage>` + 条件 → `ReturnPageResult<SysMessage>` | 管理端分页 |
| POST | `/v2/message/admin/save` | `MessageBroadcastRequest{title,content,type,level,url,targetUserIds}` → `Integer` | 广播/定向发送 |
| DELETE | `/v2/message/admin/delete?sysMessageId=` | → `Boolean` | 删除 |
| GET | `/v2/message/admin/statistic` | → `MessageStatisticVO{total,read,unread}` | 消息统计 |

**模板库契约（`/api/channels/templates`，`@ApiReturnFormatIgnore`）**：`GET /`（按 `kind` 过滤）、`POST /`（新增/更新）、`DELETE /{templateId}`、`POST /{templateId}/default`、`POST /render`、`GET /variables?kind=`。字段名与路径保持不变。

### 3.2 数据表与渠道解析

- 建表脚本：`src/main/resources/db/init/V1.0__init_all_message.sql`（结构，2026-12-17 由 V2.1 + V2.2 合并）与 `V1.0__initdata_all_message.sql`（种子，由 V2.0 + V2.2 合并）。两文件制，`CREATE TABLE IF NOT EXISTS` 幂等；同表 DDL 只由本模块持有。
- 表：`sys_message_provider`（code 唯一、type、vender、凭据、interval、status、sort）、`sys_message_template`（provider_id、channel、code、name、title、type、content、external_code、param_schema、variables、default、status、sort、remark）、`sys_message_log`（target、template_id、provider_id、channel、content、param、cost、code、subject、message_id、batch_id、track_token、read_status/read_time）、`sys_message` / `sys_message_recipient`（站内消息与逐接收人送达/已读）、`sys_account_send_log`（账号侧发送轨迹）。
- 模板发送渠道：`EMAIL`/`SMS` 由 `MailboxService.mailPush/smsPush(null)` 从账号模块取默认账号凭据；其它渠道按模板 `provider_id` 找提供商行，再 `resolveChannel`（`vender` 优先、否则 `type`）交给 `MessagePush.create`。按内容直发：`SMS` 走 `MailboxService.smsPush(null)`（凭据在账号侧，渲染占位符），`EMAIL` 只允许模板，其它渠道按提供商行解析。
- 模板渲染唯一实现是 `MessageTemplateService#render`，同时支持 `${var}` 与 `{{var}}`，并注入 `date`/`time`/`timestamp` 内置变量；`MessageTemplateService#save` 负责同种类编码唯一、默认模板唯一与删除后补位。消息模块不再有第二份模板规则。

## 4. Bean 能力矩阵

注册方式：仅 `AutoConfiguration.imports`。`MessageAutoConfiguration` 的 `@MapperScan` 扫描 `com.chua.starter.message.support.mapper`，使用 `FullyQualifiedAnnotationBeanNameGenerator`；`@ComponentScan` 扫描 `...controller`、`...template`、`...service.impl`，并以 `@EnableConfigurationProperties(MessageTrackProperties.class)` 注册配置；**本模块未使用任何 `@ConditionalOnMissingBean`**。

| Bean 名 | 类型 | 装配条件 | 可否覆盖 | 典型用途 |
|---|---|---|---|---|
| `messageServiceInfoContributor` | `ServiceInfoContributor` | 无条件（自动装配激活即注册） | 同类型 Bean 会并存，注入需指定名称或 `@Primary` | 登记「消息」端点与 `message` 标志 |
| `stationMessagePusherInitializer` | `ApplicationRunner` | `@ConditionalOnClass(name="com.chua.socket.support.session.SocketSessionTemplate")` 且 `@ConditionalOnBean(SocketSessionTemplate.class)`（socket-starter 必在 classpath，实际取决于容器是否已有该 Bean） | 可：同名 Bean 覆盖，或绕开它直接调 `StationMessagePush.setPusher` | 启动时把 Socket 推送执行器注入 `StationMessagePush` |
| `plugin.message.track-com.chua.starter.message.support.configuration.MessageTrackProperties` | `MessageTrackProperties` | `@EnableConfigurationProperties` 随自动装配注册 | 同类型 Bean 优先 | 读取 `plugin.message.track.*`，控制邮件追踪 |
| `messagePushController` | `SysMessageController`（`@RestController`） | `@ComponentScan` 覆盖 `...support.controller` | 显式名称 | `/v2/message/**` 消息/模板/日志/发送唯一入口 |
| `messageStationController` | `SysMessageStationController` | 同上 | 可覆盖 | `/v2/message/sys-message/**` 站内消息 |
| `messageStationAdminController` | `SysMessageAdminController` | 同上 | 可覆盖 | `/v2/message/admin/**` 管理端 |
| `messageTemplateSyncer` | `MessageTemplateSyncer`（实现 `SourceSyncer`） | `@ComponentScan` 覆盖 `...support.template` | 可覆盖 | 向统一模板库全量同步/清理消息模板 |
| `messageProviderSource` | `MessageProviderSource`（实现 `ProviderSource`） | `@ComponentScan` 覆盖 `...support.template` | 可覆盖 | 向模板库左栏上报提供商（凭据 ak/sk 置空） |
| `messageTemplateService` | `MessageTemplateService`（`@Service`） | `@ComponentScan` 覆盖 `...support.template` | 可覆盖 | 模板唯一业务：持久化/判重/默认/渲染 |
| `com.chua.starter.message.support.mapper.*` | MyBatis-Plus `BaseMapper` 代理 | `@MapperScan` + `FullyQualifiedAnnotationBeanNameGenerator` | 按接口类型注入 | 消息域五张表持久层 |
| `messagePushService` | `SysMessageServiceImpl`（`@Service`） | `@ComponentScan` 覆盖 `...support.service.impl` | 显式名称 | 统一发送编排；按接口 `SysMessageService` 注入 |
| `messageStationService` | `SysMessageStationServiceImpl` | 同上 | 显式名称 | 站内消息、送达/已读、广播统计 |
| `MessageStationSenderAdapter` | 平台 `StationMessageSender` 适配器 | 同上 | 可覆盖 | 把平台站内消息投递契约转到消息模块 |

## 5. 完整配置

本模块唯一的 `@ConfigurationProperties` 是 `MessageTrackProperties`，前缀 `plugin.message.track`（常量 `MessageTrackProperties.PRE`）。没有 enable 总开关、端口等其它配置；渠道启停由提供商行 `status` 决定。

| 配置路径 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `plugin.message.track.enabled` | `boolean` | `false` | 邮件阅读追踪总开关；`false` 时不生成 `track_token`、不注入追踪图 |
| `plugin.message.track.base-url` | `String` | 空（null） | 追踪图基础地址，拼成 `{base-url}/v2/message/track/{token}`。**为空时 `buildContentWithTrack` 直接返回原文**——代码不回退当前服务地址 |

```yaml
plugin:
  message:
    track:
      enabled: true
      base-url: "http://your-host:8080"
```

其余运行参数不在 yaml：防抖间隔在提供商行 `sys_message_provider_interval`（分钟，实体默认 1，`0` 表示不限制，仅 `SUCCESS` 日志参与判定）；SMTP/AK/SK/Webhook 等凭据在 account 侧账号与 `sys_message_provider` 行内。日志写入经共享执行器 `Constant.DEFAULT_EXECUTOR_TASK`（`taskExecutor`）异步落库，队列拒绝只告警、不把已确定的投递结果改成「发送失败」。邮件/短信账号凭据由 `MailboxService` 统一解析，不在消息模块另读账号表。

### 5.1 逐项配置示例

#### 邮件阅读追踪（`plugin.message.track.*`，唯一一组 YAML 配置）

| 配置项 | 含义 | 默认值 | 为空/未配置时的行为 |
|---|---|---|---|
| `plugin.message.track.enabled` | 邮件阅读追踪总开关：`true` 时对 `email`/`smtp` 渠道、内容类型为 `html`/`text/html`/`EMAIL` 的消息在末尾注入 1x1 透明追踪图，并生成 `track_token` | `false` | 关闭：不生成 `track_token`、不注入追踪图，日志 `read_status` 恒为空 |
| `plugin.message.track.base-url` | 追踪图基础地址，拼成 `{base-url}/v2/message/track/{token}`（末尾多余 `/` 会被去除） | 空（null） | **不注入追踪图，邮件内容原样发送**（代码不回退当前服务地址，见 `SysMessageServiceImpl#buildContentWithTrack`） |

```yaml
# 开启追踪（两个键通常成对配置）
plugin:
  message:
    track:
      enabled: true
      base-url: "https://msg.example.com"
```

```yaml
# 明确关闭追踪（与直接省略该段等价）
plugin:
  message:
    track:
      enabled: false
```

#### 数据库行运行参数（不在 YAML）

以下参数存放在 `sys_message_provider` 提供商行内，经 `/v2/message/provider/save|update` 维护，不走 YAML：

| 行字段 | 含义 | 默认/回落 |
|---|---|---|
| `sys_message_provider_interval` | 防抖间隔（分钟）：间隔内同一接收人同模板/同内容已有 `SUCCESS` 日志则跳过发送 | 行内未配置按 `1` 分钟；显式 `0`（或负数）表示不防抖 |
| `sys_message_provider_status` | 渠道启停：`1` 启用、`0` 停用（停用后发送/模板同步直接拒绝） | 新增时未填默认 `1` |
| `sys_message_provider_vender` / `sys_message_provider_type` | 渠道路由：优先取 `vender`，为空取 `type`，交给 `MessagePush.create(channel)` | 无默认；两者皆空解析不出有效渠道，发送报「暂不支持的消息渠道」 |
| `sys_message_provider_smtp_*` / `app_id` / `app_secret` / `webhook_url` / `endpoint` 等 | 渠道凭据与端点，由对应渠道 `MessagePush` 实现自行读取 | 无模块级默认 |

### 5.2 完整 YAML 示例

```yaml
# application.yml —— spring-api-support-common-message-starter 完整 YAML 配置
# 本模块可用的 YAML 配置只有 plugin.message.track 一组键；
# 渠道凭据与防抖间隔在 sys_message_provider 表行内维护（见 5.1），
# 数据源等宿主公共配置由 mybatis-starter 侧既有体系提供，不在此展开。

plugin:
  message:
    track:
      # 邮件阅读追踪总开关（默认 false）
      enabled: true
      # 追踪图基础地址：{base-url}/v2/message/track/{token}
      # 必须是收件人邮件客户端可访问的地址；留空则不注入追踪图
      base-url: "https://msg.example.com"
```

### 5.3 生产注意事项

1. **追踪地址必须外网可达**：`base-url` 要写成收件人邮件客户端能访问到的地址；写内网地址或留空，追踪图不会加载，`read_status` 永远停在 0（`track_token` 仍会写日志，仅影响已读回执）。
2. **防抖按提供商行配置**：`interval` 未配置默认 1 分钟；验证码等高频消息建议显式置 `0` 或按需调大，避免联调/重试被「间隔内已发送，防抖跳过」吞掉。只有 `SUCCESS` 日志参与判定，失败可立即重发。
3. **日志表增长与落库时延**：每次发送每个接收人写一条 `sys_message_log`，需定期调 `POST /v2/message/log/clean`（传 `beforeTime`）清理；日志走共享 `taskExecutor` 异步写入，队列满会告警但不影响发送结果，建议日志表单独规划容量与归档。
4. **凭据安全**：SMTP 口令、AK/SK、Webhook 地址等全部存于 `sys_message_provider` 表，注意库表访问权限；向统一模板库上报提供商时（`MessageProviderSource`）ak/sk 会被置空，但提供商管理接口的返回体仍含凭据字段，前端展示需脱敏。代码、配置、文档中一律使用占位符（如 `your-password`），禁止写入真实凭据。
5. **模块扫描**：自动配置覆盖 controller、template 与 service.impl；宿主无需补扫内部服务包。消息域组件使用独立名称，Mapper 使用全限定名；最新源码尚未完成编译和运行态装配验证。
6. **渠道包按需引入**：classpath 缺渠道包时该渠道发送报「暂不支持的消息渠道」，不影响其它渠道与管理接口；上线前用 `GET /v2/message/channel/list` 核对实际可用渠道清单。

## 6. 使用方式

### 6.1 Maven 坐标

```xml
<dependency>
    <groupId>com.chua</groupId>
    <artifactId>spring-api-support-common-message-starter</artifactId>
    <version>4.0.0.51</version>
</dependency>
```

pom 内依赖以实际 POM 为准，Swagger 注解通过 `spring-support-swagger-starter` 的 `provided` 契约提供；**渠道实现包未在本模块 pom 声明**，由宿主按需引入。注意 `spring-api-support-common-account-starter` 自身依赖 `utils-support-email-starter`（账号侧邮件收发复用同一个 `MessagePush`），因此 `email` 渠道会随账号模块传递进 classpath、开箱即用；除它之外一个渠道包都不引时，`/v2/message/channel/list` 只有 `email`、其它渠道发送返回「暂不支持的消息渠道」，但管理接口与模板同步仍可用。数据库初始化能力以宿主装配为准，必要时执行 `V1.0__init_all_message.sql` 建表。socket-starter 虽是必选依赖，但只有容器里存在 `SocketSessionTemplate` Bean 时站内推送执行器才装配。

### 6.2 渠道包（按需引入，SPI 扩展名已逐包核对；`email` 由 account-starter 传递带入，无需重复声明）

| 渠道（SPI 扩展名） | 依赖 artifactId | SPI 实现类 |
|---|---|---|
| `email` | `utils-support-email-starter` | `com.chua.email.support.EmailPush` |
| `sms` | `utils-support-sms-starter` | `com.chua.sms.support.SmsMessagePush`（厂商由 `sms.supplier` 决定：alibaba / tencent / baidu / huawei 等） |
| `dingding` | `utils-support-dingding-starter` | `com.chua.dingding.support.message.DingdingMessagePush` |
| `feishu` | `utils-support-feishu-starter` | `com.chua.feishu.support.message.FeishuMessagePush` |
| `wechat` | `utils-support-wechat-starter` | `com.chua.wechat.support.message.WechatMessagePush` |
| `webhook` | `utils-support-common-starter` | `com.chua.webhook.support.message.WebhookMessagePush` |
| `desktop` | `utils-support-desktop-starter` | `com.chua.desktop.support.DesktopMessagePush` |
| `opt` | `utils-support-otp-starter` | `com.chua.otp.support.OptClient` |
| `station` | 本模块自带 `StationMessagePush`，未带 SPI 索引，需宿主补（见第 9 节第 2 条） | `com.chua.starter.message.support.push.StationMessagePush` |

### 6.3 最小启用示例

```java
@SpringBootApplication
public class App {
    public static void main(String[] args) {
        SpringApplication.run(App.class, args);
    }
}
```

```yaml
plugin:
  message:
    track:
      enabled: false        # 需要邮件已读追踪时改 true 并配 base-url
```

录一条提供商 + 一条模板后发送：

```text
POST /v2/message/provider/save   {"sysMessageProviderCode":"smtp-main","sysMessageProviderName":"主邮件",
                                  "sysMessageProviderType":"EMAIL","sysMessageProviderVender":"email",
                                  "sysMessageProviderSmtpHost":"smtp.example.com","sysMessageProviderSmtpPort":465,
                                  "sysMessageProviderSmtpFrom":"noreply@example.com"}
POST /v2/message/template/save   {"sysMessageProviderId":1,"sysMessageTemplateCode":"EMAIL_CODE",
                                  "sysMessageTemplateName":"邮箱验证码","sysMessageTemplateType":"html",
                                  "sysMessageTemplateContent":"您的验证码是 ${code}，5 分钟内有效"}
POST /v2/message/send            {"target":["user@example.com"],"sysMessageTemplateId":"1","subject":"验证码","params":{"code":"123456"}}
POST /v2/message/send/by-code    {"templateCode":"EMAIL_CODE","roleKeys":["USER"],"targets":["user@example.com"],"params":{"code":"123456"}}
POST /v2/message/send/content    {"sysMessageProviderId":<短信提供商>,"target":["13800000000"],"content":"你好 ${name}，验证码 {{code}}","params":{"name":"张三","code":"123456"}}
```

`sysMessageTemplateId` 是字符串形式的正整数标识；按模板编码发送用 `/send/by-code`。占位符只允许 `${var}` 与 `{{var}}`（保存时校验），**发送链路与预览共用 `MessageTemplateService#render` 做替换**，并注入 `date`/`time` 内置变量。`sysMessageTemplateType` 仍参与邮件追踪判定（`html`/`text/html`/`EMAIL` 才可能被追踪）。也可注入 `SysMessageService` 直接调用，请求对象均为 `record`，按构造参数传值。

## 7. 使用场景

**适用**：

1. 多渠道通知触达：验证码短信、邮件通知、钉钉/飞书机器人、微信、Webhook、桌面弹窗、站内消息，一套管理界面配齐。
2. 需要「渠道配置 + 模板中心 + 发送日志 + 邮件已读追踪」一体的管理后台（前端直接对接 `/v2/message/**`）。
3. 已使用 `spring-support-socket-starter`，需要站内消息（未读数、已读标记、在线用户实时推送）。
4. 短信/邮件模板要汇入统一模板库（`pages/template` 集中展示），本模块自动同步。

**不适用/慎用**：

1. 双向 IM / 会话聊天：本模块是单向推送 + 流水日志，无会话、回复、收件箱交互。
2. 大规模异步群发、重试队列、状态回执对账：发送在请求线程内同步循环，无队列/限流/重发（防抖仅分钟粒度）。

**与相邻模块的取舍**：`spring-api-support-common-account-starter` 只提供账号凭据与 `MailboxService`，模板业务已完整归 message；`spring-support-socket-starter` 为站内渠道提供实时传输，本身不实现通知业务；`spring-api-support-common-system-starter` 只提供用户/角色数据（`UserQuery` 实现）与登录兼容端点，不再持有消息业务；`utils-support-*` 渠道包按需取用。

## 8. 扩展点

1. **渠道 SPI `MessagePush`**（接口在 `utils-support-common-starter`）：新增渠道三步走——① 实现 `getProvider()` / `send()`（按需覆写 `listTemplates()` / `getTemplate()`），类上标 `@Spi("别名")` + `@SpiDescribe`；② 在实现所在 jar 的 `src/main/resources/META-INF/extensions/com.chua.common.support.task.message.MessagePush` 登记 `别名=实现类全名`（`@Spi` 只是别名声明，**没有索引文件不会被收集**）；③ 提供商行填 `sys_message_provider_vender=别名`（或 `type=别名`）即可路由。
2. **站内推送执行器**：`StationMessagePush.setPusher(StationPusher)`（函数式接口 `push(userId, payload)`）。默认由 `stationMessagePusherInitializer` 接 `SocketSessionTemplate#sendToUser(userId, "message", payload)`；不用 socket 时宿主可在启动早期自行 `setPusher` 接任意推送通道。
3. **统一模板库来源**：`MessageTemplateSyncer`（`SourceSyncer`）与 `MessageProviderSource`（`ProviderSource`）实现 account 侧同步契约；宿主若有其它资产要进模板库，按同契约再实现一个 Bean，`SourceSyncerRegistry` 自动收集。
4. **服务层替换**：`SysMessageController` 依赖 `SysMessageService` 与 `MessageTemplateService` 两个接口，宿主提供同接口自定义 Bean 即可接管 `/v2/message/**` 行为；站内消息端点依赖 `SysMessageStationService`。角色接收人解析通过平台 `UserQuery` 契约，未装配 system 时自动降级为只用显式接收人。

## 9. 常见问题

1. **启动失败：容器里没有 `SysMessageService` Bean**：核对实际部署 jar 的 `AutoConfiguration.imports` 与 `MessageAutoConfiguration`，确认包含 `support.service.impl` 扫描；当前源码已覆盖该包，不要求宿主补扫。源码检查不能证明已部署 jar 与工作区一致。
2. **发送返回「暂不支持的消息渠道: xxx」**：classpath 缺对应渠道包，或提供商行 `vender`/`type` 与 SPI 扩展名不一致。先 `GET /v2/message/channel/list` 看已注册渠道，再按 6.2 表核对依赖；`station` 渠道需宿主在自身 resources 补 `META-INF/extensions/com.chua.common.support.task.message.MessagePush`，内容 `station=com.chua.starter.message.support.push.StationMessagePush`，否则报「站内消息推送器未初始化」或取不到实现。
3. **联调消息被吞（「间隔内已发送，防抖跳过」）**：提供商行 `sys_message_provider_interval` 未配置时默认 1 分钟，联调显式置 `0`；仅 `SUCCESS` 日志参与判定，失败可立即重试。
4. **与 system 同时引入出现旧名称冲突**：system 侧消息控制器、服务、DTO、Mapper 与重复实体已删除，`/v2/message/**` 只有本模块一个 owner；用户与角色数据只经 `UserQuery` 契约读取。部署 jar 仍为旧制品时可能出现旧端点，需以新构建产物为准。
5. **Spring Boot 4 兼容性**：本模块经 `AutoConfiguration.imports` 注册（未使用 Boot 3 起已移除的 `spring.factories` 自动配置），在 Spring Boot 4.1.2 + Java 25 按标准机制装配；请求 DTO 为 `record`，JSON 反序列化无兼容问题。
6. **追踪开了收不到已读回执**：`base-url` 为空时不注入追踪图（不回退当前地址），或 `base-url` 对收件人邮件客户端不可达。追踪仅覆盖 `email`/`smtp` 渠道且内容类型为 `html`/`text/html`/`EMAIL`；`track_token` 仍会写日志，`read_status` 停在 0。

## 10. 能力矩阵

| 功能 | 状态 | 依据 |
|---|---|---|
| 配置开关（共 2 处 ConditionalOnProperty） | 支持 | `plugin.account.sms-directory.enable`（`SmsDirectoryPoller` Bean 级，`havingValue="true"` 无 matchIfMissing）、`plugin.account.mail-notify.enable`（`MailNewMessagePoller`，同款无 matchIfMissing，另需 socket-starter），详见下开关表 |
| HTTP 端点 | 支持 | `/v2/message/**` 模板/渠道/站内消息面（见 §3 端点表） |
| SPI 提供与消费 | 支持 | `MessagePush` 渠道 SPI（`@Spi` + `META-INF/extensions` 索引）、`SourceSyncer`/`ProviderSource` 模板来源契约（见 §8） |
| 模块文档 | 支持 | README.md + docs/MODULE.md（本矩阵） |

## 配置开关

| 开关 | 装配条件 | 不配置时 |
|---|---|---|
| `plugin.account.sms-directory.enable` | `@ConditionalOnProperty(prefix="plugin.account.sms-directory", name="enable", havingValue="true")`（`SmsDirectoryPoller`，无 matchIfMissing；Boot Bean 层与类内双防御） | 关闭（短信目录轮询不跑） |
| `plugin.account.mail-notify.enable` | `@ConditionalOnProperty(prefix="plugin.account.mail-notify", name="enable", havingValue="true")`（`MailNewMessagePoller`，无 matchIfMissing；另需 socket-starter 提供推送通道） | 关闭（邮件新消息轮询不跑） |

## 依赖关系（pom 编译期，2026-12-18）

<!-- api-deps-graph:start -->
```mermaid
graph LR
  CUR["message"]
  UP0["account"] --> CUR
  UP1["entity"] --> CUR
  CUR --> DOWN0["eduai"]
  CUR --> DOWN1["system"]
  CUR --> DOWN2["system"]
```

- **上游（本模块依赖）**：`spring-api-support-common-account-starter`、`spring-api-support-common-entity-starter`
- **下游（依赖本模块）**：`spring-api-support-common-eduai-starter`、`spring-api-support-common-system-starter`、`spring-api-support-system-starter`
- **外部基础 starter（编译期）**：`spring-support-common-starter`、`spring-support-dispatcher-starter`、`spring-support-email-starter`、`spring-support-socket-starter`、`utils-support-email-starter`
- 说明：本图由各模块 `pom.xml` 的 `<dependencies>` 段（compile/runtime）生成，改依赖后请同步本节；跨仓（`spring-support-parent-starter` / `utils-support-*`）只列 starter 名，不再展开。
<!-- api-deps-graph:end -->
