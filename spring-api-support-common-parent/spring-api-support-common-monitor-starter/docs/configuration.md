# spring-api-support-common-monitor-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `plugin.monitor.client`（MonitorClientProperties，spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/core/client/MonitorClientProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `serverUrl` | `String` | — |
| `agentKey` | `String` | — |
| `pushIntervalSeconds` | `int` | `15` |
| `heartbeatIntervalSeconds` | `int` | `30` |
| `probePath` | `String` | `"/ms/monitor/agent/status"` |
| `reprobeIntervalSeconds` | `int` | `300` |
| `connectTimeoutMs` | `int` | `3000` |
| `readTimeoutMs` | `int` | `5000` |

```yaml
plugin.monitor.client:
  serverUrl: <<值>>
  agentKey: <<值>>
  pushIntervalSeconds: 15
  heartbeatIntervalSeconds: 30
  probePath: "/ms/monitor/agent/status"
  reprobeIntervalSeconds: 300
  connectTimeoutMs: 3000
  readTimeoutMs: 5000
```

## `plugin.monitor.influx`（MonitorInfluxProperties，spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorInfluxProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `enabled` | `boolean` | `false` |
| `url` | `String` | `"http://127.0.0.1:8086"` |
| `database` | `String` | `"monitor"` |

```yaml
plugin.monitor.influx:
  enabled: false
  url: "http://127.0.0.1:8086"
  database: "monitor"
```

## `plugin.monitor.timeseries`（MonitorTimeseriesProperties，spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/MonitorTimeseriesProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `engine` | `String` | `"influxdb"` |
| `url` | `String` | `"http://127.0.0.1:8086"` |
| `database` | `String` | `"monitor"` |

```yaml
plugin.monitor.timeseries:
  engine: "influxdb"
  url: "http://127.0.0.1:8086"
  database: "monitor"
```

## `plugin.monitor.tshark`（TsharkInstallProperties，spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/TsharkInstallProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `bin` | `String` | `""` |
| `autoInstall` | `boolean` | `true` |
| `installDir` | `String` | `""` |
| `packageUrl` | `String` | `""` |
| `packageUrlWindows` | `String` | `""` |
| `packageUrlLinux` | `String` | `""` |
| `packagePath` | `String` | `""` |
| `packagePathWindows` | `String` | `""` |
| `packagePathLinux` | `String` | `""` |
| `timeoutSeconds` | `int` | `600` |
| `tlsKeylogFile` | `String` | `""` |
| `jsonRestore` | `boolean` | `true` |

```yaml
plugin.monitor.tshark:
  bin: ""
  autoInstall: true
  installDir: ""
  packageUrl: ""
  packageUrlWindows: ""
  packageUrlLinux: ""
  packagePath: ""
  packagePathWindows: ""
  packagePathLinux: ""
  timeoutSeconds: 600
  tlsKeylogFile: ""
  jsonRestore: true
```

## `plugin.monitor.tshark.retention`（TsharkRetentionProperties，spring-api-support-common-parent/spring-api-support-common-monitor-starter/src/main/java/com/chua/starter/monitor/support/config/TsharkRetentionProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `days` | `int` | `7` |
| `sizeMb` | `int` | `512` |
| `enabled` | `boolean` | `true` |

```yaml
plugin.monitor.tshark.retention:
  days: 7
  sizeMb: 512
  enabled: true
```
