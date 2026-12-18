# spring-api-support-common-ai-starter · 架构与使用流程

> 由源码与 pom 自动抽取（2026-12-18 快照）：Java 984 个文件；打包方式 `jar`。生成器 `ops/gen-module-arch-docs.mjs`，重跑即可刷新。

## 1. 分层与文件分布

```mermaid
graph TD
  L_Controller["Controller · 142"]
  L_Service["Service · 123"]
  L_ServiceImpl["ServiceImpl · 45"]
  L_Mapper["Mapper · 82"]
  L_Entity["Entity · 55"]
  L_VO["VO · 13"]
  L_Configuration["Configuration · 17"]
  L_AutoConfiguration["AutoConfiguration · 8"]
  L_Filter["Filter · 14"]
  L_Interceptor["Interceptor · 2"]
  L_Endpoint["Endpoint · 4"]
  L_Provider["Provider · 87"]
  L_Client["Client · 10"]
  L_Controller -.-> L_Service
  L_Service -.-> L_ServiceImpl
  L_ServiceImpl -.-> L_Mapper
  L_Mapper -.-> L_Entity
  L_Entity -.-> L_VO
  L_VO -.-> L_Configuration
  L_Configuration -.-> L_AutoConfiguration
  L_AutoConfiguration -.-> L_Filter
  L_Filter -.-> L_Interceptor
  L_Interceptor -.-> L_Endpoint
  L_Endpoint -.-> L_Provider
  L_Provider -.-> L_Client
```

| 层 | 文件数 |
| --- | --- |
| Controller | 142 |
| Service | 123 |
| ServiceImpl | 45 |
| Mapper | 82 |
| Entity | 55 |
| VO | 13 |
| Configuration | 17 |
| AutoConfiguration | 8 |
| Filter | 14 |
| Interceptor | 2 |
| Endpoint | 4 |
| Provider | 87 |
| Client | 10 |

## 2. 包结构（Top 12）

```mermaid
graph LR
  P_com_chua_starter_ai_support["com.chua.starter.ai.support · 979"]
  P_com_chua_starter_aiactuator["com.chua.starter.aiactuator · 5"]
```

## 3. 入口与使用流程


| 控制器 | 基础路径 | 路由数 | 文件 |
| --- | --- | --- | --- |
| AccountChannelCatalogController | `/api` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/AccountChannelCatalogController.java |
| AccountChannelConnectionController | `/api` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/AccountChannelConnectionController.java |
| AccountChannelManagementController | `/api` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/AccountChannelManagementController.java |
| AccountChannelModelController | `/api` | 6 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/AccountChannelModelController.java |
| AccountChannelModelDirectoryController | `/api` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/AccountChannelModelDirectoryController.java |
| AccountChannelModelImportController | `/api` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/AccountChannelModelImportController.java |
| AccountChannelSyncController | `/api` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/AccountChannelSyncController.java |
| ApiChannelAuthController | `/api/channels` | 33 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/ApiChannelAuthController.java |
| ChannelConfigImportController | `/api/providers/import` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/ChannelConfigImportController.java |
| ChatChannelController | `/api/channels` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/ChatChannelController.java |
| ImageChannelController | `/api/channels` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/ImageChannelController.java |
| Model3DChannelController | `/api/channels` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/Model3DChannelController.java |
| VideoChannelController | `/api/channels` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/channel/web/VideoChannelController.java |
| AgentConfigController | `/v2/agent-config` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AgentConfigController.java |
| AIChatController | `/` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AIChatController.java |
| AiCommandController | `/v2` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiCommandController.java |
| AiManufacturerController | `/v2/manufacturer` | 10 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiManufacturerController.java |
| AiManufacturerKeyController | `/v2/manufacturer-key` | 6 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiManufacturerKeyController.java |
| AiModelCatalogController | `/v2/ai/models` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiModelCatalogController.java |
| AiModelPresetController | `/v2/models` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiModelPresetController.java |
| AiOpenaiController | `/v2` | 9 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiOpenaiController.java |
| AiOpenaiExtendedController | `/v2` | 15 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiOpenaiExtendedController.java |
| AiPipelineController | `/v2/ai/pipelines` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiPipelineController.java |
| AiPluginController | `/v2/plugins` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiPluginController.java |
| AiProtocolController | `/v2` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiProtocolController.java |
| AiRagSettingController | `/v2/rag` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiRagSettingController.java |
| AiSessionCapabilityController | `/v2/sessions/{id}` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiSessionCapabilityController.java |
| AiSessionController | `/v2/sessions` | 34 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiSessionController.java |
| AiSessionEventController | `/v2/events` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiSessionEventController.java |
| AiSessionManagementController | `/v2/session-management` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiSessionManagementController.java |
| AiWorkspaceDirectoryController | `/v2/workspace` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiWorkspaceDirectoryController.java |
| AiWorkspaceFileController | `/v2/sessions` | 9 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AiWorkspaceFileController.java |
| AuthLoginCompatController | `/v2/auth` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/AuthLoginCompatController.java |
| BotSimulateController | `/v2/connectors/simulate` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/BotSimulateController.java |
| CharacterAvatarController | `/v2/characters` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/CharacterAvatarController.java |
| ChatCapabilityController | `/v2/chat` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ChatCapabilityController.java |
| ChatSendController | `/v2/chat` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ChatSendController.java |
| ChatStreamController | `/v2/chat` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ChatStreamController.java |
| ChatStreamStatusController | `/v2/chat` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ChatStreamStatusController.java |
| ColorizeController | `/v2/ai/colorize` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ColorizeController.java |
| CommandGeneratorController | `/` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/CommandGeneratorController.java |
| ConnectorController | `/v2/connectors` | 11 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ConnectorController.java |
| DecisionProviderController | `/v2/decision-providers` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/DecisionProviderController.java |
| DetectController | `/v2/detect` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/DetectController.java |
| FaceConfigController | `/v2/face/config` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/FaceConfigController.java |
| FaceController | `/v2/face` | 27 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/FaceController.java |
| FaceRuntimeConfigController | `/` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/FaceRuntimeConfigController.java |
| GenerateConfigController | `/v2/generate/config` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/GenerateConfigController.java |
| GenerateController | `/v2/ai/generate` | 9 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/GenerateController.java |
| GenerateMediaController | `/v2/ai/generate/tasks` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/GenerateMediaController.java |
| GlobalModelController | `/v2/global-model` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/GlobalModelController.java |
| HealthController | `/v2/health` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/HealthController.java |
| ImageRecognitionConfigController | `/v2/image-recognition/config` | 0 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ImageRecognitionConfigController.java |
| ImageRecognitionController | `/v2/image-recognition` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ImageRecognitionController.java |
| ImageSearchController | `/v2/image-search` | 7 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ImageSearchController.java |
| InputOptimizeController | `/v2/input` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/InputOptimizeController.java |
| KnowledgeGraphController | `/v2/rag/graph` | 16 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/KnowledgeGraphController.java |
| LayoutConfigController | `/v2/layout/config` | 0 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/LayoutConfigController.java |
| LayoutController | `/v2/layout` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/LayoutController.java |
| OcrConfigController | `/v2/ocr/config` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/OcrConfigController.java |
| OcrController | `/v2/ocr` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/OcrController.java |
| OnnxModelParamController | `/v2/onnx/model-params` | 7 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/OnnxModelParamController.java |
| OwnerAccountController | `/v2/user` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/OwnerAccountController.java |
| PaperController | `/v2/paper` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/PaperController.java |
| PlatformKeyController | `/v2/platform-keys` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/PlatformKeyController.java |
| PluginsController | `/v2/plugins` | 9 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/PluginsController.java |
| RagController | `/v2/rag` | 15 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/RagController.java |
| RagStatusController | `/v2/rag` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/RagStatusController.java |
| ReidController | `/v2/reid` | 14 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ReidController.java |
| RemoteWorkspaceController | `/v2/remote-workspace` | 9 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/RemoteWorkspaceController.java |
| ServiceApiController | `/` | 11 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/ServiceApiController.java |
| AiAlertController | `/v2/alerts` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiAlertController.java |
| AiAppKeyController | `/v2/app-keys` | 15 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiAppKeyController.java |
| AiChannelHealthController | `/v2/channels` | 11 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiChannelHealthController.java |
| AiGlobalSettingController | `/v2/global-settings` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiGlobalSettingController.java |
| AiGroupController | `/v2/groups` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiGroupController.java |
| AiMcpConfigController | `/v2/mcp-config` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiMcpConfigController.java |
| AiModelController | `/v2/models` | 7 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiModelController.java |
| AiPluginConfigController | `/v2/plugins-config` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiPluginConfigController.java |
| AiProviderController | `/v2/providers` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiProviderController.java |
| AiRoleConfigController | `/v2/roles-config` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiRoleConfigController.java |
| AiRoleController | `/v2/roles` | 7 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiRoleController.java |
| AiRoleGroupController | `/v2/role-groups` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiRoleGroupController.java |
| AiRolePromptController | `/v2` | 7 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiRolePromptController.java |
| AiServiceStatusController | `/v2/services` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiServiceStatusController.java |
| AiSkillCatalogController | `/v2/ai/skills` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiSkillCatalogController.java |
| AiSkillsConfigController | `/v2/skills-config` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiSkillsConfigController.java |
| AiUsageController | `/v2/usage` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/AiUsageController.java |
| CharacterCatalogController | `/v2/roles/catalog` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/CharacterCatalogController.java |
| GlobalSettingDefinitionController | `/v2/global-setting-definitions` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/settings/GlobalSettingDefinitionController.java |
| SkillCatalogController | `/v2/skills/catalog` | 8 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/SkillCatalogController.java |
| SysAiSessionController | `/v2/sessions` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/SysAiSessionController.java |
| SysAiSessionGroupController | `/v2/session-groups` | 6 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/SysAiSessionGroupController.java |
| SysAiSessionTraceController | `/v2/sessions` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/SysAiSessionTraceController.java |
| TavernChatController | `/v2/tavern` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/TavernChatController.java |
| TavernController | `/v2/tavern` | 9 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/TavernController.java |
| UsageConfigController | `/v2/usage/config` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/UsageConfigController.java |
| UsageController | `/v2/usage` | 21 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/UsageController.java |
| UserAuthController | `/v2/user` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/UserAuthController.java |
| V2SkillController | `/v2/skills` | 15 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/V2SkillController.java |
| WorldSimChatController | `/v2/world-sim` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/WorldSimChatController.java |
| WorldSimController | `/v2/world-sim` | 25 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/controller/WorldSimController.java |
| AgentBrowserController | `/api/browser` | 17 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/AgentBrowserController.java |
| ApiAgentApprovalController | `/api/agents/approvals` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAgentApprovalController.java |
| ApiAgentController | `/api` | 32 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAgentController.java |
| ApiAgentEngineController | `/api/agents/engine` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAgentEngineController.java |
| ApiAgentManageController | `/api/agents/managed` | 16 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAgentManageController.java |
| ApiAgentPackageController | `/api/agents/packages` | 9 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAgentPackageController.java |
| ApiAgentRunController | `/api/agents/runs` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAgentRunController.java |
| ApiAgentRuntimeController | `/api/agents/runtime` | 10 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAgentRuntimeController.java |
| ApiAiNewsController | `/api/ai-news` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAiNewsController.java |
| ApiAsrController | `/v2/ai/asr` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAsrController.java |
| ApiAssetController | `/api/assets` | 0 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiAssetController.java |
| ApiChatController | `/api/conversations` | 33 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiChatController.java |
| ApiCompanionController | `/api/companion` | 43 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiCompanionController.java |
| ApiCronController | `/api/cron/jobs` | 11 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiCronController.java |
| ApiExtensionController | `/api/extensions` | 14 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiExtensionController.java |
| ApiFsController | `/api/fs` | 26 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiFsController.java |
| ApiKnowledgeController | `/api/knowledge` | 38 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiKnowledgeController.java |
| ApiMcpCatalogController | `/api/mcp/catalog` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiMcpCatalogController.java |
| ApiMcpController | `/api/mcp` | 15 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiMcpController.java |
| ApiMemoryController | `/api/memories` | 12 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiMemoryController.java |
| ApiModelMetricsController | `/api` | 14 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiModelMetricsController.java |
| ApiPresetController | `/api/presets` | 8 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiPresetController.java |
| ApiPresetTagController | `/api/preset-tags` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiPresetTagController.java |
| ApiProviderController | `/api` | 29 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiProviderController.java |
| ApiSessionSubAgentController | `/api/sessions` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiSessionSubAgentController.java |
| ApiSettingCompatController | `/v2/setting` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiSettingCompatController.java |
| ApiSettingController | `/v2/setting` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiSettingController.java |
| ApiSkillController | `/api/skills` | 31 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiSkillController.java |
| ApiSystemController | `/api` | 17 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiSystemController.java |
| ApiTtsController | `/api/tts` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ApiTtsController.java |
| AuthController | `/` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/AuthController.java |
| ProviderReceiverCandidateController | `/api/providers/credit` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/ProviderReceiverCandidateController.java |
| SettingsController | `/v2/settings` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/api/SettingsController.java |
| AiApiExceptionAdvice | `/` | 0 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/common/AiApiExceptionAdvice.java |
| GlobalApiExceptionHandler | `/` | 0 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/manage/common/GlobalApiExceptionHandler.java |
| NpmPluginController | `/v2/plugins/npm` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/npm/NpmPluginController.java |
| AiBotBindingController | `/v2/ai/bot-binding` | 27 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/toolmetrics/AiBotBindingController.java |
| AiGatewayController | `/v2/ai/gateway` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/toolmetrics/AiGatewayController.java |
| ToolMetricsController | `/v2/tool-usage` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/toolmetrics/ToolMetricsController.java |
| AiGitController | `/v2/sessions/{id}/git` | 13 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/java/com/chua/starter/ai/support/workspace/git/AiGitController.java |

**自动配置登记**（`META-INF/spring/...AutoConfiguration.imports`）：

- `com.chua.starter.ai.support.configuration.core.AiConfiguration`
- `com.chua.starter.ai.support.configuration.security.AiGatewaySecurityAutoConfiguration`
- `com.chua.starter.ai.support.configuration.generate.AiGenerateAutoConfiguration`
- `com.chua.starter.ai.support.configuration.protocol.AiProtocolServerConfiguration`
- `com.chua.starter.ai.support.configuration.usage.UsageAutoConfiguration`
- `com.chua.starter.ai.support.configuration.cache.AiCacheAutoConfiguration`
- `com.chua.starter.ai.support.configuration.limit.ProviderLimitAutoConfiguration`
- `com.chua.starter.aiactuator.AiActuatorAutoConfiguration`
- `com.chua.starter.ai.support.channel.cache.AccountChannelCacheConfiguration`
- `com.chua.starter.ai.support.channel.configuration.AccountChannelAutoConfiguration`

**SPI 索引**（`META-INF/extensions` / `services`）：

| 类型 | 接口 | 条目数 | 文件 |
| --- | --- | --- | --- |
| extensions | `com.chua.common.support.ai.chat.ChatClient` | 4 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.common.support.ai.chat.ChatClient |
| extensions | `com.chua.common.support.ai.image.ImageClient` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.common.support.ai.image.ImageClient |
| extensions | `com.chua.common.support.ai.rag.GlobalSettingProvider` | 28 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.common.support.ai.rag.GlobalSettingProvider |
| extensions | `com.chua.common.support.ai.video.VideoClient` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.common.support.ai.video.VideoClient |
| extensions | `com.chua.common.support.vector.VectorStorageProvider` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.common.support.vector.VectorStorageProvider |
| extensions | `com.chua.deeplearning.support.engine.ModelRegistrar` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.deeplearning.support.engine.ModelRegistrar |
| extensions | `com.chua.starter.ai.support.channel.spi.ChannelConfigImportParser` | 8 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.ai.support.channel.spi.ChannelConfigImportParser |
| extensions | `com.chua.starter.ai.support.channel.spi.ChatChannelProvider` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.ai.support.channel.spi.ChatChannelProvider |
| extensions | `com.chua.starter.ai.support.channel.spi.ImageChannelProvider` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.ai.support.channel.spi.ImageChannelProvider |
| extensions | `com.chua.starter.ai.support.channel.spi.Model3DChannelProvider` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.ai.support.channel.spi.Model3DChannelProvider |
| extensions | `com.chua.starter.ai.support.channel.spi.VideoChannelProvider` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.ai.support.channel.spi.VideoChannelProvider |
| extensions | `com.chua.starter.ai.support.manage.api.market.AgentMarketSourceProvider` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.ai.support.manage.api.market.AgentMarketSourceProvider |
| extensions | `com.chua.starter.ai.support.manage.api.market.SkillMarketSourceProvider` | 7 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.ai.support.manage.api.market.SkillMarketSourceProvider |
| extensions | `com.chua.starter.ai.support.spi.PluginMarketSourceProvider` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.ai.support.spi.PluginMarketSourceProvider |
| extensions | `com.chua.starter.common.support.channel.AccountChannelAuthManager` | 18 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.common.support.channel.AccountChannelAuthManager |
| extensions | `com.chua.starter.common.support.channel.ChannelTaskProvider` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.common.support.channel.ChannelTaskProvider |
| extensions | `com.chua.starter.common.support.channel.ChannelUpstreamAdmin` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.common.support.channel.ChannelUpstreamAdmin |
| extensions | `com.chua.starter.common.support.channel.ChannelUpstreamCodec` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.common.support.channel.ChannelUpstreamCodec |
| extensions | `com.chua.starter.common.support.channel.ChannelUpstreamProvider` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.common.support.channel.ChannelUpstreamProvider |
| extensions | `com.chua.starter.common.support.channel.KeylessChatChannel` | 2 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.common.support.channel.KeylessChatChannel |
| extensions | `com.chua.starter.common.support.channel.KeylessMediaChannel` | 3 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/extensions/com.chua.starter.common.support.channel.KeylessMediaChannel |
| services | `com.chua.starter.ai.support.manage.api.market.SkillMarketSourceProvider` | 7 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/services/com.chua.starter.ai.support.manage.api.market.SkillMarketSourceProvider |
| services | `com.chua.starter.ai.support.market.SkillMarketProvider` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/services/com.chua.starter.ai.support.market.SkillMarketProvider |
| services | `com.chua.starter.ai.support.spi.PluginMarketSourceProvider` | 5 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/services/com.chua.starter.ai.support.spi.PluginMarketSourceProvider |
| services | `com.chua.starter.ai.support.spi.SkillOfflineProvider` | 1 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/services/com.chua.starter.ai.support.spi.SkillOfflineProvider |
| services | `com.chua.starter.datasearch.credit.spi.CreditQueryProvider` | 16 | spring-api-support-common-parent/spring-api-support-common-ai-starter/src/main/resources/META-INF/services/com.chua.starter.datasearch.credit.spi.CreditQueryProvider |

## 4. 使用方式

1. 在消费方 `pom.xml` 引入本模块（部署壳或业务模块，按 R7 归属判断）。
2. 需要开关的能力，按 `docs/configuration.md` 在 `application.yml` 配置 `plugin.*`；无配置项时按默认行为装配。
3. 扩展点：实现 `docs/annotations.md` 列出的 SPI 接口并在 `META-INF/extensions/<接口FQN>` 登记，或按注解约定（`@Spi` / `@Job` / `@AsyncTaskHandler` 等）标注实现。
4. 装配后按上方「入口」处的控制器 / 启动类 / SPI 索引验证；`docs/beans.md` 列出所有 `@Bean`，便于排查条件装配。
