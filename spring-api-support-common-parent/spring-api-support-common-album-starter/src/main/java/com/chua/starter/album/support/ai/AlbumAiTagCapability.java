package com.chua.starter.album.support.ai;

import com.chua.common.support.ai.chat.ChatClient;
import com.chua.common.support.ai.chat.ChatClientCatalog;
import com.chua.common.support.lang.json.Json5;
import com.chua.common.support.lang.json.JsonObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 相册 AI 标注门面。
 *
 * <p><b>解耦边界</b>：只消费 utils 底层的 {@link ChatClient} 契约与只读目录
 * {@link ChatClientCatalog}，编译期不依赖 ai-starter（{@code ChatClient} 与
 * {@code ChatClientCatalog} 都在 utils-support-common-starter）。宿主同时装配
 * ai-starter 即有 AI 标签能力；未装配时 {@link #available()} 返回 false，
 * 调用方降级（标注不可用，不影响相册其它功能）。</p>
 *
 * <p><b>取用顺序（可配置不写死）</b>：目录默认客户端优先（宿主自定义更高优先级
 * Bean > ai-starter 聚合并默认，由容器 @ConditionalOnMissingBean 保证），
 * 其次目录第一个；都取不到返回 null。与 {@code RegistryReleaseAiCapability}
 * 一致。</p>
 *
 * @since 4.0.0.52
 */
@Slf4j
@Component
public class AlbumAiTagCapability {

    /**
     * 标注提示词：要求模型只返回 JSON 字符串数组。
     */
    private static final String TAG_PROMPT =
            "请仔细看这张图片，概括 2-8 个中文标签。只返回 JSON 字符串数组，"
                    + "例如 [\"风景\",\"日落\",\"旅行\"]，不要输出任何其它内容。";

    /**
     * 只读对话目录提供者；未装配时 {@code getIfAvailable()} 返回 null。
     */
    private final ObjectProvider<ChatClientCatalog> catalogProvider;

    /**
     * 构造。
     *
     * @param catalogProvider 只读对话目录提供者（宿主装配 ai-starter 时由
     *                        {@code ChatClientRegistry} 实现）
     */
    public AlbumAiTagCapability(ObjectProvider<ChatClientCatalog> catalogProvider) {
        this.catalogProvider = catalogProvider;
    }

    /**
     * 是否有可用的 AI 客户端（AI 标注能力是否可用）。
     *
     * @return true 可用
     */
    public boolean available() {
        return client() != null;
    }

    /**
     * 当前默认客户端的模型名，用于 {@code ai_model} 回填；取不到返回 null。
     *
     * @return 模型名
     */
    public String model() {
        ChatClient client = client();
        if (client == null) {
            return null;
        }
        try {
            return client.getModel();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 给一张图生成标签。
     *
     * @param imageUrl 图片地址（/v2/file/view 回显地址）
     * @return 标签列表（可能为空，模型没给出可解析标签时）
     * @throws IllegalStateException 未装配可用客户端或标注调用失败时
     */
    public List<String> tag(String imageUrl) {
        ChatClient client = client();
        if (client == null) {
            throw new IllegalStateException("未装配可用的 AI 客户端，无法生成 AI 标签");
        }
        String raw;
        try {
            raw = client.addImage(imageUrl).responseFormat("json_object").chatSync(TAG_PROMPT);
        } catch (Exception e) {
            throw new IllegalStateException("AI 标注调用失败: " + e.getMessage(), e);
        }
        return parseTags(raw);
    }

    /**
     * 解析模型返回的标签，兼容裸数组与 {@code {tags:[...]}} 包裹两种形态。
     *
     * @param raw 模型原始返回
     * @return 去重后的标签列表
     */
    private List<String> parseTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String text = raw.trim();
        // 剥掉模型可能包住的 ```json 代码块
        if (text.startsWith("```")) {
            int first = text.indexOf('\n');
            int last = text.lastIndexOf("```");
            if (first >= 0 && last > first) {
                text = text.substring(first + 1, last).trim();
            }
        }
        try {
            List<String> tags = Json5.fromJsonList(text, String.class);
            if (tags != null) {
                return normalize(tags);
            }
        } catch (Exception ignored) {
            // 直接数组失败，尝试对象包裹形态
        }
        try {
            JsonObject obj = Json5.getJsonObject(text);
            Object value = obj == null ? null : obj.get("tags");
            if (value == null) {
                value = obj == null ? null : obj.get("labels");
            }
            if (value instanceof List<?> list) {
                return normalize(list);
            }
        } catch (Exception ex) {
            log.warn("[album] AI 标签对象解析失败: {}", ex.getMessage());
        }
        log.warn("[album] AI 标签解析失败（无法识别的返回）: {}", text);
        return List.of();
    }

    /**
     * 归一化标签列表：trim、去 null、按内容去重。
     *
     * @param values 原始列表
     * @return 归一化后的不可变列表
     */
    private List<String> normalize(List<?> values) {
        List<String> result = new ArrayList<>();
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String tag = String.valueOf(value).trim();
            if (!tag.isEmpty() && !result.contains(tag)) {
                result.add(tag);
            }
        }
        return List.copyOf(result);
    }

    /**
     * 取一个可用客户端：目录默认优先，其次目录第一个（与
     * {@code RegistryReleaseAiCapability} 一致）。
     *
     * @return 客户端；都没有返回 null
     */
    private ChatClient client() {
        ChatClientCatalog registry = catalogProvider.getIfAvailable();
        if (registry == null) {
            return null;
        }
        ChatClient def = registry.getDefault();
        if (def != null) {
            return def;
        }
        for (ChatClient c : registry.getAll()) {
            if (c != null) {
                return c;
            }
        }
        return null;
    }
}
