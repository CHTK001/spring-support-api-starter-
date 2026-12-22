package com.chua.starter.ai.support.channel.service;

import com.chua.starter.common.support.channel.event.ChannelModelRemovedEvent;
import com.chua.starter.ai.support.channel.event.ChannelModelsRemovedEvent;
import com.chua.starter.common.support.channel.event.ChannelModelSavedEvent;
import com.chua.starter.ai.support.channel.store.SysAccountChannel;
import com.chua.starter.ai.support.channel.store.SysAccountChannelModel;
import com.chua.starter.ai.support.channel.support.AccountChannelModelInput;
import com.chua.starter.ai.support.channel.support.AccountChannelManagementIdentity;
import com.chua.starter.ai.support.channel.support.AccountChannelPlatforms;
import com.chua.starter.ai.support.channel.support.ChannelManagementException;
import com.chua.starter.ai.support.channel.view.AccountChannelModelView;
import com.chua.starter.ai.support.manage.service.SysAiModelPriceService;
import com.chua.starter.ai.support.manage.store.SysAiModelPrice;
import com.chua.starter.ai.capability.util.AiModelMetricKeys;
import com.chua.starter.ai.support.util.AiUserContext;
import com.chua.starter.account.common.ApiErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 渠道模型目录查询、管理命令及引用变更通知的事务边界。
 *
 * <p>账号模块完成模型资产写入，再同步通知消费方处理其自有引用。
 * 同步消费失败继续传播，保留写入与引用清理同进同退的语义。</p>
 *
 * @author CH
 */
@Service
@RequiredArgsConstructor
public class AccountChannelModelManagementService {

    /** 渠道定位。 */
    private final AccountChannelService accountChannelService;
    /** 模型资产业务。 */
    private final AccountChannelModelService accountChannelModelService;
    /** 事务内的领域通知。 */
    private final ApplicationEventPublisher events;
    /** 可选的模型元数据补全，不选择消费方实现。 */
    private final ObjectProvider<AccountChannelModelMetadataContributor> metadataContributors;
    /** 模型资产响应及消费方展示扩展。 */
    private final AccountChannelModelView modelView;
    /** 宿主提供的平台密钥门禁，不选择配置实现。 */
    private final ObjectProvider<AccountChannelPlatformAccess> platformAccess;
    /** 管理入口的宿主身份读取。 */
    private final AccountChannelManagementIdentity managementIdentity;
    /** 价格库写入口（手改单价即锁定，同步不覆盖）。 */
    private final SysAiModelPriceService priceService;

    /**
     * 按可见性列出模型，保留先读取资产、再校验平台门禁的顺序。
     *
     * @param provider_id 可选渠道过滤
     * @param webKey 浏览器推理平台密钥
     * @return 当前请求可见的模型详情
     */
    public List<Map<String, Object>> list(String provider_id, String webKey) {
        List<SysAccountChannelModel> models = accountChannelModelService.listAll(provider_id);
        // ONNX 供应商（用户自己添加、仅管理员可见）的模型同样不外泄
        boolean admin = managementIdentity.isAdmin();
        // Web 平台密钥门禁：配置了 web_app_key 后，非管理员必须携带匹配密钥才能拿到 Web 模型
        boolean webVisible = admin || verifyPlatformAccess(AccountChannelPlatformAccess.PLATFORM_WEB, webKey);
        List<Map<String, Object>> items = new ArrayList<>(8); // 模型数量不可预估
        for (SysAccountChannelModel model : models) {
            SysAccountChannel provider = accountChannelService.find(model.getProviderId());
            if (provider != null) {
                if (!admin && AccountChannelPlatforms.isOnnxRow(provider)) {
                    continue;
                }
                if (!webVisible && AccountChannelPlatforms.isWebRow(provider)) {
                    continue;
                }
                items.add(modelView.toResponse(provider, model));
            }
        }
        return items;
    }

    /** 未安装门禁等同于未配置密钥，已安装时各实现均须放行。 */
    private boolean verifyPlatformAccess(String platform, String key) {
        return platformAccess.orderedStream().allMatch(access -> access.verify(platform, key));
    }

    /**
     * 保存模型资产，按新增或编辑分支完成补全、写入、通知及响应。
     *
     * @param body 完整模型输入
     * @return 保存后的模型详情
     */
    @Transactional(rollbackFor = Exception.class)
    @SuppressWarnings("unchecked")
    public Map<String, Object> save(Map<String, Object> body) {
        String providerId = requireStr(body, "provider_id");
        SysAccountChannel provider = accountChannelService.require(providerId);
        Map<String, Object> modelInput = (Map<String, Object>) body.get("model");
        if (modelInput == null) {
            throw new ChannelManagementException(ApiErrorCode.INVALID_PARAM, "model 不能为空");
        }
        String modelName = requireStr(modelInput, "model");

        SysAccountChannelModel existing = accountChannelModelService.find(providerId, modelName);

        if (existing == null) {
            SysAccountChannelModel newModel = AccountChannelModelInput.toModelEntity(providerId, modelInput, System.currentTimeMillis(), requireStr(modelInput, "model"));
            // 仅新增分支补全尚未配置的指标字段。
            enrichFromMetrics(provider, newModel);
            accountChannelModelService.create(newModel);
            notifyModelSaved(provider, ChannelModelSavedEvent.Operation.CREATED);
            return modelView.toResponse(provider, newModel);
        } else {
            AccountChannelModelInput.applyModelInput(existing, modelInput);
            accountChannelModelService.saveEdited(existing);
            notifyModelSaved(provider, ChannelModelSavedEvent.Operation.UPDATED);
            return modelView.toResponse(provider, existing);
        }
    }

    /**
     * 手动设置单个模型的价格（输入/输出/缓存读/缓存写，USD per 百万 token）。
     *
     * <p>语义与「设置 → 模型指标」人工改价一致：显式赋值即进入价格库锁定集
     * （{@code sys_ai_model_price.manual_locked}），后续同步不覆盖；同时回写模型行
     * {@code metrics}，使供应商详情卡片立即显示新价格。价格库才是权威来源，
     * 模型行 metrics 只做展示镜像。</p>
     *
     * @param body 请求体：{@code provider_id}、{@code model}、{@code prices:{key:value}}、
     *             可选 {@code locked:[...]}（缺省取显式赋值的键）
     * @return 更新后的模型详情（含 manual_locked）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> savePrice(Map<String, Object> body) {
        String providerId = requireStr(body, "provider_id");
        SysAccountChannel provider = accountChannelService.require(providerId);
        String model = requireStr(body, "model");
        SysAccountChannelModel existing = accountChannelModelService.find(providerId, model);
        if (existing == null) {
            throw new ChannelManagementException(ApiErrorCode.NOT_FOUND, "provider model 不存在: " + model);
        }
        Map<String, BigDecimal> values = new LinkedHashMap<>();
        if (body.get("prices") instanceof Map<?, ?> prices) {
            for (Map.Entry<?, ?> en : prices.entrySet()) {
                if (en.getKey() == null) {
                    continue;
                }
                BigDecimal value = parseDecimal(en.getValue());
                if (value != null) {
                    values.put(en.getKey().toString(), value);
                }
            }
        }
        List<String> locked = new ArrayList<>();
        if (body.get("locked") instanceof List<?> lockedList) {
            for (Object item : lockedList) {
                if (item != null && !String.valueOf(item).isBlank() && !locked.contains(String.valueOf(item).trim())) {
                    locked.add(String.valueOf(item).trim());
                }
            }
        }
        // 显式改价即锁定（与指标库人工改价口径一致）
        if (locked.isEmpty()) {
            locked.addAll(values.keySet());
        }
        String operator = AiUserContext.currentUsername();
        if (operator == null) {
            operator = AiUserContext.currentUserId();
        }
        String priceKey = AiModelMetricKeys.normalizeKey(model);
        SysAiModelPrice price = priceService.applyManualPrice(priceKey, values, locked, operator);
        if (price != null) {
            Map<String, Object> metrics = existing.getMetrics() == null
                    ? new LinkedHashMap<>() : new LinkedHashMap<>(existing.getMetrics());
            putPrice(metrics, "price_input_per_musd", price.getPriceInput());
            putPrice(metrics, "price_output_per_musd", price.getPriceOutput());
            putPrice(metrics, "price_cache_hit_per_musd", price.getPriceCacheHit());
            putPrice(metrics, "price_cache_write_per_musd", price.getPriceCacheWrite());
            existing.setMetrics(metrics);
            accountChannelModelService.saveEdited(existing);
        }
        Map<String, Object> result = modelView.toResponse(provider, existing);
        result.put("manual_locked", price == null ? null : price.getManualLocked());
        return result;
    }

    /**
     * 价格非空才写入展示镜像（避免用 null 覆盖已同步到的价格）。
     *
     * @param metrics 模型行 metrics
     * @param key     价格键
     * @param value   数值
     */
    private static void putPrice(Map<String, Object> metrics, String key, BigDecimal value) {
        if (value != null) {
            metrics.put(key, value);
        }
    }

    /**
     * 把请求体数值解析为小数（空串 / 非数字返回 {@code null}）。
     *
     * @param raw 原始值
     * @return 小数或 {@code null}
     */
    private static BigDecimal parseDecimal(Object raw) {
        if (raw == null) {
            return null;
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 原子改名后按需补全新标识的元数据，再同步通知运行时引用消费方。
     *
     * @param body 渠道、旧名称与新名称
     * @return 改名后的模型详情
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rename(Map<String, Object> body) {
        String providerId = requireStr(body, "provider_id");
        SysAccountChannel provider = accountChannelService.require(providerId);
        String oldName = requireStr(body, "model");
        String newName = requireStr(body, "new_model");
        SysAccountChannelModel existing = accountChannelModelService.find(providerId, oldName);
        if (existing == null) {
            throw new ChannelManagementException(ApiErrorCode.NOT_FOUND, "provider model 不存在: " + oldName);
        }
        SysAccountChannelModel renamed = accountChannelModelService.rename(providerId, oldName, newName);
        if (enrichFromMetrics(provider, renamed)) {
            accountChannelModelService.updateByKey(renamed);
        }
        notifyModelSaved(provider, ChannelModelSavedEvent.Operation.RENAMED);
        return modelView.toResponse(provider, renamed);
    }

    /** 先让全部元数据扩展补全，再由当前命令决定是否持久化。 */
    private boolean enrichFromMetrics(SysAccountChannel provider, SysAccountChannelModel model) {
        boolean changed = false;
        for (AccountChannelModelMetadataContributor contributor : metadataContributors.orderedStream().toList()) {
            changed |= contributor.enrichFromMetrics(provider, model);
        }
        return changed;
    }

    /** 同步通知，异常继续传播以保留事务回滚语义。 */
    private void notifyModelSaved(SysAccountChannel provider, ChannelModelSavedEvent.Operation operation) {
        events.publishEvent(new ChannelModelSavedEvent(provider.getProviderId(), provider.getPlatform(), operation));
    }

    /** 使用资产输入映射的同一字符串转换，并保留既有必填错误。 */
    private String requireStr(Map<String, Object> map, String key) {
        String s = AccountChannelModelInput.str(map, key);
        if (s == null) {
            throw new ChannelManagementException(ApiErrorCode.INVALID_PARAM, "字段 " + key + " 不能为空");
        }
        return s;
    }

    /**
     * 删除单条模型，保留先定位渠道、再删除模型、最后清理引用的顺序。
     *
     * @param providerId 渠道标识
     * @param model 模型标识
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(String providerId, String model) {
        SysAccountChannel provider = accountChannelService.require(providerId);
        accountChannelModelService.delete(providerId, model);
        events.publishEvent(new ChannelModelRemovedEvent(providerId, provider.getPlatform(), model));
    }

    /**
     * 完成整批模型删除后，按原输入顺序同步通知引用清理。
     *
     * <p>底层命令先完成整批格式校验与写入；通知序列仍包含有效但未命中行的标识，
     * 与管理端原先对这些标识执行引用清理的行为一致。</p>
     *
     * @param ids 模型复合标识
     * @return 实际删除条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteBatch(List<String> ids) {
        int deleted = accountChannelModelService.deleteBatch(ids);
        List<AccountChannelModelService.ModelKey> keys = new ArrayList<>(ids.size());
        for (String id : ids) {
            AccountChannelModelService.ModelKey key = AccountChannelModelService.ModelKey.parse(id);
            if (key != null) {
                keys.add(key);
            }
        }
        events.publishEvent(new ChannelModelsRemovedEvent(keys));
        return deleted;
    }
}
