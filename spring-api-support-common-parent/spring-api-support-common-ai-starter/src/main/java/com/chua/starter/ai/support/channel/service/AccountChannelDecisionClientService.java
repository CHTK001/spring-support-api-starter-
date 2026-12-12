package com.chua.starter.ai.support.channel.service;

import com.chua.common.support.ai.chat.DecisionsClient;
import com.chua.common.support.ai.chat.DecisionsProtocol;
import com.chua.common.support.ai.chat.DecisionsSetting;
import com.chua.starter.ai.support.channel.store.SysAccountChannel;
import com.chua.starter.ai.support.channel.support.ProviderCredentials;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 决策能力入口（Spring Bean）。
 *
 * <p>System one / decisions 是「决策协议」，utils 侧的实现是
 * {@link DecisionsClient}（{@code POST /v1/systemone} 或 {@code /v1/decisions}），
 * 与对话用的 {@code ChatClient} 是两套接口。这里把数据库里的决策供应商装配成
 * 可注入的客户端，供会话配置与 Agent 工具按选择调用。</p>
 *
 * <p>用法：</p>
 * <pre>{@code
 *   DecisionsClient client = registry.client(providerId);
 *   DecisionsResult result = client.question(DecisionQuestion.choice(...)).decide(text);
 * }</pre>
 *
 * <p>每次从账号模块读取当前可供给渠道并创建独立客户端。决策客户端含有请求级可变状态，
 * 不可在不同 Agent 之间共享，也不可缓存后绕过渠道停用和配置热更新。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountChannelDecisionClientService {

    /**
     * 渠道业务（账号模块）：渠道行、启用口径、平台检索都从这里取
     */
    private final AccountChannelService channelService;

    /** 决策模型供给与对话模型共用渠道模型目录。 */
    private final AccountChannelModelService modelService;

    /**
     * 平台是否属于决策协议（System one / decisions）。
     *
     * @param platform 供应商平台标识
     * @return true=决策类供应商
     */
    public static boolean isDecisionPlatform(String platform) {
        if (platform == null) {
            return false;
        }
        return switch (platform.trim().toLowerCase(Locale.ROOT)) {
            case "system-one", "systemone", "typesafe", "jev", "decisions" -> true;
            default -> false;
        };
    }

    /**
     * 可选的决策供应商清单（启用 + 平台匹配），供会话配置下拉使用。
     *
     * @return 每行 provider_id / name / platform / model / models
     */
    public List<Map<String, Object>> candidates() {
        List<Map<String, Object>> out = new ArrayList<>(4);
        List<SysAccountChannel> rows = channelService.listEnabled();
        for (SysAccountChannel p : rows) {
            if (!isDecisionChannel(p)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>(4);
            row.put("provider_id", p.getProviderId());
            row.put("name", p.getName());
            row.put("platform", p.getPlatform());
            String model = extraString(p, "decision_model");
            List<String> enabledModels = modelService.listEnabled(p.getProviderId()).stream()
                    // 决策下拉只暴露明确不是 chat-only 的模型；能力缺失的旧行由
                    // isDecisionModelAllowed 保留，以免旧渠道目录因升级而消失。
                    .filter(candidate -> isDecisionModelAllowed(p.getProviderId(), candidate.getModel()))
                    .map(com.chua.starter.ai.support.channel.store.SysAccountChannelModel::getModel).toList();
            if (model != null && !model.isBlank() && !isDecisionModelAllowed(p.getProviderId(), model)) {
                if (enabledModels.isEmpty()) {
                    continue;
                }
                model = null;
            }
            if (model != null && !model.isBlank() && !modelAvailable(p.getProviderId(), model)) {
                if (enabledModels.isEmpty()) {
                    continue;
                }
                model = null;
            }
            // 未点名默认模型时，如果目录已经物化且所有启用模型都明确为 chat-only，
            // 不能把整个渠道伪装成可用的决策供应商。
            if ((model == null || model.isBlank())
                    && !modelService.listEnabled(p.getProviderId()).isEmpty()
                    && enabledModels.isEmpty()) {
                continue;
            }
            row.put("model", model);
            row.put("models", enabledModels);
            out.add(row);
        }
        return out;
    }

    /**
     * 按供应商取决策客户端。
     *
     * @param providerId 供应商 ID
     * @return 客户端；未登记、停用或构建失败返回 {@code null}
     */
    public DecisionsClient client(String providerId) {
        return client(providerId, null);
    }

    /**
     * 为一个 Agent 创建独立决策客户端。
     * @param providerId 渠道身份
     * @param model 可选模型覆盖
     * @return 客户端；当前渠道不可供给或配置错误时返回 null
     */
    public DecisionsClient client(String providerId, String model) {
        try {
            return createClient(providerId, model);
        } catch (Exception e) {
            // 不输出异常消息：上游配置或 SPI 异常可能含凭据。
            log.warn("[Decision] 供应商 {} 决策客户端构建失败（{}）", providerId, e.getClass().getSimpleName());
            return null;
        }
    }

    /**
     * 从当前启用渠道装配独立客户端；非法显式配置不得静默改用另一协议或超时。
     *
     * @param providerId 供应商 ID
     * @param requestedModel 可选的已启用目录模型覆盖
     * @return 客户端；渠道不可用时为 null
     */
    private DecisionsClient createClient(String providerId, String requestedModel) {
        if (providerId == null || providerId.isBlank()) {
            return null;
        }
        SysAccountChannel p = channelService.listEnabled().stream()
                .filter(channel -> providerId.equals(channel.getProviderId()))
                .findFirst().orElse(null);
        if (p == null || !isStructuralDecisionChannel(p)) {
            return null;
        }
        String model = requestedModel == null || requestedModel.isBlank()
                ? extraString(p, "decision_model") : requestedModel.trim();
        if (!isDecisionModelAllowed(providerId, model)
                || ((model == null || model.isBlank()) && !hasAllowedModel(providerId))) {
            return null;
        }
        if (model != null && !model.isBlank() && !modelAvailable(providerId, model)) {
            return null;
        }
        if (requestedModel != null && !requestedModel.isBlank() && modelService.find(providerId, model) == null) {
            return null;
        }
        List<String> keys = ProviderCredentials.apiKeys(p.getCredentials());
        DecisionsSetting setting = DecisionsSetting.builder()
                .provider(isDecisionPlatform(p.getPlatform()) ? p.getPlatform().trim().toLowerCase(Locale.ROOT) : "custom")
                .baseUrl(p.getBaseUrl())
                .appKey(keys.isEmpty() ? null : keys.getFirst())
                .proxy(p.getProxy())
                .model(model)
                .protocol(decisionProtocol(p))
                .timeoutMillis(decisionTimeout(p))
                .authScheme(p.getAuthScheme())
                .authHeader(extraString(p, "auth_header"))
                .authPrefix(extraString(p, "auth_prefix"))
                .extraHeaders(stringMap(p.getExtra() == null ? null : p.getExtra().get("custom_headers")))
                .extraBody(objectMap(p.getExtra() == null ? null : p.getExtra().get("extra_body")))
                .build();
        DecisionsClient client = DecisionsClient.create(setting);
        if (client == null) {
            log.warn("[Decision] 供应商 {} 无法创建决策客户端（platform={}）", providerId, p.getPlatform());
        }
        return client;
    }

    /**
     * 决策平台、显式决策协议或 JEV 模型均可声明决策能力。
     */
    private boolean isDecisionChannel(SysAccountChannel channel) {
        if (!isStructuralDecisionChannel(channel)) {
            return false;
        }
        // 默认模型可能是旧配置或 chat-only；候选计算会将其清空并从同渠道的
        // enabledModels 中选择真正的决策模型。只有整条目录没有可用模型时才隐藏渠道。
        return hasAllowedModel(channel.getProviderId());
    }

    /**
     * 仅按渠道配置判断决策意图，不读取模型目录。
     *
     * <p>客户端创建时先用这一层筛掉普通聊天渠道，再对最终选中的模型做能力门禁。</p>
     */
    private static boolean isStructuralDecisionChannel(SysAccountChannel channel) {
        if (channel == null) {
            return false;
        }
        String model = extraString(channel, "decision_model");
        return isDecisionPlatform(channel.getPlatform())
                || isSupportedProtocol(extraString(channel, "decision_protocol"))
                || (model != null && model.toLowerCase(Locale.ROOT).startsWith("jev"));
    }

    /**
     * 检查模型是否明确声明了决策能力。
     *
     * <p>模型目录是渐进迁移的：旧行可能没有 capabilities，继续按渠道协议兼容；
     * 一旦目录明确标记为 chat 且没有 decision/systemone 能力，则必须拒绝，防止聊天
     * 模型进入决策端点。该方法故意不探测上游，避免候选列表加载被网络延迟拖住。</p>
     *
     * @param providerId 渠道身份
     * @param model      模型身份，可空
     * @return 是否允许作为决策模型
     */
    private boolean isDecisionModelAllowed(String providerId, String model) {
        if (model == null || model.isBlank()) {
            return true;
        }
        var row = modelService.find(providerId, model);
        if (row == null || row.getCapabilities() == null || row.getCapabilities().isEmpty()) {
            return true;
        }
        boolean decision = false;
        boolean chat = false;
        for (Map<String, Object> capability : row.getCapabilities()) {
            if (capability == null) {
                continue;
            }
            String task = capability.get("task") == null
                    ? null : String.valueOf(capability.get("task")).trim().toLowerCase(Locale.ROOT);
            if (task == null || task.isBlank()) {
                continue;
            }
            if (switch (task) {
                case "decision", "decisions", "systemone", "system-one", "typesafe", "jev" -> true;
                default -> false;
            }) {
                decision = true;
            }
            if ("chat".equals(task)) {
                chat = true;
            }
        }
        return decision || !chat;
    }

    /**
     * 没有显式默认模型时，阻止渠道回退到一个已登记但明确 chat-only 的模型。
     * 空目录属于旧渠道配置，保持原有按协议创建客户端的兼容行为。
     */
    private boolean hasAllowedModel(String providerId) {
        List<com.chua.starter.ai.support.channel.store.SysAccountChannelModel> rows = modelService.listEnabled(providerId);
        if (rows.isEmpty()) {
            return true;
        }
        return rows.stream().anyMatch(row -> isDecisionModelAllowed(providerId, row.getModel()));
    }

    /**
     * 检查显式协议是否可识别，候选列表不能因一条错误配置而整体失败。
     */
    private static boolean isSupportedProtocol(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "openai", "decisions", "system-one", "systemone", "typesafe", "jev" -> true;
            default -> false;
        };
    }

    /**
     * 解析渠道显式协议；未配置时交给客户端按平台与模型推断。
     */
    private static DecisionsProtocol decisionProtocol(SysAccountChannel channel) {
        String value = extraString(channel, "decision_protocol");
        if (value == null || value.isBlank()) {
            return null;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "openai", "decisions" -> DecisionsProtocol.OPENAI;
            case "system-one", "systemone", "typesafe", "jev" -> DecisionsProtocol.SYSTEMONE;
            default -> throw new IllegalArgumentException("不支持的决策协议");
        };
    }

    /**
     * 读取决策请求超时（毫秒）；缺省沿用客户端默认值，非法值使客户端不可用。
     */
    private static Long decisionTimeout(SysAccountChannel channel) {
        String value = extraString(channel, "decision_timeout_millis");
        if (value == null || value.isBlank()) {
            return null;
        }
        long timeout = Long.parseLong(value.trim());
        if (timeout <= 0) {
            throw new IllegalArgumentException("决策超时必须大于零");
        }
        return timeout;
    }

    /**
     * 读 extra 里的字符串配置。
     *
     * @param p   供应商
     * @param key 键名
     * @return 值；缺失返回 null
     */
    private static String extraString(SysAccountChannel p, String key) {
        Map<String, Object> extra = p.getExtra();
        Object v = extra == null ? null : extra.get(key);
        return v == null ? null : String.valueOf(v);
    }

    /**
     * 检查决策模型当前是否开启；旧渠道尚未物化的默认模型保持兼容。
     *
     * @param providerId 渠道身份
     * @param model 模型身份
     * @return 目录中未停用
     */
    private boolean modelAvailable(String providerId, String model) {
        var row = modelService.find(providerId, model);
        return row == null || Boolean.TRUE.equals(row.getEnabled());
    }

    /** @param raw 配置 @return 请求体 */
    private static Map<String, Object> objectMap(Object raw) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (raw instanceof Map<?, ?> values) values.forEach((key, value) -> {
            if (key != null && value != null) {
                result.put(String.valueOf(key), value);
            }
        });
        return result;
    }

    /** @param raw 配置 @return 请求头 */
    private static Map<String, String> stringMap(Object raw) {
        Map<String, String> result = new LinkedHashMap<>();
        objectMap(raw).forEach((key, value) -> result.put(key, String.valueOf(value)));
        return result;
    }
}
