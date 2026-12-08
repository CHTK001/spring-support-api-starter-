package com.chua.starter.message.support.pojo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 模板预览响应。
 *
 * @param sysMessageTemplateId 模板标识
 * @param title                渲染后的标题
 * @param content              渲染后的内容
 * @param unresolvedParams     未填充的占位符
 * @param complete             占位符是否全部填充
 * @param builtInVars          内置变量清单（前端提示用）
 * @author CH
 * @since 2026/08/03
 */
@Schema(description = "模板预览响应")
public record TemplatePreviewResponse(
        @Schema(description = "模板ID") String sysMessageTemplateId,
        @Schema(description = "渲染后的标题") String title,
        @Schema(description = "渲染后的内容") String content,
        @Schema(description = "未填充的占位符") List<String> unresolvedParams,
        @Schema(description = "是否完整") Boolean complete,
        @Schema(description = "内置变量清单") List<String> builtInVars) {
}
