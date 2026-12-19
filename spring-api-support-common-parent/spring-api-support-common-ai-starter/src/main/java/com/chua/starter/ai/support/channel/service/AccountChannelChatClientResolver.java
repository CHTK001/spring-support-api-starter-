package com.chua.starter.ai.support.channel.service;

import com.chua.common.support.ai.chat.ChatClient;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.ai.capability.chat.ChatClientResolver;
import com.chua.starter.ai.support.channel.store.SysAccountChannel;
import com.chua.starter.ai.support.channel.store.SysAccountChannelModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * {@link ChatClientResolver} 的渠道台账实现：按模型名定位供应商并构建带鉴权、并发准入的客户端。
 *
 * <p>能力模块（RAG、纸面解析、输入优化等）只依赖契约；渠道表、凭据、路由与准入全部在这里，
 * 因此能力模块可以搬到 parent 而不接触持久层。</p>
 *
 * <p>模型引用支持两种写法：{@code 裸模型名}（按启用行反查供应商）与
 * {@code 供应商ID:模型名}（直接按供应商构建）。未命中、未启用、无凭据或构建失败时
 * 返回 {@code null} 并打 WARN，不抛出到能力侧。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountChannelChatClientResolver implements ChatClientResolver {

    private final AccountChannelService channels;

    private final AccountChannelModelService models;

    private final AccountChannelChatClientService clients;

    @Override
    public ChatClient resolveByModel(String modelRef) {
        String[] ref = parse(modelRef);
        if (ref == null) {
            return null;
        }
        SysAccountChannelModel row = findModel(ref[0], ref[1]);
        if (row == null || StringUtils.isBlank(row.getProviderId())) {
            return null;
        }
        try {
            return clients.create(row.getProviderId(), row.getModel(), null, null);
        } catch (Exception e) {
            log.warn("[ChatClientResolver] 构建对话客户端失败 provider={}, model={}: {}",
                    row.getProviderId(), row.getModel(), e.getMessage());
            return null;
        }
    }

    @Override
    public boolean isModelEnabled(String modelRef) {
        String[] ref = parse(modelRef);
        return ref != null && findModel(ref[0], ref[1]) != null;
    }

    @Override
    public ProviderRef providerOf(String modelRef) {
        String[] ref = parse(modelRef);
        if (ref == null) {
            return null;
        }
        SysAccountChannelModel row = findModel(ref[0], ref[1]);
        String providerId = row == null ? ref[0] : row.getProviderId();
        if (StringUtils.isBlank(providerId)) {
            return null;
        }
        SysAccountChannel provider = channels.find(providerId);
        if (provider == null) {
            return null;
        }
        return new ProviderRef(provider.getProviderId(),
                provider.getName(),
                provider.getPlatform(),
                Boolean.TRUE.equals(provider.getEnabled()),
                provider.getBaseUrl());
    }

    /**
     * 解析模型引用。
     *
     * @param modelRef 模型引用
     * @return 二元数组 {@code [providerId, model]}；providerId 可为空
     */
    private static String[] parse(String modelRef) {
        if (StringUtils.isBlank(modelRef)) {
            return null;
        }
        String value = modelRef.trim();
        int idx = value.indexOf(':');
        if (idx > 0) {
            String providerId = value.substring(0, idx).trim();
            String model = value.substring(idx + 1).trim();
            if (StringUtils.isBlank(model)) {
                return null;
            }
            return new String[]{providerId, model};
        }
        return new String[]{null, value};
    }

    /**
     * 查找启用中的渠道模型行。
     *
     * @param providerId 供应商标识，可为空
     * @param model      模型名
     * @return 启用行；不存在或未启用时返回 null
     */
    private SysAccountChannelModel findModel(String providerId, String model) {
        try {
            return StringUtils.isBlank(providerId)
                    ? models.findEnabledByModel(model)
                    : models.findEnabled(providerId, model);
        } catch (Exception e) {
            log.warn("[ChatClientResolver] 查询渠道模型失败 provider={}, model={}: {}",
                    providerId, model, e.getMessage());
            return null;
        }
    }
}
