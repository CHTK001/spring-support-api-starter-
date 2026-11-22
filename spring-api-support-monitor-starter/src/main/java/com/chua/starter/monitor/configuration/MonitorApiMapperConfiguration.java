package com.chua.starter.monitor.configuration;

import com.chua.starter.monitor.mapper.MonitorServerMapper;
import com.chua.starter.monitor.mapper.MonitorSysGenServerComponentLayoutMapper;
import com.chua.starter.monitor.mapper.MonitorSysGenServerLayoutMapper;
import com.chua.starter.monitor.mapper.MsOperationLogMapper;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 注册集成应用自身的非 ACME Mapper。
 *
 * <p>与 {@link AcmeEmbeddedConfiguration} 同一套口径：不对
 * {@code com.chua.starter.monitor.mapper} 做整包 {@code @MapperScan}——
 * 该包历史上存在过与 monitor 后端 {@code support.mapper} 同名的接口，
 * 整包扫描会让两套扫描对同一 bean 名各注册一次，启动即冲突
 * （MsMonitorConfigMapper 双重注册事故）。这里逐个显式注册主机资产、
 * 大屏布局与操作日志四个 Mapper；ACME 三件套见
 * {@link AcmeEmbeddedConfiguration}，monitor 后端自身的
 * {@code support.mapper} 与 {@code job.support.store} 仍由
 * {@code MonitorApplication} 的 {@code @MapperScan} 注册。</p>
 *
 * <p>用 {@link MapperFactoryBean} 而非 {@code sqlSessionTemplate.getMapper(...)}：
 * 后者要求接口已被 MyBatis registry 收录（有 XML namespace 的接口会在
 * 解析 mapper-locations 时顺带注册），{@code MsOperationLogMapper} 是
 * 纯 {@code BaseMapper}、没有 XML，直接 {@code getMapper} 会抛
 * {@code not known to the MybatisPlusMapperRegistry}；{@code MapperFactoryBean}
 * 在 {@code checkDaoConfig} 阶段主动注册接口，有无 XML 均可。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Configuration
public class MonitorApiMapperConfiguration {

    /**
     * 主机资产 Mapper。
     *
     * @param sqlSessionTemplate MyBatis 模板
     * @return 主机资产 Mapper 工厂
     */
    @Bean
    public MapperFactoryBean<MonitorServerMapper> monitorServerMapper(SqlSessionTemplate sqlSessionTemplate) {
        MapperFactoryBean<MonitorServerMapper> factoryBean = new MapperFactoryBean<>(MonitorServerMapper.class);
        factoryBean.setSqlSessionTemplate(sqlSessionTemplate);
        return factoryBean;
    }

    /**
     * 大屏布局 Mapper。
     *
     * @param sqlSessionTemplate MyBatis 模板
     * @return 大屏布局 Mapper 工厂
     */
    @Bean
    public MapperFactoryBean<MonitorSysGenServerLayoutMapper> monitorSysGenServerLayoutMapper(
            SqlSessionTemplate sqlSessionTemplate) {
        MapperFactoryBean<MonitorSysGenServerLayoutMapper> factoryBean =
                new MapperFactoryBean<>(MonitorSysGenServerLayoutMapper.class);
        factoryBean.setSqlSessionTemplate(sqlSessionTemplate);
        return factoryBean;
    }

    /**
     * 大屏组件布局 Mapper。
     *
     * @param sqlSessionTemplate MyBatis 模板
     * @return 大屏组件布局 Mapper 工厂
     */
    @Bean
    public MapperFactoryBean<MonitorSysGenServerComponentLayoutMapper> monitorSysGenServerComponentLayoutMapper(
            SqlSessionTemplate sqlSessionTemplate) {
        MapperFactoryBean<MonitorSysGenServerComponentLayoutMapper> factoryBean =
                new MapperFactoryBean<>(MonitorSysGenServerComponentLayoutMapper.class);
        factoryBean.setSqlSessionTemplate(sqlSessionTemplate);
        return factoryBean;
    }

    /**
     * 操作日志 Mapper。
     *
     * @param sqlSessionTemplate MyBatis 模板
     * @return 操作日志 Mapper 工厂
     */
    @Bean
    public MapperFactoryBean<MsOperationLogMapper> msOperationLogMapper(SqlSessionTemplate sqlSessionTemplate) {
        MapperFactoryBean<MsOperationLogMapper> factoryBean = new MapperFactoryBean<>(MsOperationLogMapper.class);
        factoryBean.setSqlSessionTemplate(sqlSessionTemplate);
        return factoryBean;
    }
}
