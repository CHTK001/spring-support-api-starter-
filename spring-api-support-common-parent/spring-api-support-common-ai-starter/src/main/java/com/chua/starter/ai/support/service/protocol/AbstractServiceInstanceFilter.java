package com.chua.starter.ai.support.service.protocol;

import com.chua.common.support.network.ProtocolType;
import com.chua.common.support.network.server.filter.UrlMappingServerFilter;
import com.chua.common.support.network.server.handler.ServerHandler;
import com.chua.starter.ai.support.entity.SysAiServiceInstance;

/**
 * 服务实例协议过滤器基类。
 *
 * <p>继承 {@link UrlMappingServerFilter} 获得 Ant 风格路由能力：未命中本过滤器注册的路径时
 * 自动放行到下一个过滤器，命中后直接交给服务实例网关处理。</p>
 *
 * <p><b>开关粒度是「一个接口一个开关」</b>：{@link #isEnabled()} 只判实例是否启用，
 * 具体路径由 {@link #gated(Integer, ServerHandler)} 在请求时按端点开关拦截。
 * 关掉的端点返回 404 {@code endpoint_disabled}——不返回 403，因为客户端会把它当鉴权失败反复重试；
 * 也不再按「协议族」整块关（同实例可以只关 Responses、保留 Chat）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public abstract class AbstractServiceInstanceFilter extends UrlMappingServerFilter {

    /**
     * 网关端点关闭时的错误类型。
     */
    protected static final String ENDPOINT_DISABLED = "endpoint_disabled";

    /**
     * 协议网关，不能为 null
     */
    protected final ServiceInstanceGateway gateway;

    /**
     * 服务实例配置（**启动时快照**，仅用于实例标识与协议路由）。
     *
     * <p>⚠️ 不要用它判端点开关：开关可在运行期改库，快照不会跟着变。</p>
     */
    protected final SysAiServiceInstance instance;

    /**
     * 过滤器唯一标识（类名 + 实例标识）
     */
    private final String filterId;

    /**
     * 创建协议过滤器。
     *
     * @param gateway  协议网关，不能为 null
     * @param instance 服务实例配置，不能为 null
     */
    protected AbstractServiceInstanceFilter(ServiceInstanceGateway gateway, SysAiServiceInstance instance) {
        this.gateway = gateway;
        this.instance = instance;
        this.filterId = getClass().getName() + "#" + instance.getInstanceId();
    }

    /**
     * 实例启用时生效；端点开关在请求时逐个判定。
     *
     * @return true 表示本过滤器参与请求处理
     */
    @Override
    public boolean isEnabled() {
        return instance != null && enabled(liveInstance().getEnabled());
    }

    /**
     * 取**当前**实例配置（每次请求现查），用于端点开关判定。
     *
     * <p>开关是运行期可改的：过滤器构造时拿到的 {@link #instance} 是启动快照，
     * 用它判开关会让「保存后立即生效」变成「必须重启实例」。查不到时回落到快照，
     * 保证实例被删除后仍能给出确定的响应而不是 NPE。</p>
     *
     * @return 最新实例配置，不会为 null
     */
    protected SysAiServiceInstance liveInstance() {
        SysAiServiceInstance latest = gateway.findInstance(instance.getInstanceId());
        return latest != null ? latest : instance;
    }

    /**
     * 按端点开关注册路由：开关关闭时不执行处理器，直接回 404 {@code endpoint_disabled}。
     *
     * <p>用「请求时判定」而不是「注册时跳过」：开关是运行期可改的，
     * 注册时跳过会让开关必须重启实例才生效。</p>
     *
     * @param switchKey 端点开关取值函数（入参为最新实例配置）
     * @param handler   命中且开启时的处理器，不能为 null
     * @return 加了开关判定的处理器
     */
    protected ServerHandler gated(java.util.function.Function<SysAiServiceInstance, Integer> switchKey,
                                  ServerHandler handler) {
        return (request, response) -> {
            SysAiServiceInstance live = liveInstance();
            if (!enabled(switchKey.apply(live))) {
                response.setStatus(404);
                response.setHeader("Content-Type", "application/json; charset=utf-8");
                response.setBody("{\"error\":{\"type\":\"" + ENDPOINT_DISABLED
                        + "\",\"message\":\"该接口未在本服务实例开启\"}}");
                return;
            }
            handler.handle(request, response);
        };
    }

    /**
     * 过滤器唯一标识：基类固定返回 {@code UrlMappingServerFilter}，多实例会互相覆盖，
     * 因此按「类名 + 实例标识」生成。
     *
     * @return 过滤器唯一标识
     */
    @Override
    public String getFilterId() {
        return filterId;
    }

    /**
     * 服务实例只跑 HTTP（Responses 另可升级 WebSocket），显式收窄协议范围，
     * 避免被无关链路重复装配。
     *
     * @return 支持的协议类型
     */
    @Override
    public ProtocolType[] supportProtocols() {
        return new ProtocolType[]{ProtocolType.HTTP, ProtocolType.WS};
    }

    /**
     * 判断数据库开关值是否开启。
     *
     * @param value 开关值，可为 null（历史行没有该列时按「开启」处理，避免升级即全关）
     * @return true 表示值为 1 或未配置
     */
    protected boolean enabled(Integer value) {
        return value == null || Integer.valueOf(1).equals(value);
    }
}
