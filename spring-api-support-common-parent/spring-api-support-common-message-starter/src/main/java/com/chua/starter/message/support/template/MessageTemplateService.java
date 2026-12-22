package com.chua.starter.message.support.template;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chua.starter.account.common.ApiErrorCode;
import com.chua.starter.account.common.ApiException;
import com.chua.starter.message.support.entity.SysMessageTemplate;
import com.chua.starter.message.support.mapper.SysMessageTemplateMapper;
import com.chua.common.support.task.message.MessageTemplateRenderer;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.chua.common.support.utils.StringUtils;
import com.chua.common.support.utils.CollectionUtils;

/**
 * 消息模板的唯一业务入口：持久化、判重、默认模板选择与变量渲染。
 *
 * <p>职责边界：</p>
 * <ul>
 *   <li>模板元数据：按种类（{@code SMS} / {@code EMAIL}）维护多套模板，同一种类仅一条默认模板；</li>
 *   <li>渲染：把 {@code {{变量}}} 占位替换为实际值，返回缺失变量名便于前端提示；</li>
 *   <li>收信装饰：临时账号轮询到新短信 / 新邮件时，用默认模板给消息补一个 {@code display} 字段，
 *       供渠道管理页的短信 / 邮箱组件直接展示「已渲染」的文本。</li>
 * </ul>
 *
 * <p>默认模板按需读取并缓存 {@value #DEFAULT_CACHE_MILLIS} 毫秒，模板变更立即失效缓存，
 * 避免轮询路径上每个身份都打一次库。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageTemplateService {

    /**
     * 短信模板种类
     */
    public static final String KIND_SMS = "SMS";

    /**
     * 邮件模板种类
     */
    public static final String KIND_EMAIL = "EMAIL";

    /**
     * 同时支持 ${name} 与 {{name}}，以及占位符内的空格。
     */
    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\$\\{\\s*([a-zA-Z0-9_]+)\\s*}|\\{\\{\\s*([a-zA-Z0-9_]+)\\s*}}");

    /**
     * 验证码抽取正则（4-8 位连续数字）
     */
    private static final Pattern CODE_PATTERN = Pattern.compile("\\b(\\d{4,8})\\b");

    /**
     * 默认模板缓存时长（毫秒）
     */
    private static final long DEFAULT_CACHE_MILLIS = 30_000L;

    /**
     * HTML 标签清理正则（邮件正文摘要用）
     */
    private static final Pattern HTML_PATTERN = Pattern.compile("<[^>]+>");

    /**
     * 时间格式
     */
    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    /**
     * 星期标签（周一为一周第一天，与 DayOfWeek#getValue 对应）
     */
    private static final String[] WEEKDAY_LABELS = {
            "星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"
    };

    /**
     * 模板映射器
     */
    private final SysMessageTemplateMapper mapper;

    /**
     * 当前登录用户（宿主未接鉴权时为空，内置变量 {@code currentUser} 随之留空）
     */
    private final ObjectProvider<AuthService> authServiceProvider;

    /**
     * 默认模板快照（volatile：模板变更时置空，下次读取重建）
     */
    private volatile DefaultSnapshot snapshot;

    /**
     * 查询模板列表。
     *
     * @param kind 种类（{@code SMS}/{@code EMAIL}，可空表示全部）
     * @return 模板列表：种类升序、默认优先、排序号升序
     */
    public List<SysMessageTemplate> list(String kind) {
        LambdaQueryWrapper<SysMessageTemplate> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(SysMessageTemplate::getSysMessageTemplateDelete, 0);
        if (kind != null && !kind.isBlank()) {
            wrapper.eq(SysMessageTemplate::getSysMessageChannel, normalizeKind(kind));
        }
        wrapper.orderByAsc(SysMessageTemplate::getSysMessageChannel)
                .orderByDesc(SysMessageTemplate::getSysMessageTemplateDefault)
                .orderByAsc(SysMessageTemplate::getSysMessageTemplateSort)
                .orderByDesc(SysMessageTemplate::getUpdateTime);
        return mapper.selectList(wrapper);
    }

    /** 按模板管理页条件在数据库分页，避免先全量读取再切片。 */
    public IPage<SysMessageTemplate> page(IPage<SysMessageTemplate> page, String name, String code,
            String channel, String contentType, Integer status) {
        return mapper.selectPage(page, Wrappers.<SysMessageTemplate>lambdaQuery()
                .eq(SysMessageTemplate::getSysMessageTemplateDelete, 0)
                .like(StringUtils.isNotBlank(name), SysMessageTemplate::getSysMessageTemplateName, name)
                .like(StringUtils.isNotBlank(code), SysMessageTemplate::getSysMessageTemplateCode, code)
                .eq(StringUtils.isNotBlank(channel), SysMessageTemplate::getSysMessageChannel,
                        StringUtils.isBlank(channel) ? null : normalizeKind(channel))
                .eq(StringUtils.isNotBlank(contentType), SysMessageTemplate::getSysMessageTemplateType, contentType)
                .eq(status != null, SysMessageTemplate::getSysMessageTemplateStatus, status)
                .orderByAsc(SysMessageTemplate::getSysMessageTemplateSort)
                .orderByDesc(SysMessageTemplate::getSysMessageTemplateId));
    }

    /**
     * 新增或更新模板。
     *
     * <p>传入 {@code templateId} 视为更新，否则生成新标识插入；同一种类下
     * 编码唯一、默认模板唯一，冲突时抛出业务异常。</p>
     *
     * @param input 模板内容
     * @return 落库后的模板
     */
    @Transactional(rollbackFor = Exception.class)
    public SysMessageTemplate save(SysMessageTemplate input) {
        if (input == null) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "模板内容不能为空");
        }
        String kind = normalizeKind(input.getSysMessageChannel());
        String name = requireText(input.getSysMessageTemplateName(), "模板名称");
        String code = requireText(input.getSysMessageTemplateCode(), "模板编码");
        String content = requireText(input.getSysMessageTemplateContent(), "模板正文");
        LocalDateTime now = LocalDateTime.now();

        SysMessageTemplate target;
        String oldKind = null;
        boolean wasDefault = false;
        if (input.getSysMessageTemplateId() == null) {
            target = new SysMessageTemplate();
            target.setCreateTime(now);
            target.setSysMessageChannel(kind);
        } else {
            target = getById(String.valueOf(input.getSysMessageTemplateId()));
            if (target == null) {
                throw new ApiException(ApiErrorCode.NOT_FOUND, "模板不存在: " + input.getSysMessageTemplateId());
            }
            oldKind = target.getSysMessageChannel();
            wasDefault = Integer.valueOf(1).equals(target.getSysMessageTemplateDefault());
            target.setSysMessageChannel(kind);
        }

        // 同种类编码唯一性校验（排除自身），DB 唯一索引作为兜底
        long duplicated = mapper.selectCount(Wrappers.<SysMessageTemplate>lambdaQuery()
                .eq(SysMessageTemplate::getSysMessageTemplateDelete, 0)
                .eq(SysMessageTemplate::getSysMessageChannel, kind)
                .eq(SysMessageTemplate::getSysMessageTemplateCode, code)
                .ne(target.getSysMessageTemplateId() != null,
                        SysMessageTemplate::getSysMessageTemplateId, target.getSysMessageTemplateId()));
        if (duplicated > 0) {
            throw new ApiException(ApiErrorCode.CONFLICT, "同种类下模板编码已存在: " + code);
        }

        target.setSysMessageTemplateName(name);
        target.setSysMessageTemplateCode(code);
        if (input.getSysMessageTemplateTitle() != null) {
            target.setSysMessageTemplateTitle(input.getSysMessageTemplateTitle());
        }
        target.setSysMessageTemplateContent(content);
        mergeOptions(target, input);
        // 变量清单以正文 / 主题中实际出现的占位为准，避免前端缓存导致的过期清单；
        // 调用方额外声明的变量（如脚本用变量）一并保留。
        List<String> declared = new ArrayList<>(extractVariables(content, target.getSysMessageTemplateTitle()));
        String explicitVariables = input.getSysMessageTemplateVariables() == null
                ? target.getSysMessageTemplateVariables() : input.getSysMessageTemplateVariables();
        if (explicitVariables != null) {
            for (String variable : explicitVariables.split(",")) {
                String variableName = variable == null ? "" : variable.trim();
                if (!variableName.isEmpty() && !declared.contains(variableName)) {
                    declared.add(variableName);
                }
            }
        }
        target.setSysMessageTemplateVariables(String.join(",", declared));
        target.setSysMessageTemplateStatus(input.getSysMessageTemplateStatus() == null
                ? target.getSysMessageTemplateStatus() == null ? 1 : target.getSysMessageTemplateStatus()
                : input.getSysMessageTemplateStatus());
        target.setSysMessageTemplateDefault(input.getSysMessageTemplateDefault() == null
                ? target.getSysMessageTemplateDefault() == null ? 0 : target.getSysMessageTemplateDefault()
                : input.getSysMessageTemplateDefault());
        target.setSysMessageTemplateSort(input.getSysMessageTemplateSort() == null
                ? target.getSysMessageTemplateSort() == null ? 0 : target.getSysMessageTemplateSort()
                : input.getSysMessageTemplateSort());
        requireFlag(target.getSysMessageTemplateStatus(), "启用状态");
        requireFlag(target.getSysMessageTemplateDefault(), "默认状态");
        if (!Integer.valueOf(1).equals(target.getSysMessageTemplateStatus())) {
            target.setSysMessageTemplateDefault(0);
        }
        target.setUpdateTime(now);

        if (target.getCreateTime() == null) {
            target.setCreateTime(now);
        }
        if (Integer.valueOf(1).equals(target.getSysMessageTemplateDefault())) {
            clearDefault(kind, target.getSysMessageTemplateId());
        }
        if (input.getSysMessageTemplateId() == null) {
            mapper.insert(target);
        } else {
            mapper.updateById(target);
        }
        if (wasDefault && (!kind.equals(oldKind)
                || !Integer.valueOf(1).equals(target.getSysMessageTemplateDefault()))) {
            promoteNextDefault(oldKind, target.getSysMessageTemplateId());
        }
        invalidateCache();
        return target;
    }

    /** 两套 API 共享扩展字段；省略字段时保留现值，显式空串可清空文本。 */
    private static void mergeOptions(SysMessageTemplate target, SysMessageTemplate input) {
        if (input.getSysMessageTemplateType() != null) {
            target.setSysMessageTemplateType(input.getSysMessageTemplateType());
        } else if (target.getSysMessageTemplateType() == null) {
            target.setSysMessageTemplateType("text");
        }
        if (input.getSysMessageTemplateCallbackUrl() != null) {
            target.setSysMessageTemplateCallbackUrl(input.getSysMessageTemplateCallbackUrl());
        }
        if (input.getSysMessageTemplateRemark() != null) {
            target.setSysMessageTemplateRemark(input.getSysMessageTemplateRemark());
        }
        if (input.getSysMessageExternalCode() != null) {
            target.setSysMessageExternalCode(input.getSysMessageExternalCode());
        }
        if (input.getSysMessageParamSchema() != null) {
            target.setSysMessageParamSchema(input.getSysMessageParamSchema());
        }
        if (input.getSysMessageProviderId() != null) {
            target.setSysMessageProviderId(input.getSysMessageProviderId());
        }
        if (input.getSysMessageTemplateCategory() != null) {
            target.setSysMessageTemplateCategory(input.getSysMessageTemplateCategory());
        }
        if (target.getSysMessageTemplateDelete() == null) {
            target.setSysMessageTemplateDelete(0);
        }
    }

    /**
     * 删除模板。
     *
     * <p>若删掉的是该种类的默认模板，删除后按排序号把同种类下一条启用模板
     * 顶为新默认，避免收信渲染因为「没有默认模板」而静默退回原文。</p>
     *
     * @param templateId 模板标识
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String templateId) {
        Integer id = parseId(templateId);
        if (id == null) {
            return false;
        }
        SysMessageTemplate target = getById(templateId);
        if (target == null) {
            return false;
        }
        int removed = mapper.deleteById(id);
        if (removed > 0 && target != null && Integer.valueOf(1).equals(target.getSysMessageTemplateDefault())) {
            promoteNextDefault(target.getSysMessageChannel(), id);
        }
        invalidateCache();
        return removed > 0;
    }

    /**
     * 默认模板被删除后补位：取同种类下排序最靠前的启用模板设为默认。
     *
     * @param kind 种类
     */
    private void promoteNextDefault(String kind, Integer excludedId) {
        List<SysMessageTemplate> candidates = mapper.selectList(
                Wrappers.<SysMessageTemplate>lambdaQuery()
                        .eq(SysMessageTemplate::getSysMessageTemplateDelete, 0)
                        .eq(SysMessageTemplate::getSysMessageChannel, kind)
                        .eq(SysMessageTemplate::getSysMessageTemplateStatus, 1)
                        .ne(excludedId != null, SysMessageTemplate::getSysMessageTemplateId, excludedId)
                        .orderByDesc(SysMessageTemplate::getSysMessageTemplateDefault)
                        .orderByAsc(SysMessageTemplate::getSysMessageTemplateSort)
                        .orderByDesc(SysMessageTemplate::getUpdateTime)
                        .last("limit 1"));
        if (CollectionUtils.isEmpty(candidates)) {
            return;
        }
        SysMessageTemplate promoted = candidates.get(0);
        clearDefault(kind, promoted.getSysMessageTemplateId());
        promoted.setSysMessageTemplateDefault(1);
        promoted.setUpdateTime(LocalDateTime.now());
        mapper.updateById(promoted);
        log.info("[message-template] 默认模板已撤销, 自动补位 kind={} templateCode={}", kind,
                promoted.getSysMessageTemplateCode());
    }

    /**
     * 把模板设为该种类的默认模板（同种类其它模板自动取消默认）。
     *
     * @param templateId 模板标识
     * @return 设置后的模板
     */
    @Transactional(rollbackFor = Exception.class)
    public SysMessageTemplate setDefault(String templateId) {
        SysMessageTemplate target = getById(templateId);
        if (target == null) {
            throw new ApiException(ApiErrorCode.NOT_FOUND, "模板不存在: " + templateId);
        }
        clearDefault(target.getSysMessageChannel(), target.getSysMessageTemplateId());
        target.setSysMessageTemplateDefault(1);
        target.setSysMessageTemplateStatus(1);
        target.setUpdateTime(LocalDateTime.now());
        mapper.updateById(target);
        invalidateCache();
        return target;
    }

    /**
     * 渲染模板（预览与收信装饰共用）。
     *
     * @param kind      种类
     * @param subject   主题模板（可空）
     * @param content   正文模板
     * @param variables 变量值
     * @return {@code {subject, content, missing}}，{@code missing} 为未提供值的变量名
     */
    public Map<String, Object> render(String kind, String subject, String content,
            Map<String, Object> variables) {
        normalizeKind(kind);
        Map<String, Object> values = new LinkedHashMap<>();
        if (variables != null) {
            values.putAll(variables);
        }
        // 渲染期内置变量：时间相关，避免模板里出现不可解释的空值
        long now = System.currentTimeMillis();
        LocalDateTime localNow = LocalDateTime.now();
        values.putIfAbsent("time", TIME_FORMATTER.format(Instant.ofEpochMilli(now)));
        values.putIfAbsent("date", LocalDate.now().toString());
        values.putIfAbsent("timestamp", now);
        // 内置变量：当前日期 / 时间 / 日期时间 / 当前登录用户
        values.putIfAbsent("currentDate", LocalDate.now().toString());
        values.putIfAbsent("currentTime", LocalTime.now().withNano(0).toString());
        values.putIfAbsent("currentDateTime", TIME_FORMATTER.format(Instant.ofEpochMilli(now)));
        values.putIfAbsent("currentYear", String.valueOf(localNow.getYear()));
        values.putIfAbsent("currentMonth", String.format("%02d", localNow.getMonthValue()));
        values.putIfAbsent("currentDay", String.format("%02d", localNow.getDayOfMonth()));
        values.putIfAbsent("currentWeekday", WEEKDAY_LABELS[localNow.getDayOfWeek().getValue() - 1]);
        values.putIfAbsent("currentUnix", String.valueOf(now / 1000));
        values.putIfAbsent("uuid", java.util.UUID.randomUUID().toString().replace("-", ""));
        CurrentUser user = currentUser();
        if (user != null) {
            putIfPresent(values, "currentUser", user.getName() == null || user.getName().isBlank()
                    ? user.getUsername() : user.getName());
            putIfPresent(values, "currentUsername", user.getUsername());
            putIfPresent(values, "currentUserId", user.getUserId() == null ? user.getUid() : user.getUserId());
            putIfPresent(values, "currentPhone", user.getPhone());
            putIfPresent(values, "currentEmail", extString(user, "email", "mail"));
            putIfPresent(values, "currentDeptId", user.getDeptId());
            putIfPresent(values, "currentTenantId", user.getTenantId());
        }

        Set<String> missing = new LinkedHashSet<>();
        String renderedSubject = substitute(subject, values, missing);
        String renderedContent = substitute(content, values, missing);

        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("subject", renderedSubject);
        result.put("content", renderedContent);
        result.put("missing", new ArrayList<>(missing));
        return result;
    }

    /**
     * 当前登录用户（宿主未接鉴权、或调用发生在无请求上下文的后台线程时返回 {@code null}）。
     *
     * @return 当前用户；取不到返回 {@code null}
     */
    private CurrentUser currentUser() {
        if (authServiceProvider == null) {
            return null;
        }
        try {
            AuthService service = authServiceProvider.getIfAvailable();
            return service == null ? null : service.getCurrentUser();
        } catch (RuntimeException e) {
            log.debug("读取当前登录用户失败，用户相关内置变量留空: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 写入非空变量（空值不写，让它落进「未取值变量」而不是渲染成空串）。
     */
    private static void putIfPresent(Map<String, Object> values, String key, String value) {
        if (value != null && !value.isBlank()) {
            values.putIfAbsent(key, value);
        }
    }

    /**
     * 从用户扩展属性里取第一个非空字符串。
     */
    private static String extString(CurrentUser user, String... keys) {
        Map<String, Object> ext = user.getExt();
        if (ext == null) {
            return null;
        }
        for (String key : keys) {
            Object value = ext.get(key);
            if (value != null && !String.valueOf(value).isBlank()) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    /**
     * 用默认模板给消息列表补 {@code display} 字段。
     *
     * <p>轮询到新短信 / 新邮件时调用：每个消息的原始 payload 保持不变，
     * 仅追加 {@code display = {templateId, templateName, subject, content}}，
     * 前端短信 / 邮箱组件优先展示 {@code display}，没有默认模板时退回原文。</p>
     *
     * @param kind      种类
     * @param messages  消息 payload 列表
     * @param extraVars 额外变量（如所属临时身份的 {@code phone} / {@code email}）
     */
    public void decorate(String kind, List<Map<String, Object>> messages, Map<String, Object> extraVars) {
        if (CollectionUtils.isEmpty(messages)) {
            return;
        }
        SysMessageTemplate template;
        try {
            template = defaultTemplate(kind);
        } catch (Exception e) {
            // 模板表未初始化 / 查询失败时，收信主流程不受影响（消息退回原文展示）
            log.debug("[channel-template] 默认模板读取失败, kind={}", kind, e);
            return;
        }
        if (template == null) {
            return;
        }
        for (Map<String, Object> message : messages) {
            if (message == null) {
                continue;
            }
            try {
                Map<String, Object> variables = new LinkedHashMap<>();
                if (extraVars != null) {
                    variables.putAll(extraVars);
                }
                variables.putAll(extractVariables(kind, message));
                Map<String, Object> rendered = render(kind,
                        template.getSysMessageTemplateTitle(), template.getSysMessageTemplateContent(), variables);
                Map<String, Object> display = new LinkedHashMap<>(4);
                display.put("templateId", String.valueOf(template.getSysMessageTemplateId()));
                display.put("templateName", template.getSysMessageTemplateName());
                display.put("subject", rendered.get("subject"));
                display.put("content", rendered.get("content"));
                message.put("display", display);
            } catch (Exception e) {
                // 单条渲染失败不影响收信主流程
                log.debug("[channel-template] 消息渲染失败, kind={}, template={}", kind,
                        template.getSysMessageTemplateCode(), e);
            }
        }
    }

    /**
     * 模板种类的内置变量清单（前端展示与插入占位）。
     *
     * @param kind 种类
     * @return 变量名列表
     */
    public List<String> variablesOf(String kind) {
        if (KIND_EMAIL.equals(normalizeKind(kind))) {
            return List.of("from", "subject", "body", "code", "email", "time", "date",
                    "currentUser", "currentUsername", "currentUserId", "currentPhone", "currentEmail",
                    "currentDeptId", "currentTenantId",
                    "currentDate", "currentTime", "currentDateTime",
                    "currentYear", "currentMonth", "currentDay", "currentWeekday",
                    "currentUnix", "uuid");
        }
        return List.of("from", "content", "code", "phone", "time", "date",
                "currentUser", "currentUsername", "currentUserId", "currentPhone", "currentEmail",
                "currentDeptId", "currentTenantId",
                "currentDate", "currentTime", "currentDateTime",
                "currentYear", "currentMonth", "currentDay", "currentWeekday",
                "currentUnix", "uuid");
    }

    /**
     * 取某种类的默认模板（优先 {@code default=1}，否则取第一个启用项）。
     *
     * @param kind 种类
     * @return 默认模板；没有可用模板时返回 {@code null}
     */
    public SysMessageTemplate defaultTemplate(String kind) {
        String normalized = normalizeKind(kind);
        long now = System.currentTimeMillis();
        DefaultSnapshot current = snapshot;
        if (current == null || now - current.at() > DEFAULT_CACHE_MILLIS) {
            current = refreshSnapshot();
        }
        return current.byKind().get(normalized);
    }

    /**
     * 按标识读取模板。
     *
     * @param templateId 模板标识
     * @return 模板；不存在或标识为空返回 {@code null}
     */
    public SysMessageTemplate getById(String templateId) {
        Integer id = parseId(templateId);
        return id == null ? null : mapper.selectOne(Wrappers.<SysMessageTemplate>lambdaQuery()
                .eq(SysMessageTemplate::getSysMessageTemplateId, id)
                .eq(SysMessageTemplate::getSysMessageTemplateDelete, 0));
    }

    /**
     * 按编码读取启用中的模板（跨种类：编码仅保证同种类内唯一，命中多条时优先默认模板）。
     *
     * @param code 模板编码
     * @return 模板；不存在返回 {@code null}
     */
    public SysMessageTemplate findByCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return mapper.selectOne(Wrappers.<SysMessageTemplate>lambdaQuery()
                .eq(SysMessageTemplate::getSysMessageTemplateDelete, 0)
                .eq(SysMessageTemplate::getSysMessageTemplateCode, code)
                .eq(SysMessageTemplate::getSysMessageTemplateStatus, 1)
                .orderByDesc(SysMessageTemplate::getSysMessageTemplateDefault)
                .last("limit 1"));
    }

    /**
     * 失效默认模板缓存（模板写操作后调用）。
     */
    public void invalidateCache() {
        snapshot = null;
    }

    /**
     * 重建默认模板快照。
     *
     * @return 新快照
     */
    private DefaultSnapshot refreshSnapshot() {
        List<SysMessageTemplate> enabled = mapper.selectList(
                Wrappers.<SysMessageTemplate>lambdaQuery()
                        .eq(SysMessageTemplate::getSysMessageTemplateStatus, 1)
                        .eq(SysMessageTemplate::getSysMessageTemplateDelete, 0)
                        .orderByDesc(SysMessageTemplate::getSysMessageTemplateDefault)
                        .orderByAsc(SysMessageTemplate::getSysMessageTemplateSort)
                        .orderByDesc(SysMessageTemplate::getUpdateTime));
        Map<String, SysMessageTemplate> byKind = new LinkedHashMap<>(4);
        for (SysMessageTemplate item : enabled) {
            if (item == null || item.getSysMessageChannel() == null) {
                continue;
            }
            byKind.putIfAbsent(item.getSysMessageChannel(), item);
        }
        DefaultSnapshot fresh = new DefaultSnapshot(System.currentTimeMillis(), byKind);
        snapshot = fresh;
        return fresh;
    }

    /**
     * 取消同种类其它模板的默认标记。
     *
     * @param kind       种类
     * @param keepId     保留的模板标识（可为空）
     */
    private void clearDefault(String kind, Integer keepId) {
        var update = Wrappers.<SysMessageTemplate>lambdaUpdate()
                .eq(SysMessageTemplate::getSysMessageTemplateDelete, 0)
                .eq(SysMessageTemplate::getSysMessageChannel, kind)
                .set(SysMessageTemplate::getSysMessageTemplateDefault, 0);
        if (keepId != null) {
            update.ne(SysMessageTemplate::getSysMessageTemplateId, keepId);
        }
        mapper.update(null, update);
    }

    /**
     * 解析统一表的正整数主键；非法标识不能降级为新增。
     *
     * @param templateId 模板标识
     * @return 自增主键；未提供时返回 {@code null}
     */
    public static Integer parseId(String templateId) {
        if (templateId == null || templateId.isBlank()) {
            return null;
        }
        try {
            int id = Integer.parseInt(templateId.trim());
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException e) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "模板ID必须是正整数");
        }
        throw new ApiException(ApiErrorCode.INVALID_PARAM, "模板ID必须是正整数");
    }

    /** 管理状态只接受接口约定的二态值。 */
    private static void requireFlag(Integer flag, String label) {
        if (flag == null || (flag != 0 && flag != 1)) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, label + "必须为0或1");
        }
    }

    /**
     * 从消息 payload 抽取渲染变量。
     *
     * @param kind    种类
     * @param message 消息
     * @return 变量表
     */
    private Map<String, Object> extractVariables(String kind, Map<String, Object> message) {
        Map<String, Object> variables = new LinkedHashMap<>(8);
        String body;
        if (KIND_EMAIL.equals(normalizeKind(kind))) {
            body = text(message.get("body"));
            if (body.isBlank()) {
                body = stripHtml(text(message.get("html")));
            }
            variables.put("from", text(message.get("from")));
            variables.put("subject", text(message.get("subject")));
            variables.put("body", body);
        } else {
            body = text(message.get("content"));
            variables.put("from", text(message.get("from")));
            variables.put("content", body);
        }
        variables.put("code", extractCode(body));
        variables.put("time", TIME_FORMATTER.format(Instant.ofEpochMilli(timestamp(message))));
        return variables;
    }

    /**
     * 替换占位符（{@code ${变量}}} 与 {@code {{变量}}} 等价），未提供的变量保留占位并记录到 missing。
     *
     * <p>语法与替换口径统一由 {@link MessageTemplateRenderer} 提供，短信等通道共用同一实现。</p>
     *
     * @param template 模板文本
     * @param values   变量值
     * @param missing  缺失变量收集器
     * @return 渲染结果
     */
    private static String substitute(String template, Map<String, Object> values, Set<String> missing) {
        return MessageTemplateRenderer.render(template, values, missing);
    }

    private static String variableName(Matcher matcher) {
        return matcher.group(1) == null ? matcher.group(2) : matcher.group(1);
    }

    /**
     * 抽取模板中出现的变量名。
     *
     * @param content 正文
     * @param subject 主题
     * @return 去重后的变量名
     */
    private static List<String> extractVariables(String content, String subject) {
        Set<String> names = new LinkedHashSet<>();
        collectVariables(subject, names);
        collectVariables(content, names);
        return new ArrayList<>(names);
    }

    /**
     * 收集单个文本中的变量名。
     *
     * @param text  文本
     * @param names 收集器
     */
    private static void collectVariables(String text, Set<String> names) {
        if (StringUtils.isEmpty(text)) {
            return;
        }
        Matcher matcher = VARIABLE_PATTERN.matcher(text);
        while (matcher.find()) {
            names.add(variableName(matcher));
        }
    }

    /**
     * 从文本抽取验证码（首个 4-8 位数字串）。
     *
     * @param text 文本
     * @return 验证码；未命中返回空串
     */
    private static String extractCode(String text) {
        if (StringUtils.isEmpty(text)) {
            return "";
        }
        Matcher matcher = CODE_PATTERN.matcher(text);
        return matcher.find() ? matcher.group(1) : "";
    }

    /**
     * 取消息时间戳（毫秒）。
     *
     * @param message 消息
     * @return 时间戳；缺失时返回当前时间
     */
    private static long timestamp(Map<String, Object> message) {
        Object value = message.get("createdAt");
        if (value == null) {
            value = message.get("receivedAt");
        }
        if (value instanceof Number number) {
            long raw = number.longValue();
            // 兼容秒级时间戳
            return raw < 1_000_000_000_000L ? raw * 1000L : raw;
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString().trim());
            } catch (NumberFormatException ignored) {
                // 非法时间戳退回当前时间
            }
        }
        return System.currentTimeMillis();
    }

    /**
     * 剥离 HTML 标签。
     *
     * @param html HTML 文本
     * @return 纯文本
     */
    private static String stripHtml(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return HTML_PATTERN.matcher(html).replaceAll(" ").replaceAll("\\s+", " ").trim();
    }

    /**
     * 读取非空文本字段。
     *
     * @param value 值
     * @param label 字段名（用于错误消息）
     * @return 去空格后的值
     */
    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, label + "不能为空");
        }
        return value.trim();
    }

    /**
     * 归一化模板种类。
     *
     * @param kind 原始种类
     * @return {@code SMS} / {@code EMAIL}
     */
    private static String normalizeKind(String kind) {
        String normalized = kind == null ? "" : kind.trim().toUpperCase(Locale.ROOT);
        if (normalized.matches("[A-Z][A-Z0-9_-]{0,63}")) {
            return normalized;
        }
        throw new ApiException(ApiErrorCode.INVALID_PARAM, "不支持的模板种类: " + kind);
    }

    /**
     * 安全取文本。
     *
     * @param value 值
     * @return 空串或文本
     */
    private static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    /**
     * 默认模板快照。
     *
     * @param at     生成时间（毫秒）
     * @param byKind 种类 → 默认模板
     */
    private record DefaultSnapshot(long at, Map<String, SysMessageTemplate> byKind) {
    }
}
