package com.chua.starter.achievement.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.achievement.dto.ReportStatsDTO;
import com.chua.starter.achievement.dto.UnlockedAchievementDTO;
import com.chua.starter.achievement.dto.UserAchievementStatsDTO;
import com.chua.starter.achievement.mapper.AchievementTierMapper;
import com.chua.starter.achievement.mapper.UserAchievementMapper;
import com.chua.starter.achievement.model.AchievementTier;
import com.chua.starter.achievement.model.UserAchievement;
import com.chua.starter.achievement.service.AchievementService;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import com.chua.common.support.utils.StringUtils;

/**
 * 成就控制器
 *
 * <p>面向前端提供成就查询接口：用户成就状态、段位定义、统计概览以及管理员 CRUD 操作。</p>
 *
 * @since 2026-08-07
 * @author CH
 */
@Slf4j
@RestController
@RequestMapping("/achievement")
@Tag(name = "成就系统", description = "成就查询与管理接口")
@RequiredArgsConstructor
public class AchievementController {

    /**
     * 成就业务服务
     */
    private final AchievementService achievementService;

    /**
     * 成就段位定义 映射器
     */
    private final AchievementTierMapper tierMapper;

    /**
     * 用户成就记录 映射器
     */
    private final UserAchievementMapper userAchievementMapper;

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
    private static final String ERROR_OTHER_USER_FORBIDDEN = "无权访问他人的成就数据";

    // ================== 管理员增删改查 ==================

    /**
     * 分页查询成就段位定义列表（管理员端）。
     *
     * @param page     页码，默认 1
     * @param pageSize 每页条数，默认 10
     * @param type     分组标识（可选）
     * @return 段位定义分页结果
     */
    @Operation(summary = "分页查询成就段位定义")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @GetMapping("/tiers/page")
    public ReturnResult<Page<AchievementTier>> pageTiers(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String type) {
        Page<AchievementTier> pageParam = new Page<>(page, pageSize);
        LambdaQueryWrapper<AchievementTier> wrapper = new LambdaQueryWrapper<AchievementTier>()
                .orderByAsc(AchievementTier::getType)
                .orderByAsc(AchievementTier::getSort)
                .orderByAsc(AchievementTier::getLevel);
        if (StringUtils.isNotEmpty(type)) {
            wrapper.eq(AchievementTier::getType, type);
        }
        return ReturnResult.ok(tierMapper.selectPage(pageParam, wrapper));
    }

    /**
     * 新增成就段位定义（管理员端）。
     *
     * @param tier 段位定义
     * @return 是否插入成功
     */
    @Operation(summary = "新增成就段位定义")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @PostMapping("/tiers/save")
    public ReturnResult<Boolean> saveTier(@RequestBody AchievementTier tier) {
        return ReturnResult.ok(tierMapper.insert(tier) > 0);
    }

    /**
     * 更新成就段位定义（管理员端）。
     *
     * @param tier 段位定义
     * @return 是否更新成功
     */
    @Operation(summary = "更新成就段位定义")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @PutMapping("/tiers/update")
    public ReturnResult<Boolean> updateTier(@RequestBody AchievementTier tier) {
        return ReturnResult.ok(tierMapper.updateById(tier) > 0);
    }

    /**
     * 删除成就段位定义（管理员端）。
     *
     * @param id 段位定义标识
     * @return 是否删除成功
     */
    @Operation(summary = "删除成就段位定义")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @DeleteMapping("/tiers/delete")
    public ReturnResult<Boolean> deleteTier(@RequestParam Long id) {
        return ReturnResult.ok(tierMapper.deleteById(id) > 0);
    }

    /**
     * 查询全部已定义的成就分组标识列表。
     *
     * @return 分组标识去重后的列表
     */
    @Operation(summary = "查询全部成就分组")
    @GetMapping("/tiers/types")
    public ReturnResult<List<String>> listTypes() {
        requireLogin();
        List<AchievementTier> all = tierMapper.selectList(null);
        return ReturnResult.ok(all.stream()
                .map(AchievementTier::getType)
                .distinct()
                .toList());
    }

    /**
     * 分页查询指定用户的成就记录（管理员端）。
     *
     * @param userId   用户标识
     * @param page     页码，默认 1
     * @param pageSize 每页条数，默认 10
     * @param type     分组标识（可选）
     * @return 用户成就记录分页结果
     */
    @Operation(summary = "分页查询用户成就记录")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    @GetMapping("/records/page")
    public ReturnResult<Page<UserAchievement>> pageRecords(
            @RequestParam Long userId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String type) {
        Page<UserAchievement> pageParam = new Page<>(page, pageSize);
        LambdaQueryWrapper<UserAchievement> wrapper = new LambdaQueryWrapper<UserAchievement>()
                .eq(UserAchievement::getUserId, userId)
                .orderByDesc(UserAchievement::getUnlockedAt);
        if (StringUtils.isNotEmpty(type)) {
            wrapper.eq(UserAchievement::getType, type);
        }
        return ReturnResult.ok(userAchievementMapper.selectPage(pageParam, wrapper));
    }

    // ================== 用户端接口 ==================

    /**
     * 用户标识必填提示
     */
    private static final String ERROR_USER_ID_REQUIRED = "userId is required";

    /**
     * 上报用户统计值并刷新成就判定。
     *
     * <p>前端将自身掌握的行为数据批量上报，写入 KvEngine 后统一触发成就解锁。</p>
     *
     * @param dto 上报统计值请求
     * @return 新解锁的成就列表
     */
    @Operation(summary = "上报用户统计并刷新成就")
    @PostMapping("/report")
    public ReturnResult<List<UnlockedAchievementDTO>> reportStats(@RequestBody ReportStatsDTO dto) {
        if (dto == null || dto.userId() == null) {
            return ReturnResult.error(ERROR_USER_ID_REQUIRED);
        }
        requireSelfOrAdmin(dto.userId());
        return ReturnResult.ok(achievementService.reportStats(dto.userId(), dto.stats()));
    }

    /**
     * 查询用户已解锁的成就列表。
     *
     * @param userId 用户标识
     * @return 已解锁成就列表
     */
    @Operation(summary = "查询用户已解锁成就")
    @GetMapping("/my/{userId}")
    public ReturnResult<List<UnlockedAchievementDTO>> getMyAchievements(@PathVariable Long userId) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(achievementService.getUnlocked(userId));
    }

    /**
     * 查询用户成就统计概览。
     *
     * @param userId 用户标识
     * @return 成就统计概览
     */
    @Operation(summary = "查询用户成就统计")
    @GetMapping("/stats/{userId}")
    public ReturnResult<UserAchievementStatsDTO> getStats(@PathVariable Long userId) {
        requireSelfOrAdmin(userId);
        List<UnlockedAchievementDTO> unlocked = achievementService.getUnlocked(userId);
        Map<String, Optional<UnlockedAchievementDTO>> byType = unlocked.stream()
                .collect(Collectors.groupingBy(
                        UnlockedAchievementDTO::type,
                        Collectors.maxBy(Comparator.comparingInt(UnlockedAchievementDTO::level))
                ));
        Map<String, Integer> unlockedByType = byType.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().map(UnlockedAchievementDTO::level).orElse(0)
                ));
        UserAchievementStatsDTO stats = new UserAchievementStatsDTO(
                userId,
                unlocked.size(),
                (int) achievementService.countAllTiers(),
                unlockedByType
        );
        return ReturnResult.ok(stats);
    }

    /**
     * 查询指定分组下的段位定义列表。
     *
     * @param type 分组标识
     * @return 段位定义列表
     */
    @Operation(summary = "按分组查询成就段位")
    @GetMapping("/tiers/{type}")
    public ReturnResult<List<AchievementTier>> getTierList(@PathVariable String type) {
        requireLogin();
        return ReturnResult.ok(achievementService.getTierListByType(type));
    }

    /**
     * 查询用户在指定分组下尚未解锁的段位列表。
     *
     * @param userId 用户标识
     * @param type   分组标识
     * @return 未解锁段位列表
     */
    @Operation(summary = "查询用户未完成的成就段位")
    @GetMapping("/uncompleted/{userId}/{type}")
    public ReturnResult<List<AchievementTier>> getUncompleted(@PathVariable Long userId, @PathVariable String type) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(achievementService.getUncompleted(userId, type));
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
