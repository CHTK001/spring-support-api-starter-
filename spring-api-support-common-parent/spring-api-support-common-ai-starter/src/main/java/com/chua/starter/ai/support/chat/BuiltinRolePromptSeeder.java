package com.chua.starter.ai.support.chat;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.ai.support.entity.SysAiPromptForm;
import com.chua.starter.ai.support.entity.SysAiRole;
import com.chua.starter.ai.support.entity.SysAiRolePrompt;
import com.chua.starter.ai.support.mapper.SysAiPromptFormMapper;
import com.chua.starter.ai.support.mapper.SysAiRoleMapper;
import com.chua.starter.ai.support.mapper.SysAiRolePromptMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 内置角色默认提示词初始化器。
 *
 * <p>plan 提示词按内置角色回填；内置「通用助手」的 build 提示词（即
 * {@code sys_ai_role.system_prompt} 历史列）仍保持库存默认值时，升级为
 * SCNet 系统提示词。原 Codex CLI 系统提示词改由第二个默认 build 形态
 * {@code buildx} 承载（写入 {@code sys_ai_role_prompt}）。已存在的用户自定义
 * 记录不会被覆盖；已逻辑删除的记录会按唯一键约束复活。</p>
 *
 * @since 4.0.0.56
 *
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BuiltinRolePromptSeeder {

    private static final String DEFAULT_PLAN_RESOURCE =
            "characters-builtin/default-role-plan-prompts.json";

    /**
     * 内置通用助手模板：其正文即默认 build 形态提示词的唯一来源（SCNet 系统提示词）
     */
    private static final String GENERAL_ASSISTANT_CHARACTER =
            "characters-builtin/general-assistant/CHARACTER.md";

    /**
     * 内置通用助手第二个默认 build 形态模板：原 Codex CLI 系统提示词
     */
    private static final String GENERAL_ASSISTANT_BUILDX_PROMPT =
            "characters-builtin/general-assistant/buildx-prompt.md";

    private static final String GENERAL_ASSISTANT_CODE = "general-assistant";

    /**
     * 内置形态的归属用户：与 {@code SysAiPromptFormService.BUILTIN_OWNER} 及
     * V7.0 initdata 的种子口径一致，切换器按该值过滤内置形态。
     */
    private static final String BUILTIN_FORM_OWNER = "admin";

    /**
     * 第二个默认 build 形态标识（承载原 Codex CLI 系统提示词）
     */
    private static final String FORM_KEY_BUILD_X = "buildx";

    /**
     * 角色模板 frontmatter 解析（与 CharacterCatalogController 同口径）
     */
    private static final Pattern FRONTMATTER_PATTERN =
            Pattern.compile("(?s)^---\\s*\\n(.*?)\\n---\\s*\\n(.*)");

    /**
     * 库存默认正文（V7.0 initdata 播种的通用助手提示词）；仅当内容仍等于它时才升级，
     * 避免覆盖用户在角色编辑器里的自定义。
     */
    private static final String LEGACY_GENERAL_ASSISTANT_PROMPT =
            "你是一个专业、友好的通用助手。你的职责是帮助用户解决各种问题。\n"
                    + "\n"
                    + "## 行为准则\n"
                    + "\n"
                    + "- 回答简洁明了，重点突出\n"
                    + "- 遇到不确定的问题要诚实说明\n"
                    + "- 主动提供相关信息和建议\n"
                    + "- 保持礼貌友好的语气\n"
                    + "\n"
                    + "## 输出要求\n"
                    + "\n"
                    + "- 结构清晰，分点说明\n"
                    + "- 重要信息加粗突出\n"
                    + "- 适当使用示例帮助理解";

    /**
     * 库存默认正文的模板版本：经「添加内置模板」写入的角色取
     * {@code CHARACTER.md} 正文（多一行 {@code # 通用助手} 标题），同样视为未改动。
     */
    private static final String LEGACY_GENERAL_ASSISTANT_TEMPLATE_PROMPT =
            "# 通用助手\n\n" + LEGACY_GENERAL_ASSISTANT_PROMPT;

    private final SysAiRoleMapper sysAiRoleMapper;
    private final SysAiRolePromptMapper sysAiRolePromptMapper;
    private final SysAiPromptFormMapper sysAiPromptFormMapper;
    private final ObjectMapper objectMapper;

    /**
     * 应用启动后给已存在的内置角色补齐默认分形态提示词。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void seedOnReady() {
        try {
            seedAll();
        } catch (Exception e) {
            log.warn("[BuiltinRolePrompt] 启动时回填内置角色分形态提示词失败: {}", e.getMessage());
        }
    }

    /**
     * 所有内置角色按 code 回填缺少的 plan 提示词，并保证第二个默认 build 形态可用。
     */
    public void seedAll() {
        seedBuildxForm();
        Map<String, Map<String, String>> defaults = loadDefaults();
        for (Map.Entry<String, Map<String, String>> entry : defaults.entrySet()) {
            List<SysAiRole> roles = sysAiRoleMapper.selectList(
                    Wrappers.<SysAiRole>lambdaQuery()
                            .eq(SysAiRole::getCode, entry.getKey())
                            .eq(SysAiRole::getDeleted, 0)
                            .last("LIMIT 100"));
            for (SysAiRole role : roles) {
                seedForRole(role);
            }
        }
        seedGeneralAssistantBuild();
    }

    /**
     * 保证第二个默认 build 形态（buildx）存在。
     *
     * <p>initdata 只在首次建库时执行，存量库不会重跑；这里按唯一键
     * {@code (user_id, form_key)} 幂等补一行，保证老环境的切换器也能选到 buildx。
     * 用户删过（逻辑删除）的形态不复活。</p>
     */
    private void seedBuildxForm() {
        try {
            SysAiPromptForm existing = sysAiPromptFormMapper.selectIncludingDeleted(
                    BUILTIN_FORM_OWNER, FORM_KEY_BUILD_X);
            if (existing != null) {
                return;
            }
            SysAiPromptForm form = new SysAiPromptForm();
            form.setUserId(BUILTIN_FORM_OWNER);
            form.setFormKey(FORM_KEY_BUILD_X);
            form.setFormName("构建 X");
            form.setFormIcon("ep:Monitor");
            form.setFormDescription("Codex CLI 系统提示词，按终端编码代理的方式执行");
            form.setBuiltin(1);
            form.setSort(3);
            form.setStatus(1);
            form.setDeleted(0);
            sysAiPromptFormMapper.insert(form);
            log.info("[BuiltinRolePrompt] 已补建 buildx 提示词形态");
        } catch (Exception e) {
            log.warn("[BuiltinRolePrompt] 补建 buildx 形态失败: {}", e.getMessage());
        }
    }

    /**
     * 为单个角色补齐默认 plan 提示词。
     *
     * @param role 角色
     */
    public void seedForRole(SysAiRole role) {
        if (role == null || role.getId() == null || role.getCode() == null) {
            return;
        }
        if (GENERAL_ASSISTANT_CODE.equals(role.getCode())) {
            String build = loadGeneralAssistantBuild();
            if (build != null) {
                upgradeGeneralAssistantBuild(role, build);
            }
            String buildx = loadGeneralAssistantBuildx();
            if (buildx != null) {
                upsert(role, FORM_KEY_BUILD_X, buildx, false);
            }
        }
        String plan = defaultPlan(role.getCode());
        if (plan == null || plan.isBlank()) {
            return;
        }
        upsert(role, "plan", plan);
    }

    /**
     * 为内置通用助手补齐默认 build 提示词（SCNet 系统提示词）。
     */
    private void seedGeneralAssistantBuild() {
        String content = loadGeneralAssistantBuild();
        if (content == null || content.isBlank()) {
            return;
        }
        List<SysAiRole> roles = sysAiRoleMapper.selectList(
                Wrappers.<SysAiRole>lambdaQuery()
                        .eq(SysAiRole::getCode, GENERAL_ASSISTANT_CODE)
                        .eq(SysAiRole::getDeleted, 0)
                        .last("LIMIT 100"));
        for (SysAiRole role : roles) {
            upgradeGeneralAssistantBuild(role, content);
        }
    }

    /**
     * 读取通用助手模板正文（SCNet 系统提示词）。
     *
     * @return 正文；模板缺失时返回 {@code null}
     */
    private String loadGeneralAssistantBuild() {
        return readPromptBody(GENERAL_ASSISTANT_CHARACTER, "通用助手模板");
    }

    /**
     * 读取通用助手 buildx 形态正文（原 Codex CLI 系统提示词）。
     *
     * @return 正文；模板缺失时返回 {@code null}
     */
    private String loadGeneralAssistantBuildx() {
        return readPromptBody(GENERAL_ASSISTANT_BUILDX_PROMPT, "通用助手 buildx 模板");
    }

    /**
     * 读取 classpath 模板并剥掉 frontmatter。
     *
     * @param resourcePath 模板路径
     * @param label        日志标签
     * @return 正文；模板缺失或为空时返回 {@code null}
     */
    private String readPromptBody(String resourcePath, String label) {
        ClassPathResource resource = new ClassPathResource(resourcePath);
        try (var in = resource.getInputStream()) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            Matcher matcher = FRONTMATTER_PATTERN.matcher(text);
            String body = matcher.find() ? matcher.group(2) : text;
            return body.isBlank() ? null : body.trim();
        } catch (Exception e) {
            log.warn("[BuiltinRolePrompt] 读取{}失败: {}", label, e.getMessage());
            return null;
        }
    }

    /**
     * 库存默认值升级：角色主提示词（含 settings 副本、分形态表 build 行）仍是旧默认时
     * 换成 SCNet 系统提示词。
     *
     * <p>用户改过任一处即视为自定义，整体跳过——build 提示词在角色编辑器里落在
     * {@code sys_ai_role.system_prompt}，与分形态表互不干扰。</p>
     *
     * @param role    通用助手角色
     * @param content 新的 build 提示词正文
     */
    private void upgradeGeneralAssistantBuild(SysAiRole role, String content) {
        Map<String, Object> settings = readSettings(role);
        boolean settingsUntouched = isStockPrompt(strValue(settings.get("systemPrompt")));
        boolean columnUntouched = isStockPrompt(role.getSystemPrompt());
        if (!settingsUntouched || !columnUntouched) {
            return;
        }
        upgradeStockBuildRow(role, content);
        try {
            SysAiRole update = new SysAiRole();
            update.setId(role.getId());
            update.setSystemPrompt(content);
            update.setUpdateTime(LocalDateTime.now());
            if (!settings.isEmpty()) {
                settings.put("systemPrompt", content);
                update.setSettings(objectMapper.writeValueAsString(settings));
            }
            sysAiRoleMapper.updateById(update);
            log.info("[BuiltinRolePrompt] 通用助手 build 提示词已升级为 SCNet 系统提示词 roleId={}", role.getId());
        } catch (Exception e) {
            log.warn("[BuiltinRolePrompt] 升级通用助手 build 提示词失败 roleId={}: {}", role.getId(), e.getMessage());
        }
    }

    /**
     * 分形态表里的 {@code build} 行优先级高于 {@code sys_ai_role.system_prompt}，
     * 仍是库存正文时一并升级，否则只改历史列等于升级不生效。
     *
     * @param role    通用助手角色
     * @param content 新的 build 提示词正文
     */
    private void upgradeStockBuildRow(SysAiRole role, String content) {
        try {
            SysAiRolePrompt existing = sysAiRolePromptMapper.selectIncludingDeleted(
                    role.getId(), SysAiPromptForm.FORM_KEY_BUILD, role.getUserId());
            if (existing == null || !isStockPrompt(existing.getContent())) {
                return;
            }
            // 已逻辑删除说明用户主动删过这一形态、改为继承历史列：
            // 不复活，只让下面那一步升级历史列，避免恢复用户已放弃的配置行
            if (existing.getDeleted() != null && existing.getDeleted() == 1) {
                return;
            }
            SysAiRolePrompt update = new SysAiRolePrompt();
            update.setId(existing.getId());
            update.setContent(content);
            // 不碰 status：用户主动停用过的形态不被这次升级重新打开
            sysAiRolePromptMapper.updateById(update);
            log.info("[BuiltinRolePrompt] 通用助手 build 分形态行已升级 roleId={}", role.getId());
        } catch (Exception e) {
            log.warn("[BuiltinRolePrompt] 升级通用助手 build 分形态行失败 roleId={}: {}", role.getId(), e.getMessage());
        }
    }

    /**
     * 解析角色 settings JSON；解析失败按空处理。
     *
     * @param role 角色
     * @return 可写的键值副本
     */
    private Map<String, Object> readSettings(SysAiRole role) {
        String raw = role.getSettings();
        if (raw == null || raw.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {
            });
            return new LinkedHashMap<>(parsed);
        } catch (Exception e) {
            log.warn("[BuiltinRolePrompt] 角色 settings 解析失败 roleId={}: {}", role.getId(), e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /**
     * 取字符串值。
     *
     * @param value 原始值
     * @return 字符串；非字符串或 null 返回空串
     */
    private static String strValue(Object value) {
        return value instanceof String s ? s : "";
    }

    /**
     * 判断提示词是否仍为库存默认值（空、V7.0 播种正文或模板正文）。
     *
     * @param prompt 提示词正文
     * @return 未改动返回 {@code true}
     */
    private static boolean isStockPrompt(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            return true;
        }
        String trimmed = prompt.trim();
        return LEGACY_GENERAL_ASSISTANT_PROMPT.equals(trimmed)
                || LEGACY_GENERAL_ASSISTANT_TEMPLATE_PROMPT.equals(trimmed);
    }

    /**
     * load Defaults
     * @return 返回值
    */
    private Map<String, Map<String, String>> loadDefaults() {
        ClassPathResource resource = new ClassPathResource(DEFAULT_PLAN_RESOURCE);
        try (var in = resource.getInputStream()) {
            return objectMapper.readValue(in, new TypeReference<Map<String, Map<String, String>>>() {
            });
        } catch (Exception e) {
            log.warn("[BuiltinRolePrompt] 读取默认 plan 提示词失败: {}", e.getMessage());
            return Map.of();
        }
    }

    /**
     * default Plan
     * @param code 字符串
     * @return 返回值
    */
    private String defaultPlan(String code) {
        Map<String, Map<String, String>> defaults = loadDefaults();
        Map<String, String> item = defaults.get(code);
        return item == null ? null : item.get("plan");
    }

    /**
     * 按角色与形态写入默认提示词；已有启用记录不覆盖。
     *
     * @param role 角色
     * @param mode 提示词形态
     * @param content 提示词正文
    */
    private void upsert(SysAiRole role, String mode, String content) {
        upsert(role, mode, content, true);
    }

    /**
     * 按角色与形态写入默认提示词。
     *
     * @param role          角色
     * @param mode          提示词形态
     * @param content       提示词正文
     * @param reviveDeleted 已逻辑删除的行是否复活。内置 plan 沿用历史口径（复活），
     *                      用户新增的内置形态（buildx）传 {@code false}：用户删过就尊重删除，
     *                      不在每次启动时又塞回来
    */
    private void upsert(SysAiRole role, String mode, String content, boolean reviveDeleted) {
        try {
            SysAiRolePrompt existing = sysAiRolePromptMapper.selectIncludingDeleted(
                    role.getId(), mode, role.getUserId());
            if (existing == null) {
                SysAiRolePrompt prompt = new SysAiRolePrompt();
                prompt.setRoleId(role.getId());
                prompt.setUserId(role.getUserId());
                prompt.setPromptMode(mode);
                prompt.setContent(content);
                prompt.setStatus(1);
                prompt.setDeleted(0);
                sysAiRolePromptMapper.insert(prompt);
                log.info("[BuiltinRolePrompt] 新增角色 {} 提示词 roleId={} code={}",
                        mode, role.getId(), role.getCode());
                return;
            }
            if (!reviveDeleted) {
                return;
            }
            if (existing.getDeleted() != null && existing.getDeleted() == 1) {
                sysAiRolePromptMapper.revive(existing.getId(), content, 1);
                log.info("[BuiltinRolePrompt] 复活角色 {} 提示词 roleId={} code={}",
                        mode, role.getId(), role.getCode());
            }
        } catch (Exception e) {
            log.warn("[BuiltinRolePrompt] 写入角色 {} 提示词失败 roleId={}: {}",
                    mode, role.getId(), e.getMessage());
        }
    }
}
