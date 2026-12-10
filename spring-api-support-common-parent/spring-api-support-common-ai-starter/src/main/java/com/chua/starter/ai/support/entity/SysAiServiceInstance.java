package com.chua.starter.ai.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 服务实例实体，记录服务实例的端口、**端点级开关**和用量记录配置。
 *
 * <p>开关粒度是一个接口一个开关（不是协议族）：同一实例可以只开 Chat、关掉 Responses，
 * 或保留对话但关掉模型清单与价格这类「辅助接口」。默认全开，关掉后该路径返回 404
 * {@code endpoint_disabled}，不会误把「已关闭」当成「不存在」以外的状态（避免客户端反复重试）。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Data
@TableName("sys_ai_service_instance")
public class SysAiServiceInstance {
    @TableId(type = IdType.INPUT)
    private String instanceId;
    private String instanceName;
    private Integer port;
    private Integer enabled;

    /**
     * OpenAI Chat Completions 端点开关（{@code /v1/chat/completions}）
     */
    @TableField("chat_enabled")
    private Integer chatEnabled;

    /**
     * OpenAI Responses 端点开关（{@code /v1/responses}、{@code /responses}，含 WebSocket 升级）
     */
    @TableField("responses_enabled")
    private Integer responsesEnabled;

    /**
     * Anthropic Messages 端点开关（{@code /v1/messages} 与 {@code /v1/messages/count_tokens}）
     */
    @TableField("claude_enabled")
    private Integer claudeEnabled;

    /**
     * System One 决策端点开关（{@code /v1/systemone}）
     */
    @TableField("systemone_enabled")
    private Integer systemoneEnabled;

    /**
     * Gemini 生成端点开关（{@code /v1beta/models/{model}:generateContent} 及其流式/计数变体）
     */
    private Integer geminiEnabled;

    /**
     * 模型清单端点开关（{@code /v1/models}、{@code /v1/models/**}、{@code GET /v1beta/models}）
     */
    @TableField("models_enabled")
    private Integer modelsEnabled;

    /**
     * 价格端点开关（{@code /v1/pricing}）
     */
    @TableField("pricing_enabled")
    private Integer pricingEnabled;

    private Integer recordUsage;
    private String userId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
