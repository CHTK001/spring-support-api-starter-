package com.chua.starter.message.support.sendlog;

import com.chua.starter.email.support.mail.MailboxSendLogSink;
import com.chua.starter.message.support.sendlog.store.SysAccountSendLog;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 邮件域发送日志落库适配。
 *
 * <p><b>归属</b>：发送日志表 {@code sys_account_send_log} 与其查询接口属本模块（message），
 * 邮件域只产出日志内容（{@link MailboxSendLogEntry}），落库规则（异步写、字段截断、清理）
 * 仍由 {@link SendLogService} 负责——邮件模块直接写本表即构成跨域写库。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
public class MailboxSendLogSinkAdapter implements MailboxSendLogSink {

    /**
     * 统一发送日志服务（异步写入、队列满时丢弃并计数）
     */
    private final SendLogService sendLogService;

    /**
     * 构造。
     *
     * @param sendLogService 统一发送日志服务
     */
    public MailboxSendLogSinkAdapter(SendLogService sendLogService) {
        this.sendLogService = sendLogService;
    }

    @Override
    public void record(MailboxSendLogEntry entry) {
        if (entry == null) {
            return;
        }
        SysAccountSendLog entity = new SysAccountSendLog();
        entity.setSendLogTime(LocalDateTime.now());
        entity.setSendLogKind(entry.kind());
        entity.setSendLogAccountId(entry.accountId());
        entity.setSendLogAccountName(entry.accountName());
        entity.setSendLogProvider(entry.provider());
        entity.setSendLogTarget(entry.target());
        entity.setSendLogCc(entry.cc());
        entity.setSendLogSubject(entry.subject());
        entity.setSendLogContent(entry.content());
        entity.setSendLogTemplateCode(entry.templateCode());
        entity.setSendLogCostMs(entry.costMs());
        entity.setSendLogSource(entry.source());
        entity.setSendLogSuccess(entry.success());
        entity.setSendLogMessageId(entry.messageId());
        entity.setSendLogError(entry.error());
        sendLogService.record(entity);
    }
}
