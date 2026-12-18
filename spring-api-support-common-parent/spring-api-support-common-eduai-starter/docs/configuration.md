# spring-api-support-common-eduai-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `plugin.eduai`（EduAiProperties，spring-api-support-common-parent/spring-api-support-common-eduai-starter/src/main/java/com/chua/starter/eduai/configuration/EduAiProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `marking` | `Marking` | `new Marking()` |
| `paper` | `Paper` | `new Paper()` |
| `knowledge` | `Knowledge` | `new Knowledge()` |
| `ai` | `Ai` | `new Ai()` |
| `collect` | `Collect` | `new Collect()` |
| `alert` | `Alert` | `new Alert()` |
| `async` | `boolean` | `true` |
| `timeout` | `int` | `1800` |
| `callTimeout` | `int` | `90` |
| `maxScore` | `int` | `5` |
| `wrongScoreRate` | `double` | `0.6D` |
| `imageDir` | `String` | `"./data/marking"` |
| `resumeLimit` | `int` | `50` |
| `maxConcurrent` | `int` | `1` |
| `gradeConcurrency` | `int` | `4` |
| `preprocess` | `boolean` | `true` |
| `layoutCorrection` | `boolean` | `false` |
| `extractStrategy` | `String` | `"whole"` |
| `submitGraceSeconds` | `int` | `30` |
| `maxTotalScore` | `int` | `100` |
| `defaultQuestionCount` | `int` | `20` |
| `defaultScorePerQuestion` | `int` | `5` |
| `vectorDim` | `int` | `768` |
| `enabled` | `boolean` | `true` |
| `provider` | `String` | — |
| `model` | `String` | — |
| `temperature` | `Double` | `0.3` |
| `retry` | `Retry` | `new Retry()` |
| `times` | `int` | `5` |
| `backoffMillis` | `long` | `1000L` |
| `backoffMultiplier` | `double` | `2.0D` |
| `maxBackoffMillis` | `long` | `20000L` |
| `retryOnTransient` | `boolean` | `true` |
| `defaultCron` | `String` | `"0 */30 * * * ?"` |
| `enabled` | `boolean` | `false` |
| `webhookUrl` | `String` | — |
| `timeoutMillis` | `int` | `5000` |

```yaml
plugin.eduai:
  marking: new Marking()
  paper: new Paper()
  knowledge: new Knowledge()
  ai: new Ai()
  collect: new Collect()
  alert: new Alert()
  async: true
  timeout: 1800
  callTimeout: 90
  maxScore: 5
  wrongScoreRate: 0.6D
  imageDir: "./data/marking"
```
