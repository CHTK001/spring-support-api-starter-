package com.chua.starter.system.pojo.message;

import com.chua.starter.message.support.entity.SysMessageTemplate;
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
    public static MessageTemplateVO from(SysMessageTemplate template) {
        if (template == null) {
            return null;
        }
        return new MessageTemplateVO(
                template.getSysMessageTemplateId() == null ? null : String.valueOf(template.getSysMessageTemplateId()),
                template.getSysMessageTemplateCode(),
                template.getSysMessageTemplateName(),
                template.getSysMessageTemplateTitle(),
                template.getSysMessageTemplateContent(),
                template.getSysMessageChannel(),
                template.getSysMessageTemplateType(),
                template.getSysMessageTemplateCallbackUrl(),
                template.getSysMessageTemplateSort(),
                template.getSysMessageTemplateRemark(),
                template.getSysMessageTemplateStatus(),
                template.getSysMessageExternalCode() == null
                        ? template.getSysMessageTemplateCode() : template.getSysMessageExternalCode(),
                template.getSysMessageParamSchema() == null
                        ? template.getSysMessageTemplateVariables() : template.getSysMessageParamSchema()
        );
    }

    /**
     * 视图对象转模板库实体（新增 / 更新共用，主键为空表示新增）。
     *
     * @return 模板库实体
     */
    public SysMessageTemplate toAccountTemplate() {
        SysMessageTemplate target = new SysMessageTemplate();
        target.setSysMessageTemplateId(parseId(sysMessageTemplateId));
        target.setSysMessageChannel(sysMessageChannel);
        target.setSysMessageTemplateCode(sysMessageTemplateCode);
        target.setSysMessageTemplateName(sysMessageTemplateName);
        target.setSysMessageTemplateTitle(sysMessageTemplateTitle);
        target.setSysMessageTemplateContent(sysMessageTemplateContent);
        target.setSysMessageTemplateType(sysMessageTemplateType);
        target.setSysMessageTemplateCallbackUrl(sysMessageTemplateCallbackUrl);
        target.setSysMessageTemplateStatus(sysMessageTemplateStatus == null ? 1 : sysMessageTemplateStatus);
        target.setSysMessageTemplateSort(sysMessageTemplateSort == null ? 0 : sysMessageTemplateSort);
        target.setSysMessageTemplateRemark(sysMessageTemplateRemark);
        target.setSysMessageExternalCode(sysMessageExternalCode);
        target.setSysMessageParamSchema(sysMessageParamSchema);
        return target;
    }

    /**
     * 解析字符串模板标识为统一表自增主键。
     *
     * @param templateId 模板标识
     * @return 主键；为空或非法返回 {@code null}
     */
    private static Integer parseId(String templateId) {
        if (templateId == null || templateId.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(templateId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
