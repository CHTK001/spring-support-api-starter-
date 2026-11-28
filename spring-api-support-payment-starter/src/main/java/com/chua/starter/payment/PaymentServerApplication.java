package com.chua.starter.payment;

import com.chua.starter.job.support.store.ClusterMapper;
import com.chua.starter.job.support.store.JobLogMapper;
import com.chua.starter.job.support.store.JobMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * 支付系统可部署宿主。
 *
 * <p>通过自动装配加载 spring-api-support-common-payment-starter 的 PaymentAutoConfiguration
 * （商户、渠道、订单、钱包、对账等完整支付业务），并提供本地管理员鉴权装配
 * （{@link com.chua.starter.payment.config.PaymentHostAuthFilterConfig}）。</p>
 *
 * <p>job-starter 契约要求业务方注册其作业仓储 mapper
 * （{@code JobAutoConfiguration.MAPPER_PACKAGE}）。实测 mybatis-spring 4.1.0 扫描器
 * + Spring 7.0.10 组合下，扫描注册的 MapperFactoryBean 构造参数在运行期被错误解析为
 * {@code java.lang.Class.class}（定义层核对无误，仅 job 包 store 包触发），导致
 * jobMapper.getObject 抛 BindingException。本宿主改为手工注册 store 包的三个 mapper，
 * 绕开扫描器构造参数解析。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@SpringBootApplication
public class PaymentServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentServerApplication.class, args);
    }

    /**
     * 作业仓储 mapper（手工注册，替代 @MapperScan 扫描）。
     *
     * @param sqlSessionFactory MyBatis 会话工厂
     * @return 作业 mapper 工厂 bean
     */
    @Bean
    public MapperFactoryBean<JobMapper> jobMapper(SqlSessionFactory sqlSessionFactory) {
        MapperFactoryBean<JobMapper> factoryBean = new MapperFactoryBean<>(JobMapper.class);
        factoryBean.setSqlSessionFactory(sqlSessionFactory);
        return factoryBean;
    }

    /**
     * 作业执行日志 mapper（手工注册，替代 @MapperScan 扫描）。
     *
     * @param sqlSessionFactory MyBatis 会话工厂
     * @return 作业日志 mapper 工厂 bean
     */
    @Bean
    public MapperFactoryBean<JobLogMapper> jobLogMapper(SqlSessionFactory sqlSessionFactory) {
        MapperFactoryBean<JobLogMapper> factoryBean = new MapperFactoryBean<>(JobLogMapper.class);
        factoryBean.setSqlSessionFactory(sqlSessionFactory);
        return factoryBean;
    }

    /**
     * 集群选主行锁 mapper（手工注册，替代 @MapperScan 扫描）。
     *
     * @param sqlSessionFactory MyBatis 会话工厂
     * @return 集群 mapper 工厂 bean
     */
    @Bean
    public MapperFactoryBean<ClusterMapper> clusterMapper(SqlSessionFactory sqlSessionFactory) {
        MapperFactoryBean<ClusterMapper> factoryBean = new MapperFactoryBean<>(ClusterMapper.class);
        factoryBean.setSqlSessionFactory(sqlSessionFactory);
        return factoryBean;
    }
}
