package com.chua.starter.account.manage.mailbox;

import com.chua.starter.account.spi.AccountSelection;
import com.chua.starter.email.support.mail.MailboxAccountSelection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 「业务配置选定账号」的账号侧实现。
 *
 * <p>配置管理里为邮件 / 短信指定的账号标识由 {@link AccountSelection} 提供（账号模块自己的 SPI）；
 * 邮件域只需要一个标识，不感知它存在哪里。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MailboxAccountSelectionAdapter implements MailboxAccountSelection {

    /**
     * 业务配置选定账号的 SPI（可选，未实现时退回默认解析）
     */
    private final ObjectProvider<AccountSelection> selection;

    @Override
    public String selectAccountId(String kind) {
        AccountSelection impl = selection == null ? null : selection.getIfAvailable();
        if (impl == null) {
            return null;
        }
        return impl.selectAccountId(kind);
    }
}
