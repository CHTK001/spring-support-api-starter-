package com.chua.starter.signin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.common.support.user.UserOption;
import com.chua.starter.common.support.user.UserQuery;
import com.chua.starter.signin.dto.SignInLevelConfigDTO;
import com.chua.starter.signin.dto.SignInLevelConfigUpdateRequest;
import com.chua.starter.signin.dto.SignInLevelDTO;
import com.chua.starter.signin.dto.SignInLevelRuleDTO;
import com.chua.starter.signin.dto.SignInPointsRuleDTO;
import com.chua.starter.signin.dto.SignInPointsRuleUpdateRequest;
import com.chua.starter.signin.dto.UserSignInSummaryDTO;
import com.chua.starter.signin.mapper.SignInLevelConfigMapper;
import com.chua.starter.signin.mapper.SignInLevelRuleMapper;
import com.chua.starter.signin.mapper.SignInPointsRuleMapper;
import com.chua.starter.signin.mapper.SignInRecordMapper;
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

    /**
     * 查询用户经验等级快照。
     *
     * @param userId 用户标识
     * @return 等级快照；开关关闭时 enabled=false，其余字段按 Lv.1/0 XP 返回
     */
    public SignInLevelDTO getLevelState(Long userId) {
        int xp = valueOrZero(recordMapper.selectTotalPointsByUserId(userId));
        int signInXp = pointsService.getDailySignPoints();
        if (!isXpEnabled()) {
            return new SignInLevelDTO(userId, false, 1, "", xp, 0, null, null, 0, true, signInXp);
        }
        List<SignInLevelRule> rules = enabledRules();
        if (rules.isEmpty()) {
            return new SignInLevelDTO(userId, true, 1, "", xp, 0, null, null, 0, true, signInXp);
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
                signInXp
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
        return getLevelConfig();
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
        return toPointsDTO(pointsRuleMapper.selectById(id));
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
