# spring-api-support-common-server-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `monitor.acme`（AcmeProperties，spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/acme/config/AcmeProperties.java）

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

## `plugin.monitor.agent`（AgentDeployProperties，spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/AgentDeployProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `port` | `int` | `DEFAULT_PORT` |
| `token` | `String` | `""` |
| `requestTimeoutSeconds` | `int` | `8` |

```yaml
plugin.monitor.agent:
  port: DEFAULT_PORT
  token: ""
  requestTimeoutSeconds: 8
```

## `plugin.monitor.ssh`（MonitorSshProperties，spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/MonitorSshProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `connectTimeoutSeconds` | `int` | `15` |
| `sessionTimeoutSeconds` | `int` | `30` |
| `execTimeoutSeconds` | `int` | `60` |

```yaml
plugin.monitor.ssh:
  connectTimeoutSeconds: 15
  sessionTimeoutSeconds: 30
  execTimeoutSeconds: 60
```

## `plugin.server.support.serial`（SerialProperties，spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/SerialProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `enabled` | `boolean` | `true` |
| `baudRate` | `int` | `115200` |
| `dataBits` | `int` | `8` |
| `stopBits` | `int` | `1` |
| `parity` | `int` | `0` |
| `flowControl` | `int` | `0` |
| `readTimeout` | `int` | `1000` |
| `writeTimeout` | `int` | `0` |
| `exclusive` | `boolean` | `true` |
| `devicePathPrefix` | `String` | `"/dev/"` |

```yaml
plugin.server.support.serial:
  enabled: true
  baudRate: 115200
  dataBits: 8
  stopBits: 1
  parity: 0
  flowControl: 0
  readTimeout: 1000
  writeTimeout: 0
  exclusive: true
  devicePathPrefix: "/dev/"
```

## `plugin.server.support`（ServerProperties，spring-api-support-common-parent/spring-api-support-common-server-starter/src/main/java/com/chua/starter/server/support/config/ServerProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `enabled` | `boolean` | `true` |
| `guacd` | `Guacd` | `new Guacd()` |
| `credentialKey` | `String` | `"server-support-default-credential-key"` |
| `sessionIdleMinutes` | `int` | `30` |
| `execConcurrency` | `int` | `16` |
| `telnet` | `Telnet` | `new Telnet()` |
| `port` | `int` | `23` |
| `timeout` | `int` | `8000` |
| `host` | `String` | `"127.0.0.1"` |
| `port` | `int` | `4822` |
| `clientHost` | `String` | `"127.0.0.1:8082"` |
| `drivePath` | `String` | `"/opt/spring-support/drive"` |
| `recordingPath` | `String` | `"/opt/spring-support/recordings"` |

```yaml
plugin.server.support:
  enabled: true
  guacd: new Guacd()
  credentialKey: "server-support-default-credential-key"
  sessionIdleMinutes: 30
  execConcurrency: 16
  telnet: new Telnet()
  port: 23
  timeout: 8000
  host: "127.0.0.1"
  port: 4822
  clientHost: "127.0.0.1:8082"
  drivePath: "/opt/spring-support/drive"
```
