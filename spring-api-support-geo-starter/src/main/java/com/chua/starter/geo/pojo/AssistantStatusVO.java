package com.chua.starter.geo.pojo;

/**
 * AI 助手运行状态
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的状态响应，字段名与前端
 * {@code AssistantHealth}（apps/vue-support-geo-starter/src/api/assistant.ts:11）一致；
 * 嵌套的 {@code knowledge} 由 {@link KnowledgeVO} 表达。</p>
 *
 * @param status     运行状态，当前固定为 ok
 * @param mode       运行模式，Web 版固定为 web
 * @param configured 是否已配置外部 LLM，Web 版固定为 false
 * @param model      当前使用的模型标识，未配置时为 none
 * @param knowledge  知识库信息
 *
 * @since 1.0.0
 * @author CH
 */
public record AssistantStatusVO(
        String status,
        String mode,
        boolean configured,
        String model,
        KnowledgeVO knowledge
) {

    /**
     * 知识库信息
     *
     * <p>对应原 {@code Map.of("version", "", "articleCount", 0)} 嵌套结构。</p>
     *
     * @param version      知识库版本号，未加载时为空字符串
     * @param articleCount 知识库文章数量，未加载时为 0
     */
    public record KnowledgeVO(
            String version,
            int articleCount
    ) {
    }
}
