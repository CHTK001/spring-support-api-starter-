package com.chua.starter.signin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 签到成功通知配置（走 message-starter 的消息渠道）。
 *
 * <p>签到成功一律发布 {@code SignInSuccessEvent}；本配置决定是否再用
 * {@code MessagePush} 发一条站内通知。</p>
 *
 * <ul>
 *   <li>{@code enabled}：默认 true——装了 message-starter 就发；</li>
 *   <li>{@code provider}：默认 {@code station}，即 message-starter 的站内事件通知
 *       （socket {@code message}/{@code push}，前端订阅后以事件形式到达）；
 *       可改成 {@code webhook} / {@code dispatcher} 等已注册实现；</li>
 *   <li>{@code subject}：通知标题。</li>
 * </ul>
 *
 * <pre>{@code
 * plugin:
 *   signin:
 *     notify:
 *       enabled: true
 *       provider: station
 *       subject: 签到成功
 * }</pre>
 *
 * <p>宿主未装配 message-starter 时，{@code MessagePush} 取不到实现，
 * 只记 debug 日志，不影响签到结果。</p>
 *
 * @param enabled  是否发送通知
 * @param provider 消息渠道（SPI 名称）
 * @param subject  通知标题
 * @author CH
 * @since 4.0.0.51
 */
@ConfigurationProperties(prefix = "plugin.signin.notify")
public record SignInNotifyProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("station") String provider,
        @DefaultValue("签到成功") String subject) {
}
