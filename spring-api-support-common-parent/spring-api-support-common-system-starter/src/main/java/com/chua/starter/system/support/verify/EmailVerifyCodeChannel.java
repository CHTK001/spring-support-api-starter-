package com.chua.starter.system.support.verify;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.message.support.pojo.MessageSendRequest;
import com.chua.starter.message.support.service.SysMessageService;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;

/**
 * 邮箱验证码渠道：经消息模块的模板投递，不在渠道内硬编码正文。
 *
 * <p>模板由系统配置 {@code verify-code-delivery.email-template-code} 选定（参数配置可改），
 * 未配置时回落 {@code plugin.system.verify-code.delivery.email-template-id}。模板需为
 * {@code EMAIL} 渠道、含 {@code code} 与 {@code validity} 变量。</p>
 *
 * @since 4.0.0.50
 * @author CH
 */
@Slf4j
@Spi("EMAIL")
public class EmailVerifyCodeChannel implements VerifyCodeChannel {

    /**
     * 渠道标识，与 SPI 注册键一致。
     */
    public static final String PROVIDER = "EMAIL";

    @Override
    public boolean configured() {
        SysMessageService messages = messages();
        return messages != null && messages.verificationAvailable(settings().emailTemplateId(), PROVIDER);
    }

    @Override
    public boolean readyFor(com.chua.starter.entity.system.SysUser user) {
        if (user == null || user.getSysUserEmail() == null) {
            return false;
        }
        if (user.getSysUserEmailVerified() == null || user.getSysUserEmailVerified() != 1) {
            return false;
        }
        return user.getSysUserEmail().trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    @Override
    public String maskedTarget(com.chua.starter.entity.system.SysUser user) {
        if (user == null || user.getSysUserEmail() == null) {
            return "****";
        }
        String email = user.getSysUserEmail().trim();
        int at = email.indexOf('@');
        return at <= 0 ? "****" : email.charAt(0) + "****" + email.substring(at);
    }

    @Override
    public void send(VerifyCodeMessage message) throws Exception {
        SysMessageService messages = messages();
        if (messages == null) {
            throw new IllegalStateException("账号模块不可用，无法下发邮件验证码");
        }
        Integer templateId = settings().emailTemplateId();
        if (!messages.verificationAvailable(templateId, PROVIDER)) {
            throw new IllegalStateException("邮箱验证码消息模板未配置或不可用");
        }
        var result = messages.sendVerification(new MessageSendRequest(
                List.of(message.target()), String.valueOf(templateId), "验证码通知",
                Map.of("code", message.code(), "validity", message.validityText())));
        var deliveries = result == null ? null : result.getData();
        if (result == null || !result.isSuccess() || deliveries == null || deliveries.size() != 1
                || deliveries.getFirst() == null || !deliveries.getFirst().isSuccess()) {
            throw new IllegalStateException("邮箱验证码未投递，请稍后重试");
        }
    }

    private SysMessageService messages() {
        try {
            return SpringBeanUtils.getBean(SysMessageService.class);
        } catch (RuntimeException e) {
            log.debug("[system-verify] 获取消息服务失败: {}", e.getMessage());
            return null;
        }
    }

    private VerifyCodeDeliverySettings settings() {
        return SpringBeanUtils.getBean(VerifyCodeDeliverySettings.class);
    }
}
