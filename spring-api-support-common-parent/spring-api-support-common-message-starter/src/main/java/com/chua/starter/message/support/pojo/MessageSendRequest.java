package com.chua.starter.message.support.pojo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * 按模板发送消息请求。
 *
 * <p>保留既有前端契约：接收人为字符串列表，模板标识为字符串形式的正整数标识，
 * 也兼容按模板编码发送（见 {@code /send/by-code}）。</p>
 *
 * @param target               接收人
 * @param sysMessageTemplateId 模板标识
 * @param subject              消息标题
 * @param params               消息参数
 * @author CH
 * @since 2026/08/03
 */
@Schema(description = "消息发送请求")
public record MessageSendRequest(
        @Schema(description = "接收人") List<String> target,
        @Schema(description = "模板ID") String sysMessageTemplateId,
        @Schema(description = "消息标题") String subject,
        @Schema(description = "消息参数") Map<String, Object> params) {
}
