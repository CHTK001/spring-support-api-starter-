package com.chua.starter.attendance.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.attendance.dto.AttCheckinRequest;
import com.chua.starter.attendance.dto.AttRecordDTO;
import com.chua.starter.attendance.dto.AttRuleDTO;
import com.chua.starter.attendance.dto.AttRuleSaveRequest;
import com.chua.starter.attendance.dto.AttScheduleDTO;
import com.chua.starter.attendance.dto.AttScheduleUpdateRequest;
import com.chua.starter.attendance.dto.AttStatsDTO;
import com.chua.starter.attendance.dto.AttStatsPageDTO;
import com.chua.starter.attendance.dto.AttTodayDTO;
import com.chua.starter.attendance.service.AttService;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * 打卡考勤控制器。
 *
 * <p>用户端：今日状态 / 打卡（幂等）。管理员端：规则、排班、统计。
 * 与签到（{@code /signin/**}）是两套独立业务，不共用表与规则。</p>
 *
 * @since 4.0.0.42
 */
@RestController
@RequestMapping("/attendance")
@Tag(name = "Attendance", description = "打卡考勤：区域/次数窗口打卡、排班与统计")
@RequiredArgsConstructor
public class AttController {

    private final AttService attService;
    private final ObjectProvider<AuthService> authServiceProvider;

    private static final String ERROR_LOGIN_REQUIRED = "请先登录";
    private static final String ERROR_OTHER_USER_FORBIDDEN = "无权访问他人的打卡数据";

    /** 用户打卡（幂等：同一窗口重复提交返回已有记录）。 */
    @Operation(summary = "用户打卡")
    @PostMapping("/checkin/{userId}")
    public ReturnResult<AttRecordDTO> checkin(@PathVariable Long userId, @RequestBody AttCheckinRequest request) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(attService.checkin(userId, request));
    }

    /** 今日打卡状态（用户端）。 */
    @Operation(summary = "今日打卡状态")
    @GetMapping("/today/{userId}")
    public ReturnResult<AttTodayDTO> today(@PathVariable Long userId) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(attService.today(userId));
    }

    /** 查询全部打卡规则（管理员端）。 */
    @Operation(summary = "管理员：打卡规则列表")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @GetMapping("/rules")
    public ReturnResult<List<AttRuleDTO>> listRules() {
        return ReturnResult.ok(attService.listRules());
    }

    /** 保存打卡规则（管理员端）。 */
    @Operation(summary = "管理员：保存打卡规则")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @PutMapping({"/rules", "/rules/{id}"})
    public ReturnResult<AttRuleDTO> saveRule(@PathVariable(required = false) Long id,
                                             @RequestBody AttRuleSaveRequest request) {
        return ReturnResult.ok(attService.saveRule(id, request));
    }

    /** 按周生成排班（管理员端）。 */
    @Operation(summary = "管理员：按周生成排班")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @PostMapping("/schedules/generate")
    public ReturnResult<List<AttScheduleDTO>> generateWeek(
            @RequestParam Long userId,
            @RequestParam Long ruleId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return ReturnResult.ok(attService.generateWeek(userId, ruleId, weekStart));
    }

    /** 查询排班区间（管理员端 / 本人）。 */
    @Operation(summary = "排班区间查询")
    @GetMapping("/schedules/{userId}")
    public ReturnResult<List<AttScheduleDTO>> listSchedule(
            @PathVariable Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(attService.listSchedule(userId, start, end));
    }

    /** 逐条调整排班（管理员端）。 */
    @Operation(summary = "管理员：逐条调整排班")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @PutMapping("/schedules/{id}")
    public ReturnResult<AttScheduleDTO> updateSchedule(@PathVariable Long id,
                                                       @RequestBody AttScheduleUpdateRequest request) {
        return ReturnResult.ok(attService.updateSchedule(id, request));
    }

    /** 打卡统计（管理员端）。 */
    @Operation(summary = "管理员：打卡统计")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @GetMapping("/stats")
    public ReturnResult<AttStatsPageDTO> stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(required = false) String displayName,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return ReturnResult.ok(attService.statsPage(start, end, displayName, page, pageSize));
    }

    private CurrentUser currentUser() {
        AuthService authService = authServiceProvider.getIfAvailable();
        return authService == null ? null : authService.getCurrentUser();
    }

    private CurrentUser requireLogin() {
        CurrentUser user = currentUser();
        if (user == null || user.getUserId() == null || user.getUserId().isBlank() || "0".equals(user.getUserId())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ERROR_LOGIN_REQUIRED);
        }
        return user;
    }

    private void requireSelfOrAdmin(Long userId) {
        CurrentUser user = requireLogin();
        if (isAdmin(user) || String.valueOf(userId).equals(user.getUserId())) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, ERROR_OTHER_USER_FORBIDDEN);
    }

    private static boolean isAdmin(CurrentUser user) {
        return user.hasRole(new String[]{PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN});
    }
}
