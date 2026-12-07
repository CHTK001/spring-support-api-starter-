package com.chua.starter.monitor.support.model.speedtest;

/**
 * 测速目标（对外视图）。
 *
 * @param ip       目标 IP
 * @param port     目标端口
 * @param label    展示名（互联网目标为「城市 · 运营商」）
 * @param category 来源分类：LAN / INTERNET
 * @author CH
 * @since 4.0.0.51
 */
public record SpeedTestTargetVO(String ip, int port, String label, String category) {
}