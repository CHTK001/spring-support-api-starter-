// [P3C BL-边界 豁免]

package com.chua.starter.system.support.verify;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.account.mail.MailboxSendRequest;
import com.chua.starter.account.mail.MailboxService;
import com.chua.starter.account.manage.store.AccountKind;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * 邮箱验证码渠道
 *
 * <p>发信参数不再取系统配置里的 smtp 分组，而是交给账号管理的邮件账号
 * （账号管理中 kind={@code EMAIL} 的默认账号）统一维护：本类只把「收件人 + 验证码正文」
 * 交给 {@link MailboxService}，SMTP 环境、渠道选择与投递结果校验都由账号模块的发信门面负责。</p>
 *
 * <p>SPI 以公共无参构造实例化，无法构造器注入，因此发信门面通过
 * {@link SpringBeanUtils} 延迟取用。</p>
 *
 * @since 4.0.0.50
 * @author CH
 */
@Slf4j
@Spi("EMAIL")
public class EmailVerifyCodeChannel implements VerifyCodeChannel {

    /**
     * 渠道标识，与 SPI 注册键一致
     */
    public static final String PROVIDER = "EMAIL";

    /**
     * 账号种类：邮件
     */
    private static final String KIND = AccountKind.EMAIL;

    /**
     * 邮件主题
     */
    private static final String SUBJECT = "邮箱验证码";

    @Override
    /**
     * 配置好的
    */
    public boolean configured() {
        MailboxService mailbox = mailbox();
        return null != mailbox && mailbox.sendable(KIND);
    }

    @Override
    /**
     * 发送
     * @param message 消息
     */
    public void send(VerifyCodeMessage message) throws Exception {
        MailboxService mailbox = mailbox();
        if (null == mailbox) {
            throw new IllegalStateException("账号模块不可用，无法下发邮件验证码");
        }
        if (!mailbox.sendable(KIND)) {
            throw new IllegalStateException("服务器未配置邮箱发信通道，请联系管理员在账号管理中添加邮件账号并设为默认");
        }
        MailboxSendRequest request = new MailboxSendRequest();
        request.setTo(message.target());
        request.setSubject(SUBJECT);
        request.setContent(buildContent(message));
        request.setContentType("text");
        Map<String, Object> result = mailbox.sendByKind(KIND, request);
        if (!Boolean.TRUE.equals(result.get("success"))) {
            Object reason = result.get("message");
            throw new IllegalStateException(null == reason ? "邮件投递失败" : String.valueOf(reason));
        }
    }

    /**
     * 取账号模块的发信门面
     *
     * @return 门面实例；容器未就绪时返回 {@code null}
     */
    private MailboxService mailbox() {
        try {
            return SpringBeanUtils.getBean(MailboxService.class);
        } catch (RuntimeException e) {
            log.debug("[system-verify] 获取账号发信门面失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 验证码正文
     *
     * @param message 验证码消息
     * @return 正文
     */
    private String buildContent(VerifyCodeMessage message) {
        return "您的验证码是：" + message.code() + "，" + message.expireMinutes() + "分钟内有效。"
                + "若非本人操作，请忽略本邮件并尽快修改账号密码。";
    }
}
