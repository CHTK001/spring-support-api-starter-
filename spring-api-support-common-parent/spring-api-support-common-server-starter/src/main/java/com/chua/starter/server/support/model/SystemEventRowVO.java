package com.chua.starter.server.support.model;

/**
 * 主机系统事件 / 日志行视图（主机资产「系统事件」页签，只读）。
 *
 * <p>三平台统一口径：</p>
 * <ul>
 *   <li>Windows：事件查看器通道（System / Application / Security）的近期事件，{@code Get-WinEvent}；</li>
 *   <li>Linux：{@code journalctl -o json} 近期条目（拿不到时回退 /var/log/syslog、/var/log/messages、dmesg 文本）；</li>
 *   <li>macOS：{@code log show --style compact} 统一日志近期条目。</li>
 * </ul>
 * <p>级别归一为 critical / error / warning / info / verbose（纯文本回退按关键字推断），拿不到的字段留空串不编造。</p>
 *
 * @param time    事件时间（Windows/journald 为 yyyy-MM-dd HH:mm:ss；syslog 文本回退保留原始月日时间）
 * @param level   归一化级别：critical / error / warning / info / verbose
 * @param source  来源（Windows ProviderName / Linux SYSLOG_IDENTIFIER 或进程名 / macOS 发送方）
 * @param channel 通道（Windows LogName / journald / syslog / dmesg / unified log）
 * @param eventId 事件 ID（Windows Event ID / macOS 空 / Linux 空）
 * @param message 事件消息（已去首尾空白，Windows 截断到 1500 字符防超长）
 * @author CH
 * @since 4.0.0.61
 */
public record SystemEventRowVO(
        String time,
        String level,
        String source,
        String channel,
        String eventId,
        String message) {
}
