# spring-api-support-common-device-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `plugin.device.timeseries`（DeviceTimeSeriesProperties，spring-api-support-common-parent/spring-api-support-common-device-starter/src/main/java/com/chua/starter/device/support/timeseries/DeviceTimeSeriesProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `engine` | `String` | `"bean"` |
| `retentionDays` | `int` | `30` |
| `table` | `String` | `"device_series_point"` |
| `url` | `String` | — |
| `database` | `String` | `"device"` |
| `username` | `String` | — |
| `password` | `String` | — |
| `measurement` | `String` | `"device_series"` |
| `keyPrefix` | `String` | `"device:series"` |
| `maxPointsPerSeries` | `int` | `100000` |
| `writeBatchSize` | `int` | `200` |
| `httpTimeoutSeconds` | `int` | `10` |

```yaml
plugin.device.timeseries:
  engine: "bean"
  retentionDays: 30
  table: "device_series_point"
  url: <<值>>
  database: "device"
  username: <<值>>
  password: <<值>>
  measurement: "device_series"
  keyPrefix: "device:series"
  maxPointsPerSeries: 100000
  writeBatchSize: 200
  httpTimeoutSeconds: 10
```
