package com.chua.payment.support.configuration;

import com.chua.payment.support.lock.PaymentIdempotentSupport;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.WalletAccountLogMapper;
import com.chua.payment.support.mapper.WalletAccountMapper;
import com.chua.payment.support.spi.UserOpenIdResolver;
import com.chua.payment.support.wallet.MerchantWalletGate;
import com.chua.payment.support.wallet.PaymentWalletIdempotency;
import com.chua.payment.support.wallet.WalletMybatisStore;
import com.chua.payment.wallet.WalletIdempotency;
import com.chua.payment.wallet.WalletLedger;
import com.chua.payment.wallet.WalletMerchantGate;
import com.chua.payment.wallet.WalletStore;
import com.chua.starter.common.support.serviceinfo.ServiceInfoContributor;
import com.chua.starter.common.support.serviceinfo.ServiceInfoRegistry;
import com.chua.starter.common.support.strategy.template.IdempotentTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 支付模块自动配置类，注册默认支付 OpenId 解析器与服务信息登记。
 *
 * <p>所有 Bean 均使用 {@code @ConditionalOnMissingBean} 或
 * {@code @ConditionalOnProperty} 声明，允许宿主应用覆盖默认实现。</p>
 *
 * <p>MyBatis Plus 拦截器链统一由 spring-support-mybatis-starter 的
 * {@code MybatisPlusConfiguration} 装配（含分页/乐观锁/数据权限/加解密），
 * 本模块不再重复定义（R4）。</p>
 *
 * <p>调度任务统一由 spring-support-job-starter 的 {@code @Job} 契约承接，
 * 本模块不再维护内置线程池调度引擎（R4：调度能力归口 job-starter）。</p>
 *
 * <p>{@code IdempotentTemplate} 位于 common-starter 的
 * {@code com.chua.starter.common.support.strategy.template} 包，宿主组件扫描默认覆盖不到该包，
 * 这里显式 {@code @Import} 注册，保证钱包幂等能力开箱可用。</p>
 *
 * @author CH
 * @since 4.0.0.50
 */
@AutoConfiguration
@MapperScan("com.chua.payment.support.mapper")
@ComponentScan("com.chua.payment.support")
@EnableConfigurationProperties({PaymentStockProperties.class, PaymentQrCodeProperties.class})
@Import(IdempotentTemplate.class)
public class PaymentAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(UserOpenIdResolver.class)
    /**
     * 默认用户 OpenId 解析器。
     *
     * <p>默认实现恒返回 {@code null}，表示不解析 OpenId，由宿主应用按需覆盖。</p>
     *
     * @return 默认用户 OpenId 解析器
     */
    public UserOpenIdResolver defaultUserOpenIdResolver() {
        return (merchantId, userId, channelType) -> null;
    }

    @Bean
    /**
     * 构建支付模块的服务信息贡献者。
     *
     * @return 服务信息贡献者
     */
    public ServiceInfoContributor paymentServiceInfoContributor() {
        return registry -> {
            registry.registerFlag("payment", "支付", true, "支付模块");
        };
    }

    @Bean
    @ConditionalOnMissingBean(WalletStore.class)
    /**
     * 钱包存储实现：余额条件更新 + 流水同事务。
     *
     * @param walletAccountMapper    账户映射器
     * @param walletAccountLogMapper 流水映射器
     * @param transactionManager     事务管理器
     * @return 钱包存储实现
     */
    public WalletStore walletStore(WalletAccountMapper walletAccountMapper,
                                   WalletAccountLogMapper walletAccountLogMapper,
                                   PlatformTransactionManager transactionManager) {
        return new WalletMybatisStore(walletAccountMapper, walletAccountLogMapper, transactionManager);
    }

    @Bean
    @ConditionalOnMissingBean(WalletMerchantGate.class)
    /**
     * 商户钱包闸门：读商户台账判断是否允许动账。
     *
     * @param merchantMapper 商户映射器
     * @return 商户钱包闸门
     */
    public WalletMerchantGate walletMerchantGate(MerchantMapper merchantMapper) {
        return new MerchantWalletGate(merchantMapper);
    }

    @Bean
    @ConditionalOnMissingBean(WalletIdempotency.class)
    /**
     * 钱包幂等适配器：复用支付域幂等场景。
     *
     * @param idempotentSupport 支付域幂等门面
     * @return 钱包幂等实现
     */
    public WalletIdempotency walletIdempotency(PaymentIdempotentSupport idempotentSupport) {
        return new PaymentWalletIdempotency(idempotentSupport);
    }

    @Bean
    @ConditionalOnMissingBean(WalletLedger.class)
    /**
     * 钱包动账内核：规则在 utils，存储/闸门/幂等由本模块提供。
     *
     * @param walletStore   钱包存储
     * @param merchantGate  商户闸门
     * @param walletIdempotency 幂等实现
     * @return 动账内核
     */
    public WalletLedger walletLedger(WalletStore walletStore, WalletMerchantGate merchantGate,
                                     WalletIdempotency walletIdempotency) {
        return new WalletLedger(walletStore, merchantGate, walletIdempotency);
    }
}
