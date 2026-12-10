package com.chua.starter.ai.support.service.protocol;

import com.chua.starter.ai.support.entity.SysAiServiceInstance;

/**
 * Anthropic Messages 协议过滤器。
 *
 * <p>承载 {@code /v1/messages}、{@code /v1/messages/count_tokens}，以及 Claude Code 的
 * 网关模型发现 {@code /v1/models}。开关拆成三个：{@code claude_enabled} 管对话与计数，
 * {@code models_enabled} 管模型清单——关掉清单后 Claude Code 仍可用 {@code --model} 直连。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class ClaudeMessagesFilter extends AbstractServiceInstanceFilter {

    /**
     * 创建 Anthropic Messages 过滤器。
     *
     * @param gateway  协议网关，不能为 null
     * @param instance 服务实例配置，不能为 null
     */
    public ClaudeMessagesFilter(ServiceInstanceGateway gateway, SysAiServiceInstance instance) {
        super(gateway, instance);
        route("/v1/messages/count_tokens",
                gated(SysAiServiceInstance::getClaudeEnabled,
                        (req, resp) -> gateway.handleCcCountTokens(instance, req, resp)));
        route("/v1/messages",
                gated(SysAiServiceInstance::getClaudeEnabled,
                        (req, resp) -> gateway.handleCcMessages(instance, req, resp)));
        // Claude Code 的网关模型发现走 /v1/models（anthropic-version 头），
        // 所以纯 CC 实例也必须能回答；与 OpenAI 过滤器共用 models 开关。
        route("/v1/models",
                gated(SysAiServiceInstance::getModelsEnabled,
                        (req, resp) -> gateway.handleOpenAiModels(instance, req, resp)));
        route("/v1/models/**",
                gated(SysAiServiceInstance::getModelsEnabled,
                        (req, resp) -> gateway.handleOpenAiModels(instance, req, resp)));
    }

    /**
     * 实例启用即生效；端点开关在请求时判定。
     *
     * @return true 表示实例已启用
     */
    @Override
    public boolean isEnabled() {
        return super.isEnabled();
    }
}
