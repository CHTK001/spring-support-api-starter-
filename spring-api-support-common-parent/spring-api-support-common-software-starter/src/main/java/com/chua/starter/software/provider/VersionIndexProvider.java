package com.chua.starter.software.provider;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.common.support.software.SoftwareHttp;
import com.chua.starter.common.support.software.SoftwareProvider;
import com.chua.starter.common.support.software.SoftwareProviderConfig;
import com.chua.starter.common.support.software.SoftwareVersionInfo;
import com.chua.starter.software.support.AssetSelector;
import com.chua.starter.software.support.FileNameParser;
import com.chua.starter.software.support.PageAnalyzer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Spi(value={"version-index"})
public class VersionIndexProvider
implements SoftwareProvider {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(VersionIndexProvider.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public String name() {
        return "version-index";
    }

    public boolean supports(SoftwareProviderConfig config) {
        return config != null && config.versionIndex() != null && !config.versionIndex().isBlank();
    }

    public List<SoftwareVersionInfo> listVersions(SoftwareProviderConfig config, SoftwareHttp http) throws IOException {
        String index = config.versionIndex().trim();
        String text = http.getTextQuiet(index, Math.max(http.maxPageBytes(), 4000000));
        if (text == null || text.isBlank()) {
            return List.of();
        }
        LinkedHashSet<String> versions = new LinkedHashSet<String>();
        LinkedHashMap<String, String> assetUrls = new LinkedHashMap<String, String>();
        String head = text.stripLeading();
        if (head.startsWith("[") || head.startsWith("{")) {
            try {
                this.collectIndexVersions(MAPPER.readTree(text), versions);
            }
            catch (Exception e) {
                log.debug("[software] \u7248\u672c\u7d22\u5f15 JSON \u89e3\u6790\u5931\u8d25: index={}, error={}", (Object)index, (Object)e.getMessage());
                return List.of();
            }
        } else {
            this.collectHtmlVersions(config, index, text, versions, assetUrls);
        }
        ArrayList<SoftwareVersionInfo> out = new ArrayList<SoftwareVersionInfo>();
        for (String version : versions) {
            String url = assetUrls.getOrDefault(version, this.templateUrl(config, version));
            if (url == null) {
                continue;
            }
            out.add(SoftwareVersionInfo.of((String)version, (String)url, (String)index));
        }
        return out;
    }

    public Optional<String> resolveDownloadUrl(SoftwareProviderConfig config, String version, SoftwareHttp http) {
        String template = this.templateUrl(config, version);
        return template == null ? Optional.empty() : Optional.of(template);
    }

    private void collectHtmlVersions(SoftwareProviderConfig config, String indexUrl, String html, Set<String> versions, Map<String, String> assetUrls) {
        for (String link : PageAnalyzer.extractLinks(indexUrl, html)) {
            String version2;
            try {
                URI uri = URI.create(link);
            }
            catch (IllegalArgumentException e) {
                continue;
            }
            if (!AssetSelector.accepts(link, config.formats(), config.platformOrDefault(), config.architectureOrDefault()) || (version2 = PageAnalyzer.assetVersion(link, config.productNames())) == null) {
                continue;
            }
            assetUrls.putIfAbsent(version2, link);
        }
        if (!assetUrls.isEmpty()) {
            versions.addAll(assetUrls.keySet());
            return;
        }
        Matcher matcher = Pattern.compile("href\\s*=\\s*[\"'][^\"']*?/?v?(\\d{1,5}(?:\\.\\d{1,5}){1,3})/?[\"']", 2).matcher(html);
        while (matcher.find()) {
            versions.add(matcher.group(1));
        }
        versions.removeIf(version -> this.templateUrl(config, (String)version) == null);
    }

    private void collectIndexVersions(JsonNode node, Set<String> versions) {
        if (node == null) {
            return;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                this.collectIndexVersions(item, versions);
            }
            return;
        }
        if (!node.isObject()) {
            return;
        }
        for (String field : new String[]{"version", "tag_name", "name"}) {
            String version;
            JsonNode value = node.get(field);
            if (value == null || !value.isTextual() || (version = FileNameParser.normalize(value.asText())) == null || !version.matches("\\d{1,5}(?:\\.\\d{1,5}){1,3}")) {
                continue;
            }
            versions.add(version);
        }
        for (JsonNode child : node) {
            this.collectIndexVersions(child, versions);
        }
    }

    private String templateUrl(SoftwareProviderConfig config, String version) {
        String template = config.downloadUrl();
        if (template == null || template.isBlank() || !template.contains("{version}")) {
            return null;
        }
        String url = template.replace("{version}", version);
        return AssetSelector.accepts(url, config.formats(), config.platformOrDefault(), config.architectureOrDefault()) ? url : null;
    }
}

