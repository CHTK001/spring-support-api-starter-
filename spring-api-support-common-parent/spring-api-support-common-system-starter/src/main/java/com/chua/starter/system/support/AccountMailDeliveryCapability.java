package com.chua.starter.system.support;

import com.chua.starter.message.support.mail.MailboxService;
import com.chua.starter.account.manage.store.AccountKind;
import com.chua.starter.service.support.MailDeliveryCapability;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 邮件发信能力：答案来自账号管理的 EMAIL 默认账号。
 *
 * <p>设置接口（{@code /v2/setting/default} 的 {@code other.emailVerify.enable}）不直接依赖账号模块，
 * 由本类把账号模块的结论接上去；判断与真正发信、发验证码共用
 * {@link MailboxService#sendable(String)}，因此「配置页显示可用」与「验证码发得出去」不会互相矛盾。</p>
 *
 * <p>取不到账号（未建库表、未配置默认账号等）时按「未具备」处理：这是能力开关，
 * 探测本身不应把设置接口打成 500。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountMailDeliveryCapability implements MailDeliveryCapability {

    /**
     * 信箱编排服务（发送能力的唯一口径）
     */
    private final MailboxService mailboxService;

    @Override
    public boolean available() {
        try {
            return mailboxService.sendable(AccountKind.EMAIL);
        } catch (RuntimeException e) {
            log.debug("[setting] 邮件发信能力判定失败，按未具备处理: {}", e.getMessage());
            return false;
        }
    }
}
