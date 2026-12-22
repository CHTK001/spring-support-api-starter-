模块：spring-api-support-datalake-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-datalake-starter｜构建：pom.xml｜最后更新：2026-12-22

## 1. 模块说明

- 一句话定位：数据湖独立部署壳：装配 DatalakeServer（管线编排 / Sink / 采集器 / 订阅）并暴露 /v2/datalake 管理端点。（spring-api-support-datalake-starter，spring-support-api-starter/spring-api-support-datalake-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：@SpringBootApplication DatalakeApplication
- 协作契约：提供 SPI：无；消费 SPI：无（ServiceProvider.of 命中 0 处）
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 部署入口与独立装配 | 支持 | `DatalakeApplication`（`:18196`，薄 jar/lib/config）+ `datalake.enabled=true` 装配 `DatalakeServer` 与 `/v2/datalake/**`（parent 管理面端点，见 README §4） |
| 编排决策客户端供给 | 支持 | `DatalakeDecisionConfiguration` 反射候选 + fail-closed（`@ConditionalOnClass` + `@ConditionalOnMissingBean(DecisionsClient)`） |
| CDC 被动采集器装配（DEBEZIUM） | 支持 | `spring-api-support-datalake-starter/pom.xml` 声明 `utils-support-debezium-starter`，随部署壳分发；200.200 `/v2/datalake/spi?kind=collector` 出现 `DEBEZIUM`（passive），真实 PG 16 服务配置可启动 |
| SPI 提供与消费 | 未实测 | 代码扫描未发现 SPI 索引与 `@Spi` 注解（见 §3） |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| 无 | - | - | spring-api-support-datalake-starter | 不支持 | 扫描依据：META-INF/extensions 索引 0 条、@Spi 命中 0 处（无 @Spi 登记）、ServiceProvider.of 命中 0 处；本模块无 SPI 提供与消费 |

## 4. 任务：已完成

- ~~部署壳装配 Debezium 被动采集实现（数据湖服务可选 `DEBEZIUM`）~~（2026-12-22，证据：`pom.xml` 增 `utils-support-debezium-starter`，API 根 POM 补 DM；200.200 `datalake-200200` lib 上传 Debezium 3.6.3 运行集并重启后 `/v2/datalake/spi?kind=collector` 出现 `DEBEZIUM`（passive）；真实 PostgreSQL 16 CDC 24 项校验通过，验后测试服务与容器已清理）
- ~~全仓 `Class.forName` 收口到 `ReflectUtils`~~（2026-12-17，证据：本模块 1 处改为 `ReflectUtils.loadClass(REGISTRY_CLASS)`（`DatalakeDecisionConfiguration#registryBean`），保留 `ClassNotFoundException` 语义；`mvn -o -q compile -Dmaven.test.skip=true` EXIT=0；BOM=0/严格 UTF-8/U+FFFD=0）

- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~Actuator 暴露收敛：宿主 `application.yml` 由 `health,info` 收到 `health`~~（2026-12-17，证据：`management.endpoints.web.exposure.include: health`（`show-details` 已为 never）；194 上 18196 的 `actuator/*` 本就 404（未装/未暴露），部署配置未改动）
- ~~GraalVM Native 冒烟通过（补齐 DynamicDataSource/DefaultServiceDiscovery/DiscoveryService 反射 + CharsetConstant 惰性委派）~~（2026-12-15，证据：第七次 native 重建 BUILD SUCCESS，本地冒烟 LISTEN_AFTER_S=3、`/v2/datalake/stats` 200、WS_MB=127；actuator/health 404 为未暴露端点，与 Native 无关）

## 5. 任务：进行中

- ~~README 从无到有补齐（部署壳口径：独立进程、18196、门控、决策供给、薄包形态与端点来源）~~（2026-12-15，证据：新建 README.md 与本模块矩阵同步，BOM=False/FFFD=False）
- GraalVM 194 试点切换阻塞：2026-12-15 实测 172.16.9.194 的 22/18196 均不可达（SSH 超时、curl 000），`D:\datalake\native` 目录已就绪但 exe+dll 尚未上传；通道恢复后按 cutover 脚本（先备份 `start-datalake.ps1`，失败回滚 JVM）执行并探活 `/v2/datalake/stats`

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：DatalakeApplication
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 5 个内部模块
- 易踩坑：待人工补充：本次为 2026-12-14 自动源码扫描填充（索引/@Spi/端点/依赖/入口），边界判断与坑位需模块 owner 复核
- 最近一次大任务结论：2026-12-22 部署壳装配 `utils-support-debezium-starter`，200.200 容器 `datalake-200200`（`/build/datalake/lib`）补齐 Debezium 3.6.3 运行集（kafka-clients/connect 4.3.1、connector-postgres 等 68 个缺失 jar）后，`/v2/datalake/spi?kind=collector` 列出 `DEBEZIUM`（passive）；`datalake-mysql`（MariaDB 11，`log_bin=OFF`）不能做 MySQL binlog CDC 验收，真实链路用临时 PostgreSQL 16 容器（wal_level=logical、publication + slot），验后已删除。后续部署 CDC 能力必须保留 Debezium 运行 jar，否则采集器 SPI 会在构造/启动期缺类。
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
