# spring-api-support-common-system-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `plugin.edu-auth.datasource`（EduAuthDataSourceConfiguration，spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/configuration/EduAuthDataSourceConfiguration.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `url` | `String` | — |
| `username` | `String` | — |
| `password` | `String` | — |
| `driverClassName` | `String` | — |

```yaml
plugin.edu-auth.datasource:
  url: <<值>>
  username: <<值>>
  password: <<值>>
  driverClassName: <<值>>
```

## `plugin.system.verify-code.delivery`（VerifyCodeDeliveryProperties，spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/properties/VerifyCodeDeliveryProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| （无简单字段） | - | - |

```yaml
plugin.system.verify-code.delivery:
```

## `plugin.system.verify-code`（VerifyCodeProperties，spring-api-support-common-parent/spring-api-support-common-system-starter/src/main/java/com/chua/starter/system/properties/VerifyCodeProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| （无简单字段） | - | - |

```yaml
plugin.system.verify-code:
```
