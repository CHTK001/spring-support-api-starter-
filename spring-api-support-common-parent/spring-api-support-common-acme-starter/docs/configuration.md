# spring-api-support-common-acme-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `monitor.acme`（AcmeProperties，spring-api-support-common-parent/spring-api-support-common-acme-starter/src/main/java/com/chua/starter/acme/support/config/AcmeProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `enabled` | `boolean` | `true` |
| `renewDaysBefore` | `int` | `30` |
| `applyTimeoutMinutes` | `int` | `15` |

```yaml
monitor.acme:
  enabled: true
  renewDaysBefore: 30
  applyTimeoutMinutes: 15
```
