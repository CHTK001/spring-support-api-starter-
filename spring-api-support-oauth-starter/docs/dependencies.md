# spring-api-support-oauth-starter · 依赖关系

> 由 `pom.xml` 的 `<dependencies>` 自动抽取（2026-12-18）。内部 = 同仓模块；外部基础 = 其它两仓的 starter；第三方按 groupId 归并。

```mermaid
graph LR
  CUR["spring-api-support-oauth"]
  UP0["common-system"] --> CUR
  UP1["common-account"] --> CUR
  UP2["common-service"] --> CUR
  CUR --> DOWN0["spring-api-support-monitor"]
  CUR --> DOWN1["spring-api-support-system"]
```

## 上游（本模块直接依赖）

| 坐标 | scope | optional |
| --- | --- | --- |
| `com.chua:spring-api-support-common-system-starter` | compile |  |
| `com.chua:spring-api-support-common-account-starter` | compile |  |
| `com.chua:spring-support-mybatis-starter` | compile |  |
| `com.chua:spring-support-swagger-starter` | compile |  |
| `com.chua:spring-api-support-common-service-starter` | compile |  |
| `com.chua:spring-support-datasource-starter` | compile |  |
| `com.chua:utils-support-mysql-starter` | compile |  |
| `org.springframework.boot:spring-boot-starter-web` | compile |  |
| `com.mysql:mysql-connector-j` | runtime |  |
| `me.zhyd.oauth:JustAuth` | compile |  |
| `com.alibaba.fastjson2:fastjson2` | compile |  |
| `io.jsonwebtoken:jjwt-api` | compile |  |
| `io.jsonwebtoken:jjwt-impl` | runtime |  |
| `io.jsonwebtoken:jjwt-jackson` | runtime |  |
| `com.chua:utils-support-network-starter` | compile |  |
| `com.chua:utils-support-kcp-starter` | compile |  |
| `org.springframework.boot:spring-boot-starter-actuator` | compile |  |
| `org.springframework.boot:spring-boot-health` | compile |  |

## 下游（同仓反向依赖本模块）

- `spring-api-support-monitor-starter`
- `spring-api-support-system-starter`

## 归类

- 同仓内部：`spring-api-support-common-system-starter`、`spring-api-support-common-account-starter`、`spring-api-support-common-service-starter`
- 外部基础 starter：`spring-support-mybatis-starter`、`spring-support-swagger-starter`、`spring-support-datasource-starter`、`utils-support-mysql-starter`、`utils-support-network-starter`、`utils-support-kcp-starter`
- 第三方：`org.springframework.boot:spring-boot-starter-web`、`com.mysql:mysql-connector-j`、`me.zhyd.oauth:JustAuth`、`com.alibaba.fastjson2:fastjson2`、`io.jsonwebtoken:jjwt-api`、`io.jsonwebtoken:jjwt-impl`、`io.jsonwebtoken:jjwt-jackson`、`org.springframework.boot:spring-boot-starter-actuator`、`org.springframework.boot:spring-boot-health`

> 依赖方向铁律：只能向下依赖（`spring-api-support-*` → `spring-support-*` → `utils-support-*`）；跨仓不得反向。改动依赖后请重跑生成器。
