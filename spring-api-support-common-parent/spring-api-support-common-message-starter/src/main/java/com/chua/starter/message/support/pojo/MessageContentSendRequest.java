package com.chua.starter.message.support.pojo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * 按内容发送消息请求。
 *
 * <p>兼容两套历史契约：{@code sysMessageProviderId} 走消息提供商直发；
 * {@code channel} 为老版按渠道直发入口（邮件/短信已收紧为必须走模板）。</p>
 *
 * @param sysMessageProviderId 提供商ID（直发时使用）
 * @param channel              消息渠道（老版按渠道直发入口）
 * @param target               接收人
 * @param subject              消息标题
 * @param content              消息内容
 * @param params               消息参数
 * @author CH
 * @since 2026/08/03
 */
@Schema(description = "按内容发送请求")
public record MessageContentSendRequest(
        @Schema(description = "提供商ID") Integer sysMessageProviderId,
        @Schema(description = "消息渠道") String channel,
        @Schema(description = "接收人") List<String> target,
        @Schema(description = "消息标题") String subject,
        @Schema(description = "消息内容") String content,
        @Schema(description = "消息参数") Map<String, Object> params) {
}
