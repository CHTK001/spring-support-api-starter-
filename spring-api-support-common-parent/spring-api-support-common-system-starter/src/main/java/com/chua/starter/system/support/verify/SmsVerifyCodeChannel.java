package com.chua.starter.system.support.verify;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.account.mail.MailboxSendRequest;
import com.chua.starter.account.mail.MailboxService;
import com.chua.starter.account.manage.store.AccountKind;
import com.chua.starter.account.manage.store.SysAccount;
import com.chua.starter.entity.project.SysSmsLog;
import com.chua.starter.system.async.SmsLogAsyncWriter;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/** 短信验证码投递渠道，厂商和凭据由账号模块提供，日志不保留验证码正文。 */
@Spi("SMS")
@Slf4j
public class SmsVerifyCodeChannel implements VerifyCodeChannel {

    @Override
    public boolean configured() {
        return SpringBeanUtils.getBean(MailboxService.class).sendable(AccountKind.SMS);
    }

    @Override
    public void send(VerifyCodeMessage message) throws Exception {
        MailboxService mailbox = SpringBeanUtils.getBean(MailboxService.class);
        SysAccount account = mailbox.defaultAccount(AccountKind.SMS);
        boolean success = false;
        try {
            MailboxSendRequest request = new MailboxSendRequest();
            request.setTo(message.target());
            request.setContent("您的验证码是：" + message.code() + "，" + message.validityText() + "内有效。");
            request.setTemplateParams(Map.of("code", message.code()));
            Map<String, Object> result = mailbox.sendByKind(AccountKind.SMS, request);
            success = result != null && Boolean.TRUE.equals(result.get("success"));
            if (!success) {
                throw new IllegalStateException("短信渠道投递失败");
            }
        } finally {
            SysSmsLog entry = new SysSmsLog();
            entry.setSysSmsLogTarget(message.target());
            entry.setSysSmsLogContent("验证码通知");
            entry.setSysSmsLogParam("{\"bizType\":\"" + message.bizType().replaceAll("[^a-zA-Z0-9_-]", "") + "\"}");
            entry.setSysSmsAppType(account == null ? null : account.getVendor());
            entry.setSysSmsCode(success ? "SUCCESS" : "FAILURE");
            entry.setSysSmsMessage(success ? "发送成功" : "短信投递失败");
            try {
                SpringBeanUtils.getBean(SmsLogAsyncWriter.class).write(entry);
            } catch (Exception e) {
                // 记录失败不能把已经成功投递的短信改判为失败，也不能打印含验证码的 SDK 异常。
                log.warn("短信投递日志写入失败: exception={}", e.getClass().getSimpleName());
            }
        }
    }
}
