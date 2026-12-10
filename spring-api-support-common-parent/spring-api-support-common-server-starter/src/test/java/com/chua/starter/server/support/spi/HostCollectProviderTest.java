package com.chua.starter.server.support.spi;

import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.enums.HostCollectType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Portal test for {@link HostCollectProvider}: collect-mode routing and the
 * {@code supports(context)} gate. No real collection is performed.
 */
class HostCollectProviderTest {

    private static final String[] ALIASES = {"scheduled", "openssh", "agent", "http", "prometheus", "local"};

    private static ServiceProvider<HostCollectProvider> spi() {
        return ServiceProvider.of(HostCollectProvider.class);
    }

    @Test
    void registryListsAllCollectModes() {
        for (String alias : ALIASES) {
            assertTrue(spi().getExtensions().contains(alias.toUpperCase()),
                    "missing collect alias: " + alias);
        }
    }

    @Test
    void everyAliasResolvesToMatchingType() {
        for (String alias : ALIASES) {
            HostCollectProvider provider = spi().getExtension(alias);
            assertNotNull(provider, "provider not resolvable: " + alias);
            assertNotNull(provider.type());
            assertEquals(alias.toUpperCase(), provider.type().name(), "type mismatch for " + alias);
        }
    }

    @Test
    void supportsOnlyMatchingModeWithHost() {
        MsServerHost host = new MsServerHost();
        for (String alias : ALIASES) {
            HostCollectProvider provider = spi().getExtension(alias);
            HostCollectType own = provider.type();

            HostCollectContext matching = HostCollectContext.builder().mode(own).host(host).build();
            assertTrue(provider.supports(matching), alias + " must support its own mode");

            HostCollectType other = own == HostCollectType.AGENT
                    ? HostCollectType.HTTP : HostCollectType.AGENT;
            HostCollectContext mismatched = HostCollectContext.builder().mode(other).host(host).build();
            assertFalse(provider.supports(mismatched), alias + " must reject a foreign mode");

            assertFalse(provider.supports(null), alias + " must reject null context");
            assertFalse(provider.supports(HostCollectContext.builder().mode(own).build()),
                    alias + " must reject missing host");
        }
    }

    @Test
    void registryResolvesAndDescribesAllModes() {
        HostCollectProviderRegistry registry = new HostCollectProviderRegistry();
        assertTrue(registry.resolve(HostCollectType.LOCAL).isPresent());
        assertTrue(registry.resolve(HostCollectType.SCHEDULED).isPresent());
        assertFalse(registry.resolve((HostCollectType) null).isPresent());

        Map<HostCollectType, String> described = registry.describe();
        assertEquals(ALIASES.length, described.size(), "every mode must describe its implementation");
        for (String impl : described.values()) {
            assertNotNull(impl);
            assertFalse(impl.isBlank());
        }
    }
}
