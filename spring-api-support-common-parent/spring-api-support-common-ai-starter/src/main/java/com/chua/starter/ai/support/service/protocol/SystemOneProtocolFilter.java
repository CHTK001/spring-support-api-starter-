package com.chua.starter.ai.support.service.protocol;

import com.chua.starter.ai.support.entity.SysAiServiceInstance;

/**
 * System One 决策协议过滤器。
 *
 * <p>{@code /v1/systemone} 由 {@code systemone_enabled} 单独控制：决策服务通常与对话服务
 * 分开给不同调用方，默认关闭时不影响其它端点。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class SystemOneProtocolFilter extends AbstractServiceInstanceFilter {

    /**
     * 创建 System One 协议过滤器。
     *
     * @param gateway  协议网关，不能为 null
     * @param instance 服务实例配置，不能为 null
     */
    public SystemOneProtocolFilter(ServiceInstanceGateway gateway, SysAiServiceInstance instance) {
        super(gateway, instance);
        route("/v1/systemone",
                gated(SysAiServiceInstance::getSystemoneEnabled,
                        (req, resp) -> gateway.handleSystemOne(instance, req, resp)));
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
