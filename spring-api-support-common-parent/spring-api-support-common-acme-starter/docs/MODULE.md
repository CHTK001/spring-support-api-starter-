模块：spring-api-support-common-acme-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-acme-starter｜构建：pom.xml｜最后更新：2026-12-21

## 1. 模块说明

- 一句话定位：ACME 证书完整业务——账户（含 EAB）/ 证书 / 订单三表、HTTP-01 挑战、签发与续签、到期统计、签发后按主机台账部署到目标机；HTTP 端点统一 `/v1/cert/**`。
- 依赖方向：上游 `spring-api-support-common-server-starter`（只消费 `ServerHostService` / `MsServerHost` / `SshCredential` 三个契约，不碰其 mapper）、`utils-support-acme-starter`（ACME 客户端）、`utils-support-ssh-starter`（部署）、`spring-support-socket-starter` + `socket-io-starter`（进度推送）；下游：部署壳（monitor / system 等）按需装配。
- 边界：**归本模块**——证书业务规则、三表 DDL、签发编排、挑战服务、续签任务、部署到主机的编排；**不归本模块**——主机台账（归 common-server）、证书页面渲染细节（归 `@pages/acme`）。
- 装配入口：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `com.chua.starter.acme.support.config.AcmeAutoConfiguration`（`@ComponentScan("com.chua.starter.acme.support")`）；表由 `db/init/V1.0__init_all_acme.sql` 建（`monitor_acme_account` / `monitor_acme_certificate` / `monitor_acme_order`）。
- 协作契约：消费 `com.chua.common.support.network.ssl.AcmeProvider`（ServiceProvider）、`SocketSessionTemplate`；提供 `AcmeCertificateService` / `AcmeChallengeService` 等 Bean 供宿主控制器调用（控制器在本模块内）。

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 账户 CRUD（含 EAB kid/hmac、provider 类型 acme/cas、超时） | 支持 | `controller/AcmeCertificateController` + `service/impl/MonitorAcmeAccountServiceImpl` |
| 证书申请（HTTP-01）与异步签发 | 支持 | `service/AcmeCertificateAsyncService`（`AcmeProvider` SPI + `SocketTopics` 推送进度） |
| 证书续签（cron，缺省 02:00） | 支持 | `job/AcmeCertificateRenewJob`（`monitor.acme.renew-cron`） |
| 证书下载 / 详情 / 订单列表 / 到期统计 | 支持 | `controller/AcmeCertificateController`（`/{certId}`、`/download`、`/orders`、`/stats`） |
| HTTP-01 挑战应答 | 支持 | `controller/AcmeChallengeController`（`/.well-known/acme-challenge/{token}`） |
| 签发后部署到主机（SSH 写证书/私钥） | 支持 | `AcmeCertificateAsyncService` 调 `ServerHostService.resolveCredential/findById` + `SshClient` |
| 启动恢复（重启后继续未完成订单） | 支持 | `service/AcmeStartupRecovery`（`ApplicationReadyEvent`） |
| 阿里云 CAS 证书 | 部分 | 账户 `provider_type=cas` 可存，签发路径以 acme 协议为主；CAS 侧未实测 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.common.support.network.ssl.AcmeProvider | -（消费，实现由 utils-support-acme-starter 提供） | - | utils-support-acme-starter | 支持 | `AcmeCertificateAsyncService` / `AcmeCertificateServiceImpl` 内 `ServiceProvider.of(AcmeProvider.class)` |
| 本模块无 SPI 实现提供 | - | - | - | - | `rg -n '@Spi' src/main/java` 命中 0 |

## 4. 任务：已完成

- ~~从 common-server 独立为独立 starter（包名 `com.chua.starter.acme.support`、三表 DDL 与 3 个 Mapper XML 一并迁入）~~（2026-12-19，证据：26 个 Java 源文件 + 3 个 mapper XML 迁入，包名前缀替换 0 残留、BOM=0/U+FFFD=0；`mvn -o compile` EXIT=0；server 侧删除 acme 目录与 imports 行后 `mvn -o compile` EXIT=0）
- ~~194 部署与 ACME 页面真实链路验收~~（2026-12-21，证据：最终 clean package `BUILD SUCCESS` / `EXIT=0`；ACME jar 93,636 字节，SHA256 `D655FCC880D75BA3558DCA0E24D5DFC78C8560447F9D3B9BCFB881B90770FC79`；194 `D:\monitor\upgrade-20261202\lib` 已安装并留有 `.bak-20261221-server-acme-clean2` 备份；Monitor PID `4828` 监听 8082，`/ms/server/host` 与 `/v1/cert/page` 200；最终浏览器真实 Chromium 验收 13/13，报告 `D:\ch\验收报告\02-监控\ACME证书与主机资产拆分部署验收\ACME证书与主机资产拆分部署验收.md`）

## 5. 任务：进行中

- 无。

## 6. 任务：未完成

- 阿里云 CAS 证书签发/部署未实测（账户可存，签发链未验证）。
- 与 common-server 的耦合目前是直接依赖 `ServerHostService`；后续若要彻底解耦可下沉 `HostDeployTarget` 契约（当前不阻塞）。

## 7. 上下文说明

- **包名与端点**：Java 包 `com.chua.starter.acme.support.**`（2026-12-19 从 `com.chua.starter.server.support.acme` 整体迁移，类名不变）；HTTP 端点**仍是 `/v1/cert/**`**，前端不需改路径。
- **表归属**：`monitor_acme_account` / `monitor_acme_certificate` / `monitor_acme_order` 三表 DDL 已从 `V1.0__init_all_server.sql` 移出到本模块 `V1.0__init_all_acme.sql`；存量库不受影响（`CREATE TABLE IF NOT EXISTS`），server 模块不再建这三张表。
- **mapper XML**：`MonitorAcme*Mapper.xml` 随业务迁到本模块 `src/main/resources/mapper/`，namespace 已改成新包名；mybatis 的 `classpath*:mapper/**/*.xml` 扫描可同时覆盖。
- **部署耦合点**：`AcmeCertificateAsyncService` 是唯一使用 `ServerHostService`/`SshCredential`/`MsServerHost` 的类；改造或替换主机契约时只看这一个文件。
- **2026-12-21 运行态结论**：clean 构建后的 server/acme 两包已同轮部署；`GET /v1/cert/page?pageNum=1&pageSize=10` 返回 HTTP 200、真实空页 `total=0`；浏览器 `/acme` 的证书段与账户段均可加载，当前库内证书/账户均为 0。ACME 申请签发、CAS 签发与 SSH 文件部署仍未用真实测试数据执行。
- **坑**：本模块 `@ComponentScan` 在 `AcmeAutoConfiguration` 上，包名改动必须同步该字符串（2026-12-19 已随迁移改好）；`monitor.acme.*` 配置前缀保持不变（属运维配置口径，不随模块名改）。
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
