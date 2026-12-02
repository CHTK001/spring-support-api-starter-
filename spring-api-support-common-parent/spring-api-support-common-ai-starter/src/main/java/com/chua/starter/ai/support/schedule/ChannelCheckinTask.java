package com.chua.starter.ai.support.schedule;

import com.chua.starter.ai.support.configuration.client.GlobalSettingReader;
import com.chua.starter.ai.support.channel.service.AccountChannelCheckinService;
import com.chua.starter.ai.support.service.SysAiGlobalSettingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.concurrent.TimeUnit;

/**
 * 账号渠道自动签到任务。
 *
 * <p>按 {@code ModelMetricsPushTask} 的动态 {@link Trigger} 调度范式：开关与间隔从
 * {@code sys_ai_global_setting} 的 {@code global} 分组读取：</p>
 * <ul>
 *   <li>开关：{@code enable_channel_checkin}（默认打开）</li>
 *   <li>间隔：{@code channel_checkin_interval_sec}（秒，最小 300s，默认 3600s）</li>
 *   <li>每日首次签到（UTC+8 当日 00:30 之后才允许），用 {@code channel_checkin_last_date}
 *       保存上次签到的日期（yyyy-MM-dd）做去重</li>
 * </ul>
 *
 * <p>宿主只管理设置和触发时间；渠道筛选、签到执行、凭据合并与更新统一交给
 * {@link AccountChannelCheckinService}，不在 AI 模块实现渠道业务。</p>
 *
 * <p>与 {@code auto-checkin.ts} 的「UTC+8 日期守卫 + 首日 30s 延迟」对齐：本任务由
 * 动态间隔驱动（默认 1h 一次），每次触发时先判定「今天是否已签到」，只有首次触发
 * 才真正调上游。该判定在内存里做（{@code channel_checkin_last_date} 落全局设置），
 * 避免同一日内重复请求。</p>
 *
 * @since 4.0.0.43
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChannelCheckinTask implements SchedulingConfigurer {

    /**
     * 全局设置分组
     */
    private static final String GROUP = "global";

    /**
     * 签到开关设置键
     */
    private static final String SETTING_ENABLE = "enable_channel_checkin";

    /**
     * 签到间隔设置键
     */
    private static final String SETTING_INTERVAL_SEC = "channel_checkin_interval_sec";

    /**
     * 上次签到日期（UTC+8，yyyy-MM-dd）设置键
     */
    private static final String SETTING_LAST_DATE = "channel_checkin_last_date";

    /**
     * 默认间隔（秒）
     */
    private static final long DEFAULT_INTERVAL_SEC = 3600;

    /**
     * 最小间隔（秒）
     */
    private static final long MIN_INTERVAL_SEC = 300;

    /**
     * 时区：签到按 UTC+8 的「自然日」判定
     */
    private static final ZoneId CHECKIN_ZONE = ZoneId.of("UTC+8");

    /**
     * 日期格式化（yyyy-MM-dd）
     */
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * 全局设置读取器
     */
    private final GlobalSettingReader settingReader;

    /**
     * 全局设置服务（写入当日签到日期，避免同日重复触发）
     */
    private final SysAiGlobalSettingService globalSettingService;

    /**
     * 渠道签到命令，返回无凭据的汇总。
     */
    private final AccountChannelCheckinService checkinService;

    /**
     * 注册动态调度任务，每次执行后按配置间隔计算下次执行时间。
     *
     * @param taskRegistrar 调度任务注册器
     */
    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        Trigger trigger = this::nextTriggerTime;
        taskRegistrar.addTriggerTask(this::run, trigger);
    }

    /**
     * 调度入口：校验开关 + 当日去重，命中后逐渠道逐账号串行签到。
     */
    public void run() {
        if (!isEnabled()) {
            log.debug("[ChannelCheckin] 渠道自动签到未启用，跳过");
            return;
        }
        String today = LocalDate.now(CHECKIN_ZONE).format(DATE_FORMAT);
        String lastDate = settingReader.getStr(GROUP, SETTING_LAST_DATE);
        if (today.equals(lastDate)) {
            log.debug("[ChannelCheckin] 当日已签到（{}），跳过", today);
            return;
        }

        var report = checkinService.checkinEnabledChannels();
        if (report.accounts() > 0) {
            globalSettingService.upsertValue(GROUP, SETTING_LAST_DATE, today, "渠道自动签到：上次完成签到的日期（UTC+8）");
            log.info("[ChannelCheckin] 当日签到完成 date={} channels={} accounts={} ok={} failed={}",
                    today, report.channels(), report.accounts(), report.succeeded(), report.failed());
        } else {
            log.debug("[ChannelCheckin] 无可签到账号，跳过当日标记");
        }
    }

    /**
     * 计算下次执行时间：读全局配置间隔（最小 300s），未配置时用默认值。
     *
     * @param triggerContext 触发器上下文
     * @return 下次执行时间
     */
    private Instant nextTriggerTime(TriggerContext triggerContext) {
        long intervalSec = settingReader.getInt(GROUP, SETTING_INTERVAL_SEC,
                (int) DEFAULT_INTERVAL_SEC);
        if (intervalSec < MIN_INTERVAL_SEC) {
            intervalSec = MIN_INTERVAL_SEC;
        }
        Date last = triggerContext.lastScheduledExecutionTime();
        if (last == null) {
            return Instant.now().plusMillis(TimeUnit.SECONDS.toMillis(intervalSec));
        }
        return last.toInstant().plusMillis(TimeUnit.SECONDS.toMillis(intervalSec));
    }

    /**
     * 渠道自动签到是否启用（全局分组 {@code enable_channel_checkin}，默认启用）。
     *
     * @return true 表示启用
     */
    private boolean isEnabled() {
        return settingReader.getBool(GROUP, SETTING_ENABLE, true);
    }
}
