package com.chua.starter.message.support.template;

import com.chua.starter.message.support.entity.SysMessageTemplate;

import java.time.LocalDateTime;

/**
 * 渠道模板视图（按渠道取模板时的最小出参）。
 *
 * <p>与实体 {@link SysMessageTemplate} 互转（{@link #from} / {@link #toTemplate}）：
 * 模板 ID、渠道（kind）、名称、编码、标题、内容、变量、默认/启用布尔位与排序。</p>
 *
 * @param templateId      模板 ID
 * @param templateKind    渠道标识
 * @param templateName    模板名称
 * @param templateCode    模板编码
 * @param templateSubject 标题
 * @param templateContent 内容
 * @param templateVariables 模板变量
 * @param templateDefault 是否默认（true=1）
 * @param templateEnabled 是否启用（true=1）
 * @param templateSortOrder 排序号
 * @param templateCreatedAt 创建时间
 * @param templateUpdatedAt 修改时间
 * @author CH
 * @since 4.0.0.52
 */
public record ChannelMessageTemplate(
        Integer templateId,
        String templateKind,
        String templateName,
        String templateCode,
        String templateSubject,
        String templateContent,
        String templateVariables,
        Boolean templateDefault,
        Boolean templateEnabled,
        Integer templateSortOrder,
        LocalDateTime templateCreatedAt,
        LocalDateTime templateUpdatedAt) {

    /**
     * 实体转视图。
     *
     * @param template 模板实体
     * @return 渠道模板视图
     */
    public static ChannelMessageTemplate from(SysMessageTemplate template) {
        return new ChannelMessageTemplate(
                template.getSysMessageTemplateId(),
                template.getSysMessageChannel(),
                template.getSysMessageTemplateName(),
                template.getSysMessageTemplateCode(),
                template.getSysMessageTemplateTitle(),
                template.getSysMessageTemplateContent(),
                template.getSysMessageTemplateVariables(),
                Integer.valueOf(1).equals(template.getSysMessageTemplateDefault()),
                Integer.valueOf(1).equals(template.getSysMessageTemplateStatus()),
                template.getSysMessageTemplateSort(),
                template.getCreateTime(),
                template.getUpdateTime());
    }

    /**
     * 视图转实体。
     *
     * @return 模板实体
     */
    public SysMessageTemplate toTemplate() {
        SysMessageTemplate template = new SysMessageTemplate();
        template.setSysMessageTemplateId(templateId);
        template.setSysMessageChannel(templateKind);
        template.setSysMessageTemplateName(templateName);
        template.setSysMessageTemplateCode(templateCode);
        template.setSysMessageTemplateTitle(templateSubject);
        template.setSysMessageTemplateContent(templateContent);
        template.setSysMessageTemplateVariables(templateVariables);
        template.setSysMessageTemplateDefault(templateDefault == null ? null : (templateDefault ? 1 : 0));
        template.setSysMessageTemplateStatus(templateEnabled == null ? null : (templateEnabled ? 1 : 0));
        template.setSysMessageTemplateSort(templateSortOrder);
        return template;
    }
}
