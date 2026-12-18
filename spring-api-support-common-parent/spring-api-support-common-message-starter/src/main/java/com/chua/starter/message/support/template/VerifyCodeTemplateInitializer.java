package com.chua.starter.message.support.template;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.account.template.TemplateTypes;
import com.chua.starter.message.support.entity.SysMessageProvider;
import com.chua.starter.message.support.entity.SysMessageTemplate;
import com.chua.starter.message.support.mapper.SysMessageProviderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 验证码模板初始化：缺失时补 SMS/EMAIL 两条「验证码」类型模板。
 *
 * <p>只在同渠道存在启用中的 provider 时创建，并绑定该 provider；已存在同编码模板不覆盖。
 * 模板正文使用 {@code {{code}}} / {@code {{validity}}} 占位，与消息渲染器一致。
 * 初始化失败只告警，不阻断启动。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VerifyCodeTemplateInitializer implements ApplicationRunner {

    /** 短信验证码模板编码。 */
    public static final String SMS_TEMPLATE_CODE = TemplateTypes.VERIFY_CODE_SMS;

    /** 邮件验证码模板编码。 */
    public static final String EMAIL_TEMPLATE_CODE = TemplateTypes.VERIFY_CODE_EMAIL;

    private final MessageTemplateService templateService;

    private final SysMessageProviderMapper providerMapper;

    @Override
    public void run(ApplicationArguments args) {
        ensure("SMS", SMS_TEMPLATE_CODE, "短信验证码");
        ensure("EMAIL", EMAIL_TEMPLATE_CODE, "邮箱验证码");
    }

    private void ensure(String channel, String code, String name) {
        try {
            if (templateService.findByCode(code) != null) {
                return;
            }
            SysMessageProvider provider = providerMapper.selectOne(Wrappers.<SysMessageProvider>lambdaQuery()
                    .eq(SysMessageProvider::getSysMessageProviderType, channel)
                    .eq(SysMessageProvider::getSysMessageProviderStatus, 1)
                    .eq(SysMessageProvider::getSysMessageProviderDelete, 0)
                    .orderByAsc(SysMessageProvider::getSysMessageProviderId)
                    .last("limit 1"));
            if (provider == null) {
                log.info("[verify-code] 渠道 {} 没有启用中的消息提供商，跳过模板初始化", channel);
                return;
            }
            SysMessageTemplate template = new SysMessageTemplate();
            template.setSysMessageChannel(channel);
            template.setSysMessageTemplateCode(code);
            template.setSysMessageTemplateName(name);
            template.setSysMessageTemplateType(TemplateTypes.VERIFY_CODE);
            template.setSysMessageTemplateTitle("验证码通知");
            template.setSysMessageTemplateContent("您的验证码是 {{code}}，{{validity}}内有效。若非本人操作，请忽略。");
            template.setSysMessageParamSchema("code,validity");
            template.setSysMessageProviderId(provider.getSysMessageProviderId());
            template.setSysMessageTemplateStatus(1);
            template.setSysMessageTemplateDefault(0);
            template.setSysMessageTemplateSort(0);
            template.setSysMessageTemplateCategory(1);
            templateService.save(template);
            log.info("[verify-code] 已补充{}模板: {}", channel, code);
        } catch (RuntimeException e) {
            log.warn("[verify-code] 初始化{}模板失败: code={}, error={}", channel, code, e.getMessage());
        }
    }
}
