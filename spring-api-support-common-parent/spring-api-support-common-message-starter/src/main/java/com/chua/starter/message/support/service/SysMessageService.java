package com.chua.starter.message.support.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.task.message.MessageResponse;
import com.chua.starter.message.support.entity.SysMessageLog;
import com.chua.starter.message.support.entity.SysMessageProvider;
import com.chua.starter.message.support.entity.SysMessageTemplate;
import com.chua.starter.message.support.pojo.ChannelInfo;
import com.chua.starter.message.support.pojo.MessageContentSendRequest;
import com.chua.starter.message.support.pojo.MessageRecipientStatsVO;
import com.chua.starter.message.support.pojo.MessageSendRequest;
import com.chua.starter.message.support.pojo.SendByCodeRequest;
import com.chua.starter.message.support.pojo.TemplatePreviewRequest;
import com.chua.starter.message.support.pojo.TemplatePreviewResponse;

import java.util.List;
import java.util.Map;

/**
 * 消息推送服务：消息提供商、模板、统一发送编排与推送日志。
 *
 * <p>完整消息业务归 message 模块：模板规则由 {@link com.chua.starter.message.support.template.MessageTemplateService}
 * 统一实现；账号凭据经 MailboxService 从账号模块读取；用户与角色数据经平台 UserQuery 契约读取；
 * 站内消息留痕经 SysMessageStationService 完成。</p>
 *
 * @author CH
 * @since 2026/08/03
 */
public interface SysMessageService {

    IPage<SysMessageProvider> pageForProvider(SysMessageProvider provider, long page, long pageSize);

    List<SysMessageProvider> listForProvider();

    List<ChannelInfo> listChannels();

    ReturnResult<SysMessageProvider> saveProvider(SysMessageProvider provider);

    ReturnResult<Boolean> updateProvider(SysMessageProvider provider);

    ReturnResult<Boolean> deleteProvider(Integer providerId);

    IPage<SysMessageTemplate> pageForTemplate(SysMessageTemplate template, long page, long pageSize);

    List<SysMessageTemplate> listForTemplate();

    ReturnResult<SysMessageTemplate> saveTemplate(SysMessageTemplate template);

    ReturnResult<Boolean> updateTemplate(SysMessageTemplate template);

    ReturnResult<Boolean> deleteTemplate(Integer templateId);

    ReturnResult<List<MessageResponse>> send(MessageSendRequest request);

    ReturnResult<List<MessageResponse>> sendByCode(SendByCodeRequest request);

    boolean verificationAvailable(Integer templateId, String channel);

    /**
     * 按模板编码解析可用的验证码模板 ID。
     *
     * @param code    模板编码（sys_message_template_code）
     * @param channel 渠道（SMS / EMAIL）
     * @return 可用模板 ID；编码为空、模板停用或渠道不匹配时返回 null
     */
    Integer verificationTemplateIdByCode(String code, String channel);

    ReturnResult<List<MessageResponse>> sendVerification(MessageSendRequest request);

    ReturnResult<List<MessageResponse>> sendContent(MessageContentSendRequest request);

    ReturnResult<Integer> syncTemplate(Integer providerId);

    ReturnResult<Integer> syncTemplates(String channel);

    IPage<SysMessageLog> pageForLog(SysMessageLog log, long page, long pageSize);

    ReturnResult<TemplatePreviewResponse> previewTemplate(TemplatePreviewRequest request);

    String[] renderByCode(String templateCode, Map<String, String> variables);

    ReturnResult<Integer> cleanLog(java.time.LocalDateTime beforeTime);

    ReturnResult<Boolean> markLogRead(String token);

    MessageRecipientStatsVO recipientStats(Long sysMessageId);
}
