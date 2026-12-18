# spring-api-support-common-ai-starter · 配置项

> 从 `@ConfigurationProperties` 自动抽取（2026-12-18）。无该注解时本模块没有可绑定配置，行为由代码常量或上游 starter 决定。

## `plugin.ai.chat`（AiChatProperties，spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/chat/AiChatProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| （无简单字段） | - | - |

```yaml
plugin.ai.chat:
```

## `plugin.ai.generate`（AiProperties，spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/core/AiProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `image` | `Image` | `new Image()` |
| `video` | `Video` | `new Video()` |
| `provider` | `String` | `"openai"` |
| `apiKey` | `String` | — |
| `baseUrl` | `String` | — |
| `model` | `String` | `"dall-e-3"` |
| `width` | `int` | `1024` |
| `height` | `int` | `1024` |
| `provider` | `String` | `"openai"` |
| `apiKey` | `String` | — |
| `baseUrl` | `String` | — |
| `model` | `String` | `"sora"` |
| `duration` | `Integer` | `5` |

```yaml
plugin.ai.generate:
  image: new Image()
  video: new Video()
  provider: "openai"
  apiKey: <<值>>
  baseUrl: <<值>>
  model: "dall-e-3"
  width: 1024
  height: 1024
  provider: "openai"
  apiKey: <<值>>
  baseUrl: <<值>>
  model: "sora"
```

## `plugin.ai.default-model`（DefaultModelProperties，spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/configuration/properties/DefaultModelProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `chat` | `String` | — |
| `titleSummary` | `String` | — |
| `visualAssistant` | `String` | — |
| `historyCompression` | `String` | — |
| `historyCompressionPrompt` | `String` | — |
| `translation` | `String` | — |
| `translationPrompt` | `String` | — |
| `plateDetect` | `String` | — |
| `plateRecognize` | `String` | — |
| `feature` | `String` | — |
| `ragEmbedding` | `String` | — |
| `rerank` | `String` | — |
| `imageQuality` | `String` | — |
| `textToVideo` | `String` | — |
| `textToImage` | `String` | — |
| `imageEnhance` | `String` | — |
| `ocrDetect` | `String` | — |
| `ocrRecognize` | `String` | — |
| `ocrDirection` | `String` | — |
| `ocrSuperResolution` | `String` | — |
| `layout` | `String` | — |
| `faceDetect` | `String` | — |
| `faceRecognize` | `String` | — |
| `liveness` | `String` | — |
| `eyeDetect` | `String` | — |
| `smileDetect` | `String` | — |
| `imageClassify` | `String` | — |
| `imageDetect` | `String` | — |
| `imageSegment` | `String` | — |
| `imageCaptioning` | `String` | — |
| `depth` | `String` | — |
| `faceQuality` | `String` | — |
| `pedestrian` | `String` | — |

```yaml
plugin.ai.default-model:
  chat: <<值>>
  titleSummary: <<值>>
  visualAssistant: <<值>>
  historyCompression: <<值>>
  historyCompressionPrompt: <<值>>
  translation: <<值>>
  translationPrompt: <<值>>
  plateDetect: <<值>>
  plateRecognize: <<值>>
  feature: <<值>>
  ragEmbedding: <<值>>
  rerank: <<值>>
```

## `plugin.ai.npm`（NpmPluginProperties，spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/npm/NpmPluginProperties.java）

| 字段 | 类型 | 默认值 |
| --- | --- | --- |
| `enabled` | `boolean` | `true` |
| `nodePath` | `String` | `""` |
| `npmPath` | `String` | `""` |
| `installDir` | `String` | `""` |
| `npmRegistry` | `String` | `""` |
| `hostIdleSeconds` | `long` | `300` |
| `callTimeoutSeconds` | `long` | `60` |
| `installTimeoutSeconds` | `long` | `300` |

```yaml
plugin.ai.npm:
  enabled: true
  nodePath: ""
  npmPath: ""
  installDir: ""
  npmRegistry: ""
  hostIdleSeconds: 300
  callTimeoutSeconds: 60
  installTimeoutSeconds: 300
```
