package com.chua.starter.message.support.pojo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * 模板预览请求。
 *
 * @param sysMessageTemplateId 模板标识（字符串形式的正整数）
 * @param params               模板参数
 * @author CH
 * @since 2026/08/03
 */
@Schema(description = "模板预览请求")
public record TemplatePreviewRequest(
        @Schema(description = "模板ID") String sysMessageTemplateId,
        @Schema(description = "模板参数") Map<String, Object> params) {
}
