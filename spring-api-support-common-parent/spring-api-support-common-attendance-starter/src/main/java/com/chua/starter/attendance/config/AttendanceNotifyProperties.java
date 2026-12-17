package com.chua.starter.attendance.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 打卡成功通知配置（走 message-starter 的消息渠道）。
 *
 * <ul>
 *   <li>{@code enabled}：默认 true；</li>
 *   <li>{@code provider}：默认 {@code station}（message-starter 的站内事件通知，
 *       socket {@code message}/{@code push}）；可换成 {@code webhook} / {@code dispatcher}；</li>
 *   <li>{@code subject}：通知标题。</li>
 * </ul>
 *
 * <pre>{@code
 * plugin:
 *   attendance:
 *     notify:
 *       enabled: true
 *       provider: station
 *       subject: 打卡成功
 * }</pre>
 *
 * <p>宿主未装配 message-starter 时取不到 {@code MessagePush} 实现，只记 debug 日志，
 * 不影响打卡结果。</p>
 *
 * @param enabled  是否发送通知
 * @param provider 消息渠道（SPI 名称）
 * @param subject  通知标题
 * @author CH
 * @since 4.0.0.51
 */
@ConfigurationProperties(prefix = "plugin.attendance.notify")
public record AttendanceNotifyProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("station") String provider,
        @DefaultValue("打卡成功") String subject) {
}
