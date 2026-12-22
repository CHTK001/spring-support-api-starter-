package com.chua.starter.message.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.lang.json.Json;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.task.message.MessagePush;
import com.chua.common.support.task.message.MessageRequest;
import com.chua.common.support.task.message.MessageResponse;
import com.chua.common.support.task.message.TemplateInfo;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.constant.Constant;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import com.chua.starter.common.support.user.UserContact;
import com.chua.starter.common.support.user.UserQuery;
import com.chua.starter.entity.service.SysMessage;
import com.chua.starter.entity.system.SysMessageRecipient;
import com.chua.starter.message.support.configuration.MessageTrackProperties;
import com.chua.starter.message.support.entity.SysMessageLog;
import com.chua.starter.message.support.entity.SysMessageProvider;
import com.chua.starter.message.support.entity.SysMessageTemplate;
import com.chua.starter.email.support.mail.MailboxService;
import com.chua.starter.message.support.mail.SmsTemplateSyncService;
import com.chua.starter.message.support.mapper.SysMessageLogMapper;
import com.chua.starter.message.support.mapper.SysMessageProviderMapper;
import com.chua.starter.message.support.pojo.ChannelInfo;
import com.chua.starter.message.support.pojo.MessageContentSendRequest;
import com.chua.starter.message.support.pojo.MessageRecipientStatsVO;
import com.chua.starter.message.support.pojo.MessageSendRequest;
import com.chua.starter.message.support.pojo.SendByCodeRequest;
import com.chua.starter.message.support.pojo.TemplatePreviewRequest;
import com.chua.starter.message.support.pojo.TemplatePreviewResponse;
import com.chua.starter.message.support.service.SysMessageService;
import com.chua.starter.message.support.service.SysMessageStationService;
import com.chua.starter.message.support.template.MessageTemplateService;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * 消息推送服务：提供商管理、模板管理、统一发送编排与推送日志。
 *
 * <p>模板规则唯一落点是 {@link MessageTemplateService}；邮件 / 短信凭据统一经
 * {@link MailboxService} 从账号模块读取；用户与角色联系人经 {@link UserQuery} 读取；
 * 站内消息留痕与送达记录经 {@link SysMessageStationService} 写入。本类只做编排，
 * 不访问 system 的 Mapper，也不在消息模块外重复实现模板 / 用户业务。</p>
 *
 * @author CH
 * @since 2026/08/03
 */
@Slf4j
@Service("messagePushService")
@RequiredArgsConstructor
public class SysMessageServiceImpl implements SysMessageService {

    private static final String CODE_SUCCESS = "SUCCESS";
    private static final String CODE_FAILURE = "FAILURE";
    private static final String CONTENT_TYPE_TEXT = "text";
    private static final String CHANNEL_EMAIL = "EMAIL";
    private static final String CHANNEL_SMS = "SMS";

    /** 内置时间变量格式（不可变且线程安全，类级复用避免每次渲染重解析） */
    private static final DateTimeFormatter BUILT_IN_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** 日志字段长度上限，对齐 sys_message_log 列定义。 */
    private static final int TARGET_MAX_LENGTH = 255;
    private static final int CHANNEL_MAX_LENGTH = 64;
    private static final int SUBJECT_MAX_LENGTH = 512;
    private static final int MESSAGE_MAX_LENGTH = 1000;
    private static final int MESSAGE_ID_MAX_LENGTH = 255;

    /** 内置模板变量：前端 tip 展示。 */
    private static final List<String> BUILT_IN_VARS = List.of("date", "time");

    private final SysMessageProviderMapper sysMessageProviderMapper;
    private final SysMessageLogMapper sysMessageLogMapper;
    private final MessageTrackProperties messageTrackProperties;
    private final MessageTemplateService templateService;
    private final MailboxService mailboxService;
    private final SmsTemplateSyncService smsTemplateSyncService;
    private final SysMessageStationService stationService;
    private final ObjectProvider<AuthService> authServiceProvider;
    private final ObjectProvider<UserQuery> userQueryProvider;

    /** 日志走共享有界执行器，避免同类自调用绕过异步代理。 */
    @Resource(name = Constant.DEFAULT_EXECUTOR_TASK)
    private Executor messageLogExecutor;

    @Override
    public IPage<SysMessageProvider> pageForProvider(SysMessageProvider provider, long page, long pageSize) {
        LambdaQueryWrapper<SysMessageProvider> wrapper = Wrappers.<SysMessageProvider>lambdaQuery()
                .eq(SysMessageProvider::getSysMessageProviderDelete, 0)
                .eq(provider.getSysMessageProviderId() != null,
                        SysMessageProvider::getSysMessageProviderId, provider.getSysMessageProviderId())
                .eq(StringUtils.isNotBlank(provider.getSysMessageProviderType()),
                        SysMessageProvider::getSysMessageProviderType, provider.getSysMessageProviderType())
                .like(StringUtils.isNotBlank(provider.getSysMessageProviderName()),
                        SysMessageProvider::getSysMessageProviderName, provider.getSysMessageProviderName())
                .like(StringUtils.isNotBlank(provider.getSysMessageProviderCode()),
                        SysMessageProvider::getSysMessageProviderCode, provider.getSysMessageProviderCode())
                .orderByAsc(SysMessageProvider::getSysMessageProviderSort);
        return sysMessageProviderMapper.selectPage(new Page<>(page, pageSize), wrapper);
    }

    @Override
    public List<SysMessageProvider> listForProvider() {
        return sysMessageProviderMapper.selectList(Wrappers.<SysMessageProvider>lambdaQuery()
                .eq(SysMessageProvider::getSysMessageProviderDelete, 0)
                .eq(SysMessageProvider::getSysMessageProviderStatus, 1)
                .orderByAsc(SysMessageProvider::getSysMessageProviderSort));
    }

    @Override
    public List<ChannelInfo> listChannels() {
        List<ChannelInfo> result = new ArrayList<>();
        ServiceProvider.of(MessagePush.class).forDefinitionEach(definition -> result.add(new ChannelInfo(
                definition.getName(), definition.getDescribe(), definition.getDescribeType(),
                definition.getDescribeDetail(), definition.getSupportedTypes())));
        result.sort(Comparator.comparing(ChannelInfo::channel));
        return result;
    }

    @Override
    public ReturnResult<SysMessageProvider> saveProvider(SysMessageProvider provider) {
        if (StringUtils.isBlank(provider.getSysMessageProviderCode())) {
            return ReturnResult.illegal("提供商编码不能为空");
        }
        if (StringUtils.isBlank(provider.getSysMessageProviderName())) {
            return ReturnResult.illegal("提供商名称不能为空");
        }
        Long count = sysMessageProviderMapper.selectCount(Wrappers.<SysMessageProvider>lambdaQuery()
                .eq(SysMessageProvider::getSysMessageProviderCode, provider.getSysMessageProviderCode()));
        if (count != null && count > 0) {
            return ReturnResult.illegal("提供商编码已存在: " + provider.getSysMessageProviderCode());
        }
        provider.setSysMessageProviderDelete(0);
        if (provider.getSysMessageProviderStatus() == null) {
            provider.setSysMessageProviderStatus(1);
        }
        sysMessageProviderMapper.insert(provider);
        return ReturnResult.of(provider);
    }

    @Override
    public ReturnResult<Boolean> updateProvider(SysMessageProvider provider) {
        if (provider.getSysMessageProviderId() == null) {
            return ReturnResult.illegal("提供商ID不能为空");
        }
        if (StringUtils.isNotBlank(provider.getSysMessageProviderCode())) {
            Long count = sysMessageProviderMapper.selectCount(Wrappers.<SysMessageProvider>lambdaQuery()
                    .eq(SysMessageProvider::getSysMessageProviderCode, provider.getSysMessageProviderCode())
                    .ne(SysMessageProvider::getSysMessageProviderId, provider.getSysMessageProviderId()));
            if (count != null && count > 0) {
                return ReturnResult.illegal("提供商编码已存在: " + provider.getSysMessageProviderCode());
            }
        }
        return ReturnResult.of(sysMessageProviderMapper.updateById(provider) > 0);
    }

    @Override
    public ReturnResult<Boolean> deleteProvider(Integer providerId) {
        if (providerId == null) {
            return ReturnResult.illegal("提供商信息不存在");
        }
        SysMessageProvider provider = new SysMessageProvider();
        provider.setSysMessageProviderId(providerId);
        provider.setSysMessageProviderDelete(1);
        return ReturnResult.of(sysMessageProviderMapper.updateById(provider) > 0);
    }

    @Override
    public IPage<SysMessageTemplate> pageForTemplate(SysMessageTemplate template, long page, long pageSize) {
        SysMessageTemplate c = template == null ? new SysMessageTemplate() : template;
        return templateService.page(new Page<>(Math.max(page, 1), Math.max(pageSize, 1)),
                c.getSysMessageTemplateName(), c.getSysMessageTemplateCode(),
                c.getSysMessageChannel(), c.getSysMessageTemplateType(), c.getSysMessageTemplateStatus());
    }

    @Override
    public List<SysMessageTemplate> listForTemplate() {
        return templateService.list(null).stream()
                .filter(item -> Integer.valueOf(1).equals(item.getSysMessageTemplateStatus()))
                .toList();
    }

    @Override
    public ReturnResult<SysMessageTemplate> saveTemplate(SysMessageTemplate template) {
        try {
            return ReturnResult.of(templateService.save(template));
        } catch (RuntimeException e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Boolean> updateTemplate(SysMessageTemplate template) {
        try {
            templateService.save(template);
            return ReturnResult.ok(Boolean.TRUE);
        } catch (RuntimeException e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Boolean> deleteTemplate(Integer templateId) {
        if (templateId == null) {
            return ReturnResult.illegal("模板ID不能为空");
        }
        try {
            return ReturnResult.of(templateService.delete(String.valueOf(templateId)));
        } catch (RuntimeException e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<List<MessageResponse>> send(MessageSendRequest request) {
        if (request == null || StringUtils.isBlank(request.sysMessageTemplateId())) {
            return ReturnResult.illegal("模板ID不能为空");
        }
        if (isEmpty(request.target())) {
            return ReturnResult.illegal("接收人不能为空");
        }
        String id = request.sysMessageTemplateId().trim();
        SysMessageTemplate template = id.matches("\\d+")
                ? templateService.getById(id) : templateService.findByCode(id);
        if (template == null) {
            return ReturnResult.error("模板不存在");
        }
        return doSendByTemplate(template, request.target(), request.subject(), request.params());
    }

    @Override
    public ReturnResult<List<MessageResponse>> sendByCode(SendByCodeRequest request) {
        if (request == null || StringUtils.isBlank(request.templateCode())) {
            return ReturnResult.illegal("模板编码不能为空");
        }
        SysMessageTemplate template = templateService.findByCode(request.templateCode().trim());
        if (template == null) {
            return ReturnResult.error("模板不存在");
        }
        String channel = normalizeChannel(template.getSysMessageChannel());
        List<String> targets = resolveRecipients(channel, request.roleKeys(), request.targets(), request.target());
        if (isEmpty(targets)) {
            return ReturnResult.illegal("未解析到有效接收人(请选择角色或填写接收人)");
        }
        return doSendByTemplate(template, targets, null, request.params());
    }

    /**
     * 按角色编码解析接收人，并与手工填写的接收人合并去重。
     * 用户与角色数据只经 {@link UserQuery} 契约读取。
     */
    private List<String> resolveRecipients(String channel, List<String> roleKeys,
                                           List<String> extraTargets, String singleTarget) {
        Set<String> result = new LinkedHashSet<>();
        if (extraTargets != null) {
            for (String target : extraTargets) {
                if (StringUtils.isNotBlank(target)) {
                    result.add(target.trim());
                }
            }
        }
        if (StringUtils.isNotBlank(singleTarget)) {
            result.add(singleTarget.trim());
        }
        UserQuery userQuery = userQueryProvider.getIfAvailable();
        if (userQuery == null || roleKeys == null || roleKeys.isEmpty()) {
            return new ArrayList<>(result);
        }
        boolean wantEmail = CHANNEL_EMAIL.equalsIgnoreCase(channel);
        for (UserContact contact : userQuery.findContactsByRoleKeys(roleKeys)) {
            String address = wantEmail ? contact.email() : contact.phone();
            if (StringUtils.isNotBlank(address)) {
                result.add(address.trim());
            }
        }
        return new ArrayList<>(result);
    }

    @Override
    public boolean verificationAvailable(Integer templateId, String channel) {
        if (templateId == null || StringUtils.isBlank(channel)) {
            return false;
        }
        SysMessageTemplate template = templateService.getById(String.valueOf(templateId));
        if (template == null || !Integer.valueOf(1).equals(template.getSysMessageTemplateStatus())) {
            return false;
        }
        Integer providerId = template.getSysMessageProviderId();
        if (providerId == null) {
            return false;
        }
        SysMessageProvider provider = sysMessageProviderMapper.selectById(providerId);
        return provider != null && Integer.valueOf(1).equals(provider.getSysMessageProviderStatus())
                && Integer.valueOf(0).equals(provider.getSysMessageProviderDelete())
                && channel.equalsIgnoreCase(normalizeChannel(provider.getSysMessageProviderType()));
    }

    @Override
    public Integer verificationTemplateIdByCode(String code, String channel) {
        if (StringUtils.isBlank(code) || StringUtils.isBlank(channel)) {
            return null;
        }
        SysMessageTemplate template = templateService.findByCode(code.trim());
        if (template == null || !Integer.valueOf(1).equals(template.getSysMessageTemplateStatus())) {
            return null;
        }
        Integer templateId = template.getSysMessageTemplateId();
        return verificationAvailable(templateId, channel) ? templateId : null;
    }

    @Override
    public ReturnResult<List<MessageResponse>> sendVerification(MessageSendRequest request) {
        if (request == null || isEmpty(request.target()) || request.target().size() != 1
                || StringUtils.isBlank(request.target().getFirst())) {
            return ReturnResult.illegal("验证码必须且只能指定一个接收人");
        }
        SysMessageTemplate template = templateService.getById(request.sysMessageTemplateId());
        if (template == null || !Integer.valueOf(1).equals(template.getSysMessageTemplateStatus())) {
            return ReturnResult.error("短信验证码模板未配置或不可用");
        }
        return doSendByTemplate(template, request.target(), "验证码通知", request.params());
    }

    @Override
    public ReturnResult<List<MessageResponse>> sendContent(MessageContentSendRequest request) {
        if (request == null) {
            return ReturnResult.illegal("发送请求不能为空");
        }
        if (request.sysMessageProviderId() == null) {
            return ReturnResult.illegal("提供商ID不能为空");
        }
        if (isEmpty(request.target())) {
            return ReturnResult.illegal("接收人不能为空");
        }
        if (StringUtils.isBlank(request.content())) {
            return ReturnResult.illegal("消息内容不能为空");
        }
        SysMessageProvider provider = sysMessageProviderMapper.selectById(request.sysMessageProviderId());
        if (provider == null) {
            return ReturnResult.error("消息提供商未配置");
        }
        if (Integer.valueOf(0).equals(provider.getSysMessageProviderStatus())) {
            return ReturnResult.error("消息提供商已停用");
        }
        String channel = resolveChannel(provider);
        boolean sms = CHANNEL_SMS.equalsIgnoreCase(channel)
                || CHANNEL_SMS.equalsIgnoreCase(provider.getSysMessageProviderType());
        // 邮件仍只允许模板（本入口没有邮件凭据注入）；短信支持「自有内容」与「模板 ID」两种
        if (!sms && (CHANNEL_EMAIL.equalsIgnoreCase(channel)
                || CHANNEL_EMAIL.equalsIgnoreCase(provider.getSysMessageProviderType()))) {
            return ReturnResult.error("邮件必须通过模板发送，不支持自由内容");
        }
        MessagePush messagePush;
        if (sms) {
            try {
                // 短信凭据归账号侧（邮箱工作台），与模板发送共用同一通道
                messagePush = mailboxService.smsPush(null);
            } catch (RuntimeException e) {
                return ReturnResult.error("短信发送未配置：请先在账号管理里添加短信账号并设为默认（" + e.getMessage() + "）");
            }
        } else {
            messagePush = MessagePush.create(channel);
        }
        if (messagePush == null) {
            return ReturnResult.error("暂不支持的消息渠道: " + channel);
        }
        boolean trackable = isTrackable(channel, provider.getSysMessageProviderType());
        String batchId = UUID.randomUUID().toString().replace("-", "");
        // 自有内容同样支持占位符（${var} / {{var}}），由平台模板引擎统一渲染并补内置 date/time
        Map<String, Object> renderParams = withBuiltInVars(request.params());
        Object rendered = templateService.render(channel, "", request.content(), renderParams).get("content");
        String renderedContent = rendered == null ? request.content() : String.valueOf(rendered);
        List<MessageResponse> result = new ArrayList<>(request.target().size());
        for (String target : request.target()) {
            if (StringUtils.isBlank(target)) {
                continue;
            }
            String to = target.trim();
            String trackToken = trackable ? UUID.randomUUID().toString().replace("-", "") : null;
            try {
                MessageResponse response = messagePush.send(MessageRequest.builder()
                        .to(to).subject(request.subject())
                        .content(buildContentWithTrack(trackToken, renderedContent))
                        .contentType(provider.getSysMessageProviderType())
                        .templateParams(toParamMap(renderParams))
                        .extra(channelExtra(provider, channel))
                        .build());
                if (response == null) {
                    response = MessageResponse.failure("消息渠道未返回投递结果");
                }
                result.add(response);
                saveContentLogAsync(channel, to, provider, request, response, trackToken, batchId);
            } catch (Exception e) {
                log.error("按内容发送消息失败, 接收人: {}", to, e);
                MessageResponse failure = MessageResponse.failure(e.getMessage());
                result.add(failure);
                saveContentLogAsync(channel, to, provider, request, failure, trackToken, batchId);
            }
        }
        return ReturnResult.of(result);
    }

    @Override
    public ReturnResult<Integer> syncTemplate(Integer providerId) {
        if (providerId == null) {
            return ReturnResult.illegal("提供商ID不能为空");
        }
        SysMessageProvider provider = sysMessageProviderMapper.selectById(providerId);
        if (provider == null) {
            return ReturnResult.error("消息提供商不存在");
        }
        String channel = resolveChannel(provider);
        if (CHANNEL_SMS.equalsIgnoreCase(channel) || CHANNEL_SMS.equalsIgnoreCase(provider.getSysMessageProviderType())) {
            return ReturnResult.error("短信模板由运营商控制台维护：sms4j 不提供模板枚举，请在运营商控制台登记后手工新增模板");
        }
        MessagePush messagePush = MessagePush.create(channel);
        if (messagePush == null) {
            return ReturnResult.error("暂不支持的消息渠道: " + channel);
        }
        List<TemplateInfo> templates = messagePush.listTemplates();
        if (templates == null || templates.isEmpty()) {
            return ReturnResult.error("提供商未返回可用模板");
        }
        int count = 0;
        for (TemplateInfo info : templates) {
            if (info == null || StringUtils.isBlank(info.id())) {
                continue;
            }
            SysMessageTemplate exists = templateService.findByCode(info.id());
            if (exists != null) {
                exists.setSysMessageTemplateName(info.name());
                exists.setSysMessageTemplateContent(info.content());
                exists.setSysMessageTemplateType(info.type());
                templateService.save(exists);
            } else {
                SysMessageTemplate template = new SysMessageTemplate();
                template.setSysMessageProviderId(providerId);
                template.setSysMessageChannel(channel);
                template.setSysMessageTemplateCode(info.id());
                template.setSysMessageTemplateName(info.name());
                template.setSysMessageTemplateContent(info.content());
                template.setSysMessageTemplateType(info.type());
                template.setSysMessageTemplateStatus(1);
                templateService.save(template);
            }
            count++;
        }
        return ReturnResult.of(count);
    }

    @Override
    public ReturnResult<Integer> syncTemplates(String channel) {
        String ch = StringUtils.isBlank(channel) ? CHANNEL_SMS : channel.trim();
        if (!CHANNEL_EMAIL.equalsIgnoreCase(ch) && !CHANNEL_SMS.equalsIgnoreCase(ch)) {
            return ReturnResult.error("不支持的同步渠道: " + ch + "(仅支持 EMAIL/SMS)");
        }
        Map<String, Object> result;
        try {
            result = smsTemplateSyncService.sync(null, ch);
        } catch (RuntimeException e) {
            return ReturnResult.error(e.getMessage());
        }
        int created = ((Number) result.getOrDefault("created", 0)).intValue();
        int updated = ((Number) result.getOrDefault("updated", 0)).intValue();
        return ReturnResult.ok(created + updated);
    }

    @Override
    public IPage<SysMessageLog> pageForLog(SysMessageLog log, long page, long pageSize) {
        SysMessageLog c = log == null ? new SysMessageLog() : log;
        LambdaQueryWrapper<SysMessageLog> wrapper = Wrappers.<SysMessageLog>lambdaQuery()
                .eq(SysMessageLog::getSysMessageLogDelete, 0)
                .eq(c.getSysMessageLogId() != null, SysMessageLog::getSysMessageLogId, c.getSysMessageLogId())
                .eq(c.getSysMessageTemplateId() != null, SysMessageLog::getSysMessageTemplateId, c.getSysMessageTemplateId())
                .eq(c.getSysMessageProviderId() != null, SysMessageLog::getSysMessageProviderId, c.getSysMessageProviderId())
                .eq(StringUtils.isNotBlank(c.getSysMessageLogChannel()),
                        SysMessageLog::getSysMessageLogChannel, c.getSysMessageLogChannel())
                .like(StringUtils.isNotBlank(c.getSysMessageLogTarget()),
                        SysMessageLog::getSysMessageLogTarget, c.getSysMessageLogTarget())
                .eq(StringUtils.isNotBlank(c.getSysMessageCode()), SysMessageLog::getSysMessageCode, c.getSysMessageCode())
                .eq(c.getSysMessageReadStatus() != null, SysMessageLog::getSysMessageReadStatus, c.getSysMessageReadStatus())
                .orderByDesc(SysMessageLog::getCreateTime);
        return sysMessageLogMapper.selectPage(new Page<>(Math.max(page, 1), Math.max(pageSize, 1)), wrapper);
    }

    @Override
    public ReturnResult<TemplatePreviewResponse> previewTemplate(TemplatePreviewRequest request) {
        if (request == null || StringUtils.isBlank(request.sysMessageTemplateId())) {
            return ReturnResult.illegal("模板ID不能为空");
        }
        SysMessageTemplate template = templateService.getById(request.sysMessageTemplateId());
        if (template == null) {
            return ReturnResult.error("模板不存在");
        }
        Map<String, Object> rendered = templateService.render(
                normalizeChannel(template.getSysMessageChannel()),
                template.getSysMessageTemplateTitle(),
                template.getSysMessageTemplateContent(),
                withBuiltInVars(request.params()));
        @SuppressWarnings("unchecked")
        List<String> unresolved = (List<String>) rendered.get("missing");
        return ReturnResult.ok(new TemplatePreviewResponse(
                String.valueOf(template.getSysMessageTemplateId()),
                (String) rendered.get("subject"),
                (String) rendered.get("content"),
                unresolved,
                unresolved == null || unresolved.isEmpty(),
                BUILT_IN_VARS));
    }

    @Override
    public String[] renderByCode(String templateCode, Map<String, String> variables) {
        if (StringUtils.isBlank(templateCode)) {
            return null;
        }
        SysMessageTemplate template = templateService.findByCode(templateCode.trim());
        if (template == null) {
            return null;
        }
        Map<String, Object> vars = variables == null ? new LinkedHashMap<>() : new LinkedHashMap<>(variables);
        Map<String, Object> rendered = templateService.render(
                normalizeChannel(template.getSysMessageChannel()),
                template.getSysMessageTemplateTitle(), template.getSysMessageTemplateContent(), vars);
        return new String[]{String.valueOf(rendered.get("subject")), String.valueOf(rendered.get("content"))};
    }

    @Override
    public ReturnResult<Integer> cleanLog(LocalDateTime beforeTime) {
        if (beforeTime == null) {
            return ReturnResult.illegal("截止时间不能为空");
        }
        return ReturnResult.of(sysMessageLogMapper.delete(Wrappers.<SysMessageLog>lambdaQuery()
                .le(SysMessageLog::getCreateTime, beforeTime)));
    }

    @Override
    public ReturnResult<Boolean> markLogRead(String token) {
        if (StringUtils.isBlank(token)) {
            return ReturnResult.illegal("追踪标识不能为空");
        }
        SysMessageLog messageLog = sysMessageLogMapper.selectOne(Wrappers.<SysMessageLog>lambdaQuery()
                .eq(SysMessageLog::getSysMessageTrackToken, token));
        if (messageLog == null) {
            return ReturnResult.error("追踪标识不存在");
        }
        if (Integer.valueOf(1).equals(messageLog.getSysMessageReadStatus())) {
            return ReturnResult.ok(Boolean.TRUE);
        }
        SysMessageLog update = new SysMessageLog();
        update.setSysMessageLogId(messageLog.getSysMessageLogId());
        update.setSysMessageReadStatus(1);
        update.setSysMessageReadTime(LocalDateTime.now());
        return ReturnResult.of(sysMessageLogMapper.updateById(update) > 0);
    }

    @Override
    public MessageRecipientStatsVO recipientStats(Long sysMessageId) {
        return stationService.recipientStats(sysMessageId);
    }

    /** 按模板渠道加载凭据、渲染内容并逐接收人投递。 */
    private ReturnResult<List<MessageResponse>> doSendByTemplate(SysMessageTemplate template,
                                                                List<String> targets,
                                                                String overrideSubject,
                                                                Map<String, Object> params) {
        String channel = normalizeChannel(template.getSysMessageChannel());
        if (StringUtils.isBlank(channel)) {
            return ReturnResult.error("模板未配置渠道");
        }
        MessagePush messagePush;
        SysMessageProvider templateProvider = null;
        String externalTemplateId = null;
        if (CHANNEL_EMAIL.equalsIgnoreCase(channel)) {
            try {
                messagePush = mailboxService.mailPush(null);
            } catch (RuntimeException e) {
                return ReturnResult.error("邮件发信未配置，请先在账号管理中添加邮件账号并设为默认：" + e.getMessage());
            }
        } else if (CHANNEL_SMS.equalsIgnoreCase(channel)) {
            externalTemplateId = StringUtils.isBlank(template.getSysMessageExternalCode())
                    ? template.getSysMessageTemplateCode() : template.getSysMessageExternalCode().trim();
            if (StringUtils.isBlank(externalTemplateId)) {
                return ReturnResult.error("短信模板必须配置外部运营商模板码");
            }
            try {
                messagePush = mailboxService.smsPush(null);
            } catch (RuntimeException e) {
                return ReturnResult.error("短信发信未配置，请先在账号管理中添加短信账号并设为默认：" + e.getMessage());
            }
        } else {
            Integer providerId = template.getSysMessageProviderId();
            SysMessageProvider provider = providerId == null ? null : sysMessageProviderMapper.selectById(providerId);
            templateProvider = provider;
            if (provider == null) {
                return ReturnResult.error("不支持的消息渠道: " + channel);
            }
            messagePush = MessagePush.create(resolveChannel(provider));
        }
        if (messagePush == null) {
            return ReturnResult.error("消息渠道初始化失败: " + channel);
        }

        Map<String, Object> renderParams = withBuiltInVars(params);
        String subjectTemplate = StringUtils.isNotBlank(overrideSubject)
                ? overrideSubject : template.getSysMessageTemplateTitle();
        Map<String, Object> rendered = templateService.render(channel, subjectTemplate,
                template.getSysMessageTemplateContent(), renderParams);
        String subject = rendered.get("subject") == null ? "" : String.valueOf(rendered.get("subject"));
        String content = rendered.get("content") == null ? "" : String.valueOf(rendered.get("content"));

        SysMessage platformMessage = recordPlatformMessage(template, channel, subject, content);
        Long sysMessageId = platformMessage == null || platformMessage.getSysMessageId() == null
                ? null : platformMessage.getSysMessageId().longValue();
        String recipientType = CHANNEL_SMS.equalsIgnoreCase(channel)
                ? SysMessageRecipient.TYPE_PHONE : SysMessageRecipient.TYPE_EMAIL;

        String batchId = UUID.randomUUID().toString().replace("-", "");
        List<MessageResponse> results = new ArrayList<>(targets.size());
        for (String target : targets) {
            if (StringUtils.isBlank(target)) {
                continue;
            }
            String to = target.trim();
            MessageResponse response;
            try {
                response = messagePush.send(MessageRequest.builder()
                        .to(to).subject(subject).content(content).contentType(CONTENT_TYPE_TEXT)
                        .templateId(externalTemplateId).templateParams(toParamMap(renderParams))
                        .extra(channelExtra(templateProvider, channel)).build());
                if (response == null) {
                    response = MessageResponse.failure("渠道无返回");
                }
            } catch (Exception e) {
                log.error("消息发送失败, 渠道: {}, 接收人: {}", messagePush.getProvider(), to, e);
                response = MessageResponse.failure(e.getMessage());
            }
            results.add(response);
            saveLog(channel, to, subject, content, renderParams, response, batchId);
            saveRecipient(sysMessageId, recipientType, to, response);
        }
        return ReturnResult.ok(results);
    }

    /** 在站内消息中心留一条 EMAIL/SMS 记录，写入失败不影响投递结果。 */
    private SysMessage recordPlatformMessage(SysMessageTemplate template, String channel,
                                             String subject, String content) {
        try {
            SysMessage message = new SysMessage();
            message.setSysMessageTitle(truncate(subject, 255));
            message.setSysMessageContent(content);
            message.setSysMessageType(SysMessage.Type.NOTICE);
            message.setSysMessageLevel(SysMessage.Level.NORMAL);
            message.setSysMessageChannel(channel);
            message.setSysMessageSenderId(currentUserId());
            message.setSysMessageSenderName("系统");
            message.setSysMessageReceiverId(0);
            message.setSysMessageRead(0);
            message.setSysMessageSendTime(LocalDateTime.now());
            message.setSysMessageStatus(SysMessage.Status.SENT);
            message.setSysMessageBizType("message:" + channel.toLowerCase());
            message.setSysMessageBizId(String.valueOf(template.getSysMessageTemplateId()));
            stationService.saveMessage(message);
            return message;
        } catch (Exception e) {
            log.warn("写站内消息记录失败: {}", e.getMessage());
            return null;
        }
    }

    private void saveRecipient(Long sysMessageId, String recipientType, String address, MessageResponse response) {
        try {
            SysMessageRecipient recipient = new SysMessageRecipient();
            recipient.setSysMessageId(sysMessageId);
            recipient.setRecipientType(recipientType);
            recipient.setRecipientAddress(truncate(address, TARGET_MAX_LENGTH));
            recipient.setDeliveryStatus(response != null && response.isSuccess()
                    ? SysMessageRecipient.DELIVERY_SENT : SysMessageRecipient.DELIVERY_FAILED);
            recipient.setReadStatus(SysMessageRecipient.READ_UNREAD);
            stationService.saveRecipient(recipient);
        } catch (Exception e) {
            log.warn("写接收人送达记录失败: {}", e.getMessage());
        }
    }

    private void saveLog(String channel, String target, String subject, String content,
                         Map<String, Object> params, MessageResponse response, String batchId) {
        try {
            SysMessageLog entity = new SysMessageLog();
            entity.setSysMessageLogTarget(truncate(target, TARGET_MAX_LENGTH));
            entity.setSysMessageLogChannel(truncate(channel, CHANNEL_MAX_LENGTH));
            entity.setSysMessageLogContent(content);
            entity.setSysMessageLogParam(Json.toJson(params));
            entity.setSysMessageLogSubject(truncate(subject, SUBJECT_MAX_LENGTH));
            entity.setSysMessageReadStatus(0);
            entity.setSysMessageBatchId(batchId);
            entity.setSysMessageCode(response.isSuccess() ? CODE_SUCCESS : CODE_FAILURE);
            entity.setSysMessageCost(BigDecimal.valueOf(response.getDurationMillis()));
            entity.setSysMessageMessage(truncate(response.isSuccess()
                            ? (StringUtils.isBlank(response.getErrorMessage()) ? "发送成功" : response.getErrorMessage())
                            : response.getErrorMessage(), MESSAGE_MAX_LENGTH));
            entity.setSysMessageLogMessageId(truncate(response.getMessageId(), MESSAGE_ID_MAX_LENGTH));
            entity.setSysMessageLogDelete(0);
            messageLogExecutor.execute(() -> insertLog(entity));
        } catch (RuntimeException e) {
            log.warn("消息日志未入队: batchId={}, exception={}", batchId, e.getClass().getSimpleName());
        }
    }

    public void saveContentLogAsync(String channel, String target, SysMessageProvider provider,
                                    MessageContentSendRequest request, MessageResponse response,
                                    String trackToken, String batchId) {
        try {
            SysMessageLog entity = new SysMessageLog();
            entity.setSysMessageLogTarget(truncate(target, TARGET_MAX_LENGTH));
            entity.setSysMessageProviderId(provider.getSysMessageProviderId());
            entity.setSysMessageLogChannel(truncate(channel, CHANNEL_MAX_LENGTH));
            entity.setSysMessageLogContent(request.content());
            entity.setSysMessageLogParam(Json.toPrettyJson(request.params()));
            entity.setSysMessageCost(BigDecimal.valueOf(response.getDurationMillis()));
            entity.setSysMessageCode(response.isSuccess() ? CODE_SUCCESS : CODE_FAILURE);
            entity.setSysMessageMessage(truncate(response.getErrorMessage(), MESSAGE_MAX_LENGTH));
            entity.setSysMessageLogSubject(truncate(request.subject(), SUBJECT_MAX_LENGTH));
            entity.setSysMessageLogMessageId(truncate(response.getMessageId(), MESSAGE_ID_MAX_LENGTH));
            entity.setSysMessageBatchId(batchId);
            entity.setSysMessageTrackToken(trackToken);
            entity.setSysMessageReadStatus(trackToken == null ? null : 0);
            entity.setSysMessageLogDelete(0);
            messageLogExecutor.execute(() -> insertLog(entity));
        } catch (RuntimeException e) {
            log.warn("消息日志未入队: batchId={}, exception={}", batchId, e.getClass().getSimpleName());
        }
    }

    private void insertLog(SysMessageLog entity) {
        try {
            sysMessageLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("记录消息推送日志失败, 接收人: {}, 原因: {}", entity.getSysMessageLogTarget(), e.getMessage());
        }
    }

    private Integer currentUserId() {
        try {
            AuthService auth = authServiceProvider.getIfAvailable();
            if (auth == null) {
                return 0;
            }
            CurrentUser user = auth.getCurrentUser();
            if (user == null || StringUtils.isBlank(user.getUserId())) {
                return 0;
            }
            return Integer.parseInt(user.getUserId().trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private Map<String, Object> withBuiltInVars(Map<String, Object> params) {
        Map<String, Object> merged = new LinkedHashMap<>();
        merged.put("date", LocalDate.now().toString());
        merged.put("time", LocalDateTime.now().format(BUILT_IN_TIME_FORMAT
                .withLocale(java.util.Locale.getDefault(java.util.Locale.Category.FORMAT))));
        if (params != null) {
            merged.putAll(params);
        }
        return merged;
    }

    private Map<String, String> toParamMap(Map<String, Object> params) {
        Map<String, String> result = new LinkedHashMap<>();
        if (params != null) {
            params.forEach((key, value) -> result.put(key, value == null ? "" : String.valueOf(value)));
        }
        return result;
    }

    /**
     * 构建渠道扩展参数（最终写入 {@link MessageRequest#getExtra()}）。
     *
     * <p>仅 {@code hook/webhook} 使用：endpoint 取提供商的
     * {@code sysMessageProviderWebhookUrl}，其次 {@code Endpoint}，其次 {@code ApiAddress}；
     * secret 取 {@code sysMessageProviderAppSecret}。其余渠道返回 {@code null}，不改变原行为。</p>
     *
     * @param provider     消息提供商
     * @param routeChannel 归一化后的渠道名
     * @return 扩展参数；无扩展返回 {@code null}
     */
    private Map<String, Object> channelExtra(SysMessageProvider provider, String routeChannel) {
        if (provider == null || !("hook".equalsIgnoreCase(routeChannel) || "webhook".equalsIgnoreCase(routeChannel))) {
            return null;
        }
        Map<String, Object> extra = new LinkedHashMap<>(4);
        String url = firstNotBlank(provider.getSysMessageProviderWebhookUrl(),
                provider.getSysMessageProviderEndpoint(), provider.getSysMessageProviderApiAddress());
        if (StringUtils.isNotBlank(url)) {
            extra.put("endpoint", url);
        }
        if (StringUtils.isNotBlank(provider.getSysMessageProviderAppSecret())) {
            extra.put("secret", provider.getSysMessageProviderAppSecret());
        }
        return extra.isEmpty() ? null : extra;
    }

    /**
     * 取第一个非空字符串。
     *
     * @param values 候选值
     * @return 第一个非空值；全空返回 {@code null}
     */
    private String firstNotBlank(String... values) {
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private String normalizeChannel(String channel) {
        return StringUtils.isBlank(channel) ? "" : channel.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private String resolveChannel(SysMessageProvider provider) {
        return StringUtils.isNotBlank(provider.getSysMessageProviderVender())
                ? provider.getSysMessageProviderVender() : provider.getSysMessageProviderType();
    }

    private boolean isTrackable(String channel, String contentType) {
        if (!messageTrackProperties.isEnabled()) {
            return false;
        }
        boolean email = "email".equalsIgnoreCase(channel) || "smtp".equalsIgnoreCase(channel);
        boolean html = "html".equalsIgnoreCase(contentType) || "text/html".equalsIgnoreCase(contentType)
                || CHANNEL_EMAIL.equalsIgnoreCase(contentType);
        return email && html;
    }

    private String buildContentWithTrack(String trackToken, String content) {
        if (StringUtils.isBlank(trackToken) || StringUtils.isBlank(messageTrackProperties.getBaseUrl())) {
            return content;
        }
        String trackUrl = messageTrackProperties.getBaseUrl().replaceAll("/+$", "")
                + "/v2/message/track/" + trackToken;
        return content + "\n<img src=\"" + trackUrl + "\" width=\"1\" height=\"1\" style=\"display:none;\" alt=\"\"/>";
    }

    private boolean isEmpty(List<String> targets) {
        if (targets == null || targets.isEmpty()) {
            return true;
        }
        return targets.stream().allMatch(StringUtils::isBlank);
    }

    private String truncate(String value, int maxLength) {
        if (StringUtils.isBlank(value) || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
