package com.chua.starter.ai.support.configuration.adapter;

import com.chua.deeplearning.support.engine.ModelRegistry;
import com.chua.deeplearning.support.model.HardwareConfig;
import com.chua.starter.ai.capability.model.ModelRegistryAccess;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 能力底座模型目录端口（{@link ModelRegistryAccess}）的业务侧适配器。
 *
 * <p>桥接推理引擎的 {@link ModelRegistry} 静态注册表；能力模块不直接依赖 deeplearning。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
public class ModelRegistryAccessAdapter implements ModelRegistryAccess {

    @Override
    public boolean isExistingDirectory(String value) {
        return ModelRegistry.isExistingDirectory(value);
    }

    @Override
    public boolean isRegistered(String modelId) {
        return ModelRegistry.isRegistered(modelId);
    }

    @Override
    public String registerExternalDirectory(String dirPath, String templateModelId) {
        return ModelRegistry.registerExternalDirectory(dirPath, templateModelId);
    }

    @Override
    public void discoverAll() {
        ModelRegistry.discoverAll();
    }

    @Override
    public List<String> modelIds() {
        return ModelRegistry.getAll().stream().map(ModelRegistry.Entry::modelId).toList();
    }

    @Override
    public ModelHardware hardwareOf(String modelId) {
        ModelRegistry.Entry entry = ModelRegistry.get(modelId);
        if (entry == null) {
            return null;
        }
        HardwareConfig hardware = entry.hardwareConfig();
        if (hardware == null) {
            return null;
        }
        return new ModelHardware(hardware.device(), hardware.minVramMb(),
                hardware.recommended(), hardware.description());
    }
}
