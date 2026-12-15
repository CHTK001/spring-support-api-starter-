package com.chua.starter.ai.support.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.starter.ai.support.configuration.client.EffectiveChatModelResolver;
import com.chua.starter.ai.support.configuration.client.GlobalSettingReader;
import com.chua.starter.ai.support.entity.SysAiMessage;
import com.chua.starter.ai.support.entity.SysAiSession;
import com.chua.starter.ai.support.mapper.SysAiMessageMapper;
import com.chua.starter.ai.support.mapper.SysAiSessionMapper;
import com.chua.starter.ai.support.model.AiChatRequest;
import com.chua.starter.ai.support.model.InputSuggestResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.chua.common.support.utils.CollectionUtils;

/**
 * 会话输入框预测服务。
 *
 * <p>用户在会话页把输入框留在空态时，用模型根据最近几轮对话预测「他下一句最可能说什么」，
 * 前端以灰色幽灵文本呈现，<b>只有用户按 Tab 才填入输入框，填入后仍是可编辑草稿，
 * 由用户自己确认发送</b> —— 预测本身绝不直接发出任何消息。</p>
 *
 * <p><b>模型口径（用户需求 1.1）</b>：</p>
 * <ol>
 *   <li>{@code input_suggest.suggest_model}（个人覆盖优先于全局）有值 → 用它；</li>
 *   <li>否则用调用方带来的当前会话模型（{@link #suggest(Long, String)} 的 {@code requestedModel}）；</li>
 *   <li>再兜底 {@link EffectiveChatModelResolver}（会话模型 → bot 默认 → 用户默认 → 全局默认）。</li>
 * </ol>
 *
 * <p>预测是一次<b>短调用</b>：只取最近若干条消息、限制输出 token 与字数。
 * 未开启、没有历史消息、模型不可用、调用失败、模型没给出可用内容时，都返回空建议 + 原因文案，
 * 不抛异常、不伪造内容。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionInputSuggestService {

    /**
     * 配置分组
     */
    private static final String GROUP = "input_suggest";

    /**
     * 「预测模型」字段名
     */
    private static final String FIELD_MODEL = "suggest_model";

    /**
     * 「是否启用」字段名
     */
    private static final String FIELD_ENABLED = "suggest_enabled";

    /**
     * 「自定义提示词」字段名
     */
    private static final String FIELD_PROMPT = "suggest_prompt";

    /**
     * 「温度」字段名
     */
    private static final String FIELD_TEMPERATURE = "suggest_temperature";

    /**
     * 「参与预测的最近消息条数」字段名
     */
    private static final String FIELD_CONTEXT_MESSAGES = "suggest_context_messages";

    /**
     * 参与预测的默认消息条数
     */
    private static final int DEFAULT_CONTEXT_MESSAGES = 8;

    /**
     * 参与预测的消息条数上限：再多也只是把旧话题重新拖进来
     */
    private static final int MAX_CONTEXT_MESSAGES = 20;

    /**
     * 单条消息参与预测的最大字符数（长文档/长回答按前缀截断）
     */
    private static final int TRANSCRIPT_CHARS_PER_MESSAGE = 600;

    /**
     * 默认温度：预测要稳，不需要发散
     */
    private static final double DEFAULT_TEMPERATURE = 0.4;

    /**
     * 输出 token 上限：一句话的预测，给多了纯属浪费
     */
    private static final int MAX_TOKENS = 96;

    /**
     * 预测文本的字数上限（模型偶尔会写一整段，这里兜底）
     */
    private static final int SUGGESTION_LIMIT = 120;

    /**
     * 内置默认预测指令
     */
    private static final String DEFAULT_PROMPT = """
            你是聊天输入框的联想助手。根据下面的会话上下文，预测用户下一条最可能发送的消息。
            硬性要求：
            1. 站在用户第一人称，写成用户可以立刻发出去的完整一句话；
            2. 与上下文使用同一种语言，不超过 40 个字；
            3. 只输出这句话本身：不要解释、不要引号、不要代码块、不要「预测：」之类的前缀；
            4. 不要重复用户已经说过的话，也不要总结助手做过的事；
            5. 上下文不足以推断时，输出空内容。
            """;

    /**
     * 草稿续写（非空 {@code draft}）的内置指令：只续写光标处缺失的后半句，
     * 不回整句、更不能把草稿原文再念一遍。自定义 {@code suggest_prompt} 只对
     * 空草稿的整句预测生效，续写模式固定走这里，避免两套指令互相打架。
     */
    private static final String CONTINUATION_PROMPT = """
            你是聊天输入框的续写助手。用户已经写了半句还没发出去的消息，
            请只补上紧接着后面的部分，让这句话自然完整。
            硬性要求：
            1. 只输出续写的那一小段，不要重复草稿已经写了的任何字；
            2. 与草稿使用同一种语言，续写不超过 40 个字；
            3. 不要解释、不要引号、不要代码块、不要任何前缀；
            4. 草稿已经完整、或续写不出来时，输出空内容。
            """;

    /**
     * 模型输出里常见的「前缀」：模型不守规矩时会加上，统一剥掉
     */
    private static final String[] LEADING_PREFIXES = {
            "预测内容：", "预测：", "建议：", "下一句：", "用户：", "回答：",
            "suggestion:", "prediction:", "user:"
    };

    /**
     * 会话映射
     */
    private final SysAiSessionMapper sessionMapper;

    /**
     * 消息映射
     */
    private final SysAiMessageMapper messageMapper;

    /**
     * 全局设置读取器（个人覆盖优先）
     */
    private final GlobalSettingReader globalSettingReader;

    /**
     * 生效对话模型解析器
     */
    private final EffectiveChatModelResolver effectiveChatModelResolver;

    /**
     * 对话门面（同步一次性调用）
     */
    private final AiChatFacadeService aiChatFacadeService;

    /**
     * 预测会话的下一条用户消息（整句预测，旧口径）。
     *
     * @param sessionId      会话 id
     * @param requestedModel 调用方带来的当前模型（可空）
     * @return 预测结果；不可用时 {@code suggestion} 为空且 {@code message} 说明原因
     */
    public InputSuggestResponse suggest(Long sessionId, String requestedModel) {
        return suggest(sessionId, requestedModel, null);
    }

    /**
     * 预测会话的下一条用户消息（带草稿）。
     *
     * <p>{@code draft} 为空时与 {@link #suggest(Long, String)} 完全一致（整句预测）；
     * 非空时只续写草稿光标之后的缺失部分，返回的 {@code suggestion} 是续写段，
     * 不含草稿原文（前端按 Tab/Right 接到光标处）。</p>
     *
     * @param sessionId      会话 id
     * @param requestedModel 调用方带来的当前模型（可空）
     * @param draft          编辑器现有草稿（可空）；只取末尾 2000 字参与续写
     * @return 预测结果；不可用时 {@code suggestion} 为空且 {@code message} 说明原因
     */
    public InputSuggestResponse suggest(Long sessionId, String requestedModel, String draft) {
        long start = System.currentTimeMillis();
        SysAiSession session = sessionId == null ? null : sessionMapper.selectById(sessionId);
        if (session == null) {
            return InputSuggestResponse.of("", "", System.currentTimeMillis() - start, "会话不存在");
        }
        String userId = session.getSysUserId();
        if (!enabled(userId)) {
            return InputSuggestResponse.of("", "", System.currentTimeMillis() - start, "输入预测已关闭");
        }

        String continuationDraft = normalizeDraft(draft);
        List<SysAiMessage> messages = recentMessages(sessionId, contextMessages(userId));
        if (messages.isEmpty() && continuationDraft.isEmpty()) {
            return InputSuggestResponse.of("", "", System.currentTimeMillis() - start,
                    "会话还没有消息，暂不预测");
        }

        String model = resolveModel(userId, session, requestedModel);
        if (model == null || model.isBlank()) {
            return InputSuggestResponse.of("", "", System.currentTimeMillis() - start,
                    "未解析到可用的预测模型");
        }

        String text;
        try {
            AiChatRequest request = new AiChatRequest();
            request.setModel(model);
            request.setStream(false);
            // 直连上游：预测是短调用，不进会话 Agent 运行时（那样要拉工作间/工具链，
            // 且无 sessionId 时必失败）。标记 service 后 maybeWrapAgent 直接返回原客户端。
            request.setUsageSource("service");
            request.setSystemPrompt(continuationDraft.isEmpty()
                    ? systemPrompt(userId) : CONTINUATION_PROMPT);
            request.setTemperature(temperature(userId));
            request.setMaxTokens(MAX_TOKENS);
            request.setMessages(List.of(Map.of("role", "user", "content",
                    userPrompt(messages, continuationDraft))));
            Map<String, Object> response = aiChatFacadeService.call(request);
            Object content = response == null ? null : response.get("text");
            text = content == null ? "" : String.valueOf(content);
        } catch (Exception e) {
            log.warn("[InputSuggest] 预测失败 sessionId={} model={}: {}", sessionId, model, e.getMessage());
            return InputSuggestResponse.of("", model, System.currentTimeMillis() - start,
                    "预测失败：" + e.getMessage());
        }

        String suggestion;
        if (!continuationDraft.isEmpty()) {
            // 续写不能走整句 sanitize（只取第一行）：模型常回「草稿原文 + 换行 + 续写」，
            // 第一行是草稿回声、续写在第二行，整句清洗会把续写整行丢掉再被剥空。
            suggestion = sanitizeContinuation(text, continuationDraft);
            log.info("[InputSuggest] 续写清洗 sessionId={} model={} raw={} cleaned={}",
                    sessionId, model, abbreviate(text, 300), abbreviate(suggestion, 300));
        } else {
            suggestion = sanitize(text);
        }
        if (suggestion.isEmpty()) {
            return InputSuggestResponse.of("", model, System.currentTimeMillis() - start,
                    "模型没有给出可用的预测");
        }
        return InputSuggestResponse.of(suggestion, model, System.currentTimeMillis() - start, null);
    }

    /**
     * 归一化草稿：空/纯空白归一为空串；过长只保留末尾 2000 字（续写的上下文在尾部）。
     *
     * @param draft 原始草稿（可空）
     * @return 归一化后的草稿
     */
    private String normalizeDraft(String draft) {
        if (draft == null) {
            return "";
        }
        String value = draft.strip();
        if (value.isEmpty()) {
            return "";
        }
        return value.length() <= 2000 ? value : value.substring(value.length() - 2000);
    }

    /**
     * 剥掉模型把草稿原文又念了一遍的回声：整段草稿开头、或草稿尾部 20 字开头。
     *
     * @param suggestion   已清洗的续写段
     * @param draft        归一化后的草稿
     * @return真正的新续写段（回声剥光后为空串表示续写不可用）
     */
    private String stripDraftEcho(String suggestion, String draft) {
        String value = suggestion == null ? "" : suggestion.trim();
        if (value.isEmpty() || draft == null || draft.isEmpty()) {
            return value;
        }
        if (value.startsWith(draft)) {
            return value.substring(draft.length()).trim();
        }
        if (draft.length() > 20) {
            String tail = draft.substring(draft.length() - 20);
            if (value.startsWith(tail)) {
                return value.substring(20).trim();
            }
        }
        return value;
    }

    /**
     * 是否启用输入预测（默认开）。
     *
     * @param userId 会话归属账号
     * @return true 表示启用
     */
    private boolean enabled(String userId) {
        return parseBool(globalSettingReader.getStrAs(userId, GROUP, FIELD_ENABLED), true);
    }

    /**
     * 解析预测模型。
     *
     * @param userId         会话归属账号
     * @param session        会话
     * @param requestedModel 调用方带来的当前模型
     * @return 预测模型；都无法解析时返回 null
     */
    private String resolveModel(String userId, SysAiSession session, String requestedModel) {
        String configured = globalSettingReader.getStrAs(userId, GROUP, FIELD_MODEL);
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        if (requestedModel != null && !requestedModel.isBlank()) {
            return requestedModel.trim();
        }
        return effectiveChatModelResolver.resolve(session.getModelId());
    }

    /**
     * 读取预测提示词：配置优先，空则用内置默认。
     *
     * @param userId 会话归属账号
     * @return 系统提示词
     */
    private String systemPrompt(String userId) {
        String configured = globalSettingReader.getStrAs(userId, GROUP, FIELD_PROMPT);
        return configured == null || configured.isBlank() ? DEFAULT_PROMPT : configured;
    }

    /**
     * 读取预测温度，并在合理区间内收口。
     *
     * @param userId 会话归属账号
     * @return 温度
     */
    private double temperature(String userId) {
        String raw = globalSettingReader.getStrAs(userId, GROUP, FIELD_TEMPERATURE);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_TEMPERATURE;
        }
        try {
            double value = Double.parseDouble(raw.trim());
            if (value < 0D || value > 1D) {
                return DEFAULT_TEMPERATURE;
            }
            return value;
        } catch (NumberFormatException e) {
            return DEFAULT_TEMPERATURE;
        }
    }

    /**
     * 读取参与预测的消息条数，夹在 1-{@value #MAX_CONTEXT_MESSAGES} 之间。
     *
     * @param userId 会话归属账号
     * @return 条数
     */
    private int contextMessages(String userId) {
        String raw = globalSettingReader.getStrAs(userId, GROUP, FIELD_CONTEXT_MESSAGES);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_CONTEXT_MESSAGES;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            return Math.min(Math.max(value, 1), MAX_CONTEXT_MESSAGES);
        } catch (NumberFormatException e) {
            return DEFAULT_CONTEXT_MESSAGES;
        }
    }

    /**
     * 取最近若干条消息（按 id 升序返回，便于按时间读）。
     *
     * @param sessionId 会话 id
     * @param limit     条数
     * @return 消息列表
     */
    private List<SysAiMessage> recentMessages(Long sessionId, int limit) {
        LambdaQueryWrapper<SysAiMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysAiMessage::getSysAiSessionId, sessionId)
                .orderByDesc(SysAiMessage::getId)
                .last("LIMIT " + limit);
        List<SysAiMessage> desc = messageMapper.selectList(wrapper);
        if (CollectionUtils.isEmpty(desc)) {
            return List.of();
        }
        List<SysAiMessage> ordered = new ArrayList<>(desc);
        Collections.reverse(ordered);
        return ordered;
    }

    /**
     * 拼装用户消息：对话转写 + 明确的「只要一句话」要求。
     *
     * @param messages 最近消息
     * @param draft    当前草稿（已归一化）；非空时走续写口径：带上草稿原文，只要求补后半句
     * @return 用户提示词
     */
    private String userPrompt(List<SysAiMessage> messages, String draft) {
        StringBuilder transcript = new StringBuilder(1024);
        for (SysAiMessage message : messages) {
            String content = message.getContent() == null ? "" : message.getContent().trim();
            if (content.isEmpty()) {
                continue;
            }
            transcript.append("user".equals(message.getRole()) ? "[用户] " : "[助手] ")
                    .append(truncate(content, TRANSCRIPT_CHARS_PER_MESSAGE))
                    .append('\n');
        }
        if (draft == null || draft.isEmpty()) {
            return "以下是本次会话最近的对话：\n\n" + transcript
                    + "\n现在用户把输入框留空了，请预测他下一条会发送的消息。只输出那句话本身。";
        }
        StringBuilder prompt = new StringBuilder(1024);
        prompt.append("以下是本次会话最近的对话：\n\n").append(transcript);
        prompt.append("\n用户已经在输入框里写了半句尚未发送的消息（草稿原文如下，只供你理解上下文）：\n")
                .append("「").append(draft).append("」\n")
                .append("\n请只输出紧接在草稿后面的续写部分，让这句话完整。"
                        + "不要重复草稿原文，不要加引号或解释，只输出续写本身。");
        return prompt.toString();
    }

    /**
     * 清洗模型输出：去围栏、去引号、去前缀、压成一行、按上限截断。
     *
     * @param text 模型原始输出
     * @return 可直接填入输入框的建议；无有效内容时为空串
     */
    private String sanitize(String text) {
        if (text == null) {
            return "";
        }
        String cleaned = text.replace("```markdown", "").replace("```text", "")
                .replace("```", "").trim();
        // 只取第一段非空行：模型偶尔先来一句「好的，建议如下：」再给正文
        String firstLine = "";
        for (String line : cleaned.split("\\R")) {
            if (!line.isBlank()) {
                firstLine = line.trim();
                break;
            }
        }
        if (firstLine.isEmpty()) {
            return "";
        }
        firstLine = stripQuotes(firstLine);
        firstLine = stripPrefix(firstLine);
        firstLine = firstLine.replaceAll("\\s+", " ").trim();
        firstLine = stripQuotes(firstLine);
        if (firstLine.isEmpty()) {
            return "";
        }
        return firstLine.length() <= SUGGESTION_LIMIT
                ? firstLine : firstLine.substring(0, SUGGESTION_LIMIT) + "…";
    }

    /**
     * 清洗续写输出：整段压成一行后先剥草稿回声，再取首个非空段。
     *
     * <p>与整句 {@link #sanitize} 的差别：续写不能「只取第一行」——模型常回
     * 「草稿原文 + 换行 + 续写」，第一行是回声、续写在后面。先把整段折叠再剥回声，
     * 剩下的才是要贴到光标后的那一段；回声剥完为空表示模型只复述了草稿，按无预测处理。</p>
     *
     * @param text  模型原始输出
     * @param draft 已归一化的草稿原文
     * @return 续写段；无有效内容时为空串
     */
    private String sanitizeContinuation(String text, String draft) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String cleaned = text.replace("```markdown", "").replace("```text", "")
                .replace("```", "").replaceAll("\\s+", " ").trim();
        String beforeQuotes = cleaned;
        cleaned = stripQuotes(cleaned);
        cleaned = stripPrefix(cleaned);
        String withoutEcho = stripDraftEcho(cleaned, draft);
        withoutEcho = stripQuotes(withoutEcho.trim());
        log.info("[InputSuggest] 续写清洗分步 rawLen={} afterQuotes={} afterEchoLen={} draftLen={} cleaned={}",
                text.length(), beforeQuotes.length(), withoutEcho.length(), draft == null ? 0 : draft.length(), abbreviate(withoutEcho, 300));
        if (withoutEcho.isEmpty()) {
            return "";
        }
        return withoutEcho.length() <= SUGGESTION_LIMIT
                ? withoutEcho : withoutEcho.substring(0, SUGGESTION_LIMIT) + "…";
    }

    /**
     * 截断调试日志用文本（过长只留前部并标注省略，避免把整段模型输出灌进日志）。
     *
     * @param text  原文（可空）
     * @param limit 保留字符上限
     * @return 截断后的文本
     */
    private String abbreviate(String text, int limit) {
        if (text == null) {
            return "";
        }
        String flat = text.replaceAll("\\s+", " ").trim();
        return flat.length() <= limit ? flat : flat.substring(0, limit) + "…";
    }

    /**
     * 剥掉成对的首尾引号/反引号。
     *
     * @param text 文本
     * @return 去引号后的文本
     */
    private String stripQuotes(String text) {
        String value = text.trim();
        if (value.length() < 2) {
            return value;
        }
        char first = value.charAt(0);
        char last = value.charAt(value.length() - 1);
        boolean pair = (first == '"' && last == '"')
                || (first == '\'' && last == '\'')
                || (first == '`' && last == '`')
                || (first == '“' && last == '”')
                || (first == '「' && last == '」')
                || (first == '『' && last == '』');
        return pair ? value.substring(1, value.length() - 1).trim() : value;
    }

    /**
     * 剥掉模型爱加的「预测：」之类前缀（大小写不敏感）。
     *
     * @param text 文本
     * @return 去前缀后的文本
     */
    private String stripPrefix(String text) {
        String value = text.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        for (String prefix : LEADING_PREFIXES) {
            String prefixLower = prefix.toLowerCase(Locale.ROOT);
            if (lower.startsWith(prefixLower)) {
                return value.substring(prefix.length()).trim();
            }
        }
        return value;
    }

    /**
     * 解析布尔配置。
     *
     * @param raw          原始值
     * @param defaultValue 解析失败时的默认值
     * @return 布尔值
     */
    private boolean parseBool(String raw, boolean defaultValue) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(value) || "1".equals(value) || "yes".equals(value) || "on".equals(value)) {
            return true;
        }
        if ("false".equals(value) || "0".equals(value) || "no".equals(value) || "off".equals(value)) {
            return false;
        }
        return defaultValue;
    }

    /**
     * 截断文本（超长时补省略号）。
     *
     * @param text  原文
     * @param limit 上限
     * @return 截断后的文本
     */
    private String truncate(String text, int limit) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        return trimmed.length() <= limit ? trimmed : trimmed.substring(0, limit) + "…";
    }
}
