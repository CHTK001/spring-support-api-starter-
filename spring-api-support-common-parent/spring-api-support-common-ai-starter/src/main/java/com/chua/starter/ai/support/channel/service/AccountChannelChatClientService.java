package com.chua.starter.ai.support.channel.service;

import com.chua.common.support.ai.chat.ChatClient;
import com.chua.common.support.ai.chat.ChatClientSetting;
import com.chua.common.support.ai.chat.ChatClientType;
import com.chua.common.support.ai.chat.aggregate.MemberQuota;
import com.chua.common.support.ai.chat.aggregate.MultiKeyChatClient;
import com.chua.common.support.ai.chat.route.RouteTarget;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.common.support.task.cooldown.Backoff;
import com.chua.common.support.task.cooldown.CooldownPolicies;
import com.chua.common.support.task.cooldown.CooldownPolicy;
import com.chua.starter.ai.support.channel.free.FreeChannelChatClient;
import com.chua.starter.ai.support.channel.store.SysAccountChannel;
import com.chua.starter.ai.support.channel.store.SysAccountChannelConnection;
import com.chua.starter.ai.support.channel.store.SysAccountChannelModel;
import com.chua.starter.ai.support.channel.support.MemberLimits;
import com.chua.starter.ai.support.channel.support.ProviderCredentials;
import com.chua.starter.ai.support.channel.support.ProviderProtocols;
import com.chua.starter.ai.support.channel.support.ProviderRouteTargets;
import com.chua.starter.common.support.channel.AccountChannelAuthManager;
import com.chua.starter.common.support.channel.ChannelRouteCatalog;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 渠道对话客户端唯一装配入口，负责可用性、账号池、认证、协议端点与限流配置。
 * 上层只传渠道及模型标识，拿到独立客户端后负责关闭。
 * @author CH
 */
@Service
@RequiredArgsConstructor
public class AccountChannelChatClientService implements ChannelRouteCatalog {
    /** 渠道目录。 */
    private final AccountChannelService channels;
    /** 模型目录。 */
    private final AccountChannelModelService models;
    /** 账号作用域。 */
    private final AccountChannelConnectionService connections;
    /** 已持久化的连接健康。 */
    private final AccountChannelHealthService health;
    /** Provider-wide admission shared across every model and credential. */
    private final AccountChannelConcurrencyService concurrency;

    /** Codex 账号 accessToken 对话客户端 SPI 扩展名。 */
    private static final String OPENAI_ACCESS_TOKEN_EXTENSION = "chatgpt";

    /**
     * 创建独立客户端，所有凭据处理留在账号模块。
     * @param providerId 渠道
     * @param model 模型
     * @param ownerScope 调用身份作用域
     * @param dynamicRoutes 上层路由扩展
     * @return 独立客户端
     */
    public ChatClient create(String providerId, String model, String ownerScope, Map<String, RouteTarget> dynamicRoutes) {
        channels.requireAvailableModel(providerId, model);
        SysAccountChannel channel = channels.require(providerId);
        Map<String, Object> extra = channel.getExtra() == null ? Map.of() : channel.getExtra();
        String platform = channel.getPlatform();
        SysAccountChannelModel modelRow = models.find(providerId, model);
        String protocol = ProviderProtocols.resolve(channel, modelRow);
        String extension = selectExtension(platform, protocol);
        if ("oauth".equalsIgnoreCase(channel.getAuthScheme())) {
            RouteTarget target = oauthTarget(channel, ownerScope);
            String override = protocolExtension(protocol);
            if (override == null && ("cc".equalsIgnoreCase(platform) || "claude-code".equalsIgnoreCase(platform))) {
                override = "anthropic";
            }
            if (target != null && override != null) {
                target = target.toBuilder().provider(override).build();
            }
            return concurrency.wrap(channel, oauthClient(model, target));
        }
        CooldownPolicy policy = new CooldownPolicy(number(extra, "rate_limit_base_ms"), number(extra, "rate_limit_max_ms"),
                text(extra, "rate_limit_backoff") == null ? null : Backoff.of(text(extra, "rate_limit_backoff")));
        CooldownPolicies.register(platform + "|", policy);
        CooldownPolicies.register(providerId + "|", policy);
        LinkedHashSet<String> allKeys = new LinkedHashSet<>(ProviderCredentials.apiKeys(channel.getCredentials()));
        for (SysAccountChannelConnection connection : connections.listPoolForScope(providerId, ownerScope)) {
            if (available(connection)) {
                allKeys.addAll(ProviderCredentials.apiKeys(connection.getCredentials()));
            }
        }
        List<String> keys = new ArrayList<>(allKeys);
        int maximum = (int) number(extra, "max_accounts");
        if (maximum > 0 && keys.size() > maximum) {
            keys = new ArrayList<>(keys.subList(0, maximum));
        }
        boolean free = ProviderRouteTargets.isFreeChannel(platform);
        if (keys.isEmpty()) {
            if (!free && !"none".equalsIgnoreCase(channel.getAuthScheme()) && (platform == null || !platform.toLowerCase(Locale.ROOT).startsWith("chat-"))) {
                throw new IllegalStateException("渠道没有可用凭据: " + providerId);
            }
            keys.add(null);
        }
        Map<String, String> headers = new LinkedHashMap<>();
        map(extra.get("custom_headers")).forEach((key, value) -> headers.put(key, String.valueOf(value)));
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            for (String name : strings(extra.get("passthrough_request_headers"))) {
                String value = attributes.getRequest().getHeader(name);
                if (value != null && !value.isBlank()) {
                    headers.putIfAbsent(name, value);
                }
            }
        }
        Map<String, RouteTarget> routes = dynamicRoutes == null ? ProviderRouteTargets.fromExtra(extra) : dynamicRoutes;
        Map<String, ChatClient> clients = new LinkedHashMap<>();
        // 成员配额（按 Key 的 AND 限制）：并发 / 余额 / token
        Map<String, MemberQuota> quotas = memberQuotas(providerId, ownerScope, allKeys);
        try {
            for (String key : keys) {
                ChatClientSetting setting = ChatClientSetting.builder().provider(extension).model(model).appKey(key)
                        .baseUrl(endpoint(channel, model, protocol)).authScheme(channel.getAuthScheme())
                        .authHeader(text(extra, "auth_header")).authPrefix(text(extra, "auth_prefix"))
                        .metricsUrl(text(extra, "metrics_url")).proxy(channel.getProxy()).extraHeaders(headers)
                        .passthroughResponseHeaders(strings(extra.get("passthrough_response_headers"))).routes(routes).build();
                ChatClient client = ChatClient.create(setting);
                if (client == null) {
                    throw new IllegalStateException("渠道客户端不可用: " + extension);
                }
                clients.put(key == null ? "" : key, client.model(model).extraBody(map(extra.get("extra_body"))));
            }
            MultiKeyChatClient multi = MultiKeyChatClient.multiKey(providerId, model, MultiKeyChatClient.Strategy.of(text(extra, "load_strategy")),
                    !"false".equalsIgnoreCase(text(extra, "auto_switch_on_rate_limit")), clients);
            if (multi != null) {
                multi.quotas(quotas);
            }
            return concurrency.wrap(channel, multi);
        } catch (RuntimeException failure) {
            clients.values().forEach(ChatClient::close);
            throw failure;
        }
    }

    /**
     * OAuth 协议目标由渠道 SPI 提供，经统一 FreeChannelChatClient 消费。
     * @param channel 渠道
     * @param model 模型
     * @param scope 作用域
     * @return 独立客户端
     */
    private ChatClient oauthClient(String model, RouteTarget target) {
        if (target == null) {
            throw new IllegalStateException("渠道没有可用连接");
        }
        FreeChannelChatClient client = new FreeChannelChatClient(ChatClientSetting.builder().model(model).build());
        client.register(model, target);
        return client;
    }

    /**
     * 收集每个成员 Key 的配额（AND 限制）。
     *
     * <p>连接行 extra.member_limits 配置优先；同渠道 credentials.api_key 里的裸 Key
     * 按尾 4 位在渠道 extra.member_limits 里覆盖。返回键为原始 Key（{@code MultiKeyChatClient}
     * 内部掩码），未配置的成员不在表里（等于不限额）。</p>
     *
     * @param providerId 渠道标识
     * @param ownerScope 账号作用域
     * @param allKeys    全部成员 Key（已去重，与调用顺序一致）
     * @return Key → 配额；无任何配置返回空 Map
     */
    private Map<String, MemberQuota> memberQuotas(String providerId, String ownerScope, java.util.Collection<String> allKeys) {
        SysAccountChannel channel = channels.find(providerId);
        if (channel == null) {
            return Map.of();
        }
        Map<String, Object> channelExtra = channel.getExtra();
        if (channelExtra == null) {
            channelExtra = Map.of();
        }
        java.util.List<String> ordered = new ArrayList<>(allKeys);
        java.util.List<Map<String, Object>> connExtras = new ArrayList<>(ordered.size());
        // 连接池按作用域取（与上面 keys 收集顺序一致），渠道 credentials 里的裸 Key 无连接行 → null
        java.util.List<SysAccountChannelConnection> pool = connections.listPoolForScope(providerId, ownerScope);
        for (int index = 0; index < ordered.size(); index++) {
            connExtras.add(null);
        }
        for (SysAccountChannelConnection conn : pool) {
            if (!available(conn)) {
                continue;
            }
            for (String key : ProviderCredentials.apiKeys(conn.getCredentials())) {
                int idx = ordered.indexOf(key);
                if (idx >= 0) {
                    connExtras.set(idx, conn.getExtra());
                }
            }
        }
        return MemberLimits.resolveAll(channelExtra, connExtras, ordered);
    }

    /**
     * 查询当前作用域可供给的 OAuth 模型路由，凭据转换由账号模块完成。
     * @param scope 账号作用域
     * @return 模型及渠道前缀路由
     */
    public Map<String, RouteTarget> routes(String scope) {
        Map<String, RouteTarget> result = new LinkedHashMap<>();
        for (SysAccountChannel channel : channels.listEnabledByAuthScheme("oauth")) {
            RouteTarget target = oauthTarget(channel, scope);
            if (target == null) {
                continue;
            }
            result.put(channel.getPlatform(), target);
            for (SysAccountChannelModel row : models.listEnabled(channel.getProviderId())) {
                result.put(row.getModel(), target);
            }
        }
        return result;
    }

    /** @param channel 渠道 @param scope 账号作用域 @return 聚合认证目标，无连接返回 null */
    private RouteTarget oauthTarget(SysAccountChannel channel, String scope) {        AccountChannelAuthManager spi = ServiceProvider.of(AccountChannelAuthManager.class)
                .getExtension(channel.getPlatform().toLowerCase(Locale.ROOT));
        if (spi == null) {
            throw new IllegalStateException("渠道认证实现不可用");
        }
        List<String> keys = new ArrayList<>();
        RouteTarget template = null;
        for (SysAccountChannelConnection connection : connections.listPoolForScope(channel.getProviderId(), scope)) {
            if (!available(connection)) {
                continue;
            }
            RouteTarget route = spi.toRouteTarget(connection.getCredentials());
            if (route == null || (route.getApiKey() == null && !"none".equalsIgnoreCase(route.getAuthScheme()))) {
                continue;
            }
            if (template == null) {
                template = route;
            }
            keys.add(route.getApiKey() == null ? "" : route.getApiKey());
        }
        return template == null ? null : template.toBuilder().apiKeys(keys).build();
    }

    /** @param connection 连接 @return 是否未下线 */
    private boolean available(SysAccountChannelConnection connection) {
        var state = health.find(connection.getConnectionId());
        if (state == null) {
            return true;
        }
        if ("OPEN".equalsIgnoreCase(state.getCircuitState())) {
            return false;
        }
        if ("CLOSED".equalsIgnoreCase(state.getCircuitState())) {
            return true;
        }
        return !"DOWN".equals(state.getState());
    }

    /**
     * 按渠道协议选择 ChatClient 扩展。
     *
     * <p>平台本身已有原生协议客户端（Claude/Gemini 等，{@link ChatClientType#PROVIDER_NATIVE}）
     * 时保留平台扩展；OpenAI 兼容平台才让 {@code protocol} 决定走 Chat Completions 还是
     * Responses，Anthropic 协议在通用平台上回退 Claude。</p>
     *
     * @param platform 平台标识
     * @param protocol 渠道协议
     * @return SPI 扩展名
     */
    /**
     * 协议对应的客户端扩展；普通 OpenAI 和未知协议返回 null（沿用原路由目标）。
     *
     * @param protocol 协议
     * @return 需要覆盖的扩展名
     */
    private static String protocolExtension(String protocol) {
        return switch (protocol == null ? "" : protocol) {
            case ProviderProtocols.OPENAI_RESPONSE -> ChatClient.OPENAI_RESPONSE_EXTENSION;
            case ProviderProtocols.ANTHROPIC -> "anthropic";
            case ProviderProtocols.GEMINI -> "gemini";
            default -> null;
        };
    }

    private String selectExtension(String platform, String protocol) {
        String normalized = platform == null ? ChatClient.OPENAI_EXTENSION : platform.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("chat-")) {
            normalized = normalized.substring(5);
        }
        if ("cc".equals(normalized) || "claude-code".equals(normalized)) {
            return "anthropic";
        }
        if (java.util.Set.of("claude", "anthropic", "gemini", "google").contains(normalized)) {
            return normalized;
        }
        // ChatGPT / Codex 账号渠道只有 Responses 端点，认证是 access_token 而非 API Key；
        // 必须在协议映射前直接命中 accessToken 客户端，否则会被 openai-response 抢走，
        // 落到 key 版 Responses 客户端并按 /v1/responses 拼错地址。
        if ("chatgpt".equals(normalized) || "codex".equals(normalized)) {
            return OPENAI_ACCESS_TOKEN_EXTENSION;
        }
        String candidate = switch (protocol == null ? "" : protocol) {
            case ProviderProtocols.OPENAI_RESPONSE -> ChatClient.OPENAI_RESPONSE_EXTENSION;
            case ProviderProtocols.ANTHROPIC -> "anthropic";
            case ProviderProtocols.GEMINI -> "gemini";
            default -> null;
        };
        if (candidate == null || candidate.equals(normalized)) {
            return normalized;
        }
        try {
            ChatClient probe = ChatClient.create(ChatClientSetting.builder()
                    .provider(normalized).model("probe").appKey("probe").build());
            if (probe != null) {
                boolean nativeProtocol = probe.type() == ChatClientType.PROVIDER_NATIVE;
                probe.close();
                if (nativeProtocol) {
                    return normalized;
                }
            }
        } catch (RuntimeException failure) {
            // 原生客户端构造失败时保留平台扩展，由真实调用给出可读错误；不要因探测失败改走错协议
            return normalized;
        }
        return candidate;
    }

    /**
     * 取协议端点：协议专属地址优先，其次是模型能力里登记的地址，最后回落到渠道基础地址。
     *
     * @param channel 渠道
     * @param model 模型
     * @param protocol 渠道协议
     * @return 协议端点
     */
    private String endpoint(SysAccountChannel channel, String model, String protocol) {
        Map<String, Object> endpoints = map(channel.getExtra() == null ? null : channel.getExtra().get("endpoints"));
        String configured = text(endpoints, protocol);
        if ((configured == null || configured.isBlank()) && ProviderProtocols.OPENAI_RESPONSE.equals(protocol)) {
            configured = text(endpoints, "responses");
        }
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        SysAccountChannelModel row = models.find(channel.getProviderId(), model);
        if (row != null && row.getCapabilities() != null) for (Map<String, Object> capability : row.getCapabilities()) {
            if (capability == null) {
                continue;
            }
            String url = text(endpoints, String.valueOf(capability.get("protocol")));
            if (url != null && !url.isBlank()) {
                return url;
            }
        }
        return channel.getBaseUrl();
    }
    /** @param raw 原值 @return 字符串键映射 */
    private static Map<String, Object> map(Object raw) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (raw instanceof Map<?, ?> values) values.forEach((key, value) -> {if (key != null && value != null) result.put(String.valueOf(key), value);});
        return result;
    }
    /** @param values 值 @param key 键 @return 文本 */
    private static String text(Map<String, Object> values, String key) {return values.get(key) == null ? null : String.valueOf(values.get(key));}
    /** @param values 值 @param key 键 @return 数值 */
    private static long number(Map<String, Object> values, String key) {
        try {return Long.parseLong(String.valueOf(values.get(key)));} catch (NumberFormatException ignored) {return 0;}
    }
    /** @param raw 值 @return 文本清单 */
    private static List<String> strings(Object raw) {
        if (raw == null) {
            return List.of();
        }
        return (raw instanceof List<?> list ? list.stream().map(String::valueOf) : java.util.Arrays.stream(String.valueOf(raw).split("[,\\n]")))
                .map(String::trim).filter(value -> !value.isEmpty()).distinct().toList();
    }
}
