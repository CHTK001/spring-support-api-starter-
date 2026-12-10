package com.chua.starter.software.http;

import com.chua.common.support.network.client.ClientRequest;
import com.chua.common.support.network.client.ClientResponse;
import com.chua.common.support.network.client.HttpClient;
import com.chua.common.support.network.client.HttpClientFactory;
import com.chua.common.support.network.http.HttpMethod;
import com.chua.starter.common.support.software.SoftwareHttp;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SoftwareHttpClient
implements SoftwareHttp {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareHttpClient.class);
    private static final int DEFAULT_MAX_PAGE_BYTES = 0x400000;
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private int connectTimeoutMillis = 10000;
    private int readTimeoutMillis = 30000;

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
        return client.execute(request);
    }

    public void setConnectTimeoutMillis(int connectTimeoutMillis) {
        this.connectTimeoutMillis = connectTimeoutMillis;
    }

    public void setReadTimeoutMillis(int readTimeoutMillis) {
        this.readTimeoutMillis = readTimeoutMillis;
    }
}

