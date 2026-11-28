package com.chua.starter.signin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 签到成功推送配置
 *
 * <p>签到成功一律发布 {@link com.chua.starter.signin.event.SignInSuccessEvent}，
 * 是否额外向用户实时推送由 {@link #protocol()} 决定：</p>
 * <ul>
 *   <li>{@code none}（默认）：只发布事件，不推送，宿主自行订阅处理；</li>
 *   <li>{@code socket}：事件到达后经宿主提供的
 *       {@code SocketSessionTemplate} 推送到前端（具体协议由部署壳选择的实现决定）。</li>
 * </ul>
 *
 * <p>配置示例：</p>
 * <pre>{@code
 * plugin:
 *   signin:
 *     push:
 *       protocol: socket
 *       module: signin
 *       event: done
 * }</pre>
 *
 * @param protocol 推送协议开关，默认 none
 * @param module   前端订阅模块名，默认 signin
 * @param event    前端订阅事件名，默认 done
 * @author CH
 * @since 4.0.0.51
 */
@ConfigurationProperties(prefix = "plugin.signin.push")
public record SignInPushProperties(
        @DefaultValue("none") Protocol protocol,
        @DefaultValue("signin") String module,
        @DefaultValue("done") String event) {

    /**
     * 推送协议
     */
    public enum Protocol {

        /**
         * 不推送，仅发布事件
         */
        NONE,

        /**
         * 经 SocketSessionTemplate 推送，具体协议由部署壳选择
         */
        SOCKET
    }
}
