package com.chua.starter.system.support.verify;

import com.chua.common.support.utils.StringUtils;
import com.chua.starter.message.support.service.SysMessageService;
import com.chua.starter.service.SysSettingService;
import com.chua.starter.service.pojo.setting.SysSettingUpdate;
import com.chua.starter.system.properties.VerifyCodeDeliveryProperties;
import com.chua.spring.support.configuration.SpringBeanUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 验证码投递模板解析：系统配置优先，yml 兜底。
 *
 * <p>系统配置里存的是「模板编码」（可在「参数配置」中维护），按编码到消息模块解析可用模板 ID；
 * 未配置或模板不可用时回落 {@link VerifyCodeDeliveryProperties} 的模板 ID（兼容旧部署）。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerifyCodeDeliverySettings {

    /** 短信验证码模板编码的配置键。 */
    public static final String SMS_TEMPLATE_CODE_KEY = "verify-code-delivery.sms-template-code";

    /** 邮件验证码模板编码的配置键。 */
    public static final String EMAIL_TEMPLATE_CODE_KEY = "verify-code-delivery.email-template-code";

    /** 系统配置服务（可为空，宿主未装配时只用 yml）。 */
    private final ObjectProvider<SysSettingService> settingService;

    /** yml 兜底配置。 */
    private final VerifyCodeDeliveryProperties properties;

    /**
     * 短信验证码模板 ID。
     *
     * @return 可用模板 ID，未配置返回 null
     */
    public Integer smsTemplateId() {
        return resolve(SMS_TEMPLATE_CODE_KEY, properties.smsTemplateId(), "SMS");
    }

    /**
     * 邮件验证码模板 ID。
     *
     * @return 可用模板 ID，未配置返回 null
     */
    public Integer emailTemplateId() {
        return resolve(EMAIL_TEMPLATE_CODE_KEY, properties.emailTemplateId(), "EMAIL");
    }

    private Integer resolve(String settingCode, Integer fallback, String channel) {
        String templateCode = read(settingCode);
        if (StringUtils.isNotBlank(templateCode)) {
            try {
                SysMessageService messages = SpringBeanUtils.getBean(SysMessageService.class);
                Integer templateId = messages.verificationTemplateIdByCode(templateCode.trim(), channel);
                if (templateId != null) {
                    return templateId;
                }
                log.warn("[verify-code] 系统配置的{}模板不可用: code={}, channel={}", channel, templateCode, channel);
            } catch (RuntimeException e) {
                log.debug("[verify-code] 解析模板编码失败: {}", e.getMessage());
            }
        }
        return fallback;
    }

    private String read(String settingCode) {
        SysSettingService service = settingService.getIfAvailable();
        if (service == null) {
            return null;
        }
        try {
            var rows = service.list(new SysSettingUpdate(), null);
            if (rows == null) {
                return null;
            }
            for (var row : rows) {
                if (settingCode.equals(row.getSysSettingCode())) {
                    return row.getSysSettingValue();
                }
            }
        } catch (RuntimeException e) {
            log.debug("[verify-code] 读取系统配置失败: setting={}, error={}", settingCode, e.getMessage());
        }
        return null;
    }
}
