package com.chua.starter.signin.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import com.chua.starter.signin.dto.SignInConfigAuditPageDTO;
import com.chua.starter.signin.dto.SignInDayDTO;
import com.chua.starter.signin.dto.SignInLevelConfigDTO;
import com.chua.starter.signin.dto.SignInLevelConfigUpdateRequest;
import com.chua.starter.signin.dto.SignInLevelDTO;
import com.chua.starter.signin.dto.SignInPointsRuleDTO;
import com.chua.starter.signin.dto.SignInPointsPageDTO;
import com.chua.starter.signin.dto.SignInPointsRuleUpdateRequest;
import com.chua.starter.signin.dto.SignInRankDTO;
import com.chua.starter.signin.dto.SignInResultDTO;
import com.chua.starter.signin.dto.SignInStatsDTO;
import com.chua.starter.signin.dto.SignInTodayDTO;
import com.chua.starter.signin.dto.SignInUserPageDTO;
import com.chua.starter.signin.dto.UserSignInSummaryDTO;
import com.chua.starter.signin.service.SignInLevelService;
import com.chua.starter.signin.service.SignInPointsService;
import com.chua.starter.signin.service.SignInService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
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

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * 签到控制器
 *
 * <p>提供签到系统的用户端接口（签到、日历、统计、经验等级）和管理员端接口
 * （用户签到汇总、经验等级配置、积分规则）。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Slf4j
@RestController
@RequestMapping("/signin")
@Tag(name = "Sign-In System", description = "签到系统：每日签到、月度日历、积分统计、经验等级")
@RequiredArgsConstructor
public class SignInController {

    /** 月度日历的数据键格式，与 SQL 的 {@code DATE_FORMAT(..., '%Y-%m')} 保持一致。 */
    private static final DateTimeFormatter YEAR_MONTH_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM", Locale.ROOT);

    /**
     * 签到核心服务
     */
    private final SignInService signInService;

    /**
     * 签到经验等级服务
     */
    private final SignInLevelService signInLevelService;

    /**
     * 积分服务（流水分页）
     */
    private final SignInPointsService pointsService;

    /**
     * 当前身份提供者（宿主未接入认证体系时为空）
     */
    private final ObjectProvider<AuthService> authServiceProvider;

    /**
     * 未登录提示
     */
    private static final String ERROR_LOGIN_REQUIRED = "请先登录";

    /**
     * 越权访问提示
     */
    private static final String ERROR_OTHER_USER_FORBIDDEN = "无权访问他人的签到数据";

    /**
     * 用户签到。
     *
     * <p>包含防抖机制：同一用户同一日期重复请求将被拦截。</p>
     *
     * @param userId 用户标识
     * @return 签到结果
     */
    @Operation(summary = "用户签到")
    @PostMapping("/do")
    public ReturnResult<SignInResultDTO> doSignIn(@RequestParam Long userId) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(signInService.signIn(userId));
    }

    /**
     * 查询今日是否已签到。
     *
     * @param userId 用户标识
     * @return 签到状态
     */
    @Operation(summary = "查询今日签到状态")
    @GetMapping("/today/{userId}")
    public ReturnResult<SignInTodayDTO> checkToday(@PathVariable Long userId) {
        requireSelfOrAdmin(userId);
        boolean signed = signInService.isSignedToday(userId);
        return ReturnResult.ok(new SignInTodayDTO(signed, userId));
    }

    /**
     * 查询月度签到日历。
     *
     * @param userId    用户标识
     * @param yearMonth 年月，格式 yyyy-MM，默认当月
     * @return 已签到日期列表
     */
    @Operation(summary = "查询月度签到日历")
    @GetMapping("/calendar/{userId}")
    public ReturnResult<List<SignInDayDTO>> getCalendar(
            @PathVariable Long userId,
            @RequestParam(required = false) String yearMonth) {
        requireSelfOrAdmin(userId);
        if (yearMonth == null) {
            yearMonth = java.time.LocalDate.now().format(YEAR_MONTH_FORMATTER);
        }
        return ReturnResult.ok(signInService.getCalendar(userId, yearMonth));
    }

    /**
     * 查询用户签到统计。
     *
     * @param userId 用户标识
     * @return 签到统计
     */
    @Operation(summary = "查询用户签到统计")
    @GetMapping("/stats/{userId}")
    public ReturnResult<SignInStatsDTO> getStats(@PathVariable Long userId) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(signInService.getStats(userId));
    }

    /**
     * 查询用户经验等级。
     *
     * <p>经验取累计签到积分，等级由管理端配置的等级规则换算；经验等级体系关闭时
     * {@code enabled} 返回 {@code false}，前端隐藏等级展示，签到积分照常发放。</p>
     *
     * @param userId 用户标识
     * @return 经验等级快照
     */
    @Operation(summary = "查询用户经验等级")
    @GetMapping("/level/{userId}")
    public ReturnResult<SignInLevelDTO> getLevel(@PathVariable Long userId) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(signInLevelService.getLevelState(userId));
    }

    /**
     * 分页查询积分流水。
     *
     * <p>用户端按本人校验后查询自己的流水；管理员端用
     * {@code @Permission} 保护。两者共用同一分页服务，
     * 前端按当前用户展示时只传自身 {@code userId}。</p>
     *
     * @param userId 用户标识
     * @param page 页码，默认 1
     * @param pageSize 每页条数，默认 20（上限 100）
     * @return 积分流水分页
     */
    @Operation(summary = "积分流水分页")
    @GetMapping("/points-page/{userId}")
    public ReturnResult<SignInPointsPageDTO> pagePoints(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(pointsService.pagePointsRecords(userId, page, pageSize));
    }

    /**
     * 分页查询用户签到汇总（管理员端）。
     *
     * <p>按用户聚合签到天数和总积分，按积分降序排列。</p>
     *
     * @param page     页码，默认 1
     * @param pageSize 每页条数，默认 10
     * @return 用户签到汇总列表
     */
    @Operation(summary = "管理员：用户签到汇总分页")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @GetMapping("/users/page")
    public ReturnResult<SignInUserPageDTO> pageUsers(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        List<UserSignInSummaryDTO> records = signInService.getEnrichedUserSummaryPage(page, pageSize);
        long total = signInService.countUserSummary();
        return ReturnResult.ok(new SignInUserPageDTO(records, total, page, pageSize));
    }

    /**
     * 查询经验等级配置（管理员端）。
     *
     * @return 开关与全部等级规则
     */
    @Operation(summary = "管理员：查询经验等级配置")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @GetMapping("/level-config")
    public ReturnResult<SignInLevelConfigDTO> getLevelConfig() {
        return ReturnResult.ok(signInLevelService.getLevelConfig());
    }

    /**
     * 保存经验等级配置（管理员端）。
     *
     * @param request 开关与等级规则
     * @return 保存后的配置
     */
    @Operation(summary = "管理员：保存经验等级配置")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @PutMapping("/level-config")
    public ReturnResult<SignInLevelConfigDTO> saveLevelConfig(
            @RequestBody SignInLevelConfigUpdateRequest request) {
        return ReturnResult.ok(signInLevelService.saveLevelConfig(request));
    }

    /**
     * 查询周期排行榜（近 7 日 / 近 30 日）。
     *
     * @param period 周期天数，仅接受 7 或 30
     * @param limit 返回条数，默认 20（上限 100）
     * @return 排行榜行
     */
    @Operation(summary = "周期签到排行榜")
    @GetMapping("/rank")
    public ReturnResult<List<SignInRankDTO>> rank(
            @RequestParam(defaultValue = "7") Integer period,
            @RequestParam(defaultValue = "20") Integer limit) {
        CurrentUser user = requireLogin();
        Long currentUserId = null;
        try {
            if (user != null && user.getUserId() != null && !user.getUserId().isBlank() && !"0".equals(user.getUserId())) {
                currentUserId = Long.valueOf(user.getUserId());
            }
        } catch (NumberFormatException ignored) {
            currentUserId = null;
        }
        return ReturnResult.ok(signInLevelService.getRank(period, limit, currentUserId));
    }

    /**
     * 配置审计分页（管理员端）：按创建时间倒序，可按动作过滤。
     *
     * @param action 动作过滤（LEVEL_CONFIG / POINTS_RULE），为空查全部
     * @param page 页码，默认 1
     * @param pageSize 每页条数，默认 20（上限 100）
     * @return 审计分页
     */
    @Operation(summary = "管理员：配置审计分页")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @GetMapping("/config-audit/page")
    public ReturnResult<SignInConfigAuditPageDTO> pageConfigAudit(
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return ReturnResult.ok(signInLevelService.pageConfigAudit(action, page, pageSize));
    }

    /**
     * 查询签到积分规则（管理员端）。
     *
     * @return 积分规则列表
     */
    @Operation(summary = "管理员：查询签到积分规则")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @GetMapping("/points-rules")
    public ReturnResult<List<SignInPointsRuleDTO>> listPointsRules() {
        return ReturnResult.ok(signInLevelService.listPointsRules());
    }

    /**
     * 更新签到积分规则（管理员端）。
     *
     * @param id      规则标识
     * @param request 更新内容
     * @return 更新后的规则
     */
    @Operation(summary = "管理员：更新签到积分规则")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @PutMapping("/points-rules/{id}")
    public ReturnResult<SignInPointsRuleDTO> updatePointsRule(
            @PathVariable Long id,
            @RequestBody SignInPointsRuleUpdateRequest request) {
        return ReturnResult.ok(signInLevelService.updatePointsRule(id, request));
    }

    /**
     * 取得当前登录用户；宿主未接入认证体系时返回 {@code null}。
     *
     * @return 当前登录用户，未登录或无身份源时为 {@code null}
     */
    private CurrentUser currentUser() {
        AuthService authService = authServiceProvider.getIfAvailable();
        return authService == null ? null : authService.getCurrentUser();
    }

    /**
     * 要求已登录，未登录直接以 401 拒绝。
     *
     * @return 当前登录用户
     */
    private CurrentUser requireLogin() {
        CurrentUser user = currentUser();
        // 兜底实现 DefaultAuthService 会返回 userId="0" 的匿名占位用户，按未登录处理
        if (user == null || user.getUserId() == null
                || user.getUserId().isBlank() || "0".equals(user.getUserId())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ERROR_LOGIN_REQUIRED);
        }
        return user;
    }

    /**
     * 要求本人或管理员，越权直接以 403 拒绝。
     *
     * @param userId 目标用户标识
     */
    private void requireSelfOrAdmin(Long userId) {
        CurrentUser user = requireLogin();
        if (isAdmin(user) || String.valueOf(userId).equals(user.getUserId())) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, ERROR_OTHER_USER_FORBIDDEN);
    }

    /**
     * 判断当前用户是否管理员（ADMIN / SUPER_ADMIN）。
     *
     * <p>角色匹配复用 {@link CurrentUser#hasRole(String[])}，与 {@code @Permission} 的判定口径一致。</p>
     *
     * @param user 当前登录用户
     * @return 管理员返回 {@code true}
     */
    private static boolean isAdmin(CurrentUser user) {
        return user.hasRole(new String[]{PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN});
    }
}
