package com.chua.starter.message.support.api;

import com.chua.starter.message.support.entity.SysMessageTemplate;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

/**
 * 消息模板出参/入参。
 *
 * <p>控制器与 {@code SysMessageService} 之间流转的模板视图；与实体
 * {@link SysMessageTemplate} 一一对应，{@link #from} / {@link #toTemplate} 互转。
 * 校验分组：新增走 {@code AddGroup}、修改走 {@code UpdateGroup}，由
 * {@code MessageTemplateVO} 组件注解声明、控制器 {@code @Validated} 触发生效。</p>
 *
 * @param sysMessageTemplateId 模板ID
 * @param sysMessageProviderId 提供商ID
 * @param sysMessageTemplateCode 模板编码
 * @param sysMessageTemplateName 模板名称
 * @param sysMessageTemplateTitle 标题
 * @param sysMessageTemplateContent 内容
 * @param sysMessageChannel 渠道: EMAIL/SMS
 * @param sysMessageTemplateType 类型: text/html/markdown
 * @param sysMessageTemplateCallbackUrl 回调地址
 * @param sysMessageTemplateSort 排序
 * @param sysMessageTemplateRemark 备注
 * @param sysMessageTemplateStatus 0禁用 1启用
 * @param sysMessageExternalCode 外部/运营商模板码
 * @param sysMessageParamSchema 模板参数结构
 * @param sysMessageTemplateVariables 模板变量清单
 * @param sysMessageTemplateCategory 分类
 * @param sysMessageTemplateDefault 是否默认 0否 1是
 * @param createTime 创建时间
 * @param updateTime 修改时间
 * @author CH
 * @since 4.0.0.52
 */
public record MessageTemplateVO(
        @Schema(description = "模板ID")
        @NotBlank(groups = com.chua.starter.message.support.validation.UpdateGroup.class)
        String sysMessageTemplateId,
        @Schema(description = "提供商ID")
        Integer sysMessageProviderId,
        @Schema(description = "模板编码")
        @NotBlank(groups = {com.chua.starter.message.support.validation.AddGroup.class,
                com.chua.starter.message.support.validation.UpdateGroup.class})
        String sysMessageTemplateCode,
        @Schema(description = "模板名称")
        String sysMessageTemplateName,
        @Schema(description = "标题")
        String sysMessageTemplateTitle,
        @Schema(description = "内容")
        @NotBlank(groups = {com.chua.starter.message.support.validation.AddGroup.class,
                com.chua.starter.message.support.validation.UpdateGroup.class})
        String sysMessageTemplateContent,
        @Schema(description = "渠道: EMAIL/SMS")
        String sysMessageChannel,
        @Schema(description = "类型: text/html/markdown")
        String sysMessageTemplateType,
        @Schema(description = "回调地址")
        String sysMessageTemplateCallbackUrl,
        @Schema(description = "排序")
        Integer sysMessageTemplateSort,
        @Schema(description = "备注")
        String sysMessageTemplateRemark,
        @Schema(description = "0禁用 1启用")
        Integer sysMessageTemplateStatus,
        @Schema(description = "外部/运营商模板码")
        String sysMessageExternalCode,
        @Schema(description = "模板参数结构")
        String sysMessageParamSchema,
        @Schema(description = "模板变量清单")
        String sysMessageTemplateVariables,
        @Schema(description = "分类")
        Integer sysMessageTemplateCategory,
        @Schema(description = "是否默认 0否 1是")
        Integer sysMessageTemplateDefault,
        @Schema(description = "创建时间")
        LocalDateTime createTime,
        @Schema(description = "修改时间")
        LocalDateTime updateTime) {

    /**
     * 空条件（分页查询默认条件）。
     *
     * @return 全空模板视图
     */
    public static MessageTemplateVO empty() {
        return new MessageTemplateVO(null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null);
    }

    /**
     * 实体转视图。
     *
     * @param template 模板实体
     * @return 视图；实体为空返回 {@code null}
     */
    public static MessageTemplateVO from(SysMessageTemplate template) {
        if (template == null) {
            return null;
        }
        return new MessageTemplateVO(
                String.valueOf(template.getSysMessageTemplateId()),
                template.getSysMessageProviderId(),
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
                template.getSysMessageExternalCode(),
                template.getSysMessageParamSchema(),
                template.getSysMessageTemplateVariables(),
                template.getSysMessageTemplateCategory(),
                template.getSysMessageTemplateDefault(),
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
        template.setSysMessageTemplateId(
                com.chua.starter.message.support.template.MessageTemplateService.parseId(sysMessageTemplateId));
        template.setSysMessageProviderId(sysMessageProviderId);
        template.setSysMessageChannel(sysMessageChannel);
        template.setSysMessageTemplateCode(sysMessageTemplateCode);
        template.setSysMessageTemplateName(sysMessageTemplateName);
        template.setSysMessageTemplateTitle(sysMessageTemplateTitle);
        template.setSysMessageTemplateContent(sysMessageTemplateContent);
        template.setSysMessageTemplateType(sysMessageTemplateType);
        template.setSysMessageTemplateCallbackUrl(sysMessageTemplateCallbackUrl);
        template.setSysMessageTemplateRemark(sysMessageTemplateRemark);
        template.setSysMessageTemplateStatus(sysMessageTemplateStatus);
        template.setSysMessageTemplateSort(sysMessageTemplateSort);
        template.setSysMessageExternalCode(sysMessageExternalCode);
        template.setSysMessageParamSchema(sysMessageParamSchema);
        template.setSysMessageTemplateVariables(sysMessageTemplateVariables);
        template.setSysMessageTemplateCategory(sysMessageTemplateCategory);
        template.setSysMessageTemplateDefault(sysMessageTemplateDefault);
        return template;
    }
}
