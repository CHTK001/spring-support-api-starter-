package com.chua.starter.ai.support.service.protocol;

import com.chua.common.support.network.server.handler.ServerHandler;
import com.chua.starter.ai.support.entity.SysAiServiceInstance;

/**
 * Gemini 协议过滤器。
 *
 * <p>{@code /v1beta/models} 同时是「模型清单」与「生成」两条路径：GET 是清单，
 * POST {@code :generateContent} 是生成。因此按请求方法拆开关——
 * 清单受 {@code models_enabled}，生成受 {@code gemini_enabled}，
 * 两者都读请求时的最新配置。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class GeminiProtocolFilter extends AbstractServiceInstanceFilter {

    /**
     * 创建 Gemini 协议过滤器。
     *
     * @param gateway  协议网关，不能为 null
     * @param instance 服务实例配置，不能为 null
     */
    public GeminiProtocolFilter(ServiceInstanceGateway gateway, SysAiServiceInstance instance) {
        super(gateway, instance);
        ServerHandler handler = (req, resp) -> gateway.handleGemini(instance, req, resp);
        // 同一路径两种方法两种开关：GET 是清单（models），其余是生成（gemini）
        route("/v1beta/models", (req, resp) -> {
            boolean list = req.getMethod() != null && "GET".equalsIgnoreCase(req.getMethod().name());
            gated(list ? SysAiServiceInstance::getModelsEnabled : SysAiServiceInstance::getGeminiEnabled,
                    handler).handle(req, resp);
        });
        route("/v1beta/models/**",
                gated(SysAiServiceInstance::getGeminiEnabled, handler));
    }
}
