package com.chua.starter.software.http;

import com.chua.common.support.network.client.ClientRequest;
import com.chua.common.support.network.client.ClientResponse;
import com.chua.common.support.network.client.HttpClient;
import com.chua.common.support.network.client.HttpClientFactory;
import com.chua.common.support.network.http.HttpMethod;
import com.chua.starter.common.support.software.SoftwareHttp;
import com.chua.starter.software.service.SoftwareSettingService;
import com.chua.starter.software.support.ProxyEndpoint;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * {@link SoftwareHttp} 的宿主实现：统一 UA、超时、重定向与 GitHub 令牌。
 *
 * <p>GitHub API 匿名限流为每小时 60 次，配置 {@code software.github.token}
 * 后对 {@code api.github.com} 请求自动附带 {@code Authorization: Bearer}，
 * 提到 5000 次/小时；其它站点不加，避免把令牌发给第三方。</p>
 */
@Component
public class SoftwareHttpClient
implements SoftwareHttp {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareHttpClient.class);
    private static final int DEFAULT_MAX_PAGE_BYTES = 0x400000;
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final String GITHUB_HOST = "api.github.com";
    private final SoftwareSettingService settingService;
    private int connectTimeoutMillis = 10000;
    private int readTimeoutMillis = 30000;

    public SoftwareHttpClient(SoftwareSettingService settingService) {
        this.settingService = settingService;
    }

    public String getText(String url, int maxBytes) throws IOException {
        ClientResponse response = this.request(url, HttpMethod.GET);
        if (response == null) {
            throw new IOException("\u8bf7\u6c42\u65e0\u54cd\u5e94: " + url);
        }
        if (response.getStatusCode() < 200 || response.getStatusCode() >= 400) {
            throw new IOException("HTTP " + response.getStatusCode() + ": " + url);
        }
        byte[] body = response.getBody();
        if (body == null || body.length == 0) {
            return "";
        }
        int limit = maxBytes > 0 ? Math.min(maxBytes, body.length) : body.length;
        return new String(body, 0, limit, StandardCharsets.UTF_8);
    }

    public String getTextQuiet(String url, int maxBytes) {
        try {
            return this.getText(url, maxBytes);
        }
        catch (Exception e) {
            log.debug("[software] \u83b7\u53d6\u6587\u672c\u5931\u8d25: url={}, error={}", (Object)url, (Object)e.getMessage());
            return null;
        }
    }

    public long contentLength(String url) {
        try {
            ClientResponse response = this.request(url, HttpMethod.HEAD);
            if (response == null) {
                return -1L;
            }
            int status = response.getStatusCode();
            if (status < 200 || status >= 400) {
                return -1L;
            }
            String length = response.getHeader("Content-Length");
            if (length == null || length.isBlank()) {
                return -1L;
            }
            long value = Long.parseLong(length.trim());
            return value > 0L ? value : -1L;
        }
        catch (Exception e) {
            log.debug("[software] \u63a2\u6d4b\u957f\u5ea6\u5931\u8d25: url={}, error={}", (Object)url, (Object)e.getMessage());
            return -1L;
        }
    }

    public int maxPageBytes() {
        return 0x400000;
    }

    private ClientResponse request(String url, HttpMethod method) {
        HttpClient client = HttpClientFactory.getClient();
        ClientRequest request = ClientRequest.of((String)url, (HttpMethod)method);
        request.setConnectTimeout((long)this.connectTimeoutMillis);
        request.setReadTimeout((long)this.readTimeoutMillis);
        request.setFollowRedirects(true);
        request.header("User-Agent", USER_AGENT);
        request.header("Accept", "application/json, text/html, */*");
        try {
            ProxyEndpoint proxy = ProxyEndpoint.parse(this.settingService.get(SoftwareSettingService.KEY_PROXY));
            if (proxy != null) {
                request.setProxy(proxy.host(), proxy.port());
            }
        } catch (Exception e) {
            log.debug("[software] \u4ee3\u7406\u914d\u7f6e\u8bfb\u53d6\u5931\u8d25: {}", (Object)e.getMessage());
        }
        String token = this.githubToken();
        if (!token.isEmpty() && this.isGithubApi(url)) {
            request.header("Authorization", "Bearer " + token);
            request.header("X-GitHub-Api-Version", "2022-11-28");
        }
        return client.execute(request);
    }

    /**
     * GitHub 令牌：来自设置 {@code software.github.token}，未配置返回空串。
     *
     * @return 令牌
     */
    private String githubToken() {
        try {
            String token = this.settingService.get(SoftwareSettingService.KEY_GITHUB_TOKEN);
            return token == null ? "" : token.trim();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 是否 GitHub API（只对该域发送令牌，避免泄漏给第三方站点）。
     *
     * @param url 请求地址
     * @return 是否 GitHub API
     */
    private boolean isGithubApi(String url) {
        try {
            String host = URI.create(url).getHost();
            return host != null && GITHUB_HOST.equalsIgnoreCase(host);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public void setConnectTimeoutMillis(int connectTimeoutMillis) {
        this.connectTimeoutMillis = connectTimeoutMillis;
    }

    public void setReadTimeoutMillis(int readTimeoutMillis) {
        this.readTimeoutMillis = readTimeoutMillis;
    }
}

