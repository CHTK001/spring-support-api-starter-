package com.chua.starter.signin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import com.chua.starter.common.support.user.UserOption;
import com.chua.starter.common.support.user.UserQuery;
import com.chua.starter.signin.dto.SignInConfigAuditPageDTO;
import com.chua.starter.signin.dto.SignInLevelConfigDTO;
import com.chua.starter.signin.dto.SignInLevelConfigUpdateRequest;
import com.chua.starter.signin.dto.SignInLevelDTO;
import com.chua.starter.signin.dto.SignInLevelRuleDTO;
import com.chua.starter.signin.dto.SignInRankDTO;
import com.chua.starter.signin.dto.SignInPointsRuleDTO;
import com.chua.starter.signin.dto.SignInPointsRuleUpdateRequest;
import com.chua.starter.signin.dto.UserSignInSummaryDTO;
import com.chua.starter.signin.mapper.SignInConfigAuditMapper;
import com.chua.starter.signin.mapper.SignInLevelConfigMapper;
import com.chua.starter.signin.mapper.SignInLevelRuleMapper;
import com.chua.starter.signin.mapper.SignInPointsRuleMapper;
import com.chua.starter.signin.mapper.SignInRecordMapper;
import com.chua.starter.signin.model.SignInConfigAudit;
import com.chua.starter.signin.model.SignInLevelConfig;
import com.chua.starter.signin.model.SignInLevelRule;
import com.chua.starter.signin.model.SignInPointsRule;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 签到经验等级服务。
 *
 * <p>经验（XP）不建独立流水：直接取 {@code sign_in_record.points} 累计值，
 * 等级由 {@code sign_in_level_rule} 中启用的门槛换算。经验开关关闭时，
 * 签到积分仍照常发放，仅 {@link #getLevelState(Long)} 返回 {@code enabled=false}
 * 让前端回落普通签到卡片。</p>
 *
 * @since 4.0.0.42
 */
@Service
@RequiredArgsConstructor
public class SignInLevelService {

    /**
     * 经验等级总开关配置键
     */
    private static final String CONFIG_XP_ENABLED = "XP_ENABLED";

    /**
     * 等级规则表
     */
    private final SignInLevelRuleMapper levelRuleMapper;

    /**
     * 等级配置表
     */
    private final SignInLevelConfigMapper levelConfigMapper;

    /**
     * 积分规则表
     */
    private final SignInPointsRuleMapper pointsRuleMapper;

    /**
     * 签到记录表（仅读本模块自己的累计积分）
     */
    private final SignInRecordMapper recordMapper;

    /**
     * 积分计算服务（取每日基础经验）
     */
    private final SignInPointsService pointsService;

    /**
     * 用户查询契约（宿主装配 system 实现；未装配时汇总名称降级为空，不读用户表）
     */
    private final ObjectProvider<UserQuery> userQueryProvider;

    /** 配置审计表 */
    private final SignInConfigAuditMapper auditMapper;

    /** 鉴权服务（审计修改人解析；未接入时为空） */
    private final ObjectProvider<AuthService> authServiceProvider;

    /**
     * 查询用户经验等级快照。
     *
     * @param userId 用户标识
     * @return 等级快照；开关关闭时 enabled=false，其余字段按 Lv.1/0 XP 返回
     */
    public SignInLevelDTO getLevelState(Long userId) {
        int xp = valueOrZero(recordMapper.selectTotalPointsByUserId(userId));
        int signInXp = pointsService.getDailySignPoints();
        StreakMilestone nextStreak = nextStreakMilestone(userId);
        if (!isXpEnabled()) {
            return new SignInLevelDTO(userId, false, 1, "", xp, 0, null, null, 0, true, signInXp,
                    nextStreak.days(), nextStreak.points(), nextStreak.daysToGo(), null);
        }
        List<SignInLevelRule> rules = enabledRules();
        if (rules.isEmpty()) {
            return new SignInLevelDTO(userId, true, 1, "", xp, 0, null, null, 0, true, signInXp,
                    nextStreak.days(), nextStreak.points(), nextStreak.daysToGo(), null);
        }
        SignInLevelRule current = rules.get(0);
        SignInLevelRule next = null;
        for (int i = 0; i < rules.size(); i++) {
            SignInLevelRule rule = rules.get(i);
            if (xp >= valueOrZero(rule.getXpThreshold())) {
                current = rule;
                next = i + 1 < rules.size() ? rules.get(i + 1) : null;
            } else {
                next = rule;
                break;
            }
        }
        int levelStartXp = valueOrZero(current.getXpThreshold());
        int progress;
        boolean maxLevel = next == null;
        if (maxLevel) {
            progress = 100;
        } else {
            int span = Math.max(1, valueOrZero(next.getXpThreshold()) - levelStartXp);
            progress = Math.min(100, Math.max(0, (xp - levelStartXp) * 100 / span));
        }
        Integer daysToNextLevel = null;
        if (!maxLevel && signInXp > 0 && next.getXpThreshold() != null) {
            int remaining = Math.max(0, next.getXpThreshold() - xp);
            daysToNextLevel = (int) Math.ceil((double) remaining / signInXp);
        }
        return new SignInLevelDTO(
                userId,
                true,
                valueOrOne(current.getLevelNo()),
                current.getTitle() == null ? "" : current.getTitle(),
                xp,
                levelStartXp,
                maxLevel ? null : next.getXpThreshold(),
                maxLevel ? null : next.getTitle(),
                progress,
                maxLevel,
                signInXp,
                nextStreak.days(),
                nextStreak.points(),
                nextStreak.daysToGo(),
                daysToNextLevel
        );
    }

    /**
     * 查询经验等级配置（管理员端）：开关 + 全部等级规则（含禁用）。
     *
     * @return 等级配置
     */
    public SignInLevelConfigDTO getLevelConfig() {
        List<SignInLevelRule> rules = levelRuleMapper.selectList(
                Wrappers.<SignInLevelRule>lambdaQuery()
                        .orderByAsc(SignInLevelRule::getXpThreshold)
                        .orderByAsc(SignInLevelRule::getLevelNo));
        List<SignInLevelRuleDTO> views = rules.stream().map(this::toRuleDTO).toList();
        return new SignInLevelConfigDTO(isXpEnabled(), views);
    }

    /**
     * 保存经验等级配置（管理员端，全量替换）。
     *
     * <p>校验：至少一条规则、首级门槛为 0、启用规则门槛严格递增；
     * 保存时按门槛升序重排 {@code levelNo}，并同步 XP 开关。</p>
     *
     * @param request 开关与等级规则
     * @return 保存后的配置
     */
    @Transactional(rollbackFor = Exception.class)
    public SignInLevelConfigDTO saveLevelConfig(SignInLevelConfigUpdateRequest request) {
        if (request == null || request.rules() == null || request.rules().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "至少保留一个等级");
        }
        List<SignInLevelRuleDTO> sorted = request.rules().stream()
                .sorted(Comparator.comparingInt(r -> valueOrZero(r.xpThreshold())))
                .toList();
        List<SignInLevelRuleDTO> enabled = sorted.stream()
                .filter(r -> !Integer.valueOf(0).equals(r.status()))
                .toList();
        if (enabled.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "至少保留一个启用等级");
        }
        if (valueOrZero(enabled.get(0).xpThreshold()) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "第 1 级的经验门槛必须为 0");
        }
        for (int i = 1; i < enabled.size(); i++) {
            if (valueOrZero(enabled.get(i).xpThreshold()) <= valueOrZero(enabled.get(i - 1).xpThreshold())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "等级经验门槛必须严格递增");
            }
        }

        SignInLevelConfigDTO before = getLevelConfig();
        levelRuleMapper.delete(Wrappers.<SignInLevelRule>lambdaQuery().isNotNull(SignInLevelRule::getId));
        for (int i = 0; i < sorted.size(); i++) {
            SignInLevelRuleDTO dto = sorted.get(i);
            SignInLevelRule entity = new SignInLevelRule();
            entity.setLevelNo(i + 1);
            entity.setXpThreshold(dto.xpThreshold());
            entity.setTitle(dto.title() == null ? "" : dto.title());
            entity.setStatus(dto.status() == null ? 1 : dto.status());
            levelRuleMapper.insert(entity);
        }

        if (request.enabled() != null) {
            saveXpEnabled(request.enabled());
        }
        SignInLevelConfigDTO after = getLevelConfig();
        writeAudit("LEVEL_CONFIG", null, levelConfigJson(before), levelConfigJson(after));
        return after;
    }

    /**
     * 查询全部签到积分规则（管理员端，含禁用）。
     *
     * @return 积分规则列表
     */
    public List<SignInPointsRuleDTO> listPointsRules() {
        List<SignInPointsRule> rules = pointsRuleMapper.selectList(
                Wrappers.<SignInPointsRule>lambdaQuery().orderByAsc(SignInPointsRule::getId));
        return rules.stream().map(this::toPointsDTO).toList();
    }

    /**
     * 更新一条签到积分规则（管理员端）。
     *
     * <p>字段为 null 表示不修改；积分值不得为负，状态只接受 0/1。</p>
     *
     * @param id 规则标识
     * @param request 更新内容
     * @return 更新后的规则
     */
    @Transactional(rollbackFor = Exception.class)
    public SignInPointsRuleDTO updatePointsRule(Long id, SignInPointsRuleUpdateRequest request) {
        SignInPointsRule rule = pointsRuleMapper.selectById(id);
        if (rule == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "积分规则不存在");
        }
        String beforeJson = pointsRuleJson(toPointsDTO(rule));
        if (request != null) {
            if (request.points() != null) {
                if (request.points() < 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "积分规则值不能为负数");
                }
                rule.setPoints(request.points());
            }
            if (request.description() != null) {
                rule.setDescription(request.description());
            }
            if (request.status() != null) {
                if (!Integer.valueOf(0).equals(request.status()) && !Integer.valueOf(1).equals(request.status())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "状态只能为 0 或 1");
                }
                rule.setStatus(request.status());
            }
        }
        pointsRuleMapper.updateById(rule);
        SignInPointsRuleDTO after = toPointsDTO(pointsRuleMapper.selectById(id));
        writeAudit("POINTS_RULE", id, beforeJson, pointsRuleJson(after));
        return after;
    }

    /**
     * 在签到汇总基础上补齐用户名称与等级（管理员端）。
     *
     * <p>用户名称经底层 {@link UserQuery} 契约批量取（宿主未装配时为空，不直读用户表）；
     * 等级由本模块规则换算。入参列表元素会被替换为补齐后的不可变视图。</p>
     *
     * @param records 原始汇总（仅 userId/signInDays/totalPoints）
     * @return 补齐名称与等级后的汇总
     */
    public List<UserSignInSummaryDTO> enrichSummary(List<UserSignInSummaryDTO> records) {
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        Map<Long, UserOption> users = loadUsers(records.stream().map(UserSignInSummaryDTO::userId).toList());
        List<UserSignInSummaryDTO> result = new ArrayList<>(records.size());
        for (UserSignInSummaryDTO record : records) {
            UserOption user = users.get(record.userId());
            SignInLevelDTO level = getLevelState(record.userId());
            result.add(new UserSignInSummaryDTO(
                    record.userId(),
                    user == null ? null : user.username(),
                    user == null ? null : user.nickname(),
                    displayName(user),
                    level.enabled() ? level.level() : null,
                    level.enabled() ? level.title() : null,
                    record.currentStreak(),
                    record.maxStreak(),
                    record.lastSignInDate(),
                    record.signInDays(),
                    record.totalPoints()
            ));
        }
        return List.copyOf(result);
    }

    /**
     * 查询周期排行榜（近 7 日 / 近 30 日，按窗口内积分降序）。
     *
     * <p>窗口起止由服务端 {@code LocalDate.now()} 计算，前端只传周期枚举，
     * 避免任意天数绕过口径；名称与等级复用管理员汇总同一补齐路径。</p>
     *
     * @param period 周期天数，仅接受 7 或 30
     * @param limit 返回条数上限（上限 100）
     * @param currentUserId 当前用户标识（用于计算本人排名；为 null 时不查本人行）
     * @return 排行榜行（rank 从 1 开始，含本人行时排在末尾并标注 isMe）
     */
    public List<SignInRankDTO> getRank(int period, int limit, Long currentUserId) {
        if (period != 7 && period != 30) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "排行榜周期只能是 7 或 30 天");
        }
        int safeLimit = Math.max(1, Math.min(100, limit));
        java.time.LocalDate end = java.time.LocalDate.now();
        java.time.LocalDate start = end.minusDays(period - 1L);
        List<SignInRankDTO> rows = recordMapper.selectRankPage(start, end, safeLimit);
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, UserOption> users = loadUsers(rows.stream().map(SignInRankDTO::userId).toList());
        List<SignInRankDTO> result = new ArrayList<>(rows.size());
        int rank = 1;
        for (SignInRankDTO row : rows) {
            UserOption user = users.get(row.userId());
            SignInLevelDTO level = getLevelState(row.userId());
            result.add(new SignInRankDTO(
                    rank++,
                    row.userId(),
                    displayName(user),
                    level.enabled() ? level.level() : null,
                    level.enabled() ? level.title() : null,
                    row.signInDays(),
                    row.periodPoints(),
                    row.totalPoints(),
                    row.currentStreak()
            ));
        }
        // 本人不在前 limit 名时，追加一行本人真实排名（避免用户找不到自己）
        if (currentUserId != null && result.stream().noneMatch(r -> currentUserId.equals(r.userId()))) {
            SignInRankDTO mine = rankOfUser(currentUserId, start, end);
            if (mine != null) {
                result.add(mine);
            }
        }
        return List.copyOf(result);
    }

    /** 兼容旧签名：不查本人行 */
    public List<SignInRankDTO> getRank(int period, int limit) {
        return getRank(period, limit, null);
    }

    private SignInRankDTO rankOfUser(Long userId, java.time.LocalDate start, java.time.LocalDate end) {
        // 全量聚合取排名：窗口内人数通常不大，直接查全量再定位，避免再写一份 SQL 口径
        List<SignInRankDTO> all = recordMapper.selectRankPage(start, end, 10000);
        for (int i = 0; i < all.size(); i++) {
            if (userId.equals(all.get(i).userId())) {
                SignInRankDTO row = all.get(i);
                Map<Long, UserOption> users = loadUsers(List.of(userId));
                UserOption user = users.get(userId);
                SignInLevelDTO level = getLevelState(userId);
                return new SignInRankDTO(
                        i + 1,
                        row.userId(),
                        displayName(user),
                        level.enabled() ? level.level() : null,
                        level.enabled() ? level.title() : null,
                        row.signInDays(),
                        row.periodPoints(),
                        row.totalPoints(),
                        row.currentStreak()
                );
            }
        }
        return null;
    }

    /** 配置审计分页（管理员端）：按创建时间倒序，可按动作过滤。 */
    public SignInConfigAuditPageDTO pageConfigAudit(String action, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(100, pageSize));
        long total = auditMapper.selectCount(Wrappers.<SignInConfigAudit>lambdaQuery()
                .eq(action != null && !action.isBlank(), SignInConfigAudit::getAction, action));
        List<SignInConfigAudit> rows = auditMapper.selectList(Wrappers.<SignInConfigAudit>lambdaQuery()
                .eq(action != null && !action.isBlank(), SignInConfigAudit::getAction, action)
                .orderByDesc(SignInConfigAudit::getCreateTime)
                .orderByDesc(SignInConfigAudit::getId)
                .last("LIMIT " + safeSize + " OFFSET " + ((long) (safePage - 1) * safeSize)));
        List<SignInConfigAuditPageDTO.SignInConfigAuditDTO> views = rows.stream()
                .map(r -> new SignInConfigAuditPageDTO.SignInConfigAuditDTO(
                        r.getId(), r.getOperatorId(), r.getOperatorName(), r.getAction(), r.getTargetId(),
                        r.getBeforeJson(), r.getAfterJson(), r.getCreateTime()))
                .toList();
        return new SignInConfigAuditPageDTO(views, total, safePage, safeSize);
    }

    private void writeAudit(String action, Long targetId, String beforeJson, String afterJson) {
        SignInConfigAudit audit = new SignInConfigAudit();
        CurrentUser user = currentOperator();
        if (user != null) {
            try {
                audit.setOperatorId(user.getUserId() == null || user.getUserId().isBlank() ? null : Long.valueOf(user.getUserId()));
            } catch (NumberFormatException ignored) {
                audit.setOperatorId(null);
            }
            audit.setOperatorName(user.getUsername());
        }
        audit.setAction(action);
        audit.setTargetId(targetId);
        audit.setBeforeJson(beforeJson);
        audit.setAfterJson(afterJson);
        auditMapper.insert(audit);
    }

    private CurrentUser currentOperator() {
        AuthService authService = authServiceProvider.getIfAvailable();
        if (authService == null) {
            return null;
        }
        try {
            return authService.getCurrentUser();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String levelConfigJson(SignInLevelConfigDTO config) {
        return "{\"enabled\":" + config.enabled() + ",\"rules\":" + config.rules().stream()
                .map(r -> "{\"levelNo\":" + r.levelNo() + ",\"xpThreshold\":" + r.xpThreshold()
                        + ",\"title\":\"" + escapeJson(r.title()) + "\",\"status\":" + r.status() + "}")
                .collect(Collectors.joining(",")) + "}";
    }

    private String pointsRuleJson(SignInPointsRuleDTO rule) {
        return "{\"id\":" + rule.id() + ",\"type\":\"" + escapeJson(rule.type()) + "\",\"points\":" + rule.points()
                + ",\"description\":\"" + escapeJson(rule.description()) + "\",\"status\":" + rule.status() + "}";
    }

    private static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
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
                .collect(Collectors.toMap(UserOption::userId, Function.identity(), (a, b) -> a));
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

    private boolean isXpEnabled() {
        SignInLevelConfig config = levelConfigMapper.selectOne(Wrappers.<SignInLevelConfig>lambdaQuery()
                .eq(SignInLevelConfig::getConfigKey, CONFIG_XP_ENABLED));
        if (config == null || config.getConfigValue() == null) {
            return true;
        }
        return !"0".equals(config.getConfigValue().trim());
    }

    private void saveXpEnabled(boolean enabled) {
        SignInLevelConfig config = levelConfigMapper.selectOne(Wrappers.<SignInLevelConfig>lambdaQuery()
                .eq(SignInLevelConfig::getConfigKey, CONFIG_XP_ENABLED));
        if (config == null) {
            config = new SignInLevelConfig();
            config.setConfigKey(CONFIG_XP_ENABLED);
            config.setConfigValue(enabled ? "1" : "0");
            levelConfigMapper.insert(config);
        } else {
            config.setConfigValue(enabled ? "1" : "0");
            levelConfigMapper.updateById(config);
        }
    }

    private record StreakMilestone(Integer days, Integer points, Integer daysToGo) {
        static StreakMilestone none() {
            return new StreakMilestone(null, null, null);
        }
    }

    private StreakMilestone nextStreakMilestone(Long userId) {
        Integer currentStreak = recordMapper.selectCurrentStreakByUserId(userId);
        int streak = valueOrZero(currentStreak);
        List<SignInPointsRule> rules = pointsRuleMapper.selectList(
                Wrappers.<SignInPointsRule>lambdaQuery()
                        .eq(SignInPointsRule::getStatus, 1)
                        .in(SignInPointsRule::getType, List.of("STREAK_BONUS_3", "STREAK_BONUS_7", "STREAK_BONUS_30"))
                        .orderByAsc(SignInPointsRule::getId));
        Map<String, Integer> thresholds = Map.of(
                "STREAK_BONUS_3", 3,
                "STREAK_BONUS_7", 7,
                "STREAK_BONUS_30", 30);
        for (SignInPointsRule rule : rules) {
            Integer threshold = thresholds.get(rule.getType());
            if (threshold != null && threshold > streak) {
                return new StreakMilestone(threshold, rule.getPoints(), threshold - streak);
            }
        }
        return StreakMilestone.none();
    }

    private List<SignInLevelRule> enabledRules() {
        return levelRuleMapper.selectList(Wrappers.<SignInLevelRule>lambdaQuery()
                .eq(SignInLevelRule::getStatus, 1)
                .orderByAsc(SignInLevelRule::getXpThreshold)
                .orderByAsc(SignInLevelRule::getLevelNo));
    }

    private SignInLevelRuleDTO toRuleDTO(SignInLevelRule rule) {
        return new SignInLevelRuleDTO(rule.getId(), rule.getLevelNo(), rule.getXpThreshold(), rule.getTitle(), rule.getStatus());
    }

    private SignInPointsRuleDTO toPointsDTO(SignInPointsRule rule) {
        return new SignInPointsRuleDTO(rule.getId(), rule.getType(), rule.getPoints(), rule.getDescription(), rule.getStatus());
    }

    private static int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private static int valueOrOne(Integer value) {
        return value == null ? 1 : value;
    }
}
