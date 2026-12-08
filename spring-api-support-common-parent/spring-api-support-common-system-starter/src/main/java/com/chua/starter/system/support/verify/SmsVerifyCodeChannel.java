package com.chua.starter.system.support.verify;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.message.support.pojo.MessageSendRequest;
import com.chua.starter.message.support.service.SysMessageService;
import com.chua.starter.system.properties.VerifyCodeDeliveryProperties;

import java.util.Map;

/** 短信验证码经消息模块投递，系统不访问消息持久层或厂商 SDK。 */
@Spi("SMS")
public class SmsVerifyCodeChannel implements VerifyCodeChannel {

    @Override
    public boolean configured() {
        Integer templateId = SpringBeanUtils.getBean(VerifyCodeDeliveryProperties.class).smsTemplateId();
        return SpringBeanUtils.getBean(SysMessageService.class).verificationAvailable(templateId, "SMS");
    }

    @Override
    public void send(VerifyCodeMessage message) throws Exception {
        SysMessageService messages = SpringBeanUtils.getBean(SysMessageService.class);
        Integer templateId = SpringBeanUtils.getBean(VerifyCodeDeliveryProperties.class).smsTemplateId();
        if (!messages.verificationAvailable(templateId, "SMS")) {
            throw new IllegalStateException("短信验证码消息模板未配置或不可用");
        }
        var result = messages.sendVerification(new MessageSendRequest(
                java.util.List.of(message.target()), String.valueOf(templateId), "验证码通知",
                Map.of("code", message.code(), "validity", message.validityText())));
        var deliveries = result == null ? null : result.getData();
        if (result == null || !result.isSuccess() || deliveries == null || deliveries.size() != 1
                || deliveries.getFirst() == null || !deliveries.getFirst().isSuccess()) {
            throw new IllegalStateException("短信验证码未投递，请稍后重试");
        }
    }
}
