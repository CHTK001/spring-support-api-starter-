package com.chua.starter.geo.pojo;

import java.util.List;

/**
 * AI 助手流式聊天请求
 *
 * <p>替代原先 {@code @RequestBody Map<String, Object>}。对应前端
 * {@code streamAssistantChat}（apps/vue-support-geo-starter/src/api/assistant.ts:33）
 * 发送的 {@code { messages: [{role, content}], diagnosticContext: null }}。</p>
 *
 * @param messages          对话消息列表，按时间顺序排列，控制器只读取最后一条的 content；
 *                          可为 null 或空列表，此时按空用户消息处理
 * @param diagnosticContext 前端附带的诊断上下文，当前控制器未使用，可为 null
 *
 * @since 1.0.0
 * @author CH
 */
public record AssistantChatRequest(
        List<ChatMessage> messages,
        Object diagnosticContext
) {

    /**
     * 单条对话消息
     *
     * @param role    角色，如 user / assistant
     * @param content 消息正文
     */
    public record ChatMessage(
            String role,
            String content
    ) {
    }
}
