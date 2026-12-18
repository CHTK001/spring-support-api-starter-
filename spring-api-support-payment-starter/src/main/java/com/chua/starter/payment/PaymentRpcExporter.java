package com.chua.starter.payment;

import com.chua.common.support.network.rpc.RpcServer;
import com.chua.payment.support.rpc.client.UserPaymentRpcService;
import com.chua.starter.rpc.support.monitor.RpcServerHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 把客户端支付查询 RPC 导出到当前 RPC 服务端。
 *
 * <p>导出的是容器里<b>生效的</b> {@link UserPaymentRpcService} Bean（{@code @Primary} 优先）——
 * 部署壳提供的 {@code GuardedUserPaymentRpcServiceImpl} 会胜出，从而把鉴权、限流与审计
 * 放在协议入口之前；模块内的原始实现只做查询。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "plugin.rpc", name = "enable", havingValue = "true")
public class PaymentRpcExporter implements ApplicationRunner {

    private final ObjectProvider<UserPaymentRpcService> rpcServices;

    /**
     * 构造导出器。
     *
     * @param rpcServices 生效的客户端查询服务（{@code @Primary} 优先）
     */
    public PaymentRpcExporter(ObjectProvider<UserPaymentRpcService> rpcServices) {
        this.rpcServices = rpcServices;
    }

    @Override
    public void run(ApplicationArguments args) {
        RpcServer server = RpcServerHolder.getRpcServer();
        if (server == null) {
            log.warn("[payment-rpc] 未取到 RpcServer（plugin.rpc.enable 未生效？），跳过导出");
            return;
        }
        UserPaymentRpcService service = rpcServices.getIfAvailable();
        if (service == null) {
            log.warn("[payment-rpc] 容器中没有 UserPaymentRpcService，跳过导出");
            return;
        }
        String serviceName = UserPaymentRpcService.class.getName();
        try {
            server.register(serviceName, service);
            log.info("[payment-rpc] 已导出 {}（实现 {}）到 {}（协议 {}）", serviceName,
                    service.getClass().getSimpleName(), server.getClass().getSimpleName(), server.getProtocol());
        } catch (RuntimeException error) {
            log.error("[payment-rpc] 导出 {} 失败: {}", serviceName, error.getMessage(), error);
        }
    }
}
