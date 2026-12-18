# spring-api-support-common-entity-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-entity"]
  CUR --> DOWN0["common-message"]
  CUR --> DOWN1["common-service"]
  CUR --> DOWN2["common-system"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-common-message-starter`
- `spring-api-support-common-service-starter`
- `spring-api-support-common-system-starter`

## 归类

- 同仓内部：无
- 外部基础 starter：`spring-support-mybatis-starter`、`spring-support-swagger-starter`
- 第三方：无

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
