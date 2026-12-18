# spring-api-support-geo-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `geo`（GeoProperties，spring-api-support-geo-starter/src/main/java/com/chua/starter/geo/config/GeoProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `tile` | `TileCfg` | `new TileCfg()` |
| `export` | `ExportCfg` | `new ExportCfg()` |
| `proxy` | `ProxyCfg` | `new ProxyCfg()` |
| `tiandituToken` | `String` | — |
| `allowInvalidCerts` | `boolean` | — |
| `size` | `int` | `256` |
| `maxConcurrency` | `int` | `50` |
| `retryTimes` | `int` | `2` |
| `timeoutSeconds` | `int` | `15` |
| `delayMs` | `int` | `20` |
| `cacheEnabled` | `boolean` | `true` |
| `cacheMaxSizeMb` | `int` | `2048` |
| `defaultZoom` | `int` | `15` |
| `compression` | `String` | `"lzw"` |
| `buildPyramid` | `boolean` | `true` |
| `generateSidecars` | `boolean` | `true` |
| `enabled` | `boolean` | `false` |
| `url` | `String` | `""` |

```yaml
geo:
  tile: new TileCfg()
  export: new ExportCfg()
  proxy: new ProxyCfg()
  tiandituToken: <<值>>
  allowInvalidCerts: <<值>>
  size: 256
  maxConcurrency: 50
  retryTimes: 2
  timeoutSeconds: 15
  delayMs: 20
  cacheEnabled: true
  cacheMaxSizeMb: 2048
```
