package com.chua.starter.system.job;

import com.chua.starter.message.support.mail.MailboxSendRequest;
import com.chua.starter.message.support.mail.MailboxService;
import com.chua.starter.account.manage.store.AccountKind;
import com.chua.starter.job.support.notify.JobAlarmMessage;
import com.chua.starter.job.support.notify.JobAlarmNotifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 系统管理应用的调度任务邮件告警通道（类型 EMAIL）。
 *
 * <p>发信凭据统一由<b>账号管理</b>维护：本类只把告警内容交给
 * {@link MailboxService#sendByKind(String, MailboxSendRequest)}，由它取
 * kind={@link AccountKind#EMAIL} 的默认账号并装配套 utils 的邮件 SPI 投递。
 * 系统设置里的 {@code smtp} 分组自本版本起不再参与发送（历史值保留但停用）。</p>
 *
 * <p>为什么不直接用 {@code spring.mail.*} 的 {@code JavaMailSender}：
 * 本仓库的邮件账号是运行时的账号管理数据，运维在「账号管理」里改账号即生效，
 * 不需要重启、也不需要往配置文件里塞明文密码。{@code JavaMailSender} 读的是
 * {@code spring.mail.*}，系统应用根本没配，结果会永远是「未配置邮件账号」——
 * 这正是采集侧那份实现被迫放弃 MailService 的原因（见 {@code CollectJobEmailAlarmNotifier}）。
 * 系统应用依赖了 account-starter，能直接复用同一套发送门面（与
 * {@code SysMessagePushServiceImpl} 的 EMAIL 分支保持同一份口径）。</p>
 *
 * <p>告警通道是 SPI：job-starter 自身不绑定通道，宿主注册 {@link JobAlarmNotifier}
 * Bean 即接通。系统应用不依赖采集模块，所以要在自己这里补上通道实现。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnClass(JobAlarmNotifier.class)
public class SystemJobEmailAlarmNotifier implements JobAlarmNotifier {

    /**
     * 账号模块的发信门面（邮件 / 短信统一入口）。
     */
    private final MailboxService mailboxService;

    /**
     * 时间展示格式，与任务日志一致。
     */
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    @Override
    public String type() {
        return JobAlarmMessage.TYPE_EMAIL;
    }

    @Override
    public void notify(JobAlarmMessage message) throws Exception {
        String[] targets = recipients(message == null ? null : message.target());
        if (targets.length == 0) {
            throw new IllegalStateException("告警目标里没有有效的收件邮箱");
        }
        if (!mailboxService.sendable(AccountKind.EMAIL)) {
            throw new IllegalStateException("邮件发信未配置，请先在账号管理里添加邮件账号并设为默认");
        }
        MailboxSendRequest request = new MailboxSendRequest();
        request.setTo(String.join(",", targets));
        request.setSubject(subject(message));
        request.setContent(content(message));
        request.setContentType("text");
        Map<String, Object> result;
        try {
            result = mailboxService.sendByKind(AccountKind.EMAIL, request);
        } catch (RuntimeException e) {
            throw new IllegalStateException("邮件告警发送失败: " + e.getMessage(), e);
        }
        if (result == null || !Boolean.TRUE.equals(result.get("success"))) {
            Object reason = result == null ? null : result.get("message");
            throw new IllegalStateException("邮件告警发送失败: "
                    + (reason == null ? "邮件渠道无返回" : reason));
        }
        log.info("[system] 调度任务邮件告警已发送 job={} target={}", message.jobName(), message.target());
    }

    /**
     * 拆收件人：逗号（中英文）或分号分隔，去空白。
     *
     * @param target 告警目标
     * @return 收件人数组
     */
    private String[] recipients(String target) {
        if (target == null || target.isBlank()) {
            return new String[0];
        }
        List<String> list = new ArrayList<>();
        for (String item : target.split("[,，;；]")) {
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) {
                list.add(trimmed);
            }
        }
        return list.toArray(String[]::new);
    }

    /**
     * 告警邮件标题。
     *
     * @param message 告警消息
     * @return 标题
     */
    private String subject(JobAlarmMessage message) {
        return "【调度任务失败】" + safe(message.jobName());
    }

    /**
     * 告警邮件正文：任务、节点、耗时、时刻与失败原因。
     *
     * @param message 告警消息
     * @return 正文
     */
    private String content(JobAlarmMessage message) {
        long occurredAt = message.occurredAtMs() > 0 ? message.occurredAtMs() : System.currentTimeMillis();
        return "任务: " + safe(message.jobName()) + "\n"
                + "节点: " + safe(message.nodeId()) + "\n"
                + "耗时: " + message.costMs() + "ms\n"
                + "时刻: " + TIME_FORMAT.format(Instant.ofEpochMilli(occurredAt)) + "\n"
                + "原因:\n" + safe(message.exception()) + "\n";
    }

    /**
     * 空值兜底。
     *
     * @param text 文本
     * @return 非空文本
     */
    private String safe(String text) {
        return text == null || text.isBlank() ? "—" : text;
    }
}
