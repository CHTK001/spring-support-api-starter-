package com.chua.starter.attendance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.datasearch.holiday.spi.HolidayProvider;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.task.idempotent.IdempotentFlow;
import com.chua.starter.attendance.dto.AttCheckinRequest;
import com.chua.starter.attendance.dto.AttRecordDTO;
import com.chua.starter.attendance.dto.AttRuleDTO;
import com.chua.starter.attendance.dto.AttRuleSaveRequest;
import com.chua.starter.attendance.dto.AttScheduleDTO;
import com.chua.starter.attendance.dto.AttScheduleUpdateRequest;
import com.chua.starter.attendance.dto.AttStatsDTO;
import com.chua.starter.attendance.dto.AttStatsPageDTO;
import com.chua.starter.attendance.dto.AttTodayDTO;
import com.chua.starter.attendance.dto.AttWindowDTO;
import com.chua.starter.attendance.mapper.AttRecordMapper;
import com.chua.starter.attendance.mapper.AttRuleMapper;
import com.chua.starter.attendance.mapper.AttScheduleMapper;
import com.chua.starter.attendance.model.AttRecord;
import com.chua.starter.attendance.model.AttRule;
import com.chua.starter.attendance.model.AttSchedule;
import com.chua.starter.common.support.idempotent.IdempotentFlowSupport;
import com.chua.starter.attendance.config.AttendanceIdempotentProperties;
import com.chua.starter.attendance.event.AttCheckinSuccessEvent;
import com.chua.starter.common.support.user.UserOption;
import com.chua.starter.common.support.user.UserQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 打卡考勤服务。
 *
 * <p>与签到是两套独立业务：打卡按次数窗口与排班上班日执行，
 * 节假日由 datasearch 的 {@link HolidayProvider} SPI 判定（宿主未装配实现时
 * 按工作日口径降级）；打卡写入经 {@code IdempotentFlow} 幂等门户去重（跨实例由唯一键兜底），
 * 唯一键 {@code (user_id, checkin_date, slot_no)} 再兜底。</p>
 *
 * @since 4.0.0.42
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AttService {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final double EARTH_RADIUS_M = 6371000.0;

    /** 幂等场景名；真正幂等键由 userId + 日期 + 窗口组成 */
    private static final String SCENE_ATTENDANCE = "attendance";

    /** 幂等流（按 plugin.attendance.idempotent 装配） */
    private IdempotentFlow idempotentFlow;

    private final AttRuleMapper ruleMapper;
    private final AttRecordMapper recordMapper;
    private final AttScheduleMapper scheduleMapper;

    /** 用户查询契约（宿主装配 system 实现；未装配时统计名称降级为空，不直读用户表） */
    private final ObjectProvider<UserQuery> userQueryProvider;

    /** 幂等配置（plugin.attendance.idempotent：provider / lockType / ttl） */
    private final AttendanceIdempotentProperties idempotentProperties;

    /** 事件发布器：打卡成功后在事务提交时发布通知事件 */
    private final ApplicationEventPublisher eventPublisher;
    /**
     * 装配幂等流：提供者与锁类型来自配置，按名取不到锁实现时严格失败（不静默降级）。
     */
    @jakarta.annotation.PostConstruct
    void initIdempotentFlow() {
        this.idempotentFlow = IdempotentFlowSupport.of(SCENE_ATTENDANCE, idempotentProperties);
        log.info("打卡幂等口径: {}", IdempotentFlowSupport.describe(idempotentProperties));
    }

    // ------------------------------------------------------------ 规则

    /** 查询全部打卡规则（管理员端）。 */
    public List<AttRuleDTO> listRules() {
        return ruleMapper.selectList(Wrappers.<AttRule>lambdaQuery().orderByAsc(AttRule::getId))
                .stream().map(this::toRuleDTO).toList();
    }

    /**
     * 保存打卡规则（管理员端）：新建或更新。
     *
     * <p>校验：次数只允许 2/4，四次打卡时四窗必填且每窗结束晚于开始；
     * 区域开启时中心点与半径必填且半径大于 0。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public AttRuleDTO saveRule(Long id, AttRuleSaveRequest request) {
        validateRuleRequest(request);
        AttRule entity = id == null ? new AttRule() : ruleMapper.selectById(id);
        if (id != null && entity == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "打卡规则不存在");
        }
        entity.setRuleName(request.ruleName());
        entity.setCheckinCount(request.checkinCount());
        entity.setWindow1Start(request.window1Start());
        entity.setWindow1End(request.window1End());
        entity.setWindow2Start(request.window2Start());
        entity.setWindow2End(request.window2End());
        entity.setWindow3Start(request.window3Start());
        entity.setWindow3End(request.window3End());
        entity.setWindow4Start(request.window4Start());
        entity.setWindow4End(request.window4End());
        entity.setLocationEnabled(request.locationEnabled() == null ? 0 : request.locationEnabled());
        entity.setCenterLat(request.centerLat());
        entity.setCenterLng(request.centerLng());
        entity.setRadiusMeters(request.radiusMeters());
        entity.setSkipHoliday(request.skipHoliday() == null ? 1 : request.skipHoliday());
        entity.setAutoSchedule(request.autoSchedule() == null ? 1 : request.autoSchedule());
        entity.setStatus(request.status() == null ? 1 : request.status());
        if (id == null) {
            ruleMapper.insert(entity);
        } else {
            ruleMapper.updateById(entity);
        }
        return toRuleDTO(ruleMapper.selectById(entity.getId()));
    }

    // ------------------------------------------------------------ 打卡

    /**
     * 用户打卡：按当前时间命中窗口，幂等写入。
     *
     * <p>节假日跳过且当日无排班上班日时拒绝打卡；
     * 区域开启时计算球面距离，超半径拒绝。同一窗口重复提交
     * （含网络重试）返回已有记录（{@code alreadyCheckedIn=true}），不重复计数。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public AttRecordDTO checkin(Long userId, AttCheckinRequest request) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        AttSchedule schedule = scheduleFor(userId, today);
        AttRule rule = resolveRule(userId, schedule);
        if (rule == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未配置可用的打卡规则");
        }
        // 每日兜底：当日无排班且规则开启自动生成时，按节假日/工作日口径补一行当日排班，
        // 再走同一打卡链路；已有排班（含人工调整/请假）不覆盖。
        if (schedule == null && Integer.valueOf(1).equals(rule.getAutoSchedule())) {
            schedule = ensureTodaySchedule(userId, rule, today);
        }
        if (!isWorkdayRequired(rule, schedule, today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "今日非上班日，无需打卡");
        }
        int slot = matchSlot(rule, now.toLocalTime(), today);
        if (slot < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前不在任何打卡时间窗内");
        }

        Integer distance = null;
        if (Integer.valueOf(1).equals(rule.getLocationEnabled())) {
            if (request == null || request.lat() == null || request.lng() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "已开启区域打卡，请上传位置");
            }
            distance = distanceMeters(rule.getCenterLat(), rule.getCenterLng(), request.lat(), request.lng());
            if (rule.getRadiusMeters() == null || distance > rule.getRadiusMeters()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不在打卡区域范围内");
            }
        }

        String businessKey = userId + ":" + today + ":" + slot;
        // lambda 捕获值：schedule / distance 在上面被条件赋值，这里取最终快照
        final AttSchedule finalSchedule = schedule;
        final Integer finalDistance = distance;
        final LocalDateTime finalNow = now;
        // 幂等门户：同一用户同一窗口只允许执行一次写入；重复 / 处理中返回 null，由下方回读库内记录。
        // 跨实例并发由 att_record(user_id, checkin_date, slot_no) 唯一键兜底（捕获 DuplicateKeyException）。
        AttRecordDTO result = idempotentFlow.execute(businessKey, () -> doCheckin(userId, rule, finalSchedule, today, slot, finalNow, finalDistance, request));
        if (result != null) {
            publishCheckinSuccess(userId, result);
            return result;
        }
        AttRecord existing = findRecord(userId, today, slot);
        if (existing != null) {
            return toRecordDTO(existing, true);
        }
        throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "打卡处理中，请稍后重试");
    }

    /**
     * 真实打卡写入（幂等门户内的唯一执行体）。
     *
     * @param userId   用户标识
     * @param rule     命中的打卡规则
     * @param schedule 当日排班
     * @param today    打卡日期
     * @param slot     窗口序号
     * @param now      打卡时刻
     * @param distance 距中心点距离（未开启区域时为 null）
     * @param request  打卡入参
     * @return 打卡结果
     */
    private AttRecordDTO doCheckin(Long userId, AttRule rule, AttSchedule schedule, LocalDate today, int slot,
                                   LocalDateTime now, Integer distance, AttCheckinRequest request) {
        try {
            AttRecord existing = findRecord(userId, today, slot);
            if (existing != null) {
                return toRecordDTO(existing, true);
            }
            AttRecord record = new AttRecord();
            record.setUserId(userId);
            record.setRuleId(rule.getId());
            record.setScheduleId(schedule == null ? null : schedule.getId());
            record.setCheckinDate(today);
            record.setSlotNo(slot);
            record.setCheckinTime(now);
            record.setLat(request == null ? null : request.lat());
            record.setLng(request == null ? null : request.lng());
            record.setDistanceMeters(distance);
            record.setStatus(1);
            record.setSource("USER");
            recordMapper.insert(record);
            return toRecordDTO(record, false);
        } catch (DuplicateKeyException e) {
            // 跨实例并发：唯一键兜底命中，回读已存在记录作为幂等响应
            AttRecord duplicated = findRecord(userId, today, slot);
            if (duplicated != null) {
                return toRecordDTO(duplicated, true);
            }
            throw e;
        }
    }

    /** 今日打卡状态（用户端）：窗口状态与原因由服务端计算，前端只展示。 */
    public AttTodayDTO today(Long userId) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        AttSchedule schedule = scheduleFor(userId, today);
        AttRule rule = resolveRule(userId, schedule);
        List<AttRecord> todayRecords = recordMapper.selectList(
                Wrappers.<AttRecord>lambdaQuery()
                        .eq(AttRecord::getUserId, userId)
                        .eq(AttRecord::getCheckinDate, today)
                        .orderByAsc(AttRecord::getSlotNo));
        List<AttRecordDTO> views = todayRecords.stream().map(r -> toRecordDTO(r, false)).toList();
        String serverTime = now.toString();
        boolean holidayAvailable = firstHolidayProvider() != null;
        if (rule == null) {
            return AttTodayDTO.of(userId, null, false, false, 0, List.of(), null, null, views,
                    List.of(), "NO_RULE", holidayAvailable, false, serverTime);
        }
        boolean required = isWorkdayRequired(rule, schedule, today);
        boolean holidaySkip = Integer.valueOf(1).equals(rule.getSkipHoliday()) && isHoliday(today);
        boolean locationRequired = Integer.valueOf(1).equals(rule.getLocationEnabled());
        int expected = expectedCount(schedule, rule);
        List<Integer> checked = todayRecords.stream().map(AttRecord::getSlotNo).toList();
        Map<Integer, Long> recordIdBySlot = todayRecords.stream()
                .collect(Collectors.toMap(AttRecord::getSlotNo, AttRecord::getId, (a, b) -> a));
        List<AttWindowDTO> windows = new ArrayList<>();
        Integer nextSlot = null;
        String nextStart = null;
        LocalTime nowTime = now.toLocalTime();
        for (int slot = 1; slot <= expected; slot++) {
            String start = windowStart(rule, slot);
            String end = windowEnd(rule, slot);
            String status;
            if (recordIdBySlot.containsKey(slot)) {
                status = "DONE";
            } else if (!required) {
                status = "UPCOMING";
            } else if (start != null && end != null && !nowTime.isBefore(parseWindowTime(start)) && !nowTime.isAfter(parseWindowTime(end))) {
                status = "OPEN";
            } else if (end != null && nowTime.isAfter(parseWindowTime(end))) {
                status = "MISSED";
            } else {
                status = "UPCOMING";
            }
            windows.add(new AttWindowDTO(slot, start, end, status, locationRequired, recordIdBySlot.get(slot)));
            if (nextSlot == null && required && !checked.contains(slot)) {
                nextSlot = slot;
                nextStart = start;
            }
        }
        String reason;
        if (schedule != null && schedule.getLeaveType() != null && !schedule.getLeaveType().isBlank()) {
            reason = "LEAVE";
        } else if (!required && holidaySkip) {
            reason = "HOLIDAY_SKIP";
        } else if (!required) {
            reason = schedule == null ? "NO_SCHEDULE" : "REST_DAY";
        } else {
            reason = "REQUIRED";
        }
        return AttTodayDTO.of(userId, rule.getId(), required, holidaySkip, expected, checked, nextSlot, nextStart, views,
                windows, reason, holidayAvailable, locationRequired, serverTime);
    }

    // ------------------------------------------------------------ 排班

    /**
     * 按周生成排班：从周一到周日逐日一条，已有排班不覆盖（支持逐条调整后保留）。
     *
     * <p>节假日跳过开启时，非工作日生成 {@code isWorkday=0} 的休息行，
     * 不生成打卡要求；调休补班日按工作日生成。</p>
     *
     * @param userId 用户标识
     * @param ruleId 打卡规则标识
     * @param weekStart 周一日期
     * @return 本周 7 天排班
     */
    @Transactional(rollbackFor = Exception.class)
    public List<AttScheduleDTO> generateWeek(Long userId, Long ruleId, LocalDate weekStart) {
        AttRule rule = ruleMapper.selectById(ruleId);
        if (rule == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "打卡规则不存在");
        }
        LocalDate monday = weekStart.with(java.time.DayOfWeek.MONDAY);
        for (int i = 0; i < 7; i++) {
            LocalDate date = monday.plusDays(i);
            AttSchedule existing = scheduleFor(userId, date);
            if (existing != null) {
                continue;
            }
            AttSchedule row = new AttSchedule();
            row.setUserId(userId);
            row.setRuleId(ruleId);
            row.setScheduleDate(date);
            row.setCheckinCount(rule.getCheckinCount());
            row.setIsWorkday(isWorkdayByHolidayOrWeekday(rule, date) ? 1 : 0);
            scheduleMapper.insert(row);
        }
        return listSchedule(userId, monday, monday.plusDays(6));
    }

    /** 查询排班区间（管理员端 / 用户端本人）。 */
    public List<AttScheduleDTO> listSchedule(Long userId, LocalDate start, LocalDate end) {
        LocalDate from = start == null ? LocalDate.now().with(java.time.DayOfWeek.MONDAY) : start;
        LocalDate to = end == null ? from.plusDays(6) : end;
        return scheduleMapper.selectList(Wrappers.<AttSchedule>lambdaQuery()
                        .eq(AttSchedule::getUserId, userId)
                        .between(AttSchedule::getScheduleDate, from, to)
                        .orderByAsc(AttSchedule::getScheduleDate))
                .stream().map(this::toScheduleDTO).toList();
    }

    /** 逐条调整排班（管理员端）。 */
    @Transactional(rollbackFor = Exception.class)
    public AttScheduleDTO updateSchedule(Long id, AttScheduleUpdateRequest request) {
        AttSchedule row = scheduleMapper.selectById(id);
        if (row == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "排班记录不存在");
        }
        if (request != null) {
            if (request.shiftName() != null) {
                row.setShiftName(request.shiftName());
            }
            if (request.checkinCount() != null) {
                if (!Integer.valueOf(2).equals(request.checkinCount()) && !Integer.valueOf(4).equals(request.checkinCount())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "每日打卡次数只能是 2 或 4");
                }
                row.setCheckinCount(request.checkinCount());
            }
            if (request.isWorkday() != null) {
                row.setIsWorkday(request.isWorkday());
            }
            if (request.leaveType() != null) {
                row.setLeaveType(request.leaveType());
            }
            if (request.remark() != null) {
                row.setRemark(request.remark());
            }
            if (request.scheduleDate() != null) {
                AttSchedule conflict = scheduleFor(row.getUserId(), request.scheduleDate());
                if (conflict != null && !conflict.getId().equals(row.getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "该用户在所选日期已有排班");
                }
                row.setScheduleDate(request.scheduleDate());
            }
        }
        scheduleMapper.updateById(row);
        return toScheduleDTO(scheduleMapper.selectById(id));
    }

    // ------------------------------------------------------------ 统计

    /**
     * 打卡统计（管理员端）：区间内应打 / 实打 / 缺卡。
     *
     * <p>应打只统计上班日排班（节假日跳过日不计）；无排班时按工作日口径
     * 兜底生成应打基线，与打卡时的每日兜底记录同一口径——
     * 不是额外造假数据，而是把「应打」算清楚。</p>
     */
    public List<AttStatsDTO> stats(LocalDate start, LocalDate end, String displayNameKeyword) {
        LocalDate from = start == null ? LocalDate.now().withDayOfMonth(1) : start;
        LocalDate to = end == null ? from.withDayOfMonth(from.lengthOfMonth()) : end;
        List<AttSchedule> schedules = scheduleMapper.selectList(Wrappers.<AttSchedule>lambdaQuery()
                .between(AttSchedule::getScheduleDate, from, to));
        List<AttRecord> records = recordMapper.selectList(Wrappers.<AttRecord>lambdaQuery()
                .between(AttRecord::getCheckinDate, from, to));

        Map<Long, List<AttSchedule>> byUser = schedules.stream().collect(Collectors.groupingBy(AttSchedule::getUserId));
        Map<Long, List<AttRecord>> recByUser = records.stream().collect(Collectors.groupingBy(AttRecord::getUserId));
        List<Long> userIds = new ArrayList<>(byUser.keySet());
        userIds.addAll(recByUser.keySet());
        userIds = userIds.stream().distinct().sorted().toList();

        List<AttStatsDTO> result = new ArrayList<>();
        for (Long uid : userIds) {
            List<AttSchedule> rows = byUser.getOrDefault(uid, List.of());
            int expected = rows.stream()
                    .filter(r -> Integer.valueOf(1).equals(r.getIsWorkday()))
                    .mapToInt(r -> r.getCheckinCount() == null ? 2 : r.getCheckinCount())
                    .sum();
            int workdays = (int) rows.stream().filter(r -> Integer.valueOf(1).equals(r.getIsWorkday())).count();
            int holidaySkips = (int) rows.stream().filter(r -> Integer.valueOf(0).equals(r.getIsWorkday())).count();
            int leave = (int) rows.stream().filter(r -> r.getLeaveType() != null && !r.getLeaveType().isBlank()).count();
            int actual = recByUser.getOrDefault(uid, List.of()).size();
            int missing = Math.max(0, expected - actual);
            result.add(new AttStatsDTO(uid, null, null, null, expected, actual, missing, workdays, holidaySkips, leave));
        }
        result.sort(Comparator.comparingInt(a -> a.missingCount() == null ? 0 : -a.missingCount()));
        Map<Long, UserOption> users = loadUsers(userIds);
        List<AttStatsDTO> enriched = result.stream().map(row -> {
            UserOption user = users.get(row.userId());
            String name = displayName(user);
            if (displayNameKeyword != null && !displayNameKeyword.isBlank()
                    && (name == null || !name.contains(displayNameKeyword.trim()))) {
                return null;
            }
            return new AttStatsDTO(row.userId(), name, row.level(), row.levelTitle(),
                    row.expectedCount(), row.actualCount(), row.missingCount(),
                    row.workdayCount(), row.holidaySkipCount(), row.leaveCount());
        }).filter(java.util.Objects::nonNull).toList();
        return List.copyOf(enriched);
    }

    /** 打卡统计分页（管理员端）：后端聚合后按页返回，避免前端全量拉取再切片。 */
    public AttStatsPageDTO statsPage(LocalDate start, LocalDate end, String displayNameKeyword, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(100, pageSize));
        List<AttStatsDTO> all = stats(start, end, displayNameKeyword);
        long total = all.size();
        int from = Math.min(all.size(), (safePage - 1) * safeSize);
        int to = Math.min(all.size(), from + safeSize);
        return new AttStatsPageDTO(all.subList(from, to), total, safePage, safeSize);
    }

    // ------------------------------------------------------------ 内部

    private void validateRuleRequest(AttRuleSaveRequest request) {
        if (request == null || request.ruleName() == null || request.ruleName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "规则名称不能为空");
        }
        Integer count = request.checkinCount();
        if (!Integer.valueOf(2).equals(count) && !Integer.valueOf(4).equals(count)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "每日打卡次数只能是 2 或 4");
        }
        checkWindow(request.window1Start(), request.window1End(), 1);
        checkWindow(request.window2Start(), request.window2End(), 2);
        if (Integer.valueOf(4).equals(count)) {
            checkWindow(request.window3Start(), request.window3End(), 3);
            checkWindow(request.window4Start(), request.window4End(), 4);
        }
        if (Integer.valueOf(1).equals(request.locationEnabled())) {
            if (request.centerLat() == null || request.centerLng() == null || request.radiusMeters() == null || request.radiusMeters() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "开启区域打卡时中心点与辐射范围必填");
            }
        }
    }

    private void checkWindow(String start, String end, int slot) {
        if (start == null || end == null || start.isBlank() || end.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "第 " + slot + " 次打卡时间窗必填");
        }
        LocalTime s = parseTime(start, slot);
        LocalTime e = parseTime(end, slot);
        if (!e.isAfter(s)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "第 " + slot + " 次打卡结束时间必须晚于开始时间");
        }
    }

    private LocalTime parseTime(String value, int slot) {
        try {
            return LocalTime.parse(value, HH_MM);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "第 " + slot + " 次打卡时间格式应为 HH:mm");
        }
    }

    /**
     * 当日兜底排班：无排班时按规则生成一行（幂等，唯一键兜底）。
     *
     * <p>结论：需要兜底行——统计的应打基线和打卡的窗口归属都以排班为准，
     * 无排班时用规则即时补一行，节假日跳过日生成休息行且不要求打卡；
     * 已有人工排班/请假不覆盖。</p>
     */
    private AttSchedule ensureTodaySchedule(Long userId, AttRule rule, LocalDate today) {
        AttSchedule existing = scheduleFor(userId, today);
        if (existing != null) {
            return existing;
        }
        AttSchedule row = new AttSchedule();
        row.setUserId(userId);
        row.setRuleId(rule.getId());
        row.setScheduleDate(today);
        row.setCheckinCount(rule.getCheckinCount());
        row.setIsWorkday(isWorkdayByHolidayOrWeekday(rule, today) ? 1 : 0);
        try {
            scheduleMapper.insert(row);
        } catch (RuntimeException duplicate) {
            AttSchedule raced = scheduleFor(userId, today);
            if (raced != null) {
                return raced;
            }
            throw duplicate;
        }
        return row;
    }

    private AttSchedule scheduleFor(Long userId, LocalDate date) {
        return scheduleMapper.selectOne(Wrappers.<AttSchedule>lambdaQuery()
                .eq(AttSchedule::getUserId, userId)
                .eq(AttSchedule::getScheduleDate, date));
    }

    private AttRule resolveRule(Long userId, AttSchedule schedule) {
        if (schedule != null && schedule.getRuleId() != null) {
            AttRule bySchedule = ruleMapper.selectById(schedule.getRuleId());
            if (bySchedule != null && Integer.valueOf(1).equals(bySchedule.getStatus())) {
                return bySchedule;
            }
        }
        return ruleMapper.selectOne(Wrappers.<AttRule>lambdaQuery()
                .eq(AttRule::getStatus, 1)
                .orderByAsc(AttRule::getId)
                .last("LIMIT 1"));
    }

    private boolean isWorkdayRequired(AttRule rule, AttSchedule schedule, LocalDate date) {
        if (schedule != null) {
            return Integer.valueOf(1).equals(schedule.getIsWorkday())
                    && schedule.getLeaveType() == null;
        }
        return isWorkdayByHolidayOrWeekday(rule, date);
    }

    private boolean isWorkdayByHolidayOrWeekday(AttRule rule, LocalDate date) {
        if (Integer.valueOf(1).equals(rule.getSkipHoliday()) && isHoliday(date)) {
            return false;
        }
        return !isWeekend(date) || isWorkdayByHoliday(date);
    }

    private int expectedCount(AttSchedule schedule, AttRule rule) {
        if (schedule != null && schedule.getCheckinCount() != null) {
            return schedule.getCheckinCount();
        }
        return rule.getCheckinCount() == null ? 2 : rule.getCheckinCount();
    }

    private int matchSlot(AttRule rule, LocalTime now, LocalDate date) {
        int count = rule.getCheckinCount() == null ? 2 : rule.getCheckinCount();
        for (int slot = 1; slot <= count; slot++) {
            String s = windowStart(rule, slot);
            String e = windowEnd(rule, slot);
            if (s == null || e == null) {
                continue;
            }
            LocalTime start = LocalTime.parse(s, HH_MM);
            LocalTime end = LocalTime.parse(e, HH_MM);
            if (!now.isBefore(start) && !now.isAfter(end)) {
                return slot;
            }
        }
        return -1;
    }

    private String windowStart(AttRule rule, int slot) {
        return switch (slot) {
            case 1 -> rule.getWindow1Start();
            case 2 -> rule.getWindow2Start();
            case 3 -> rule.getWindow3Start();
            case 4 -> rule.getWindow4Start();
            default -> null;
        };
    }

    private String windowEnd(AttRule rule, int slot) {
        return switch (slot) {
            case 1 -> rule.getWindow1End();
            case 2 -> rule.getWindow2End();
            case 3 -> rule.getWindow3End();
            case 4 -> rule.getWindow4End();
            default -> null;
        };
    }

    private AttRecord findRecord(Long userId, LocalDate date, int slot) {
        return recordMapper.selectOne(Wrappers.<AttRecord>lambdaQuery()
                .eq(AttRecord::getUserId, userId)
                .eq(AttRecord::getCheckinDate, date)
                .eq(AttRecord::getSlotNo, slot));
    }

    private LocalTime parseWindowTime(String value) {
        return LocalTime.parse(value, HH_MM);
    }

    private boolean isHoliday(LocalDate date) {
        HolidayProvider provider = firstHolidayProvider();
        return provider != null && provider.isHoliday(date);
    }

    private boolean isWorkdayByHoliday(LocalDate date) {
        HolidayProvider provider = firstHolidayProvider();
        return provider != null && provider.isWorkday(date);
    }

    private boolean isWeekend(LocalDate date) {
        return date.getDayOfWeek() == java.time.DayOfWeek.SATURDAY || date.getDayOfWeek() == java.time.DayOfWeek.SUNDAY;
    }

    private HolidayProvider firstHolidayProvider() {
        try {
            List<HolidayProvider> providers = ServiceProvider.of(HolidayProvider.class).collectDistinct();
            return providers.isEmpty() ? null : providers.get(0);
        } catch (Throwable ex) {
            log.warn("[attendance] 节假日 SPI 装载失败，按普通工作日降级: {}", ex.getMessage());
            return null;
        }
    }

    private int distanceMeters(BigDecimal centerLat, BigDecimal centerLng, BigDecimal lat, BigDecimal lng) {
        double lat1 = Math.toRadians(centerLat.doubleValue());
        double lat2 = Math.toRadians(lat.doubleValue());
        double dLat = lat2 - lat1;
        double dLng = Math.toRadians(lng.doubleValue() - centerLng.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return (int) Math.round(EARTH_RADIUS_M * c);
    }

    private AttRuleDTO toRuleDTO(AttRule r) {
        return new AttRuleDTO(r.getId(), r.getRuleName(), r.getCheckinCount(),
                r.getWindow1Start(), r.getWindow1End(), r.getWindow2Start(), r.getWindow2End(),
                r.getWindow3Start(), r.getWindow3End(), r.getWindow4Start(), r.getWindow4End(),
                r.getLocationEnabled(), r.getCenterLat(), r.getCenterLng(), r.getRadiusMeters(),
                r.getSkipHoliday(), r.getAutoSchedule(), r.getStatus());
    }

    /**
     * 发布打卡成功事件（有事务时延到提交后，避免通知先于数据可见）。
     *
     * <p>只对真实写入的新记录调用；幂等重放路径不发布。</p>
     *
     * @param userId 用户标识
     * @param record 打卡记录
     */
    private void publishCheckinSuccess(Long userId, AttRecordDTO record) {
        AttCheckinSuccessEvent event = new AttCheckinSuccessEvent(
                userId, record.recordId(), record.slotNo(), record.checkinDate());
        try {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        eventPublisher.publishEvent(event);
                    }
                });
            } else {
                eventPublisher.publishEvent(event);
            }
        } catch (Exception e) {
            log.warn("发布打卡成功事件失败，不影响打卡结果: {}", e.getMessage());
        }
    }

    private AttRecordDTO toRecordDTO(AttRecord r, boolean already) {
        return new AttRecordDTO(r.getId(), r.getUserId(), r.getRuleId(), r.getSlotNo(),
                r.getCheckinDate(), r.getCheckinTime(), already, r.getDistanceMeters());
    }

    private Map<Long, UserOption> loadUsers(List<Long> userIds) {
        UserQuery query = userQueryProvider.getIfAvailable();
        if (query == null || userIds.isEmpty()) {
            return Map.of();
        }
        List<UserOption> options = query.findByUserIds(userIds);
        if (options == null || options.isEmpty()) {
            return Map.of();
        }
        return options.stream()
                .filter(o -> o.userId() != null)
                .collect(Collectors.toMap(UserOption::userId, o -> o, (a, b) -> a));
    }

    private String displayName(UserOption user) {
        if (user == null) {
            return null;
        }
        if (user.nickname() != null && !user.nickname().isBlank()) {
            return user.nickname().trim();
        }
        if (user.username() != null && !user.username().isBlank()) {
            return user.username().trim();
        }
        return null;
    }

    private AttScheduleDTO toScheduleDTO(AttSchedule s) {
        return new AttScheduleDTO(s.getId(), s.getUserId(), s.getRuleId(), s.getScheduleDate(),
                s.getShiftName(), s.getCheckinCount(), s.getIsWorkday(), s.getLeaveType(), s.getRemark());
    }
}
