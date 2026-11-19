package com.chua.starter.system.pojo.message;

import com.chua.starter.account.template.store.SysAiChannelMessageTemplate;
import com.chua.starter.system.validator.group.AddGroup;
import com.chua.starter.system.validator.group.UpdateGroup;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.List;

/**
 * 消息模板视图对象
 *
 * <p>模板数据源为账号侧统一模板库（{@code sys_ai_channel_message_template}）。
 * 本 VO 保持历史 {@code /v2/message/template} 接口的字段名不变，
 * 仅模板标识从数值主键改为模板库的字符串 UUID。</p>
 *
 * @since 4.0.0.59
 * @author CH
 */
@Schema(description = "消息模板")
public record MessageTemplateVO(
        /**
         * 模板标识（模板库 UUID，更新时必填）
         */
        @NotBlank(groups = {UpdateGroup.class})
        @Schema(description = "模板标识")
        String sysMessageTemplateId,
        /**
         * 模板编码（同种类内唯一；短信同步场景即运营商模板码）
         */
        @NotBlank(groups = {AddGroup.class, UpdateGroup.class})
        @Schema(description = "模板编码")
        String sysMessageTemplateCode,
        /**
         * 模板名称
         */
        @Schema(description = "模板名称")
        String sysMessageTemplateName,
        /**
         * 模板标题（邮件主题；短信为空）
         */
        @Schema(description = "模板标题")
        String sysMessageTemplateTitle,
        /**
         * 模板内容（可含 {{var}} 占位符）
         */
        @NotBlank(groups = {AddGroup.class, UpdateGroup.class})
        @Schema(description = "模板内容")
        String sysMessageTemplateContent,
        /**
         * 消息渠道: EMAIL/SMS
         */
        @Schema(description = "消息渠道: EMAIL/SMS")
        String sysMessageChannel,
        /**
         * 内容类型: text/html/markdown（模板库统一按 text 处理）
         */
        @Schema(description = "内容类型: text/html/markdown")
        String sysMessageTemplateType,
        /**
         * 回调地址（保留字段，暂不启用）
         */
        @Schema(description = "回调地址")
        String sysMessageTemplateCallbackUrl,
        /**
         * 排序号
         */
        @Schema(description = "排序号")
        Integer sysMessageTemplateSort,
        /**
         * 备注（保留字段，暂不启用）
         */
        @Schema(description = "备注")
        String sysMessageTemplateRemark,
        /**
         * 0禁用 1启用
         */
        @Schema(description = "0禁用 1启用")
        Integer sysMessageTemplateStatus,
        /**
         * 外部/运营商模板码（与模板编码同值）
         */
        @Schema(description = "外部/运营商模板码")
        String sysMessageExternalCode,
        /**
         * 模板变量说明(逗号分隔变量名)
         */
        @Schema(description = "模板变量说明(逗号分隔变量名)")
        String sysMessageParamSchema
) {

    /**
     * 模板库实体转视图对象。
     *
     * @param template 模板库实体
     * @return 视图对象；入参为空返回 {@code null}
     */
    public static MessageTemplateVO from(SysAiChannelMessageTemplate template) {
        if (template == null) {
            return null;
        }
        List<String> variables = template.getTemplateVariables();
        return new MessageTemplateVO(
                template.getTemplateId(),
                template.getTemplateCode(),
                template.getTemplateName(),
                template.getTemplateSubject(),
                template.getTemplateContent(),
                template.getTemplateKind(),
                "text",
                null,
                template.getTemplateSortOrder(),
                null,
                template.getTemplateEnabled() == null || template.getTemplateEnabled() ? 1 : 0,
                template.getTemplateCode(),
                variables == null ? null : String.join(",", variables)
        );
    }

    /**
     * 视图对象转模板库实体（新增 / 更新共用，主键为空表示新增）。
     *
     * @return 模板库实体
     */
    public SysAiChannelMessageTemplate toAccountTemplate() {
        SysAiChannelMessageTemplate target = new SysAiChannelMessageTemplate();
        target.setTemplateId(sysMessageTemplateId);
        target.setTemplateKind(sysMessageChannel);
        target.setTemplateCode(sysMessageTemplateCode);
        target.setTemplateName(sysMessageTemplateName);
        target.setTemplateSubject(sysMessageTemplateTitle);
        target.setTemplateContent(sysMessageTemplateContent);
        target.setTemplateEnabled(sysMessageTemplateStatus == null || sysMessageTemplateStatus != 0);
        target.setTemplateSortOrder(sysMessageTemplateSort == null ? 0 : sysMessageTemplateSort);
        target.setTemplateVariables(splitVariables(sysMessageParamSchema));
        return target;
    }

    /**
     * 拆分变量说明为变量清单。
     *
     * @param schema 逗号分隔的变量名
     * @return 变量清单；入参为空返回 {@code null}
     */
    private static List<String> splitVariables(String schema) {
        if (schema == null || schema.isBlank()) {
            return null;
        }
        List<String> variables = new ArrayList<>();
        for (String item : schema.split(",")) {
            String name = item.trim();
            if (!name.isEmpty()) {
                variables.add(name);
            }
        }
        return variables;
    }
}
