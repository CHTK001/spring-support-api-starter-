package com.chua.payment.support.configuration;

import com.chua.payment.support.endpoint.PaymentOpsEndpoint;
import com.chua.payment.support.mapper.MerchantChannelMapper;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.PaymentNotifyErrorMapper;
import com.chua.payment.support.mapper.PaymentNotifyLogMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.mapper.PaymentRefundOrderMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * 支付可观测端点的装配。
 *
 * <p>单独成一个自动配置，是为了在<b>宿主没有 Actuator</b> 时整块跳过：类级
 * {@link ConditionalOnClass} 用类名字符串声明，Boot 在加载本类之前就按元数据过滤，
 * 因此 {@link PaymentOpsEndpoint} 里的 Actuator 注解不会被解析。</p>
 *
 * <p>端点只在 {@code management.endpoints.web.exposure.include} 含 {@code payment} 时对外可用
 * （支付宿主配置为 {@code health,payment}）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@AutoConfiguration(after = PaymentAutoConfiguration.class)
@ConditionalOnClass(name = "org.springframework.boot.actuate.endpoint.web.annotation.WebEndpoint")
@ConditionalOnProperty(prefix = "management.endpoint.payment", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class PaymentEndpointAutoConfiguration {

    /**
     * 注册支付运行时可观测端点。
     *
     * @param merchantChannelMapper    商户渠道映射
     * @param merchantMapper           商户映射
     * @param paymentOrderMapper       支付订单映射
     * @param paymentRefundOrderMapper 退款单映射
     * @param paymentNotifyLogMapper   回调日志映射
     * @param paymentNotifyErrorMapper 回调补偿映射
     * @return 支付可观测端点
     */
    @Bean
    @ConditionalOnMissingBean
    public PaymentOpsEndpoint paymentOpsEndpoint(MerchantChannelMapper merchantChannelMapper,
                                                 MerchantMapper merchantMapper,
                                                 PaymentOrderMapper paymentOrderMapper,
                                                 PaymentRefundOrderMapper paymentRefundOrderMapper,
                                                 PaymentNotifyLogMapper paymentNotifyLogMapper,
                                                 PaymentNotifyErrorMapper paymentNotifyErrorMapper) {
        return new PaymentOpsEndpoint(merchantChannelMapper,
                merchantMapper,
                paymentOrderMapper,
                paymentRefundOrderMapper,
                paymentNotifyLogMapper,
                paymentNotifyErrorMapper);
    }
}
