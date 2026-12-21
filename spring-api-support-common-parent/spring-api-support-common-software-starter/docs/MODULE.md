模块：spring-api-support-common-software-starter｜仓库：spring-support-api-starter｜路径：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter｜构建：pom.xml｜最后更新：2026-12-19

## 1. 模块说明

- 一句话定位：软件资源维护 - 软件目录扫描 / 提供商 SPI / 版本检索与下载 / 任务管理（单条全局 SSE）（spring-api-support-common-software-starter，spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter）
- 依赖方向：上游（本模块依赖）／下游（依赖本模块）
- 边界：归属本模块的业务／不归属（见规则.md R1/R2）
- 装配入口：AutoConfiguration.imports 1 条（com.chua.starter.software.config.SoftwareAutoConfiguration）；SPI 索引 META-INF/extensions 提供 1 个接口、5 条实现登记
- 协作契约：提供 SPI：com.chua.starter.common.support.software.SoftwareProvider；消费 SPI：com.chua.starter.common.support.software.SoftwareProvider
- 协作契约（与相邻模块）：

## 2. 功能矩阵

| 功能 | 状态 | 依据 |
| --- | --- | --- |
| 控制器 SoftwareController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareController.java；端点 /{id}、/{id}/check、/{id}/download-latest 等 10 项 |
| 控制器 SoftwareDirectoryController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareDirectoryController.java；端点 /{id}、/{id}/probe、/{id}/scan 等 5 项 |
| 控制器 SoftwareEventController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareEventController.java；端点 /ms/software/events |
| 控制器 SoftwareJobController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareJobController.java；端点 /{id}、/{id}/cancel、/{id}/retry 等 5 项 |
| 控制器 SoftwareProviderController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareProviderController.java；端点 /{id}、/{id}/check、/categories 等 8 项 |
| 控制器 SoftwareProviderLogoController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareProviderLogoController.java；端点 /{id}/logo、/ms/software/providers |
| 控制器 SoftwareSettingController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareSettingController.java；端点 /ms/software/settings |
| 控制器 SoftwareVersionController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareVersionController.java；端点 /{id}、/{id}/file、/batch-delete 等 7 项 |
| 控制器 SoftwareLibraryController | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/controller/SoftwareLibraryController.java；端点 /ms/software/libraries（配置视图）、/local（本机扫描）、/online（在线库列表）、/{providerId}/versions（提供商版本清单）、/download（下载到库目录）等 5 项 |
| 服务 SoftwareLibraryService / OsLibraryPaths | 支持 | spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/service/SoftwareLibraryService.java；库目录配置（设置键 software.library.dir，默认按 OsLibraryPaths 推导当前 OS lib）+ 本机 .dll/.so/.dylib 扫描 + 在线库列表 + 下载委托 |

## 3. SPI 支持矩阵

| SPI 接口 | 别名 | 实现类 | 所在模块 | 状态 | 依据 |
| --- | --- | --- | --- | --- | --- |
| com.chua.starter.common.support.software.SoftwareProvider | baoku | com.chua.starter.software.provider.BaokuSiteProvider | spring-api-support-common-software-starter | 支持 | META-INF/extensions/com.chua.starter.common.support.software.SoftwareProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.common.support.software.SoftwareProvider | github | com.chua.starter.software.provider.GithubReleaseProvider | spring-api-support-common-software-starter | 支持 | META-INF/extensions/com.chua.starter.common.support.software.SoftwareProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.common.support.software.SoftwareProvider | official-site | com.chua.starter.software.provider.OfficialSiteProvider | spring-api-support-common-software-starter | 支持 | META-INF/extensions/com.chua.starter.common.support.software.SoftwareProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.common.support.software.SoftwareProvider | template | com.chua.starter.software.provider.TemplateProvider | spring-api-support-common-software-starter | 支持 | META-INF/extensions/com.chua.starter.common.support.software.SoftwareProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.common.support.software.SoftwareProvider | version-index | com.chua.starter.software.provider.VersionIndexProvider | spring-api-support-common-software-starter | 支持 | META-INF/extensions/com.chua.starter.common.support.software.SoftwareProvider 索引登记；本模块源码含实现类 |
| com.chua.starter.common.support.software.SoftwareProvider | - | -（消费） | spring-api-support-common-software-starter | 支持 | ServiceProvider.of 调用：spring-support-api-starter/spring-api-support-common-parent/spring-api-support-common-software-starter/src/main/java/com/chua/starter/software/provider/SoftwareProviderResolver.java |

## 4. 任务：已完成

- ~~README 从无到有补齐（公共模块口径：目录/提供商/版本/任务/事件/设置六组端点与管理员门控）~~（2026-12-15，证据：新建 README.md 与本模块矩阵同步，BOM=False/FFFD=False）
- ~~功能矩阵与 SPI 矩阵扫描填充~~（2026-12-14，证据：源码扫描 SPI 索引/@Spi/端点/依赖，汇总 temp/module-fill-report.txt；gen-module-docs -Verify）
- ~~下载摘要校验闭环~~（2026-12-15，证据：mvn 增量 compile EXIT=0（clean 为既有 Lombok 基线失败，不在本轮文件）；194 整批替换 software jar 209689（旧 212233 备份 lib-backup-20261215-075655-sha256，远端 SHA 与本地一致）；真链路任务 159/160 DONE、摘要回填 e22634c9…且二次下载不变；浏览器版本弹窗显示完整 SEG_PASS；主报告 §20.8）
- ~~软件层批量检查~~（2026-12-15，证据：新增 POST /ms/software/softwares/check-batch + SoftwareBatchCheckRequest，去重保序只查所选集合；194 整批替换 jar 212104（SHA FBBE3F76…031D76，旧 209689 备份 lib-backup-20261215-122016-batchcheck）；直连任务 161 DONE（found=68）；浏览器勾选 360软件宝库+7zip 显示批量检查（2）并真实发出 check-batch，任务 162 DONE（found=19，asyncTaskId=sw-job-162），SEG_PASS；主报告 §20.9）
- ~~扫描任务进度溢出修复（doneSteps > totalSteps）~~（2026-12-17，证据：`JobContext#step` 在 `total>0` 时 `Math.min(total, done+1)` 夹紧；`mvn -o -q compile/package` EXIT=0；194 部署 jar 214435（SHA 27E32997…ED6ABB，旧 212104 备份 `lib-backup-20261217-*`）后作业 172 `DONE` 且 `doneSteps=4/totalSteps=4`、overflow=false；主报告 §20.12）
- ~~软件名 URL 编码脏数据修复（%E8%B0%B7… 直接上屏）~~（2026-12-17，证据：新增 `support/SoftwareNames`（只还原 `%HH` 三元组、不把 `+` 当空格）+ `FileNameParser.parse` 预解码 + `SoftwareDirectoryService.repairEncodedNames()` 存量修复；194 同轮扫描后 `id=63` 由编码串还原为「谷哥地球-天地图(360专版)」、60 条抽样脏名 1→0；主报告 §20.12）
- ~~软件模块生产级逐控件浏览器验收（四页 62 条断言全过）~~（2026-12-17，证据：软件管理 26/26、提供商管理 14/14、配置管理 12/12、软件任务 10/10；检查/下载/扫描/批量/编辑/删除取消等均由真实 `POST /ms/software/**` 200 + 任务台账回读证实；`catalog#25 版本弹窗表头全选` 首轮假通过（正则命中「已选 0 个」），17:16 定点复核「已选 89 / 批量按钮 89 / 共 89 个版本」为真实通过（`probe25-result.json`）；证据 65 张截图与 `results-<page>.json`、`summary.json` 在 `D:\ch\验收报告\04-系统\软件资源维护模块部署与验收\生产级全控件\`；主报告 §20.12）
- ~~提供商「类型」software/suite 落地（实体 `providerType` + DDL `provider_type` + 存量套装标 suite + 前端徽标/表单）~~（2026-12-19，证据：实体与 DDL 已带 providerType；194 因 `V1.1` script_name 已于 2026-12-12 被另一会话记账、本次改名不触发重跑，按用户既定方案对 194 库手工 `ALTER TABLE sw_provider ADD COLUMN provider_type VARCHAR(16) NOT NULL DEFAULT 'software'`（信息架构校验通过、与源码 DDL L52 同规格，165 行默认值生效）；`libreoffice/wps/onlyoffice/navicat/360软件宝库/qqpcmgr` 6 行 GET→PUT 全量回写为 `suite` 并回读确认（hit=6 changed=6 fail=0）；主报告 §20.16）
- ~~lap 提供商接入并真实检查更新~~（2026-12-19，证据：建行 id=188（`githubRepo=julyx10/lap`+`vendor=github`+`providerType=software`）；`POST /ms/software/providers/188/check?download=false` 作业 196 DONE `found=20 created=20 failed=0`；sw id=70 latest=0.4.1（与站内一致）versions=20；GitHub Releases 原始 26 个中 v0.1.0–v0.1.5 六个最早版本仅含 dmg/deb 等资产、未命中下载选择器被滤掉，`pr-build`（CI 标签，prerelease=1）有匹配资产被收录；主报告 §20.16）

## 5. 任务：进行中

- 动态库管理（前后端，2026-12-21 开始）：软件资源模块新增「动态库管理」菜单页（/software/libraries）与后端 /ms/software/libraries/** 端点——库目录配置（设置键 software.library.dir，默认按 OsLibraryPaths 推导当前操作系统的 lib：Windows SystemRoot\System32/SysWOW64/java.home\bin，Linux /usr/lib、macOS /usr/lib）+ 本机动态库扫描（.dll/.so/.dylib，关键字过滤）+ 在线库列表（category=library 的已启用提供商）+ 提供商版本清单 + 下载到库目录（复用 SoftwareDownloadService 下载链路，JobPlan 类型 library-download，可重放 params）。当前阻塞/下一步：保持进行中直至 194 部署 + 浏览器真链路验收完成（编译 EXIT=0、定向 vue-tsc EXIT=0、BOM=False/FFFD=0 已过）。

## 6. 任务：未完成

- 暂无

## 7. 上下文说明（大任务后必更新）

- 关键类/入口：BaokuSiteProvider、GithubReleaseProvider、OfficialSiteProvider、SoftwareController、SoftwareDirectoryController、SoftwareEventController、SoftwareJobController、SoftwareProviderController、SoftwareProviderLogoController、TemplateProvider 等 11 项
- 当前有效口径：SPI 口径：ServiceProvider + META-INF/extensions 索引 + @Spi，名称规范化大写（全局 §SPI 口径）；直接依赖 5 个内部模块
- 易踩坑：①增量 DDL 必须换新版本/文件名——`V1.0__init_all_api_common_software.sql` 已在存量库按 script_name+version 记账，改动同文件内容不触发重跑；**且 `V1.1` 这个 script_name 在 2026-12-12 已被另一会话记过账**（`sys_database_version` executed_on=12-12 16:05，success=true），故本次把文件改名 V1.1 在 194 上仍不触发重跑，补列守卫从未真正执行（实体带字段、表缺列、建行恒 500）。可靠修法=对存量库直接手工 `ALTER TABLE ... ADD COLUMN`（与源码 DDL 同规格），改名只保证全新库/未记过该名环境的自动补列。②提供商 PUT 是全量覆盖，必须 GET 后 `{...cur, 改动}` 回写（漏字段会被清空）。③检查是异步作业：`POST /ms/software/providers/{id}/check` 返回 job，轮询 `/ms/software/jobs/{id}` 到 DONE 再回读版本。④官网内容与配置不匹配时改配置而非改解析器（snipaste format exe→zip、motty 补 githubRepo）。⑤`/已选\s*\d+/` 会命中「已选 0 个」，版本弹窗全选断言用「已选 N / 批量按钮 N / 共 N 个版本」三值。⑥GitHub 版本解析按「有匹配可下载资产」过滤 release：资产不匹配 filePatterns/format/platform/arch 的 tag 会被跳过（lap 26 个 raw release 只落 20 个），prerelease 标签有资产也会收录并标记 prerelease。
- 最近一次大任务结论：2026-12-19 提供商类型 software/suite 与 lap 接入完成——DDL 缺列根因定案（V1.0 与 V1.1 均已记账、守卫未执行），194 手工 ALTER 补 `provider_type` 列生效；lap 建行 188、检查作业 196 DONE 回读 20 版本 latest=0.4.1；6 个套装行标 `suite` 并回读；主报告 §20.16 已续写
- 扩展文档（本模块，自动生成）：[`docs/architecture.md`](architecture.md)（架构图 + 使用流程）、[`docs/dependencies.md`](dependencies.md)（上游/下游/外部 starter）、[`docs/annotations.md`](annotations.md)（注解清单与用法）、[`docs/configuration.md`](configuration.md)（`@ConfigurationProperties` 全量字段）、[`docs/beans.md`](beans.md)（`@Bean` 清单与条件）
