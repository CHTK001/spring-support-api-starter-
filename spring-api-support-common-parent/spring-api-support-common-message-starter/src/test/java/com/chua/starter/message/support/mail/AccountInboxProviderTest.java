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
    void capabilityFlagsAreBooleanNoThrow() {
        for (String alias : ALIASES) {
            AccountInboxProvider provider = spi().getExtension(alias);
            // These defaults drive UI button visibility; calling them must not throw.
            provider.supportsMarkSeen();
            provider.supportsDelete();
        }
    }
}
