# spring-api-support-common-parent

API 公共业务模块聚合器。本模块是 `spring-support-api-starter` 仓库 API 反应堆的**核心层聚合**：`packaging=pom`，自身不含代码，继承根 POM `com.chua:spring-support-api-parent:4.0.0.51`，统一管理被应用层复用的 `common-*` 业务/契约模块。

当前在构建子模块共 **12** 个，见下文清单。

## 分层依赖关系

应用层 starter 依赖 `common-*` 基础层；`common-*` 之间同样保持单向分层（`entity` / `configuration` 最底层，`service` 居中；`system` 依赖 `service`，`tenant` 依赖 `system`；`signin` 只依赖基础层与 `spring-support-*`，不反向依赖其它 `common-*`）。依赖边均来自各模块 `pom.xml` 的真实声明：

```mermaid
graph TB
    subgraph APP["应用层 starter"]
        SYSTEM_APP["spring-api-support-system-starter"]
        OAUTH["spring-api-support-oauth-starter"]
        TENANTED["spring-api-support-tenanted-starter"]
        MONITOR_APP["spring-api-support-monitor-starter"]
        SCHEDULER["spring-api-support-collect-scheduler-starter"]
        EDUAI_APP["spring-api-support-eduai-starter"]
        PAYMENT_APP["spring-api-support-payment-starter"]
    end

    subgraph COMMON["common-* 核心层"]
        SYSTEM["common-system"]
        TENANT["common-tenant"]
        SIGNIN["common-signin"]
        SERVICE["common-service"]
        ENTITY["common-entity"]
        CONFIG["common-configuration"]
        EDUAI["common-eduai"]
        MONITOR["common-monitor"]
        DEVICE["common-device"]
        MESSAGE["common-message"]
        PAYMENT["common-payment"]
        DOCKER["common-docker"]
    end

    SYSTEM_APP --> SYSTEM
    SYSTEM_APP --> SERVICE
    SYSTEM_APP --> TENANT
    OAUTH --> SYSTEM
    OAUTH --> SERVICE
    TENANTED --> SYSTEM
    TENANTED --> TENANT
    MONITOR_APP --> MONITOR
    MONITOR_APP --> SYSTEM
    SCHEDULER --> TENANT
    EDUAI_APP --> EDUAI
    EDUAI_APP --> SYSTEM
    PAYMENT_APP --> PAYMENT

    SYSTEM --> SERVICE
    SYSTEM --> ENTITY
    SYSTEM --> CONFIG
    SYSTEM --> MESSAGE
    TENANT --> SYSTEM
    SERVICE --> ENTITY
    SERVICE --> CONFIG
```

## 子模块清单

| 模块 | 一句话职责 | README |
| --- | --- | --- |
| spring-api-support-common-configuration-starter | 公共配置模块：全局配置类、拦截器、过滤器等基础设施，被所有应用模块共享 | [README](./spring-api-support-common-configuration-starter/README.md) |
| spring-api-support-common-entity-starter | 实体定义模块：按业务域分包统一定义业务实体，最底层 Common 模块 | [README](./spring-api-support-common-entity-starter/README.md) |
| spring-api-support-common-service-starter | 通用服务模块：字典、文件系统、设置、日志等基础通用服务 | [README](./spring-api-support-common-service-starter/README.md) |
| spring-api-support-common-tenant-starter | 多租户管理：租户、服务、菜单的管理与同步 | [README](./spring-api-support-common-tenant-starter/README.md) |
| spring-api-support-common-system-starter | 系统服务模块：用户、角色、菜单、部门等基础系统服务 | [README](./spring-api-support-common-system-starter/README.md) |
| spring-api-support-common-signin-starter | 通用签到模块：每日签到 + 连续天数 + 积分 + 签到成功事件（推送协议可配） | [README](./spring-api-support-common-signin-starter/README.md) |
| spring-api-support-common-eduai-starter | 教育 AI：题库、组卷、阅卷、知识库、错题与考试 | [README](./spring-api-support-common-eduai-starter/README.md) |
| spring-api-support-common-monitor-starter | 监控业务：指标历史、告警、采集调度、Agent 客户端与监控布局 | [README](./spring-api-support-common-monitor-starter/README.md) |
| spring-api-support-common-device-starter | 设备接入：多厂商设备、通道、视频、云台、门禁、事件与能力矩阵 | [README](./spring-api-support-common-device-starter/README.md) |
| spring-api-support-common-message-starter | 消息推送：提供商、模板、日志与统一发送 SPI | [README](./spring-api-support-common-message-starter/README.md) |
| spring-api-support-common-payment-starter | 支付业务：商户、渠道、订单、退款、钱包与对账 | [README](./spring-api-support-common-payment-starter/README.md) |
| spring-api-support-common-docker-starter | Docker 管理：容器、镜像、网络、卷、镜像库与 SSE 执行回显 | [README](./spring-api-support-common-docker-starter/README.md) |

> 无 README 的模块，职责摘自其 `pom.xml` 的 `<description>`。

## 配置前缀与关键类

下表前缀取自各模块 `*Properties` 上的 `@ConfigurationProperties`，类名为 grep 可定位到的实际类型：

| 模块 | 配置前缀 | 关键类 |
| --- | --- | --- |
| spring-api-support-common-configuration-starter | `request.trace.strategy` | `RequestTraceStrategyRuntimeProperties` |
| spring-api-support-common-entity-starter | 无（纯实体定义） | — |
| spring-api-support-common-service-starter | `plugin.filesystem`、`plugin.filesystem.upload` | `FileSystemProperties`、`SysFileUploadProperties`、`SysDictService`、`SysFileSystemService`、`SysSettingService` |
| spring-api-support-common-tenant-starter | `plugin.mybatis-plus.tenant` | `TenantProperties`、`TenantAutoConfiguration` |
| spring-api-support-common-system-starter | `plugin.system.security`、`plugin.system.header-policy` | `SystemSecurityProperties`、`HeaderPolicyProperties`、`SysUserService`、`SystemAutoConfiguration` |
| spring-api-support-common-signin-starter | `plugin.signin.push` | `SignInPushProperties`、`SignInService`、`SignInPushService`、`SignInAutoConfiguration` |
| spring-api-support-common-eduai-starter | `plugin.eduai` | `EduAiProperties`、`EduAiAutoConfiguration` |
| spring-api-support-common-monitor-starter | `plugin.monitor.influx`、`plugin.monitor.timeseries` | `MonitorInfluxProperties`、`MonitorTimeseriesProperties`、`MonitorAutoConfiguration` |
| spring-api-support-common-device-starter | `plugin.device.timeseries` | `DeviceTimeSeriesProperties`、`DeviceAutoConfiguration` |
| spring-api-support-common-message-starter | `plugin.message.track` | `MessageTrackProperties`、`MessageAutoConfiguration` |
| spring-api-support-common-payment-starter | `plugin.payment.callback`、`plugin.payment.provider` | `PaymentCallbackProperties`、`PaymentProviderProperties` |
| spring-api-support-common-docker-starter | 无 | — |

## 如何新增子模块

1. **命名**：新模块目录与 `artifactId` 统一为 `spring-api-support-common-<业务域>-starter`。
2. **目录**：在本聚合器目录下新建同名目录，编写 `pom.xml`，`<parent>` 指向 `com.chua:spring-api-support-common-parent:4.0.0.51`，`packaging` 使用默认 `jar`。
3. **登记**：在本聚合器 `pom.xml` 的 `<modules>` 中追加 `<module>spring-api-support-common-xxx-starter</module>`。
4. **版本管理**：在根 POM `spring-support-api-parent` 的 `<dependencyManagement>` 中登记坐标，供应用层 starter 按需引用（现有 `common-*` 均已登记）。
5. **分层约束**：新模块只能向下依赖更底层的 `common-*` 与 `utils-*` 模块，禁止反向依赖应用层 starter；被依赖时宿主即获得该模块完整能力，不得出现业务穿插（见仓库 `AGENTS.md` 与根目录 `规则.md`）。
