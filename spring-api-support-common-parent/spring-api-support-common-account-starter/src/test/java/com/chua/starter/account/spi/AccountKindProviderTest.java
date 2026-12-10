package com.chua.starter.account.spi;

import com.chua.common.support.spi.ServiceProvider;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Portal test for {@link AccountKindProvider}: account-kind catalogue identity and the
 * shared normalisation rule. Field/validation behaviour is per-kind and not duplicated here.
 */
class AccountKindProviderTest {

    private static final String[] ALIASES = {"api-key", "credit-card", "email", "phone", "sms", "temp-phone"};

    private static ServiceProvider<AccountKindProvider> spi() {
        return ServiceProvider.of(AccountKindProvider.class);
    }

    @Test
    void registryListsEveryAccountKind() {
        for (String alias : ALIASES) {
            assertTrue(spi().getExtensions().contains(alias.toUpperCase()),
                    "missing account kind alias: " + alias);
        }
    }

    @Test
    void everyAliasResolvesToStableKindAndLabel() {
        Set<String> kinds = new HashSet<>();
        for (String alias : ALIASES) {
            AccountKindProvider provider = spi().getExtension(alias);
            assertNotNull(provider, "kind provider not resolvable: " + alias);
            assertNotNull(provider.kind());
            assertFalse(provider.kind().isBlank());
            assertNotNull(provider.label());
            assertFalse(provider.label().isBlank(), "blank label for " + alias);
            assertNotNull(provider.icon());
            assertFalse(provider.icon().isBlank(), "blank icon for " + alias);
            assertNotNull(provider.secretType());
            assertFalse(provider.secretType().isBlank(), "blank secretType for " + alias);
            kinds.add(provider.kind());
        }
        assertEquals(ALIASES.length, kinds.size(), "account kind values must be unique");
    }

    @Test
    void knownKindsResolveToExpectedIdentity() {
        assertEquals("API_KEY", spi().getExtension("api-key").kind());
        assertEquals("CREDIT_CARD", spi().getExtension("credit-card").kind());
        assertEquals("EMAIL", spi().getExtension("email").kind());
        assertEquals("PHONE", spi().getExtension("phone").kind());
        assertEquals("SMS", spi().getExtension("sms").kind());
        assertEquals("TEMP_PHONE", spi().getExtension("temp-phone").kind());
    }

    @Test
    void normalizeTrimsAndUppercasesButKeepsNull() {
        assertEquals("EMAIL", AccountKindProvider.normalize("  email "));
        assertEquals("API_KEY", AccountKindProvider.normalize("api_key"));
        assertNull(AccountKindProvider.normalize(null));
        assertNull(AccountKindProvider.normalize("   "));
    }
}
