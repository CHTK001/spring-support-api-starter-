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
     * 360 软件宝库详情页由 {@code baoku} 专用实现解析：本实现对这类页面也能抠出直链，
     * 但会把商品/渠道号当成版本号（实测 {@code 2000004989}），必须让专属实现独占。
     */
    private static final java.util.regex.Pattern BAOKU_DETAIL =
            java.util.regex.Pattern.compile("^https?://baoku\\.360\\.cn/[a-z]+/\\d+\\.html$", 2);

    public String name() {
        return "official-site";
    }

    public boolean supports(SoftwareProviderConfig config) {
        if (config == null) {
            return false;
        }
        if (OfficialSiteProvider.isBaokuDetail(config.releasePage()) || OfficialSiteProvider.isBaokuDetail(config.officialSite())) {
            return false;
        }
        return config.officialSite() != null && !config.officialSite().isBlank() || config.releasePage() != null && !config.releasePage().isBlank();
    }

    private static boolean isBaokuDetail(String page) {
        return page != null && BAOKU_DETAIL.matcher(page.trim()).matches();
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

