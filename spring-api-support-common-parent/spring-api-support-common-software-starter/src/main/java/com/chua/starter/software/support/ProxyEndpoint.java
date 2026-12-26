package com.chua.starter.software.support;

/**
 * 软件模块 HTTP 代理配置的解析结果（{@code host:port}）。
 *
 * <p>配置项 {@code software.http.proxy} 同时用于提供商检查与文件下载：留空表示直连；
 * 解析失败返回 {@code null}，由调用方决定是否记录告警。统一解析避免两处各自切分字符串。</p>
 *
 * @param host 代理主机
 * @param port 代理端口（1-65535）
 */
public record ProxyEndpoint(String host, int port) {

    /**
     * 解析 {@code host:port} 形式的代理配置。
     *
     * @param raw 原始配置值
     * @return 合法配置返回解析结果；空值或格式非法返回 {@code null}
     */
    public static ProxyEndpoint parse(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        int index = text.lastIndexOf(':');
        if (index <= 0 || index == text.length() - 1) {
            return null;
        }
        try {
            int port = Integer.parseInt(text.substring(index + 1).trim());
            if (port <= 0 || port > 65535) {
                return null;
            }
            return new ProxyEndpoint(text.substring(0, index).trim(), port);
        }
        catch (NumberFormatException e) {
            return null;
        }
    }
}
