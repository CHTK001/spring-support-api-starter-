# spring-api-support-common-parent · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-parent"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-dispatcher-starter` | compile |  |
| `com.chua:spring-api-support-common-account-starter` | compile |  |
| `com.chua:spring-api-support-common-entity-starter` | compile |  |
| `com.chua:spring-support-socket-starter` | compile |  |
| `com.chua:utils-support-email-starter` | compile |  |
| `com.chua:spring-support-email-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | provided |  |
| `org.junit.jupiter:junit-jupiter` | test |  |

## 下游（同仓反向依赖本模块）

无（同仓无模块直接依赖本模块）。

## 归类

- 同仓内部：无
- 外部基础 starter：`spring-support-common-starter`、`spring-support-dispatcher-starter`、`spring-api-support-common-account-starter`、`spring-api-support-common-entity-starter`、`spring-support-socket-starter`、`utils-support-email-starter`、`spring-support-email-starter`、`spring-support-swagger-starter`
- 第三方：`org.junit.jupiter:junit-jupiter`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
