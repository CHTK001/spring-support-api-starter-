package com.chua.starter.software.service;

import com.chua.starter.software.entity.SwProvider;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 提供商图标服务（服务端取图）。
 *
 * <p>用途：提供商卡片需要显示官网图标，但浏览器所在机器往往连不通官网
 * （实测本机对 {@code https://www.7-zip.org/favicon.ico} 直连返回 000），
 * 而部署机（194）可以直连。因此由服务端按 {@code logoUrl} / 官网域名抓取
 * {@code favicon.ico} 等候选，带缓存返回给前端，前端不再直连外网。</p>
 *
 * <p>安全约束：只访问 http(s)、只取图片响应、限制字节数、拒绝回环/内网地址
 * （避免被用作 SSRF 跳板），并且只按库内已登记的官网地址抓取。</p>
 */
@Service
public class ProviderLogoService {

    private static final Logger log = LoggerFactory.getLogger(ProviderLogoService.class);

    /** 单张图标最大字节数，超过即放弃。 */
    private static final int MAX_BYTES = 512 * 1024;

    /** 成功缓存时长。 */
    private static final Duration TTL = Duration.ofHours(24);

    /** 失败缓存时长：避免每次打开列表都对同一站点重试。 */
    private static final Duration NEGATIVE_TTL = Duration.ofMinutes(10);

    private final SoftwareProviderService providerService;

    private final HttpClient http;

    private final Map<Long, CachedLogo> cache = new ConcurrentHashMap<>();

    public ProviderLogoService(SoftwareProviderService providerService) {
        this.providerService = providerService;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /** 图标字节与内容类型。 */
    public record Logo(byte[] bytes, String contentType) {
    }

    private record CachedLogo(Logo logo, long expireAt) {
    }

    /**
     * 读取提供商图标；取不到返回 {@code null}（前端回落到首字母图块）。
     *
     * @param providerId 提供商主键
     * @return 图标内容或 {@code null}
     */
    public Logo load(Long providerId) {
        if (providerId == null) {
            return null;
        }
        CachedLogo cached = cache.get(providerId);
        if (cached != null && cached.expireAt() > System.currentTimeMillis()) {
            return cached.logo();
        }
        SwProvider provider = this.providerService.get(providerId);
        Logo logo = provider == null ? null : this.resolve(provider);
        long ttl = logo == null ? NEGATIVE_TTL.toMillis() : TTL.toMillis();
        cache.put(providerId, new CachedLogo(logo, System.currentTimeMillis() + ttl));
        return logo;
    }

    /** 清空缓存（提供商被编辑后由调用方按需触发，当前保留为运维入口）。 */
    public void evict(Long providerId) {
        if (providerId == null) {
            cache.clear();
        } else {
            cache.remove(providerId);
        }
    }

    private Logo resolve(SwProvider provider) {
        for (String candidate : this.candidates(provider)) {
            Logo logo = this.fetch(candidate);
            if (logo != null) {
                return logo;
            }
        }
        return null;
    }

    /**
     * 候选地址：显式 logoUrl 优先，其后是官网 origin 下的常用图标文件。
     *
     * @param provider 提供商
     * @return 有序候选地址
     */
    private List<String> candidates(SwProvider provider) {
        Set<String> urls = new LinkedHashSet<>();
        String explicit = this.trim(provider.getLogoUrl());
        if (explicit.startsWith("http://") || explicit.startsWith("https://")) {
            urls.add(explicit);
        }
        String site = this.trim(provider.getOfficialSite());
        String origin = this.origin(site);
        if (origin != null) {
            urls.add(origin + "/favicon.ico");
            urls.add(origin + "/apple-touch-icon.png");
            urls.add(origin + "/favicon.png");
        }
        return new ArrayList<>(urls);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String origin(String site) {
        if (site.isEmpty()) {
            return null;
        }
        try {
            URI uri = URI.create(site);
            String scheme = uri.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                return null;
            }
            if (uri.getHost() == null) {
                return null;
            }
            int port = uri.getPort();
            String suffix = port > 0 ? ":" + port : "";
            return scheme.toLowerCase() + "://" + uri.getHost() + suffix;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Logo fetch(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (RuntimeException e) {
            return null;
        }
        if (!this.isPublicHost(uri.getHost())) {
            return null;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "software-provider-logo/1.0")
                    .header("Accept", "image/*")
                    .GET()
                    .build();
            HttpResponse<InputStream> response = this.http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() / 100 != 2) {
                return null;
            }
            String contentType = response.headers().firstValue("content-type").orElse("image/x-icon");
            if (!contentType.toLowerCase().startsWith("image/")) {
                return null;
            }
            try (InputStream in = response.body()) {
                byte[] bytes = this.readLimited(in);
                return bytes.length == 0 ? null : new Logo(bytes, contentType);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            log.debug("[software-logo] 抓取失败: url={}, error={}", url, e.getMessage());
            return null;
        }
    }

    private byte[] readLimited(InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(4096);
        byte[] buffer = new byte[4096];
        int total = 0;
        int read;
        while ((read = in.read(buffer)) >= 0) {
            total += read;
            if (total > MAX_BYTES) {
                return new byte[0];
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /**
     * 只允许公网地址：拒绝回环、内网、链路本地与多播地址，避免 SSRF。
     *
     * @param host 主机名
     * @return 是否可访问
     */
    private boolean isPublicHost(String host) {
        if (host == null || host.isBlank()) {
            return false;
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(host)) {
                if (address.isLoopbackAddress()
                        || address.isSiteLocalAddress()
                        || address.isLinkLocalAddress()
                        || address.isAnyLocalAddress()
                        || address.isMulticastAddress()) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
