package com.chua.starter.ai.support.service.protocol;

import com.chua.common.support.network.server.request.ServerRequest;
import com.chua.common.support.network.server.response.ServerResponse;
import com.chua.common.support.network.server.websocket.WebSocketSession;
import com.chua.starter.ai.support.entity.SysAiServiceInstance;

import java.io.IOException;

/**
 * 服务实例对外协议网关契约。
 *
 * <p>协议过滤器只负责「路径 → 协议」的识别，鉴权、模型范围校验、协议转换、
 * 流式回写与访问日志统一由实现方完成，过滤器不持有任何业务规则。</p>
 *
 * <p>方法参数直接使用框架的 {@link ServerRequest} / {@link ServerResponse}，
 * 避免把框架交换对象暴露到协议层之外；实现方自行包装内部交换视图。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public interface ServiceInstanceGateway {

    /**
     * 按实例标识取最新配置（供协议过滤器在请求时判定端点开关）。
     *
     * <p>开关是运行期可改的：过滤器构造时拿到的是启动快照，必须现查才能
     * 「保存后立即生效」。查不到（实例已删）返回 {@code null}，调用方回落快照。</p>
     *
     * @param instanceId 实例标识，不能为 null
     * @return 最新实例配置；实例不存在时返回 {@code null}
     */
    SysAiServiceInstance findInstance(String instanceId);

    /**
     * 处理 OpenAI Chat Completions 请求。
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  框架请求对象，不能为 null
     * @param response 框架响应对象，不能为 null
     * @throws IOException 读取请求体或回写响应失败时抛出
     */
    void handleOpenAiChat(SysAiServiceInstance instance, ServerRequest request, ServerResponse response)
            throws IOException;

    /**
     * 处理 OpenAI / Anthropic 模型目录请求。
     *
     * <p>同一路径按 {@code anthropic-version} 请求头切换响应结构：Claude Code 的网关模型发现
     * 读取 Anthropic 形状，其余客户端读取 OpenAI 形状。</p>
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  框架请求对象，不能为 null
     * @param response 框架响应对象，不能为 null
     * @throws IOException 回写响应失败时抛出
     */
    void handleOpenAiModels(SysAiServiceInstance instance, ServerRequest request, ServerResponse response)
            throws IOException;

    /**
     * 处理 OpenAI Responses 请求。
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  框架请求对象，不能为 null
     * @param response 框架响应对象，不能为 null
     * @throws IOException 读取请求体或回写响应失败时抛出
     */
    void handleOpenAiResponses(SysAiServiceInstance instance, ServerRequest request, ServerResponse response)
            throws IOException;

    /**
     * 处理 OpenAI Responses WebSocket 会话。
     *
     * <p>连接升级后由协议过滤器接管：客户端在同一连接上发送 {@code response.create}
     * 事件，服务端按 Responses 事件序列回写文本帧；连接可承载多轮请求。</p>
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  升级请求（鉴权头来自这里），不能为 null
     * @param session  已建立的 WebSocket 会话，不能为 null
     * @throws IOException 读取或写出失败时抛出
     */
    void handleOpenAiResponsesWebSocket(SysAiServiceInstance instance, ServerRequest request,
                                        WebSocketSession session) throws IOException;

    /**
     * 处理 Anthropic Messages 请求。
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  框架请求对象，不能为 null
     * @param response 框架响应对象，不能为 null
     * @throws IOException 读取请求体或回写响应失败时抛出
     */
    void handleCcMessages(SysAiServiceInstance instance, ServerRequest request, ServerResponse response)
            throws IOException;

    /**
     * 处理 Anthropic count_tokens 请求。
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  框架请求对象，不能为 null
     * @param response 框架响应对象，不能为 null
     * @throws IOException 读取请求体或回写响应失败时抛出
     */
    void handleCcCountTokens(SysAiServiceInstance instance, ServerRequest request, ServerResponse response)
            throws IOException;

    /**
     * 处理 Gemini 模型列表、生成、流式生成与 countTokens 请求。
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  框架请求对象，不能为 null
     * @param response 框架响应对象，不能为 null
     * @throws IOException 读取请求体或回写响应失败时抛出
     */
    void handleGemini(SysAiServiceInstance instance, ServerRequest request, ServerResponse response)
            throws IOException;

    /**
     * 处理 System One 决策请求。
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  框架请求对象，不能为 null
     * @param response 框架响应对象，不能为 null
     * @throws IOException 读取请求体或回写响应失败时抛出
     */
    void handleSystemOne(SysAiServiceInstance instance, ServerRequest request, ServerResponse response)
            throws IOException;

    /**
     * 处理模型价格清单请求（{@code /v1/pricing}）。
     *
     * <p>只返回当前调用方可见模型的价格：输入/输出/Cache 单价、币种、计费模式。
     * 价格来自 {@code sys_ai_pricing}，与用量页同一份数据源，不在这里二次估算。</p>
     *
     * @param instance 服务实例配置，不能为 null
     * @param request  框架请求对象，不能为 null
     * @param response 框架响应对象，不能为 null
     * @throws IOException 回写响应失败时抛出
     */
    void handlePricing(SysAiServiceInstance instance, ServerRequest request, ServerResponse response)
            throws IOException;
}
