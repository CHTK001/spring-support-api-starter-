package com.chua.starter.software.provider;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.common.support.software.SoftwareHttp;
import com.chua.starter.common.support.software.SoftwareProvider;
import com.chua.starter.common.support.software.SoftwareProviderConfig;
import com.chua.starter.common.support.software.SoftwareVersionInfo;
import com.chua.starter.software.support.AssetSelector;
import com.chua.starter.software.support.PageAnalyzer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Spi(value={"official-site"})
public class OfficialSiteProvider
implements SoftwareProvider {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(OfficialSiteProvider.class);

    /**
     * 360 软件宝库交由 {@code baoku} 专用实现处理：详情页由它按商品 id 精确取直链，
     * 首页/列表页不是单个软件，不能被本实现当成「官网」去匹配（否则首页上的推广直链
     * 会被误当成该提供商的版本，例如把「谷哥地球」的商品号 {@code 600034069} 当版本）。
     */
    private static final java.util.regex.Pattern BAOKU_SITE =
            java.util.regex.Pattern.compile("^https?://([a-z0-9-]+\\.)*baoku\\.360\\.cn(/|$)", 2);

    public String name() {
        return "official-site";
    }

    public boolean supports(SoftwareProviderConfig config) {
        if (config == null) {
            return false;
        }
        if (OfficialSiteProvider.isBaokuSite(config.releasePage()) || OfficialSiteProvider.isBaokuSite(config.officialSite())) {
            return false;
        }
        return config.officialSite() != null && !config.officialSite().isBlank() || config.releasePage() != null && !config.releasePage().isBlank();
    }

    private static boolean isBaokuSite(String page) {
        return page != null && BAOKU_SITE.matcher(page.trim()).find();
    }

    public List<SoftwareVersionInfo> listVersions(SoftwareProviderConfig config, SoftwareHttp http) throws IOException {
        ArrayList<String> pages = new ArrayList<String>();
        if (config.releasePage() != null && !config.releasePage().isBlank()) {
            pages.add(config.releasePage().trim());
        }
        if (config.officialSite() != null && !config.officialSite().isBlank()) {
            pages.add(config.officialSite().trim());
        }
        for (String page : pages) {
            List<SoftwareVersionInfo> versions;
            String html = http.getTextQuiet(page, http.maxPageBytes());
            if (html == null || html.isBlank() || (versions = this.analyze(config, page, html)).isEmpty()) {
                continue;
            }
            return versions;
        }
        return List.of();
    }

    private List<SoftwareVersionInfo> analyze(SoftwareProviderConfig config, String page, String html) {
        LinkedHashMap<String, String> versionToUrl = new LinkedHashMap<String, String>();
        LinkedHashMap<String, Integer> scores = new LinkedHashMap<String, Integer>();
        for (String link : PageAnalyzer.extractLinks(page, html)) {
            int score;
            String download;
            String version = PageAnalyzer.assetVersion(link, config.productNames());
            if (version == null || (download = AssetSelector.accepts(link, config.formats(), config.platformOrDefault(), config.architectureOrDefault()) ? link : this.templateUrl(config, version)) == null || (score = AssetSelector.score(download)) <= scores.getOrDefault(version, Integer.MIN_VALUE)) {
                continue;
            }
            scores.put(version, score);
            versionToUrl.put(version, download);
        }
        for (String version : PageAnalyzer.structuredVersions(html, config.productNames())) {
            String download = this.templateUrl(config, version);
            if (download == null) {
                continue;
            }
            versionToUrl.putIfAbsent(version, download);
        }
        ArrayList<SoftwareVersionInfo> out = new ArrayList<SoftwareVersionInfo>();
        for (Map.Entry entry : versionToUrl.entrySet()) {
            out.add(SoftwareVersionInfo.of((String)((String)entry.getKey()), (String)((String)entry.getValue()), (String)page));
        }
        return out;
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

