package com.chua.starter.message.support.template.store;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 短信 / 邮件消息模板持久化实体（统一消息模板表）。
 *
 * <p>统一落在消息模块的 {@code sys_message_template} 表，不再使用历史上的
 * {@code sys_ai_channel_message_template} 独立表。模板用于把渠道收到的原始消息
 * 渲染成渠道管理页可读的展示文本（{@code display}），并支持在页面里自定义与选择：</p>
 * <ul>
 *   <li>{@code kind}：模板种类（{@code SMS} / {@code EMAIL}），对应 {@code sys_message_channel}；</li>
 *   <li>{@code code}：稳定编码，同一种类内唯一，便于脚本与前端引用；</li>
 *   <li>{@code content} / {@code subject}：正文与邮件主题，变量占位写作 {@code {{变量名}}}；</li>
 *   <li>{@code variables}：模板声明的变量名清单（逗号分隔，落 {@code sys_message_param_schema}）；</li>
 *   <li>{@code defaultTemplate}：同一种类的默认模板标记（有且仅有一条生效）。</li>
 * </ul>
 *
 * <p>字段与 {@code sys_message_template} 的列一一对应，扩展字段（提供商、内容类型、
 * 外部模板码、回调地址、分类、备注等）由同表的 {@code SysMessageTemplate} 维护。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Data
@TableName("sys_message_template")
public class SysAiChannelMessageTemplate implements Serializable {

    /**
     * 串行版本
     */
    private static final long serialVersionUID = 1L;

    /**
     * 模板标识（复用统一表自增主键）
     */
    @TableId(value = "sys_message_template_id", type = IdType.AUTO)
    private Integer templateId;

    /**
     * 模板种类（SMS / EMAIL），落 {@code sys_message_channel}
     */
    @TableField("sys_message_channel")
    private String templateKind;

    /**
     * 模板名称（展示用）
     */
    @TableField("sys_message_template_name")
    private String templateName;

    /**
     * 模板编码（同一种类内唯一）
     */
    @TableField("sys_message_template_code")
    private String templateCode;

    /**
     * 邮件主题（仅 EMAIL 使用，可含变量），落 {@code sys_message_template_title}
     */
    @TableField("sys_message_template_title")
    private String templateSubject;

    /**
     * 模板正文（可含 {{变量}} 占位）
     */
    @TableField("sys_message_template_content")
    private String templateContent;

    /**
     * 模板声明的变量名清单（逗号分隔，落 {@code sys_message_param_schema}）
     */
    @TableField("sys_message_param_schema")
    private String templateVariables;

    /**
     * 是否为该种类的默认模板
     */
    @TableField("sys_message_template_default")
    private Boolean templateDefault;

    /**
     * 是否启用
     */
    @TableField("sys_message_template_status")
    private Boolean templateEnabled;

    /**
     * 排序号（升序展示）
     */
    @TableField("sys_message_template_sort")
    private Integer templateSortOrder;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime templateCreatedAt;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime templateUpdatedAt;
}
