package com.chua.starter.ai.support.configuration.adapter;

import com.chua.deeplearning.support.engine.ModelParams;
import com.chua.starter.ai.capability.model.ModelParamStore;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 能力底座模型级参数端口（{@link ModelParamStore}）的业务侧适配器。
 *
 * <p>桥接推理引擎进程内的 {@link ModelParams} 静态存储；能力模块不直接依赖 deeplearning。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
public class ModelParamStoreAdapter implements ModelParamStore {

    @Override
    public Map<String, Object> get(String modelId) {
        Map<String, Object> params = ModelParams.get(modelId);
        return params == null || params.isEmpty() ? Map.of() : new LinkedHashMap<>(params);
    }

    @Override
    public void put(String modelId, Map<String, Object> params) {
        ModelParams.put(modelId, params);
    }

    @Override
    public void putAll(String modelId, Map<String, Object> params) {
        ModelParams.putAll(modelId, params);
    }

    @Override
    public void remove(String modelId) {
        ModelParams.remove(modelId);
    }

    @Override
    public Set<String> getAllKeys() {
        return ModelParams.getAllKeys();
    }

    @Override
    public String resolveDevice(String modelId, Map<String, Object> options) {
        return ModelParams.resolveDevice(modelId, options);
    }
}
