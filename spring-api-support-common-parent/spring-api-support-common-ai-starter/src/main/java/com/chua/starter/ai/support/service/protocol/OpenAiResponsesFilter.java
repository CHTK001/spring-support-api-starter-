package com.chua.starter.ai.support.service.protocol;

import com.chua.common.support.network.server.request.ServerRequest;
import com.chua.common.support.network.server.websocket.WebSocketSession;
import com.chua.common.support.network.server.websocket.WebSocketUpgradeHandler;
import com.chua.common.support.network.server.handler.ServerHandler;
import com.chua.starter.ai.support.entity.SysAiServiceInstance;

/**
 * OpenAI Responses 协议过滤器（HTTP 与 WebSocket 共用）。
 *
 * <p>{@code responses_enabled} 是它自己的开关，与 Chat Completions 互不影响：
 * 可以只开 Chat 而关掉 Responses（Codex 这类客户端会因此拿到 404）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class OpenAiResponsesFilter extends AbstractServiceInstanceFilter implements WebSocketUpgradeHandler {

    /**
     * 创建 OpenAI Responses 过滤器。
     *
     * @param gateway  协议网关，不能为 null
     * @param instance 服务实例配置，不能为 null
     */
    public OpenAiResponsesFilter(ServiceInstanceGateway gateway, SysAiServiceInstance instance) {
        super(gateway, instance);
        ServerHandler handler = (req, resp) -> gateway.handleOpenAiResponses(instance, req, resp);
        route("/v1/responses", gated(SysAiServiceInstance::getResponsesEnabled, handler));
        route("/responses", gated(SysAiServiceInstance::getResponsesEnabled, handler));
    }

    /**
     * 实例启用即生效；{@code responses_enabled} 在请求时判定。
     *
     * @return true 表示实例已启用
     */
    @Override
    public boolean isEnabled() {
        return super.isEnabled();
    }

    /**
     * 仅接受 Responses 端点、且该端点开启时的升级请求。
     *
     * @param request 升级请求
     * @return true 表示由本过滤器接管
     */
    @Override
    public boolean supportsWebSocket(ServerRequest request) {
        if (!isEnabled() || !enabled(liveInstance().getResponsesEnabled())) {
            return false;
        }
        String path = request.getPath();
        return "/v1/responses".equals(path) || "/responses".equals(path);
    }

    /**
     * 把升级后的会话交给网关处理（鉴权、多轮事件、流式回写都在网关内）。
     *
     * @param request 升级请求
     * @param session WebSocket 会话
     * @throws Exception 处理失败时抛出
     */
    @Override
    public void handleWebSocket(ServerRequest request, WebSocketSession session) throws Exception {
        gateway.handleOpenAiResponsesWebSocket(instance, request, session);
    }
}
