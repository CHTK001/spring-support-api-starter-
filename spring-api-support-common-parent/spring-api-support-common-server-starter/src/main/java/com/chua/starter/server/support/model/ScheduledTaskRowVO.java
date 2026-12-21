package com.chua.starter.server.support.model;

/**
 * 主机计划任务行视图（主机资产「任务计划」页签）。
 *
 * <p>口径：按「这台主机自己注册的计划任务」列出，而不是平台侧的批量作业台账：</p>
 * <ul>
 *   <li>Windows：{@code Get-ScheduledTask} + {@code Get-ScheduledTaskInfo}（任务计划程序里的全部任务）；</li>
 *   <li>Linux：{@code systemctl show '*.timer'}（systemd 定时器）＋ {@code /etc/crontab}、
 *       {@code /etc/cron.d/*}、{@code crontab -l}（用户 / root 的 cron 条目）＋ {@code /etc/cron.{hourly,daily,weekly,monthly}} 脚本；</li>
 *   <li>macOS：{@code /Library/LaunchDaemons}、{@code /Library/LaunchAgents}、{@code ~/Library/LaunchAgents}
 *       里的 launchd plist（{@code plutil -convert json} 解析）＋ {@code launchctl list} 装载状态。</li>
 * </ul>
 * <p>拿不到的字段留空串 / null，不编造。</p>
 *
 * @param name        任务名（Windows TaskName / timer 单元名 / cron 文件名#行 / launchd Label）
 * @param path        位置（Windows TaskPath / cron 文件 / plist 路径）
 * @param source      来源（Windows 任务计划 / systemd 定时器 / cron 任务 / cron.d / crontab / launchd 作业）
 * @param schedule    触发规则（触发器摘要 / OnCalendar / cron 表达式 / StartInterval / StartCalendarInterval）
 * @param action      执行动作（命令或程序参数；systemd timer 为其激活的 service）
 * @param user        运行身份
 * @param state       状态（Ready / Running / Disabled / active / inactive / 运行中 / 已加载 / 未加载）
 * @param enabled     是否启用（true 启用 / false 停用 / null 无启用概念或未知）
 * @param nextRun     下次运行（能拿到时给出，否则空串）
 * @param lastRun     上次运行（能拿到时给出，否则空串）
 * @param description 描述 / 备注
 * @author CH
 * @since 4.0.0.61
 */
public record ScheduledTaskRowVO(
        String name,
        String path,
        String source,
        String schedule,
        String action,
        String user,
        String state,
        Boolean enabled,
        String nextRun,
        String lastRun,
        String description) {
}
