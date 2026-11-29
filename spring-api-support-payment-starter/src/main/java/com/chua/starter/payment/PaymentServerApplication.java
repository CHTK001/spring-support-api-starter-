package com.chua.starter.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 支付系统可部署宿主。
 *
 * <p>通过自动装配加载 spring-api-support-common-payment-starter 的 PaymentAutoConfiguration
 * （商户、渠道、订单、钱包、对账等完整支付业务），由 OAuth 运行时提供登录身份。</p>
 *
 * <p>调度与持久层由各业务模块自动装配。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@SpringBootApplication
public class PaymentServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentServerApplication.class, args);
    }

}
