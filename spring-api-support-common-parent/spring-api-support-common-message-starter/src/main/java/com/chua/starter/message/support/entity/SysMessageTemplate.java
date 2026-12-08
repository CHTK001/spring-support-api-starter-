package com.chua.starter.message.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.chua.starter.mybatis.pojo.SysBase;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 消息模板实体
 * <p>
 * 对应表 sys_message_template，是发送、收信展示与模板管理共用的唯一持久化实体。
 * </p>
 *
 * @since 2026/08/03
 * @author CH
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_message_template")
public class SysMessageTemplate extends SysBase {

    /**
     * 模板标识 - 主键自增
     */
    @TableId(value = "sys_message_template_id", type = IdType.AUTO)
    private Integer sysMessageTemplateId;

    /**
     * 提供商标识，关联 sys_message_provider。
     */
    private Integer sysMessageProviderId;

    /**
     * 模板编码 - 模板唯一标识
     */
    private String sysMessageTemplateCode;

    /**
     * 模板名称
     */
    private String sysMessageTemplateName;

    /**
     * 内容类型：text、html、markdown；渠道单独保存。
     */
    private String sysMessageTemplateType;

    /** 邮件主题，支持与正文相同的变量占位符。 */
    private String sysMessageTemplateTitle;

    /** 消息渠道，如 EMAIL、SMS、PLATFORM。 */
    private String sysMessageChannel;

    /** 厂商侧模板编码，与内部稳定编码分别保存。 */
    private String sysMessageExternalCode;

    /** 参数结构定义，保留调用方提交的 JSON Schema。 */
    private String sysMessageParamSchema;

    /** 变量名清单，逗号分隔，包含正文、主题及额外声明的变量。 */
    private String sysMessageTemplateVariables;

    /**
     * 子类型 - 短信通知/验证码等
     */
    private Integer sysMessageTemplateCategory;

    /**
     * 模板内容 - 模板内容，变量用${var}表示
     */
    private String sysMessageTemplateContent;

    /**
     * 回调地址 - 邮件状态回调URL
     */
    private String sysMessageTemplateCallbackUrl;

    /**
     * 是否删除 - 0:未删除, 1:已删除
     */
    private Integer sysMessageTemplateDelete;

    /**
     * 是否启用 - 0:禁用, 1:启用
     */
    private Integer sysMessageTemplateStatus;

    /**
     * 模板优先级
     */
    private Integer sysMessageTemplateSort;

    /**
     * 是否默认 - 0:否, 1:是
     */
    private Integer sysMessageTemplateDefault;

    /**
     * 备注说明
     */
    private String sysMessageTemplateRemark;
}
