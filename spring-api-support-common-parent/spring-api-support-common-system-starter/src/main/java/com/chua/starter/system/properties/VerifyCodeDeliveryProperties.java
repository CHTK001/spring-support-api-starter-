package com.chua.starter.system.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 验证码消息模板配置；未配置模板时不宣称渠道可用。
 * @param smsTemplateId 消息模块中的短信模板标识
 * @author CH
 */
@ConfigurationProperties(prefix = "plugin.system.verify-code.delivery")
public record VerifyCodeDeliveryProperties(Integer smsTemplateId) {
}
