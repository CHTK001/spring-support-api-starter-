package com.chua.starter.server.support.spi;

import com.chua.common.support.spi.ServiceProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Portal test for {@link HostDetectProvider}: identity routing and credential policy.
 * Actual SSH/WinRM detection is not exercised (needs a real host + credentials).
 */
class HostDetectProviderTest {

    private static final String[] ALIASES = {"linux", "windows", "macos", "freebsd", "solaris", "aix", "agent"};

    private static ServiceProvider<HostDetectProvider> spi() {
        return ServiceProvider.of(HostDetectProvider.class);
    }

    @Test
    void registryListsAllOperatingSystems() {
        for (String alias : ALIASES) {
            assertTrue(spi().getExtensions().contains(alias.toUpperCase()),
                    "missing osType alias: " + alias);
        }
    }

    @Test
    void everyAliasResolvesToMatchingOsType() {
        for (String alias : ALIASES) {
            HostDetectProvider provider = spi().getExtension(alias);
            assertNotNull(provider, "provider not resolvable: " + alias);
            assertEquals(alias.toUpperCase(), provider.osType(), "osType mismatch for " + alias);
        }
    }

    @Test
    void credentialPolicyMatchesTransport() {
        // SSH / WinRM channels must bind a login identity.
        for (String alias : new String[]{"linux", "windows", "macos", "freebsd", "solaris", "aix"}) {
            assertTrue(spi().getExtension(alias).requiresCredential(),
                    alias + " must require credentials");
        }
        // Agent channel self-reports from the host, so it must not require credentials.
        assertFalse(spi().getExtension("agent").requiresCredential(),
                "agent channel must not require credentials");
    }

    @Test
    void registryRoutesCaseInsensitivelyAndRejectsUnknown() {
        HostDetectProviderRegistry registry = new HostDetectProviderRegistry();
        assertTrue(registry.resolve("linux").isPresent());
        assertTrue(registry.resolve("LINUX").isPresent());
        assertTrue(registry.resolve("Windows").isPresent());
        assertEquals("LINUX", registry.resolve("linux").get().osType());
        assertFalse(registry.resolve("plan9").isPresent());
        assertFalse(registry.resolve((String) null).isPresent());
        assertFalse(registry.resolve("  ").isPresent());
        assertFalse(registry.supports("plan9"));
        assertTrue(registry.supports("agent"));
    }
}
