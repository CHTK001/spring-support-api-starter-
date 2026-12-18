# spring-api-support-geo-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["spring-api-support-geo"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `org.springframework.boot:spring-boot-health` | compile |  |
| `org.springframework.boot:spring-boot-starter-web` | compile |  |
| `com.chua:spring-support-common-starter` | compile |  |
| `com.chua:utils-support-image-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | compile |  |
| `org.springframework.boot:spring-boot-starter-validation` | compile |  |
| `com.github.ben-manes.caffeine:caffeine` | compile |  |

## 下游（同仓反向依赖本模块）

无（同仓无模块直接依赖本模块）。

## 归类

- 同仓内部：无
- 外部基础 starter：`spring-support-common-starter`、`utils-support-image-starter`、`spring-support-swagger-starter`
- 第三方：`org.springframework.boot:spring-boot-health`、`org.springframework.boot:spring-boot-starter-web`、`org.springframework.boot:spring-boot-starter-validation`、`com.github.ben-manes.caffeine:caffeine`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
