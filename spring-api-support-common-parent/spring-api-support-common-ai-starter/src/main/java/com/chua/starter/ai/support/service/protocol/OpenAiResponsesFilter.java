package com.chua.starter.ai.support.service.protocol;

import com.chua.common.support.network.server.request.ServerRequest;
import com.chua.common.support.network.server.websocket.WebSocketSession;
import com.chua.common.support.network.server.websocket.WebSocketUpgradeHandler;
import com.chua.starter.ai.support.entity.SysAiServiceInstance;

/**
 * OpenAI Responses 协议过滤器。
 *
 * <p>承载 {@code POST /v1/responses} 与 {@code POST /responses}（客户端 base_url 已带
 * {@code /v1} 时不会再重复拼接）。Codex CLI 的 {@code wire_api = "responses"} 走这条链路。</p>
 *
 * <p>同一路径同时支持 WebSocket 升级：Codex 打开 {@code supports_websockets} 后连接到
 * {@code ws://host:port/v1/responses}，在连接上发送 {@code response.create} 事件并按
 * Responses 事件序列接收回包。升级后的会话交给网关处理，HTTP 请求链路不变。</p>
 *
 * <p>协议开关跟随实例的 OpenAI 开关：Responses 与 Chat Completions 同属 OpenAI 协议族，
 * 打开 OpenAI 即同时开放两个端点。</p>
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
        route("/v1/responses", (req, resp) -> gateway.handleOpenAiResponses(instance, req, resp));
        route("/responses", (req, resp) -> gateway.handleOpenAiResponses(instance, req, resp));
    }

    /**
     * OpenAI 协议开关打开时生效。
     *
     * @return true 表示实例已启用 OpenAI 协议
     */
    @Override
    public boolean isEnabled() {
        return super.isEnabled() && enabled(instance.getOpenaiEnabled());
    }

    /**
     * 仅接管 Responses 端点的升级请求。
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
