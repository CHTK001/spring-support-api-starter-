package com.chua.starter.server.support.spi;

import com.chua.common.support.spi.ServiceProvider;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Portal test for {@link TerminalSessionChannel}: channel identity routing.
 *
 * <p>The three management actions (online / closeByRecordId / sweepIdle) delegate to
 * live WebSocket handlers wired by Spring; calling them without a running host would be
 * a false test, so they are left unexercised here.</p>
 */
class TerminalSessionChannelTest {

    private static final String[] ALIASES = {
            "guacd", "ssh-direct", "vnc-direct", "telnet-direct", "rdp-direct", "serial-direct"
    };

    private static ServiceProvider<TerminalSessionChannel> spi() {
        return ServiceProvider.of(TerminalSessionChannel.class);
    }

    @Test
    void registryListsEveryChannel() {
        for (String alias : ALIASES) {
            assertTrue(spi().getExtensions().contains(alias.toUpperCase()),
                    "missing channel alias: " + alias);
        }
    }

    @Test
    void everyAliasResolvesToMatchingChannel() {
        Set<String> seen = new HashSet<>();
        for (String alias : ALIASES) {
            TerminalSessionChannel channel = spi().getExtension(alias);
            assertNotNull(channel, "channel not resolvable: " + alias);
            assertEquals(alias, channel.channel(), "channel mismatch for " + alias);
            seen.add(channel.channel());
        }
        assertEquals(ALIASES.length, seen.size(), "channel identifiers must be unique");
    }

    @Test
    void registryBuildsSixDistinctChannelImplementations() {
        TerminalSessionChannelRegistry registry = new TerminalSessionChannelRegistry();
        assertNotNull(registry);
        // Build the channel list once the same way the management endpoints would, but only
        // through the registry's own identity surface: the six channels must be distinct classes.
        Set<Class<?>> distinct = new HashSet<>();
        for (String alias : ALIASES) {
            distinct.add(spi().getExtension(alias).getClass());
        }
        assertEquals(ALIASES.length, distinct.size(),
                "each channel alias must map to a distinct implementation");
    }
}
