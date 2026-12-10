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
     * 仅接受 Responses 端点、且实例已启用时的升级请求。
     *
     * <p><b>这里刻意不判 {@code responses_enabled}</b>：传输层是「先回 101、再找处理器」，
     * 若在此返回 false，关闭状态下的升级会落进通用 WS 循环（只回 pong、不派发协议事件），
     * 客户端拿到一个「连上了但永远没响应」的连接——比直接失败更难排查。
     * 开关判定改在 {@link #handleWebSocket} 里：先回一帧结构化错误再关闭。</p>
     *
     * @param request 升级请求
     * @return true 表示由本过滤器接管
     */
    @Override
    public boolean supportsWebSocket(ServerRequest request) {
        if (!isEnabled()) {
            return false;
        }
        String path = request.getPath();
        return "/v1/responses".equals(path) || "/responses".equals(path);
    }

    /**
     * 把升级后的会话交给网关处理；端点开关关闭时回错误帧并关闭会话。
     *
     * @param request 升级请求
     * @param session WebSocket 会话
     * @throws Exception 处理失败时抛出
     */
    @Override
    public void handleWebSocket(ServerRequest request, WebSocketSession session) throws Exception {
        if (!enabled(liveInstance().getResponsesEnabled())) {
            session.sendText("{\"type\":\"error\",\"error\":{\"type\":\"" + ENDPOINT_DISABLED
                    + "\",\"message\":\"该接口未在本服务实例开启\"}}");
            session.close(ENDPOINT_DISABLED);
            return;
        }
        gateway.handleOpenAiResponsesWebSocket(instance, request, session);
    }
}
