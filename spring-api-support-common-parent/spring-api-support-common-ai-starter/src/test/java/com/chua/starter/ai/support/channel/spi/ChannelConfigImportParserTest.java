package com.chua.starter.ai.support.channel.spi;

import com.chua.common.support.spi.ServiceProvider;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Portal test for {@link ChannelConfigImportParser}: every registered source parses a
 * real sample configuration into supplier drafts. No database or network is touched.
 */
class ChannelConfigImportParserTest {

    private static final String[] ALIASES = {
            "env", "magpie", "opencode", "cc-switch", "claude-settings", "cursor", "codex-cli", "gemini-cli"
    };

    private static ServiceProvider<ChannelConfigImportParser> spi() {
        return ServiceProvider.of(ChannelConfigImportParser.class);
    }

    private static ChannelImportFile text(String name, String body) {
        return new ChannelImportFile(name, body.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void registryListsEverySource() {
        for (String alias : ALIASES) {
            assertTrue(spi().getExtensions().contains(alias.toUpperCase()),
                    "missing parser alias: " + alias);
        }
    }

    @Test
    void everyAliasResolvesToParser() {
        for (String alias : ALIASES) {
            ChannelConfigImportParser parser = spi().getExtension(alias);
            assertNotNull(parser, "parser not resolvable: " + alias);
            assertTrue(parser instanceof ChannelConfigImportParser);
        }
    }

    @Test
    void everyParserRejectsMissingFiles() {
        for (String alias : ALIASES) {
            ChannelConfigImportParser parser = spi().getExtension(alias);
            Exception ex = assertThrows(Exception.class, () -> parser.parse(List.of()),
                    alias + " must reject an empty file list");
            assertTrue(ex instanceof IllegalArgumentException,
                    alias + " should raise a readable IllegalArgumentException, got " + ex);
        }
    }

    @Test
    void envParsesOpenAiCompatibleGateway() throws Exception {
        String body = String.join("\n",
                "OPENAI_BASE_URL=https://api.deepseek.com/v1",
                "OPENAI_API_KEY=sk-env-1",
                "OPENAI_MODEL=deepseek-chat");
        List<ChannelImportEntry> entries = spi().getExtension("env").parse(List.of(text(".env", body)));
        assertEquals(1, entries.size());
        ChannelImportEntry entry = entries.get(0);
        assertEquals("env", entry.getSource());
        assertEquals("custom", entry.getPlatform());
        assertEquals("https://api.deepseek.com/v1", entry.getBaseUrl());
        assertEquals("sk-env-1", entry.getApiKey());
        assertTrue(entry.isHasKey());
        assertEquals("Deepseek", entry.getName());
        assertEquals(1, entry.getModels().size());
        assertEquals("deepseek-chat", entry.getModels().get(0).getId());
    }

    @Test
    void envParsesAnthropicGateway() throws Exception {
        String body = String.join("\n",
                "ANTHROPIC_BASE_URL=https://api.anthropic.com",
                "ANTHROPIC_AUTH_TOKEN=sk-ant-1",
                "ANTHROPIC_DEFAULT_SONNET_MODEL=claude-sonnet-4");
        List<ChannelImportEntry> entries = spi().getExtension("env").parse(List.of(text(".env", body)));
        assertEquals(1, entries.size());
        assertEquals("anthropic", entries.get(0).getPlatform());
        assertEquals("sk-ant-1", entries.get(0).getApiKey());
        assertEquals("claude-sonnet-4", entries.get(0).getModels().get(0).getId());
    }

    @Test
    void envReturnsEmptyWhenNothingConfigured() throws Exception {
        List<ChannelImportEntry> entries = spi().getExtension("env")
                .parse(List.of(text(".env", "# empty\nFOO=bar")));
        assertTrue(entries.isEmpty(), "no base url and no key must yield no draft");
    }

    @Test
    void magpieParsesProviderArray() throws Exception {
        String body = "{\"providers\":[{\"id\":\"deepseek\",\"name\":\"DeepSeek\","
                + "\"baseAPI\":\"https://api.deepseek.com/v1\",\"key\":\"sk-magpie\","
                + "\"models\":[\"deepseek-chat\",\"deepseek-reasoner\"]}]}";
        List<ChannelImportEntry> entries = spi().getExtension("magpie").parse(List.of(text("providers.json", body)));
        assertEquals(1, entries.size());
        ChannelImportEntry entry = entries.get(0);
        assertEquals("magpie", entry.getSource());
        assertEquals("DeepSeek", entry.getName());
        assertEquals("https://api.deepseek.com/v1", entry.getBaseUrl());
        assertEquals("sk-magpie", entry.getApiKey());
        assertEquals(2, entry.getModels().size());
    }

    @Test
    void opencodeParsesProviderModelsAndLimits() throws Exception {
        String body = "{\"provider\":{\"deepseek\":{\"npm\":\"@ai-sdk/openai-compatible\","
                + "\"name\":\"DeepSeek\",\"options\":{\"baseURL\":\"https://api.deepseek.com/v1\","
                + "\"apiKey\":\"sk-open\"},\"models\":{\"deepseek-chat\":{\"name\":\"DeepSeek Chat\","
                + "\"limit\":{\"context\":128000,\"output\":8192}}}}}}";
        List<ChannelImportEntry> entries = spi().getExtension("opencode").parse(List.of(text("opencode.json", body)));
        assertEquals(1, entries.size());
        ChannelImportEntry entry = entries.get(0);
        assertEquals("custom", entry.getPlatform());
        assertEquals("https://api.deepseek.com/v1", entry.getBaseUrl());
        assertEquals("sk-open", entry.getApiKey());
        assertEquals(1, entry.getModels().size());
        assertEquals(128000L, entry.getModels().get(0).getContextWindow());
        assertEquals(8192L, entry.getModels().get(0).getMaxOutputTokens());
    }

    @Test
    void claudeSettingsParsesAnthropicEnv() throws Exception {
        String body = "{\"env\":{\"ANTHROPIC_AUTH_TOKEN\":\"sk-ant-2\","
                + "\"ANTHROPIC_BASE_URL\":\"https://api.anthropic.com\","
                + "\"ANTHROPIC_DEFAULT_SONNET_MODEL\":\"claude-sonnet-4\"}}";
        List<ChannelImportEntry> entries = spi().getExtension("claude-settings")
                .parse(List.of(text("settings.json", body)));
        assertEquals(1, entries.size());
        assertEquals("anthropic", entries.get(0).getPlatform());
        assertEquals("sk-ant-2", entries.get(0).getApiKey());
        assertEquals("claude-sonnet-4", entries.get(0).getModels().get(0).getId());
    }

    @Test
    void geminiCliParsesKeyModelAndBaseUrl() throws Exception {
        String body = "{\"env\":{\"GEMINI_API_KEY\":\"AIza-gemini\"},"
                + "\"model\":{\"name\":\"gemini-2.5-pro\"},"
                + "\"baseUrl\":\"https://generativelanguage.googleapis.com\"}";
        List<ChannelImportEntry> entries = spi().getExtension("gemini-cli")
                .parse(List.of(text("settings.json", body)));
        assertEquals(1, entries.size());
        ChannelImportEntry entry = entries.get(0);
        assertEquals("custom", entry.getPlatform());
        assertEquals("AIza-gemini", entry.getApiKey());
        assertEquals("https://generativelanguage.googleapis.com", entry.getBaseUrl());
        assertEquals("gemini-2.5-pro", entry.getModels().get(0).getId());
    }

    @Test
    void codexCliParsesTomlAndAuthJson() throws Exception {
        String toml = String.join("\n",
                "model = \"gpt-5-codex\"",
                "model_provider = \"openai\"",
                "[model_providers.openai]",
                "base_url = \"https://api.openai.com/v1\"");
        String auth = "{\"OPENAI_API_KEY\":\"sk-codex\"}";
        List<ChannelImportEntry> entries = spi().getExtension("codex-cli").parse(List.of(
                text("config.toml", toml), text("auth.json", auth)));
        assertEquals(1, entries.size());
        ChannelImportEntry entry = entries.get(0);
        assertEquals("custom", entry.getPlatform());
        assertEquals("https://api.openai.com/v1", entry.getBaseUrl());
        assertEquals("sk-codex", entry.getApiKey());
        assertEquals("gpt-5-codex", entry.getModels().get(0).getId());
    }

    @Test
    void sqliteParsersRejectNonDatabaseInput() {
        byte[] notDb = "this is not a sqlite database".getBytes(StandardCharsets.UTF_8);
        for (String alias : new String[]{"cursor", "cc-switch"}) {
            ChannelConfigImportParser parser = spi().getExtension(alias);
            Exception ex = assertThrows(Exception.class,
                    () -> parser.parse(List.of(new ChannelImportFile("db.bin", notDb))));
            assertTrue(ex instanceof IllegalArgumentException, alias + " should reject non-SQLite bytes");
            assertTrue(ex.getMessage() != null && ex.getMessage().contains("SQLite"),
                    alias + " error should mention SQLite, got: " + ex.getMessage());
        }
    }
}
