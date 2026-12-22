package com.chua.starter.software.support;

import com.chua.starter.software.support.AssetPicker;
import com.chua.starter.software.support.FileNameParser;
import com.chua.starter.software.support.PackageScanner;
import com.chua.starter.software.support.ParsedPackage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PageAnalyzer {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern A_HREF = Pattern.compile("<a[^>]+href=[\"']([^\"'#]+)[\"']", 2);
    private static final Pattern EMBEDDED_URL = Pattern.compile("https?://[^\\s\"'<>()\\\\]+", 2);
    private static final Pattern RELATIVE_ASSET = Pattern.compile("(?:^|[\\s\"'(<>=,;:])((?:[A-Za-z0-9_@.\\-]+/)+[A-Za-z0-9_.\\-]+\\.[A-Za-z0-9]{1,5})", 2);
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>", 34);

    private PageAnalyzer() {
    }

    /**
     * 提取页面里的链接。
     *
     * <p>除了 {@code <a href>}，还会扫描正文里内嵌的绝对安装包地址——不少国内厂商的下载按钮
     * 由脚本从 JSON 里取值（如 {@code "windows":{"baidu":"https://...exe"}}），只认 a 标签会
     * 得出「页面没有安装包」的错误结论。</p>
     *
     * @param baseUrl 页面地址（用于解析相对链接）
     * @param html    页面内容
     * @return 链接列表
     */
    public static List<String> extractLinks(String baseUrl, String html) {
        LinkedHashSet<String> links = new LinkedHashSet<String>();
        if (html == null || html.isBlank()) {
            return new ArrayList<String>();
        }
        URI base = URI.create(baseUrl);
        Matcher matcher = A_HREF.matcher(html);
        while (matcher.find()) {
            String href = matcher.group(1).trim();
            if (href.isEmpty() || href.startsWith("javascript:") || href.startsWith("mailto:") || href.startsWith("tel:") || href.startsWith("data:")) {
                continue;
            }
            try {
                URI absolute = base.resolve(URI.create(href));
                String value = absolute.toString();
                if (!value.startsWith("http")) {
                    continue;
                }
                links.add(value);
            }
            catch (IllegalArgumentException illegalArgumentException) {}
        }
        String text = html.replace("\\/", "/").replace("\\u0026", "&");
        Matcher embedded = EMBEDDED_URL.matcher(text);
        while (embedded.find()) {
            String value = trimUrl(embedded.group());
            if (value == null) {
                continue;
            }
            links.add(value);
        }
        Matcher relative = RELATIVE_ASSET.matcher(text);
        while (relative.find()) {
            String candidate = relative.group(1);
            if (!PackageScanner.PACKAGE_EXTENSIONS.contains(AssetPicker.extension(candidate))) {
                continue;
            }
            try {
                URI absolute = base.resolve(URI.create(candidate));
                String value = absolute.toString();
                if (value.startsWith("http")) {
                    links.add(value);
                }
            }
            catch (IllegalArgumentException illegalArgumentException) {}
        }
        return new ArrayList<String>(links);
    }

    /**
     * 去掉 URL 尾部的标点与转义残留，只保留安装包直链。
     *
     * @param raw 原始匹配文本
     * @return 规范化 URL，非安装包返回 null
     */
    private static String trimUrl(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        while (!value.isEmpty() && ",;)]}、，。；".indexOf(value.charAt(value.length() - 1)) >= 0) {
            value = value.substring(0, value.length() - 1);
        }
        if (value.isEmpty() || !PackageScanner.PACKAGE_EXTENSIONS.contains(AssetPicker.extension(value))) {
            return null;
        }
        return value;
    }

    public static Set<String> extractVersions(String text) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        if (text == null) {
            return out;
        }
        Matcher matcher = Pattern.compile("(?:^|[\\s_\\-\\[\\(>\"'])(?:[vV]|[vV]er\\.?|version[-_ ]?)?(\\d{1,5}(?:\\.\\d{1,5}){1,4})(?=$|[\\s_\\-.\\]\\)<\"'])").matcher(text);
        while (matcher.find()) {
            out.add(matcher.group(1));
        }
        return out;
    }

    public static String assetVersion(String url, String ... productNames) {
        String path = PageAnalyzer.pathOf(url);
        if (path == null) {
            return null;
        }
        String file = path.substring(path.lastIndexOf(47) + 1);
        if (!PackageScanner.PACKAGE_EXTENSIONS.contains(AssetPicker.extension(file))) {
            return null;
        }
        if (!PageAnalyzer.assetMatchesProduct(url, productNames)) {
            return null;
        }
        ParsedPackage parsed = FileNameParser.parse(file);
        if (parsed.hasVersion() && parsed.version().matches("\\d{1,5}(?:\\.\\d{1,5}){1,3}[a-zA-Z0-9]*|\\d{4,10}")) {
            return parsed.version();
        }
        int lastSlash = path.lastIndexOf(47);
        if (lastSlash <= 0) {
            return null;
        }
        String parent = path.substring(0, lastSlash);
        return (parent = parent.substring(parent.lastIndexOf(47) + 1)).matches("[vV]?\\d{1,5}(?:\\.\\d{1,5}){1,3}") ? parent.replaceFirst("^[vV]", "") : null;
    }

    public static boolean assetMatchesProduct(String url, String ... productNames) {
        String path = PageAnalyzer.pathOf(url);
        if (path == null) {
            return false;
        }
        String file = path.substring(path.lastIndexOf(47) + 1);
        if (!PackageScanner.PACKAGE_EXTENSIONS.contains(AssetPicker.extension(file))) {
            return false;
        }
        String parsedName = PageAnalyzer.normalizeProduct(FileNameParser.parse(file).name());
        if (productNames == null || productNames.length == 0) {
            return true;
        }
        for (String name : productNames) {
            String suffix;
            String normalized = PageAnalyzer.normalizeProduct(name);
            if (normalized.isEmpty() || !parsedName.startsWith(normalized) || !(suffix = parsedName.substring(normalized.length())).isEmpty() && !suffix.matches("(?:(?:user|system)?(?:setup|installer|install|portable|release)|x8664|x64|amd64|arm64|aarch64|win64|win32)+")) {
                continue;
            }
            return true;
        }
        return false;
    }

    public static Set<String> structuredVersions(String html, String ... productNames) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        if (html == null || productNames == null || productNames.length == 0) {
            return out;
        }
        Matcher scripts = Pattern.compile("<script\\b[^>]*type\\s*=\\s*[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>", 34).matcher(html);
        while (scripts.find()) {
            try {
                PageAnalyzer.collectProductVersions(JSON.readTree(scripts.group(1)), productNames, out);
            }
            catch (Exception exception) {}
        }
        return out;
    }

    public static String title(String html) {
        if (html == null) {
            return "";
        }
        Matcher matcher = TITLE.matcher(html);
        if (matcher.find()) {
            return matcher.group(1).replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        }
        return "";
    }

    private static void collectProductVersions(JsonNode node, String[] productNames, Set<String> out) {
        if (node == null) {
            return;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                PageAnalyzer.collectProductVersions(item, productNames, out);
            }
            return;
        }
        if (!node.isObject()) {
            return;
        }
        if (PageAnalyzer.isProductType(node.path("@type"))) {
            String name = PageAnalyzer.normalizeProduct(node.path("name").asText(""));
            for (String product : productNames) {
                if (name.isEmpty() || !name.equals(PageAnalyzer.normalizeProduct(product))) {
                    continue;
                }
                String version = node.path("softwareVersion").asText("").replaceFirst("^[vV]", "");
                if (!version.matches("\\d{1,5}(?:\\.\\d{1,5}){1,3}(?:[a-zA-Z][a-zA-Z0-9.-]*)?")) {
                    break;
                }
                out.add(version);
                break;
            }
        }
        PageAnalyzer.collectProductVersions(node.get("@graph"), productNames, out);
        PageAnalyzer.collectProductVersions(node.get("mainEntity"), productNames, out);
    }

    private static boolean isProductType(JsonNode type) {
        if (type == null) {
            return false;
        }
        if (type.isArray()) {
            for (JsonNode item : type) {
                if (!PageAnalyzer.isProductType(item)) {
                    continue;
                }
                return true;
            }
            return false;
        }
        if (!type.isTextual()) {
            return false;
        }
        String value = type.asText().replaceFirst("^https?://schema\\.org/", "");
        return "SoftwareApplication".equals(value) || "Product".equals(value);
    }

    private static String normalizeProduct(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
    }

    /**
     * 取 URL 的路径部分（小写化由调用方决定）。
     *
     * <p>文件名可能带未编码的 {@code [ ]} 等字符（如 {@code _sogou_pinyin_[Release]_1.2.3.exe}），
     * 此时 {@link URI#create(String)} 会抛异常，退化为手工切分而不是判定为「不是安装包」。</p>
     *
     * @param url 地址
     * @return 路径，解析失败返回 null
     */
    public static String pathOf(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        if (!url.contains("://")) {
            return url;
        }
        try {
            return URI.create(url).getPath();
        }
        catch (IllegalArgumentException e) {
            // 文件名里带未编码的 [ ] 等字符（如 _sogou_pinyin_[Release]_1.2.3.exe）时 URI 解析失败，
            // 退化为手工切分，不能因此判定「不是安装包」
            return manualPath(url);
        }
    }

    /**
     * 手工截取 URL 路径（scheme://authority/path?query#fragment）。
     *
     * @param url 地址
     * @return 路径；无路径时返回 {@code /}
     */
    private static String manualPath(String url) {
        int scheme = url.indexOf("://");
        int start = url.indexOf('/', scheme + 3);
        if (start < 0) {
            return "/";
        }
        int end = url.length();
        int query = url.indexOf('?', start);
        if (query >= 0 && query < end) {
            end = query;
        }
        int fragment = url.indexOf('#', start);
        if (fragment >= 0 && fragment < end) {
            end = fragment;
        }
        return url.substring(start, end);
    }
}

