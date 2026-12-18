package com.chua.payment.support.rpc.client;

import com.chua.common.support.network.rpc.RpcServer;
import com.chua.starter.rpc.support.monitor.RpcServerHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/**
 * 把客户端支付查询 RPC 显式导出到当前 RPC 服务端。
 *
 * <h2>为什么需要这一步</h2>
 * <p>{@code spring-support-rpc-starter} 的 {@code @RpcService} 扫描会把实现包装成
 * {@code RpcServiceBean} 并在其 {@code afterPropertiesSet} 里导出；在支付宿主上实测该导出
 * 没有落进框架启动的 JSON-RPC 服务端（服务端在监听、路由表却为空，请求 404）。这里在应用
 * 就绪后从 {@link RpcServerHolder} 取同一个服务端实例再注册一次：注册按服务名幂等，
 * 框架侧若已导出也不会产生第二个服务。</p>
 *
 * <p>只导出「客户端只读查询」契约（{@link UserPaymentRpcService}），不下单、不退款、不转账。
 * 由 {@code PaymentRpcExportAutoConfiguration} 在 {@code plugin.rpc.enable=true} 且宿主
 * 具备 RPC 能力时装配。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@RequiredArgsConstructor
public class UserPaymentRpcExporter implements ApplicationRunner {

    private final UserPaymentRpcService userPaymentRpcService;

    @Override
    public void run(ApplicationArguments args) {
        RpcServer server = RpcServerHolder.getRpcServer();
        if (server == null) {
            log.warn("[payment-rpc] 未取到 RpcServer（plugin.rpc.enable 未生效？），跳过客户端查询服务导出");
            return;
        }
        String serviceName = UserPaymentRpcService.class.getName();
        try {
            server.register(serviceName, userPaymentRpcService);
            log.info("[payment-rpc] 已导出 {} 到 {}（协议 {}）", serviceName,
                    server.getClass().getSimpleName(), server.getProtocol());
        } catch (RuntimeException error) {
            log.error("[payment-rpc] 导出 {} 失败: {}", serviceName, error.getMessage(), error);
        }
    }
}
