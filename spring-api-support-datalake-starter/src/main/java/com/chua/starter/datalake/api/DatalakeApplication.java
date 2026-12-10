package com.chua.starter.datalake.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 数据湖独立部署入口。
 *
 * <p>把数据湖能力（管线编排、Sink、采集器、订阅与 Hook）作为独立 API 服务运行，
 * 与「数据抓取」（spring-support-collect-starter）完全分开：抓取侧只通过
 * {@code datalake} 输出节点投递数据，不共享本进程的任何业务状态。</p>
 *
 * <p>装配条件：{@code datalake.enabled=true}（见 application.yml）时，
 * {@code DatalakeManageAutoConfiguration} 创建 {@link com.chua.datalake.support.server.DatalakeServer}
 * 与 {@code /v2/datalake/**} 管理端点；缺数据源时管线配置退化为内存模式。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@SpringBootApplication
public class DatalakeApplication {

    /**
     * 启动入口。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(DatalakeApplication.class, args);
    }
}
