package com.chua.starter.software.provider;

import com.chua.starter.common.support.software.SoftwareHttp;
import com.chua.starter.common.support.software.SoftwareProvider;
import com.chua.starter.common.support.software.SoftwareProviderConfig;
import com.chua.starter.common.support.software.SoftwareVersionInfo;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 360 软件宝库（baoku.360.cn）详情页提供商。
 *
 * <p>该站是下载门户：详情页（形如 {@code https://baoku.360.cn/ltgj/600001358.html}）
 * 正文里给出「版本 x.y.z」，安装包直链形如
 * {@code https://softdl6.360tpcdn.com/pcrj/setup<名称>_<商品id>_<渠道id>.exe}——
 * 文件名没有点分版本、名称还可能被百分号编码，通用「官网页」提供商匹配不到。</p>
 *
 * <p>因此本实现按页面路径里的商品 id 精确挑直链、按正文「版本」取版本号，
 * 只对 baoku 详情页生效；首页/列表页不做处理（那是站点，不是某个软件）。</p>
 *
 * @author 黄月英
 */
public class BaokuSiteProvider implements SoftwareProvider {

    private static final Logger log = LoggerFactory.getLogger(BaokuSiteProvider.class);

    private static final String HOST = "baoku.360.cn";

    private static final Pattern DETAIL_PATH = Pattern.compile("^/([a-z]+)/(\\d+)\\.html$");

    private static final Pattern VERSION_TEXT = Pattern.compile("版本\\s*[:：]?\\s*(\\d{1,5}(?:\\.\\d{1,5}){1,3})");

    private static final Pattern PACKAGE_URL = Pattern.compile("https?://[^\"'\\s<>]+?\\.(?:exe|msi)");

    @Override
    public String name() {
        return "baoku";
    }

    @Override
    public boolean supports(SoftwareProviderConfig config) {
        if (config == null) {
            return false;
        }
        for (String site : new String[]{config.releasePage(), config.officialSite()}) {
            String pid = productId(site);
            if (pid != null) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<SoftwareVersionInfo> listVersions(SoftwareProviderConfig config, SoftwareHttp http) {
        List<SoftwareVersionInfo> out = new ArrayList<>();
        if (config == null) {
            return out;
        }
        for (String page : new String[]{config.releasePage(), config.officialSite()}) {
            String pid = productId(page);
            if (pid == null) {
                continue;
            }
            SoftwareVersionInfo info = this.resolveOne(page.trim(), pid, http);
            if (info != null) {
                out.add(info);
                return out;
            }
        }
        return out;
    }

    @Override
    public Optional<String> resolveDownloadUrl(SoftwareProviderConfig config, String version, SoftwareHttp http) {
        return this.listVersions(config, http).stream()
                .filter(info -> info.version().equals(version))
                .map(SoftwareVersionInfo::downloadUrl)
                .findFirst();
    }

    private SoftwareVersionInfo resolveOne(String page, String pid, SoftwareHttp http) {
        String html = http.getTextQuiet(page, http.maxPageBytes());
        if (html == null || html.isBlank()) {
            return null;
        }
        String version = firstVersion(html);
        if (version == null) {
            log.debug("[baoku] 详情页未解析出版本: {}", page);
            return null;
        }
        String url = pickPackage(html, pid);
        if (url == null) {
            log.debug("[baoku] 详情页未找到商品 {} 的安装包直链: {}", pid, page);
            return null;
        }
        String fileName = fileName(url);
        return new SoftwareVersionInfo(version, version, null, url, false, fileName, -1L, null, "baoku:" + pid);
    }

    /**
     * 从页面正文取「版本 x.y.z」。
     *
     * @param html 页面
     * @return 版本号，未找到返回 {@code null}
     */
    static String firstVersion(String html) {
        Matcher matcher = VERSION_TEXT.matcher(html);
        return matcher.find() ? matcher.group(1) : null;
    }

    /**
     * 按商品 id 挑安装包直链（文件名里带 {@code _<pid>_}）。
     *
     * @param html 页面
     * @param pid  商品 id
     * @return 直链，未找到返回 {@code null}
     */
    static String pickPackage(String html, String pid) {
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        Matcher matcher = PACKAGE_URL.matcher(html);
        while (matcher.find()) {
            urls.add(matcher.group());
        }
        String needle = "_" + pid + "_";
        for (String url : urls) {
            if (url.contains(needle)) {
                return url;
            }
        }
        return null;
    }

    /**
     * 取商品 id（详情页路径最后一段数字）。
     *
     * @param url 页面地址
     * @return 商品 id，非 baoku 详情页返回 {@code null}
     */
    static String productId(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(url.trim());
            if (uri.getHost() == null || !uri.getHost().toLowerCase(Locale.ROOT).endsWith(HOST)) {
                return null;
            }
            Matcher matcher = DETAIL_PATH.matcher(uri.getPath() == null ? "" : uri.getPath());
            return matcher.matches() ? matcher.group(2) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * 直链文件名（还原百分号编码）。
     *
     * @param url 直链
     * @return 文件名
     */
    static String fileName(String url) {
        if (url == null) {
            return null;
        }
        int slash = url.lastIndexOf('/');
        String name = slash >= 0 ? url.substring(slash + 1) : url;
        String decoded;
        try {
            decoded = URLDecoder.decode(name, StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            decoded = name;
        }
        return decoded;
    }
}
