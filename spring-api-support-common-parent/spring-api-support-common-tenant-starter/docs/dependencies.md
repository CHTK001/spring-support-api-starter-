# spring-api-support-common-tenant-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-tenant"]
  UP0["common-system"] --> CUR
  CUR --> DOWN0["spring-api-support-system"]
  CUR --> DOWN1["spring-api-support-tenanted"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-api-support-common-system-starter` | compile |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-support-sync-starter` | compile |  |
| `com.chua:spring-support-datasource-starter` | compile |  |
| `com.chua:spring-support-socket-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-system-starter`
- `spring-api-support-tenanted-starter`

## 归类

- 同仓内部：`spring-api-support-common-system-starter`
- 外部基础 starter：`spring-support-mybatis-starter`、`spring-support-sync-starter`、`spring-support-datasource-starter`、`spring-support-socket-starter`、`spring-support-swagger-starter`
- 第三方：无

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
