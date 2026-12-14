package com.chua.payment.support.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.entity.MemberUser;
import com.chua.payment.support.mapper.MemberUserMapper;
import com.chua.payment.support.service.MemberService;
import com.chua.starter.job.support.annotation.Job;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会员到期处理任务（时间轮兜底扫描）。
 *
 * <p>正常到期由 {@code MemberServiceImpl} 的时间轮回调置 EXPIRED；本任务每分钟扫描
 * 「状态仍 ACTIVE 但到期时刻已过」的行补置过期，覆盖进程重启丢时间轮的窗口。单轮最多处理 200 行。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "plugin.payment.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MemberExpiryTask implements PaymentManagedTask {

    /**
     * 用户会员映射器
     */
    private final MemberUserMapper memberUserMapper;
    /**
     * 会员服务（到期置位与时间轮注册唯一入口）
     */
    private final MemberService memberService;

    /**
     * 启动时把重启后仍在时间轮外、且已到期的会员重新登记一遍，并补置已过期行。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            // 先补置已到期仍 ACTIVE 的行
            expireOverdue();
            // 再把未到期行重新登记到时间轮
            List<MemberUser> active = memberUserMapper.selectList(new LambdaQueryWrapper<MemberUser>()
                    .eq(MemberUser::getStatus, "ACTIVE")
                    .gt(MemberUser::getExpireAt, LocalDateTime.now())
                    .last("limit 1000"));
            if (memberService instanceof com.chua.payment.support.service.impl.MemberServiceImpl impl) {
                for (MemberUser member : active) {
                    impl.scheduleExpiry(member.getId(), member.getExpireAt());
                }
            }
            log.info("[Member] 启动到期登记完成 registered={}", active.size());
        } catch (Exception e) {
            log.warn("[Member] 启动到期登记失败（不阻断启动）", e);
        }
    }

    /**
     * 扫描已到期仍为 ACTIVE 的会员行并补置过期。
     */
    public void expireOverdue() {
        List<MemberUser> overdue = memberUserMapper.selectList(new LambdaQueryWrapper<MemberUser>()
                .eq(MemberUser::getStatus, "ACTIVE")
                .le(MemberUser::getExpireAt, LocalDateTime.now())
                .last("limit 200"));
        int expired = 0;
        for (MemberUser member : overdue) {
            try {
                if (memberService.expireMemberUser(member.getId())) {
                    expired++;
                }
            } catch (Exception e) {
                log.error("[Member] 补置过期失败 memberUserId={}", member.getId(), e);
            }
        }
        if (expired > 0) {
            log.info("[Member] 到期扫描补置过期 {} 行", expired);
        }
    }

    @Override
    /**
     * 任务标识
     * @return 返回值
     */
    public String taskKey() {
        return "payment-member-expiry-scan";
    }

    @Override
    /**
     * 任务名称
     * @return 返回值
     */
    public String taskName() {
        return "会员到期扫描";
    }

    @Override
    /**
     * 默认 cron 表达式
     * @return 返回值
     */
    public String defaultCron() {
        return "0 * * * * ?";
    }

    @Override
    /**
     * 任务说明
     * @return 返回值
     */
    public String description() {
        return "扫描已到行期仍有效的用户会员并补置过期（时间轮之外的兜底，覆盖进程重启窗口）。";
    }

    @Override
    @Job(
            value = "payment-member-expiry-scan",
            cron = "0 * * * * ?",
            desc = "扫描已到行期仍有效的用户会员并补置过期（时间轮之外的兜底）。"
    )
    /**
     * 执行到期扫描
     */
    public void execute() {
        expireOverdue();
    }
}
