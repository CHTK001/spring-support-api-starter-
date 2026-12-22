模块：spring-api-support-common-monitor-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter｜构建：pom.xml｜最后更新：2026-12-14

## 1. 模块说明

- 一句话定位：监控公共业务：采集任务、指标时序、告警、布局与 Agent 心跳；
        通过服务契约连接主机台账与数据源，通过 SPI 接入采集能力。（spring-api-support-common-monitor-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 2 条（com.chua.starter.monitor.support.config.MonitorAutoConfiguration、com.chua.starter.monitor.core.client.MonitorClientAutoConfiguration）；SPI 索引 META-INF/extensions 提供 4 个接口、9 条实现登记
- 协作契约：提供 SPI：com.chua.common.support.nativeapi.SpeedTestProvider、com.chua.starter.monitor.support.service.alarm.NotifySender、com.chua.starter.monitor.support.spi.MetricProvider、com.chua.starter.server.support.spi.HostAgentHistoryWriter；消费 SPI：com.chua.common.support.lang.datasource.series.SeriesEngine、com.chua.common.support.network.protocol.ProtocolRestorer、com.chua.starter.monitor.support.service.alarm.NotifySender、com.chua.starter.monitor.support.spi.MetricProvider
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 AgentEndpointController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/AgentEndpointController.java；端点 /config/{monitorId}、/heartbeat、/list 等 6 项 |
| 控制器 AlarmController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/AlarmController.java；端点 /event、/event/{id}/handle、/event/batch-handle 等 14 项 |
| 控制器 AssetLinkageController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/asset/controller/AssetLinkageController.java；端点 /{hostId}、/ms/monitor/asset、/search |
| 控制器 HostMetricHistoryController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/HostMetricHistoryController.java；端点 /{hostId}/metric-history、/ms/monitor/host |
| 控制器 MetricSeriesController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/MetricSeriesController.java；端点 /metrics、/ms/monitor/metric、/series |
| 控制器 MonitorController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/MonitorController.java；端点 /{id}、/ai/analyze、/ai/host/{id}/analyze 等 36 项 |
| 控制器 MonitorDiscoveryController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/node/MonitorDiscoveryController.java；端点 /ms/monitor/node/discovery、/protocols、/services 等 4 项 |
| 控制器 MonitorNodeController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/node/MonitorNodeController.java；端点 /list、/ms/monitor/node、/online 等 4 项 |
| 控制器 ServerComponentLayoutController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/controller/layout/ServerComponentLayoutController.java；端点 /{layoutId}、/{layoutId}/position、/{layoutId}/status 等 13 项 |
| 控制器 ServerLayoutController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/controller/layout/ServerLayoutController.java；端点 /apply/{serverId}/{layoutId}、/component/config/{serverId}、/component/config/{serverId}/{componentId} 等 16 项 |
| 控制器 SpeedTestController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/SpeedTestController.java；端点 /capability、/ms/monitor/speedtest、/run 等 5 项 |
| 控制器 TsharkCaptureController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/controller/TsharkCaptureController.java；端点 /capture、/capture/{id}/stop、/check 等 26 项 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.common.support.nativeapi.SpeedTestProvider | ookla | com.chua.starter.monitor.support.speedtest.OoklaSpeedTestProvider | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.common.support.nativeapi.SpeedTestProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.monitor.support.service.alarm.NotifySender | log | com.chua.starter.monitor.support.service.alarm.LogNotifySender | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.starter.monitor.support.service.alarm.NotifySender 索引登记；本模块源码含实现类 |
| com.chua.starter.monitor.support.service.alarm.NotifySender | webhook | com.chua.starter.monitor.support.service.alarm.WebhookNotifySender | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.starter.monitor.support.service.alarm.NotifySender 索引登记；本模块源码含实现类 |
| com.chua.starter.monitor.support.spi.MetricProvider | prometheus | com.chua.starter.monitor.support.provider.PrometheusProvider | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.starter.monitor.support.spi.MetricProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.monitor.support.spi.MetricProvider | redis-local | com.chua.starter.monitor.support.provider.redis.RedisLocalProvider | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.starter.monitor.support.spi.MetricProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.monitor.support.spi.MetricProvider | server-http | com.chua.starter.monitor.support.provider.server.ServerHttpProvider | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.starter.monitor.support.spi.MetricProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.monitor.support.spi.MetricProvider | server-local | com.chua.starter.monitor.support.provider.server.ServerLocalProvider | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.starter.monitor.support.spi.MetricProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.monitor.support.spi.MetricProvider | server-terminal | com.chua.starter.monitor.support.provider.server.ServerTerminalProvider | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.starter.monitor.support.spi.MetricProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.server.support.spi.HostAgentHistoryWriter | agentHostHistory | com.chua.starter.monitor.support.spi.impl.AgentHostHistoryWriter | spring-api-support-common-monitor-starter | 支持 | META-INF/extensions/com.chua.starter.server.support.spi.HostAgentHistoryWriter 索引登记；本模块源码含实现类 |
| com.chua.common.support.lang.datasource.series.SeriesEngine | - | -（消费） | spring-api-support-common-monitor-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/SeriesEngineConfiguration.java |
| com.chua.common.support.network.protocol.ProtocolRestorer | - | -（消费） | spring-api-support-common-monitor-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/service/impl/TsharkCaptureService.java |
| com.chua.starter.monitor.support.service.alarm.NotifySender | - | -（消费） | spring-api-support-common-monitor-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/service/alarm/impl/AlarmEngineServiceImpl.java |
| com.chua.starter.monitor.support.spi.MetricProvider | - | -（消费） | spring-api-support-common-monitor-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/registry/ProviderRegistry.java |

## 4. 任务：已完成


- ~~全仓 `Class.forName` 收口到 `ReflectUtils`~~（2026-12-17，证据：本模块 1 处改为 `ReflectUtils.loadClass(...)`（`MonitorClientAutoConfiguration` 的 OSHI 采集器可选加载），保留 `ClassNotFoundException` 语义；`mvn -o -q compile -Dmaven.test.skip=true` EXIT=0；BOM=0/严格 UTF-8/U+FFFD=0）

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~README 尾部能力矩阵与开关小节补齐（monitor.mode/socket.enable/oauth.require-auth 三门控与 agent tcp-port 字段项）~~（2026-12-15，证据：README.md §10 与本矩阵同步，BOM=False/FFFD=False）

## 5. 任务：进行中

- Formatter 缓存 locale 保持（2026-12-22）：指定 formatter 调用已完成 locale 保持修正，编译/编码已通过；部分长文件全文审阅输出曾截断，完整人工审阅状态见 `D:/ch/project/temp/efficiency-api-review.json`，运行态未实测。

- 三仓全生产源码逐文件效率复核（2026-12-22）：告警趋势两种固定时间格式器已缓存；待统一台账和编码复核。

- 暂无

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：AgentEndpointController、AlarmController、AssetLinkageController、HostMetricHistoryController、LogNotifySender、OoklaSpeedTestProvider、PrometheusProvider、ServerComponentLayoutController、ServerHttpProvider、ServerLayoutController 等 12 项
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 14 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-14 批量扫描填充 §1/§2/§3/§7（证据：temp/module-fill-report.txt；ops/gen-module-docs.ps1 -Verify）
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
