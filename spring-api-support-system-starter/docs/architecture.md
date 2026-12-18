# spring-api-support-system-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 18 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 1"]
  L_Configuration["Configuration · 3"]
  L_Application["Application · 1"]
  L_Controller -.-> L_Configuration
  L_Configuration -.-> L_Application
```

| 层 | 文件数 |
| --- | --- |
| Controller | 1 |
| Configuration | 3 |
| Application | 1 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_system_pojo["com.chua.starter.system.pojo · 6"]
  P_com_chua_starter_system_config["com.chua.starter.system.config · 4"]
  P_com_chua_starter_system_job["com.chua.starter.system.job · 2"]
  P_com_chua_starter_system_demo["com.chua.starter.system.demo · 1"]
  P_com_chua_starter_system_fix["com.chua.starter.system.fix · 1"]
  P_com_chua_starter_system_health["com.chua.starter.system.health · 1"]
  P_com_chua_starter_system["com.chua.starter.system · 1"]
  P_com_chua_starter_system_web["com.chua.starter.system.web · 1"]
  P_org_springframework_boot_autoconfigure_data["org.springframework.boot.autoconfigure.data · 1"]
```

## 3. 入口与使用流程

- 启动类：`SystemApplication`（spring-api-support-system-starter/src/main/java/com/chua/starter/system/SystemApplication.java）
- 流程：`main()` → Spring Boot 装配（`@SpringBootApplication`）→ 加载 `AutoConfiguration.imports` 与组件扫描 → 绑定 `plugin.*` 配置 → 数据源/迁移脚本执行 → Web 容器监听 → 控制器/SPI 对外提供能力。`

| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| SystemAdminController | `/system/admin` | 10 | spring-api-support-system-starter/src/main/java/com/chua/starter/system/web/SystemAdminController.java |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
