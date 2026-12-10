package com.chua.starter.ai.support.service.protocol;

import com.chua.starter.ai.support.entity.SysAiServiceInstance;

/**
 * OpenAI Chat Completions 协议过滤器。
 *
 * <p>承载 {@code /v1/chat/completions}、{@code /v1/models} 与 {@code /v1/pricing}；
 * {@code /v1/models} 同时服务 OpenAI 客户端与 Claude Code 的网关模型发现
 * （按 {@code anthropic-version} 请求头切换响应结构）。</p>
 *
 * <p>三个路径各有独立开关，而且都按**请求时的最新配置**判定：
 * 改库后无需重启实例即可生效。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class OpenAiChatCompletionsFilter extends AbstractServiceInstanceFilter {

    /**
     * 创建 OpenAI Chat Completions 过滤器。
     *
     * @param gateway  协议网关，不能为 null
     * @param instance 服务实例配置，不能为 null
     */
    public OpenAiChatCompletionsFilter(ServiceInstanceGateway gateway, SysAiServiceInstance instance) {
        super(gateway, instance);
        route("/v1/chat/completions",
                gated(SysAiServiceInstance::getChatEnabled, (req, resp) -> gateway.handleOpenAiChat(instance, req, resp)));
        route("/v1/models",
                gated(SysAiServiceInstance::getModelsEnabled, (req, resp) -> gateway.handleOpenAiModels(instance, req, resp)));
        route("/v1/models/**",
                gated(SysAiServiceInstance::getModelsEnabled, (req, resp) -> gateway.handleOpenAiModels(instance, req, resp)));
        route("/v1/pricing",
                gated(SysAiServiceInstance::getPricingEnabled, (req, resp) -> gateway.handlePricing(instance, req, resp)));
    }
}
