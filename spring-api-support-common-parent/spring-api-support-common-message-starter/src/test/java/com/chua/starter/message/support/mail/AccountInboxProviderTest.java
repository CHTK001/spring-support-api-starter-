package com.chua.starter.message.support.mail;

import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.email.support.mail.AccountInboxProvider;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Portal test for {@link AccountInboxProvider}: inbox source catalogue identity.
 * Actual IMAP/POP3/phone polling needs live servers and is not exercised here.
 */
class AccountInboxProviderTest {

    private static final String[] ALIASES = {
            "email-imap", "email-pop3", "temp-mail", "temp-mail-io", "guerrilla-mail", "phone", "temp-phone"
    };

    private static ServiceProvider<AccountInboxProvider> spi() {
        return ServiceProvider.of(AccountInboxProvider.class);
    }

    @Test
    void registryListsEveryInboxSource() {
        for (String alias : ALIASES) {
            assertTrue(spi().getExtensions().contains(alias.toUpperCase()),
                    "missing inbox alias: " + alias);
        }
    }

    @Test
    void everyAliasResolvesToProviderWithKinds() {
        Set<String> ids = new HashSet<>();
        for (String alias : ALIASES) {
            AccountInboxProvider provider = spi().getExtension(alias);
            assertNotNull(provider, "inbox provider not resolvable: " + alias);
            assertNotNull(provider.provider());
            assertFalse(provider.provider().isBlank(), "blank provider id for " + alias);
            Set<String> kinds = provider.accountKinds();
            assertNotNull(kinds);
            assertFalse(kinds.isEmpty(), "provider " + alias + " declares no account kind");
            ids.add(provider.provider());
        }
        assertEquals(ALIASES.length, ids.size(), "inbox provider identifiers must be unique");
    }

    @Test
    void emailAndPhoneSourcesDeclareExpectedKinds() {
        for (String alias : new String[]{"email-imap", "email-pop3", "temp-mail", "temp-mail-io", "guerrilla-mail"}) {
            assertTrue(spi().getExtension(alias).accountKinds().contains("EMAIL"),
                    alias + " should declare EMAIL");
        }
        for (String alias : new String[]{"phone", "temp-phone"}) {
            String expected = alias.equals("phone") ? "PHONE" : "TEMP_PHONE";
            assertTrue(spi().getExtension(alias).accountKinds().contains(expected),
                    alias + " should declare " + expected);
        }
    }

    @Test
    void capabilityFlagsDifferentiateWritableImapFromReadOnlySources() {
        AccountInboxProvider imap = spi().getExtension("email-imap");
        assertTrue(imap.supportsMarkSeen(), "IMAP 应支持回写已读标记");
        assertTrue(imap.supportsDelete(), "IMAP 应支持删除邮件");

        for (String alias : new String[]{
                "email-pop3", "temp-mail", "temp-mail-io", "guerrilla-mail", "phone", "temp-phone"}) {
            AccountInboxProvider provider = spi().getExtension(alias);
            assertFalse(provider.supportsMarkSeen(), alias + " 只读来源不得声明支持已读回写");
            assertFalse(provider.supportsDelete(), alias + " 只读来源不得声明支持删除邮件");
            // 只读来源的真实写入口必须明确拒绝，而不是伪装成功（界面据能力位禁用按钮）
            assertThrows(UnsupportedOperationException.class,
                    () -> provider.markSeen(null, null, null, "m1", true),
                    alias + " 的 markSeen 应明确拒绝");
            assertThrows(UnsupportedOperationException.class,
                    () -> provider.delete(null, null, null, "m1"),
                    alias + " 的 delete 应明确拒绝");
        }
    }
}
