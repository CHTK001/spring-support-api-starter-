package com.chua.starter.message.support.mail;

import com.chua.common.support.task.message.MessagePush;
import com.chua.common.support.task.message.TemplateInfo;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.email.support.mail.MailboxService;
import com.chua.starter.account.common.ApiErrorCode;
import com.chua.starter.account.common.ApiException;
import com.chua.starter.message.support.template.MessageTemplateService;
import com.chua.starter.message.support.entity.SysMessageTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 渠道模板同步（短信 / 邮件）。
 *
 * <p>不绑定厂商：按账号 {@code vendor} 解析 {@link MessagePush} SPI，调用通用的
 * {@link MessagePush#listTemplates()}，把取回的模板按 {@code templateCode} 落到
 * 消息模板表（kind=SMS / EMAIL）。短信统一由 {@code utils-support-sms-starter} 的
 * {@code sms} 通道提供（sms4j）。</p>
 *
 * <p><b>能力边界</b>：邮件实现查邮件服务端；sms4j 只做短信下发、不提供运营商模板枚举，
 * 因此 {@code sms} 通道的 {@code listTemplates()} 恒为已登记项（当前为空），
 * 短信模板同步的 {@code fetched} 为 0 属真实读数，模板由厂商控制台维护。
 * 界面据此区分提示，不得把空读数渲染成「同步失败」。</p>
 *
 * <p>同一 code 已存在时更新名称与内容，保留原有默认 / 排序 / 启停设置。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsTemplateSyncService {

    /**
     * 消息模板种类 - 短信
     */
    private static final String KIND_SMS = "SMS";

    /**
     * 消息模板种类 - 邮件
     */
    private static final String KIND_EMAIL = "EMAIL";

    /**
     * 信箱服务（按 vendor 解析短信通道）
     */
    private final MailboxService mailboxService;

    /**
     * 消息模板服务
     */
    private final MessageTemplateService messageTemplateService;

    /**
     * 同步指定短信账号对应厂商的模板（默认同步短信种类）。
     *
     * @param accountId 账号标识
     * @return {@code {provider, fetched, created, updated, skipped}}
     */
    public Map<String, Object> sync(String accountId) {
        return sync(accountId, KIND_SMS);
    }

    /**
     * 同步指定账号对应厂商的模板到消息模板库（短信 / 邮件通用）。
     *
     * @param accountId 账号标识
     * @param kind      模板种类（{@code SMS} / {@code EMAIL}）
     * @return {@code {provider, fetched, created, updated, skipped}}
     */
    public Map<String, Object> sync(String accountId, String kind) {
        String normalizedKind = normalizeKind(kind);
        MessagePush push = KIND_EMAIL.equals(normalizedKind)
                ? mailboxService.mailPush(accountId)
                : mailboxService.smsPush(accountId);
        List<TemplateInfo> remote;
        try {
            remote = push.listTemplates();
        } catch (Exception e) {
            throw new ApiException(ApiErrorCode.UPSTREAM_ERROR,
                    "读取短信模板失败：" + rootMessage(e), e);
        }
        if (remote == null) {
            remote = new ArrayList<>();
        }
        Map<String, SysMessageTemplate> existing = new LinkedHashMap<>();
        for (SysMessageTemplate template : messageTemplateService.list(normalizedKind)) {
            existing.put(template.getSysMessageTemplateCode(), template);
        }

        int created = 0;
        int updated = 0;
        int skipped = 0;
        for (TemplateInfo info : remote) {
            if (info == null || StringUtils.isBlank(info.id()) || StringUtils.isBlank(info.content())) {
                skipped++;
                continue;
            }
            SysMessageTemplate target = existing.get(info.id());
            boolean isNew = target == null;
            if (isNew) {
                target = new SysMessageTemplate();
                target.setSysMessageChannel(normalizedKind);
                target.setSysMessageTemplateCode(info.id());
            }
            target.setSysMessageExternalCode(info.id());
            target.setSysMessageTemplateName(StringUtils.defaultString(info.name(), info.id()));
            target.setSysMessageTemplateContent(info.content());
            try {
                existing.put(info.id(), messageTemplateService.save(target));
            } catch (ApiException e) {
                log.warn("[sms-template] 同步模板失败: code={}, msg={}", info.id(), e.getMessage());
                skipped++;
                continue;
            }
            if (isNew) {
                created++;
            } else {
                updated++;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>(5);
        result.put("provider", push.getProvider());
        result.put("fetched", remote.size());
        result.put("created", created);
        result.put("updated", updated);
        result.put("skipped", skipped);
        log.info("[sms-template] 同步完成: accountId={}, provider={}, fetched={}, created={}, updated={}, skipped={}",
                accountId, push.getProvider(), remote.size(), created, updated, skipped);
        return result;
    }

    /**
     * 取最底层异常信息。
     *
     * @param error 异常
     * @return 可读信息
     */
    private String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return StringUtils.defaultString(cause.getMessage(), cause.getClass().getSimpleName());
    }

    /**
     * 归一化模板种类。
     *
     * @param kind 原始种类
     * @return {@code SMS} / {@code EMAIL}
     */
    private static String normalizeKind(String kind) {
        String normalized = kind == null ? "" : kind.trim().toUpperCase();
        if (KIND_SMS.equals(normalized) || "EMAIL".equals(normalized)) {
            return normalized;
        }
        throw new ApiException(ApiErrorCode.INVALID_PARAM, "不支持的模板种类: " + kind);
    }
}
