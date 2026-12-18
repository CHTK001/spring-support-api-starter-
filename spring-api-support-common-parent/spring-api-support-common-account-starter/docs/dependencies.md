# spring-api-support-common-account-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["common-account"]
  CUR --> DOWN0["common-ai"]
  CUR --> DOWN1["common-eduai"]
  CUR --> DOWN2["common-message"]
  CUR --> DOWN3["common-system"]
  CUR --> DOWN4["spring-api-support-oauth"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-support-datasearch-starter` | compile |  |
| `com.chua:spring-support-email-starter` | compile | 是 |
| `com.chua:spring-support-socket-starter` | compile |  |
| `org.junit.jupiter:junit-jupiter` | test |  |
| `com.h2database:h2` | test |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-common-ai-starter`
- `spring-api-support-common-eduai-starter`
- `spring-api-support-common-message-starter`
- `spring-api-support-common-system-starter`
- `spring-api-support-oauth-starter`

## 归类

- 同仓内部：无
- 外部基础 starter：`spring-support-common-starter`、`spring-support-mybatis-starter`、`spring-support-datasearch-starter`、`spring-support-email-starter`、`spring-support-socket-starter`
- 第三方：`org.junit.jupiter:junit-jupiter`、`com.h2database:h2`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
