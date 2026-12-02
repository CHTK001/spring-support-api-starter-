package com.chua.starter.ai.support.channel.support;

import com.chua.starter.ai.support.channel.store.SysAccountChannel;
import com.chua.starter.ai.support.channel.store.SysAccountChannelModel;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 渠道接入协议的统一解析。
 *
 * <p>协议既可能写在渠道 {@code extra.protocol}（新建/编辑供应商时保存），也可能写在
 * 模型能力节点的 {@code protocol}（兼容历史数据）。解析顺序固定为：渠道级配置优先，
 * 其次当前模型的能力节点，最后才是该渠道全部模型里唯一确定的协议；混装协议不猜。</p>
 *
 * <p>本类只负责「这个渠道说哪种协议」，不决定用哪个 ChatClient，也不读写数据库。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public final class ProviderProtocols {

    /** OpenAI Chat Completions。 */
    public static final String OPENAI = "openai";

    /** OpenAI Responses。 */
    public static final String OPENAI_RESPONSE = "openai-response";

    /** Anthropic / Claude Messages（简称 CC）。 */
    public static final String ANTHROPIC = "anthropic";

    /** Google Gemini 原生协议。 */
    public static final String GEMINI = "gemini";

    private ProviderProtocols() {
    }

    /**
     * 规范化协议标识。
     *
     * @param value 原值
     * @return 小写协议；空值返回 null
     */
    public static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim().toLowerCase(Locale.ROOT);
        return text.isEmpty() ? null : text;
    }

    /**
     * 解析指定模型当前应使用的协议。
     *
     * @param channel 渠道
     * @param model   当前模型行，可为 null
     * @return 协议；无法确定返回 null
     */
    public static String resolve(SysAccountChannel channel, SysAccountChannelModel model) {
        String configured = channel == null ? null : normalize(extraText(channel.getExtra(), "protocol"));
        if (configured != null) {
            return configured;
        }
        return protocolOf(model);
    }

    /**
     * 解析渠道唯一协议（用于目录同步等没有具体模型的场景）。
     *
     * @param channel 渠道
     * @param models  渠道模型行
     * @return 协议；混装或未配置返回 null
     */
    public static String resolve(SysAccountChannel channel, List<SysAccountChannelModel> models) {
        String configured = channel == null ? null : normalize(extraText(channel.getExtra(), "protocol"));
        if (configured != null) {
            return configured;
        }
        Set<String> values = new LinkedHashSet<>();
        if (models != null) {
            for (SysAccountChannelModel model : models) {
                String protocol = protocolOf(model);
                if (protocol != null) {
                    values.add(protocol);
                }
            }
        }
        return values.size() == 1 ? values.iterator().next() : null;
    }

    /**
     * 取模型能力节点里的协议。
     *
     * @param model 模型行
     * @return 唯一协议；多协议混装返回 null
     */
    public static String protocolOf(SysAccountChannelModel model) {
        if (model == null || model.getCapabilities() == null) {
            return null;
        }
        Set<String> values = new LinkedHashSet<>();
        for (Map<String, Object> capability : model.getCapabilities()) {
            if (capability == null) {
                continue;
            }
            String protocol = normalize(capability.get("protocol") == null
                    ? null : String.valueOf(capability.get("protocol")));
            if (protocol != null) {
                values.add(protocol);
            }
        }
        return values.size() == 1 ? values.iterator().next() : null;
    }

    /**
     * 读取 extra 中的文本。
     *
     * @param extra 扩展配置
     * @param key   键
     * @return 文本；缺失返回 null
     */
    private static String extraText(Map<String, Object> extra, String key) {
        if (extra == null) {
            return null;
        }
        Object value = extra.get(key);
        return value == null ? null : String.valueOf(value);
    }
}
