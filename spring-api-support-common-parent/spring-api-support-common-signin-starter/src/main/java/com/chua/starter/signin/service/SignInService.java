package com.chua.starter.signin.service;

import com.chua.starter.common.support.strategy.template.IdempotentTemplate;
import com.chua.starter.redis.support.template.LockTemplate;
import com.chua.starter.signin.dto.SignInDayDTO;
import com.chua.starter.signin.dto.SignInPointDTO;
import com.chua.starter.signin.dto.SignInResultDTO;
import com.chua.starter.signin.dto.SignInStatsDTO;
import com.chua.starter.signin.dto.UserSignInSummaryDTO;
import com.chua.starter.signin.event.SignInSuccessEvent;
import com.chua.starter.signin.mapper.SignInRecordMapper;
import com.chua.starter.signin.model.SignInRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 签到核心服务
 *
 * <p>提供每日签到、防抖、连续天数计算、积分发放等完整签到业务逻辑。
 * 防抖机制使用 Redis 分布式锁 + 数据库唯一索引双层保障。</p>
 *
 * <p>签到成功后发布 {@link SignInSuccessEvent}，供推送、消息、积分等消费方按需订阅；
 * 本模块不内置成就或其它业务判定。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignInService {

    /**
     * 分布式锁 键 前缀，格式：锁:signin:{用户id}:{日期}
     */
    private static final String LOCK_KEY_PREFIX = "signin:lock:";

    /**
     * 防抖锁等待时间（毫秒），0 表示非阻塞，获取不到立即返回失败
     */
    private static final long LOCK_WAIT_MILLIS = 0L;

    /**
     * 防抖锁持有时间（秒），防止锁未释放导致死锁
     */
    private static final long LOCK_LEASE_SECONDS = 10L;

    /**
     * 签到记录 映射器
     */
    private final SignInRecordMapper recordMapper;

    /**
     * 积分计算服务
     */
    private final SignInPointsService pointsService;

    /**
     * 分布式锁模板（Redis Redisson 实现，由 spring-support-redis-starter 自动装配）
     */
    private final LockTemplate lockTemplate;

    /**
     * 事件发布器，用于发布签到成功事件
     */
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 经验等级服务（管理员汇总的名称/等级补齐）
     */
    private final SignInLevelService levelService;

    /**
     * 幂等模板（common-starter）：同一用户同一天签到请求只执行一次
     */
    private final IdempotentTemplate idempotentTemplate;

    /**
     * 用户签到操作。
     *
     * <p>流程：</p>
     * <ol>
     *   <li>分布式锁防抖（同一用户同一日期的请求串行执行）</li>
     *   <li>校验今日是否已签到（数据库查询）</li>
     *   <li>计算连续天数（检查昨日签到记录）</li>
     *   <li>插入签到记录</li>
     *   <li>计算积分并写入积分流水</li>
     *   <li>更新签到记录的积分字段</li>
     *   <li>发布签到成功事件 {@link SignInSuccessEvent}</li>
     * </ol>
     *
     * @param userId 用户标识
     * @return 签到结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SignInResultDTO signIn(Long userId) {
        LocalDate today = LocalDate.now();
        String lockKey = LOCK_KEY_PREFIX + userId + ":" + today;
        String idempotentKey = "signin:" + userId + ":" + today;

        // 幂等：同一用户同一天重复提交（含网络重试）只允许执行一次写入。
        // 幂等模板先占位，重复请求直接回今日已签到结果，不重复发积分。
        boolean acquired = idempotentTemplate.tryAcquire(idempotentKey, 10, java.util.concurrent.TimeUnit.SECONDS);
        if (!acquired) {
            SignInRecord existing = recordMapper.selectByUserIdAndDate(userId, today);
            if (existing != null) {
                return new SignInResultDTO(
                        false,
                        true,
                        "今日已签到",
                        existing.getPoints(),
                        existing.getStreak(),
                        recordMapper.selectTotalPointsByUserId(userId),
                        recordMapper.selectByUserIdOrderByDateDesc(userId).size(),
                        null
                );
            }
            return new SignInResultDTO(false, true, "请勿重复签到", null, null, null, null, null);
        }
        boolean success = false;
        try {
        // 并发串行：同一用户同一天的并发请求经分布式锁串行，避免同时读到“未签到”。
        boolean locked = lockTemplate.tryLock(lockKey, Duration.ofMillis(LOCK_WAIT_MILLIS),
                Duration.ofSeconds(LOCK_LEASE_SECONDS), () -> {});
        if (!locked) {
            idempotentTemplate.release(idempotentKey);
            SignInResultDTO result = new SignInResultDTO(
                    false,
                    true,
                    "请勿重复签到",
                    null,
                    null,
                    null,
                    null,
                    null
            );
            return result;
        }

        try {
            // 校验今日是否已签到
            SignInRecord existing = recordMapper.selectByUserIdAndDate(userId, today);
            if (existing != null) {
                SignInResultDTO result = new SignInResultDTO(
                        false,
                        true,
                        "今日已签到",
                        existing.getPoints(),
                        existing.getStreak(),
                        recordMapper.selectTotalPointsByUserId(userId),
                        recordMapper.selectByUserIdOrderByDateDesc(userId).size(),
                        null
                );
                success = false;
                idempotentTemplate.complete(idempotentKey, false);
                return result;
            }

            // 查询昨日签到记录，计算连续天数
            LocalDate yesterday = today.minusDays(1);
            SignInRecord yesterdayRecord = recordMapper.selectByUserIdAndDate(userId, yesterday);
            int streak = (yesterdayRecord != null) ? yesterdayRecord.getStreak() + 1 : 1;

            // 插入签到记录（积分暂为 0，稍后更新）
            SignInRecord record = new SignInRecord();
            record.setUserId(userId);
            record.setSignDate(today);
            record.setStreak(streak);
            record.setPoints(0);
            recordMapper.insert(record);

            // 计算积分并写入流水
            List<SignInPointDTO> pointsBreakdown = pointsService.calculatePoints(userId, streak, record.getId());
            int todayPoints = pointsService.sumPoints(pointsBreakdown);

            // 更新签到记录的积分字段
            record.setPoints(todayPoints);
            recordMapper.updateById(record);

            // 查询累计数据
            Integer totalPoints = recordMapper.selectTotalPointsByUserId(userId);
            List<SignInRecord> allRecords = recordMapper.selectByUserIdOrderByDateDesc(userId);

            // 构建结果
            SignInResultDTO result = new SignInResultDTO(
                    true,
                    false,
                    "签到成功",
                    todayPoints,
                    streak,
                    totalPoints,
                    allRecords.size(),
                    pointsBreakdown
            );

            // 发布签到成功事件（推送、消息、积分等消费方按需订阅）：
            // 必须等事务提交后再发，否则消费方可能在提交前读到旧状态。
            try {
                if (TransactionSynchronizationManager.isSynchronizationActive()) {
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            try {
                                eventPublisher.publishEvent(new SignInSuccessEvent(userId, result));
                            } catch (Exception e) {
                                log.warn("发布签到成功事件失败，不影响签到流程: {}", e.getMessage());
                            }
                        }
                    });
                } else {
                    eventPublisher.publishEvent(new SignInSuccessEvent(userId, result));
                }
            } catch (Exception e) {
                log.warn("注册签到成功事件失败，不影响签到流程: {}", e.getMessage());
            }

            log.info("用户 {} 签到成功，连续 {} 天，获得 {} 积分", userId, streak, todayPoints);
            success = true;
            idempotentTemplate.complete(idempotentKey, true);
            return result;

        } catch (Exception e) {
            log.error("签到失败: userId={}, error={}", userId, e.getMessage(), e);
            idempotentTemplate.release(idempotentKey);
            throw new RuntimeException("签到失败: " + e.getMessage(), e);
        } finally {
            lockTemplate.release(lockKey);
        }
        } catch (RuntimeException e) {
            if (!success) {
                idempotentTemplate.release(idempotentKey);
            }
            throw e;
        }
    }

    /**
     * 查询今日是否已签到。
     *
     * @param userId 用户标识
     * @return true 已签到，false 未签到
     */
    public boolean isSignedToday(Long userId) {
        return recordMapper.selectByUserIdAndDate(userId, LocalDate.now()) != null;
    }

    /**
     * 查询指定月份的签到日历数据。
     *
     * @param userId    用户标识
     * @param yearMonth 年月，格式 yyyy-MM
     * @return 日历项列表
     */
    public List<SignInDayDTO> getCalendar(Long userId, String yearMonth) {
        return recordMapper.selectByUserIdAndMonth(userId, yearMonth).stream()
                .map(record -> new SignInDayDTO(record.getSignDate(), true, record.getPoints() == null ? 0 : record.getPoints()))
                .collect(Collectors.toList());
    }

    /**
     * 查询用户签到统计。
     *
     * @param userId 用户标识
     * @return 签到统计
     */
    public SignInStatsDTO getStats(Long userId) {
        Integer totalDays = recordMapper.selectTotalDaysByUserId(userId);
        Integer maxStreak = recordMapper.selectMaxStreakByUserId(userId);
        Integer totalPoints = recordMapper.selectTotalPointsByUserId(userId);
        LocalDate today = LocalDate.now();
        SignInRecord todayRecord = recordMapper.selectByUserIdAndDate(userId, today);

        SignInStatsDTO stats = new SignInStatsDTO(
                userId,
                totalDays == null ? 0 : totalDays,
                todayRecord != null ? todayRecord.getStreak() : 0,
                maxStreak != null ? maxStreak : 0,
                totalPoints != null ? totalPoints : 0,
                todayRecord != null
        );
        return stats;
    }

    /**
     * 分页查询用户签到汇总（管理员端）。
     *
     * @param page     页码
     * @param pageSize 每页条数
     * @return 用户签到汇总列表
     */
    public List<UserSignInSummaryDTO> getUserSummaryPage(int page, int pageSize) {
        long offset = (long) (page - 1) * pageSize;
        return recordMapper.selectUserSummaryPage(offset, pageSize);
    }

    /**
     * 分页查询并补齐用户名称与等级的签到汇总（管理员端）。
     *
     * @param page 页码
     * @param pageSize 每页条数
     * @return 补齐后的用户签到汇总列表
     */
    public List<UserSignInSummaryDTO> getEnrichedUserSummaryPage(int page, int pageSize) {
        return levelService.enrichSummary(getUserSummaryPage(page, pageSize));
    }

    /**
     * 查询参与签到的用户总数（管理员端）。
     *
     * @return 用户总数
     */
    public long countUserSummary() {
        Long count = recordMapper.countUserSummary();
        return count != null ? count : 0L;
    }
}