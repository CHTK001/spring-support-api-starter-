package com.chua.starter.release.support.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** StreamPark 连接配置。未配置 base-url 时，StreamPark 能力保持明确的未配置降级。 */
@ConfigurationProperties(prefix = "plugin.release.streampark")
public class ReleaseStreamParkProperties {

    private String baseUrl = "";
    private String token = "";
    private long teamId;
    private int connectTimeoutSeconds = 5;
    private int readTimeoutSeconds = 15;

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token == null ? "" : token.trim();
    }

    public long getTeamId() {
        return teamId;
    }

    public void setTeamId(long teamId) {
        this.teamId = Math.max(0, teamId);
    }

    public int getConnectTimeoutSeconds() {
        return connectTimeoutSeconds;
    }

    public void setConnectTimeoutSeconds(int connectTimeoutSeconds) {
        this.connectTimeoutSeconds = Math.max(1, Math.min(connectTimeoutSeconds, 60));
    }

    public int getReadTimeoutSeconds() {
        return readTimeoutSeconds;
    }

    public void setReadTimeoutSeconds(int readTimeoutSeconds) {
        this.readTimeoutSeconds = Math.max(1, Math.min(readTimeoutSeconds, 120));
    }

    public boolean configured() {
        return !baseUrl.isBlank();
    }
}
