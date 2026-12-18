package com.chua.payment.support.configuration;

import com.chua.payment.support.rpc.client.UserPaymentRpcExporter;
import com.chua.payment.support.rpc.client.UserPaymentRpcService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * 客户端支付查询服务的 RPC 导出装配。
 *
 * <p>只有在「宿主带 RPC 能力（{@code RpcServerHolder} 存在）」且 {@code plugin.rpc.enable=true}
 * 时装配；类级 {@link ConditionalOnClass} 用类名字符串，宿主没有 RPC starter 时整块跳过，
 * 不会加载依赖 RPC 的类。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@AutoConfiguration(after = PaymentAutoConfiguration.class)
@ConditionalOnClass(name = "com.chua.starter.rpc.support.monitor.RpcServerHolder")
@ConditionalOnProperty(prefix = "plugin.rpc", name = "enable", havingValue = "true")
public class PaymentRpcExportAutoConfiguration {

    /**
     * 注册客户端查询服务的 RPC 导出器。
     *
     * @param userPaymentRpcService 客户端支付查询契约实现
     * @return 导出器（应用就绪后把服务注册进当前 RpcServer）
     */
    @Bean
    @ConditionalOnMissingBean
    public ApplicationRunner userPaymentRpcExporter(UserPaymentRpcService userPaymentRpcService) {
        return new UserPaymentRpcExporter(userPaymentRpcService);
    }
}
