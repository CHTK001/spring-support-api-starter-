# spring-api-support-common-software-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-software"]
  CUR --> DOWN0["spring-api-support-monitor"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:utils-support-common-starter` | compile |  |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.fasterxml.jackson.core:jackson-databind` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |
| `org.springframework.boot:spring-boot-webmvc` | provided |  |
| `com.chua:spring-support-asynctask-starter` | compile |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-monitor-starter`

## 归类

- 同仓内部：无
- 外部基础 starter：`utils-support-common-starter`、`spring-support-common-starter`、`spring-support-mybatis-starter`、`spring-support-swagger-starter`、`spring-support-asynctask-starter`
- 第三方：`com.fasterxml.jackson.core:jackson-databind`、`org.springframework.boot:spring-boot-webmvc`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
