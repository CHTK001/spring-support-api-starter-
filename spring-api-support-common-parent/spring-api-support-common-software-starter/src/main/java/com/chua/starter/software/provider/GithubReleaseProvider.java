package com.chua.starter.software.provider;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.common.support.software.SoftwareHttp;
import com.chua.starter.common.support.software.SoftwareProvider;
import com.chua.starter.common.support.software.SoftwareProviderConfig;
import com.chua.starter.common.support.software.SoftwareVersionInfo;
import com.chua.starter.software.support.AssetPicker;
import com.chua.starter.software.support.AssetSelector;
import com.chua.starter.software.support.FileNameParser;
import com.chua.starter.software.support.GlobMatcher;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Spi(value={"github"})
public class GithubReleaseProvider
implements SoftwareProvider {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(GithubReleaseProvider.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String API = "https://api.github.com/repos/";
    private static final int MAX_JSON_BYTES = 0x800000;

    public String name() {
        return "github";
    }

    public boolean supports(SoftwareProviderConfig config) {
        return config != null && config.githubRepo() != null && !config.githubRepo().isBlank();
    }

    public List<SoftwareVersionInfo> listVersions(SoftwareProviderConfig config, SoftwareHttp http) throws IOException {
        List<SoftwareVersionInfo> versions = this.listFromApi(config, http);
        if (!versions.isEmpty()) {
            return versions;
        }
        return this.listFromAtom(config, http);
    }

    public Optional<String> resolveDownloadUrl(SoftwareProviderConfig config, String version, SoftwareHttp http) {
        try {
            for (SoftwareVersionInfo info : this.listVersions(config, http)) {
                if (!info.version().equalsIgnoreCase(version)) {
                    continue;
                }
                return Optional.ofNullable(info.downloadUrl());
            }
        }
        catch (IOException e) {
            log.debug("[software] GitHub \u7248\u672c\u89e3\u6790\u5931\u8d25: repo={}, error={}", (Object)config.githubRepo(), (Object)e.getMessage());
        }
        return Optional.ofNullable(this.templateUrl(config, version));
    }

    private List<SoftwareVersionInfo> listFromApi(SoftwareProviderConfig config, SoftwareHttp http) {
        String repo = config.githubRepo().trim();
        String url = API + repo + "/releases?per_page=100";
        String json = http.getTextQuiet(url, 0x800000);
        if (json == null || json.isBlank()) {
            return List.of();
        }
        ArrayList<SoftwareVersionInfo> out = new ArrayList<SoftwareVersionInfo>();
        try {
            JsonNode array = MAPPER.readTree(json);
            if (!array.isArray()) {
                return List.of();
            }
            String releasePrefix = "https://github.com/" + repo + "/releases/download/";
            for (JsonNode release : array) {
                String tag;
                if (release.path("draft").asBoolean(false) || (tag = release.path("tag_name").asText("")).isBlank()) {
                    continue;
                }
                String version = FileNameParser.normalize(tag);
                AssetPicker.Candidate candidate = this.pickAsset(release.path("assets"), config, tag, releasePrefix);
                String downloadUrl = candidate != null ? candidate.url() : this.templateUrl(config, version);
                if (downloadUrl == null) {
                    continue;
                }
                String fileName = candidate != null ? candidate.name() : null;
                long size = candidate != null ? candidate.size() : -1L;
                String sha256 = candidate != null ? this.digestOf(release.path("assets"), candidate.name()) : null;
                out.add(new SoftwareVersionInfo(version, tag, release.path("published_at").asText(null), downloadUrl, release.path("prerelease").asBoolean(false), fileName, size, sha256, "github:" + repo));
            }
        }
        catch (Exception e) {
            log.debug("[software] GitHub API \u89e3\u6790\u5931\u8d25: repo={}, error={}", (Object)repo, (Object)e.getMessage());
        }
        return out;
    }

    private List<SoftwareVersionInfo> listFromAtom(SoftwareProviderConfig config, SoftwareHttp http) {
        String repo = config.githubRepo().trim();
        String xml = http.getTextQuiet("https://github.com/" + repo + "/releases.atom", http.maxPageBytes());
        if (xml == null || xml.isBlank()) {
            return List.of();
        }
        LinkedHashSet<String> tags = new LinkedHashSet<String>();
        Matcher matcher = Pattern.compile("<id>[^<]*/([^<]*/releases/tag/[^<]+)</id>", 2).matcher(xml);
        while (matcher.find()) {
            String raw = matcher.group(1);
            tags.add(raw.substring(raw.lastIndexOf(47) + 1));
        }
        ArrayList<SoftwareVersionInfo> out = new ArrayList<SoftwareVersionInfo>();
        for (String tag : tags) {
            String version = FileNameParser.normalize(tag);
            String downloadUrl = this.templateUrl(config, version);
            if (downloadUrl == null) {
                continue;
            }
            out.add(new SoftwareVersionInfo(version, tag, null, downloadUrl, false, null, -1L, null, "github-atom:" + repo));
        }
        return out;
    }

    private AssetPicker.Candidate pickAsset(JsonNode assets, SoftwareProviderConfig config, String tag, String releasePrefix) {
        if (assets == null || !assets.isArray()) {
            return null;
        }
        List<String> formats = config.formats();
        String platform = config.platformOrDefault();
        String architecture = config.architectureOrDefault();
        ArrayList<AssetPicker.Candidate> candidates = new ArrayList<AssetPicker.Candidate>();
        for (JsonNode asset : assets) {
            String url = asset.path("browser_download_url").asText(null);
            if (url == null || !url.startsWith(releasePrefix)) {
                continue;
            }
            String name = asset.path("name").asText(GithubReleaseProvider.lastSegment(url));
            if (!GlobMatcher.anyMatch(config.filePatterns(), name) || !AssetSelector.accepts(name, formats, platform, architecture) || !AssetSelector.accepts(url, formats, platform, architecture)) {
                continue;
            }
            candidates.add(new AssetPicker.Candidate(name, url, asset.path("size").asLong(-1L)));
        }
        AssetPicker.Candidate best = AssetPicker.pick(candidates, formats, platform, architecture);
        if (best != null) {
            return best;
        }
        return null;
    }

    private String digestOf(JsonNode assets, String name) {
        if (assets == null || !assets.isArray()) {
            return null;
        }
        for (JsonNode asset : assets) {
            if (!name.equals(asset.path("name").asText(null))) {
                continue;
            }
            String digest = asset.path("digest").asText("");
            if (digest.startsWith("sha256:")) {
                return digest.substring("sha256:".length());
            }
            return null;
        }
        return null;
    }

    private String templateUrl(SoftwareProviderConfig config, String version) {
        String template = config.downloadUrl();
        if (template == null || template.isBlank() || !template.contains("{version}")) {
            return null;
        }
        String url = template.replace("{version}", version);
        if (!AssetSelector.accepts(url, config.formats(), config.platformOrDefault(), config.architectureOrDefault())) {
            return null;
        }
        return url;
    }

    private static String lastSegment(String url) {
        int index = url.lastIndexOf(47);
        return index < 0 ? url : url.substring(index + 1);
    }
}

