package com.chua.starter.system.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 验证码消息模板配置（yml 兜底）。
 *
 * <p>运行时优先读系统配置 {@code verify-code-delivery.sms-template-code} /
 * {@code verify-code-delivery.email-template-code}（按模板编码解析）；未配置时回落本属性里的模板 ID。
 * 两者都为空时不宣称渠道可用。</p>
 *
 * @param smsTemplateId   消息模块中的短信模板标识（兜底）
 * @param emailTemplateId 消息模块中的邮件模板标识（兜底）
 * @author CH
 */
@ConfigurationProperties(prefix = "plugin.system.verify-code.delivery")
public record VerifyCodeDeliveryProperties(Integer smsTemplateId, Integer emailTemplateId) {
}
