package com.chua.starter.ai.support.policy;

import com.chua.starter.common.support.api.policy.PolicyApplyResult;
import com.chua.starter.common.support.api.policy.PolicyModule;
import com.chua.starter.common.support.api.policy.PolicyValues;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * AI 审查策略模块适配（注册进统一策略中心）。
 *
 * <p>业务仍在 {@code AiOpenaiExtendedController#moderations}（{@code POST /v1/moderations}），
 * 本类只持有开关/模型/阈值三类配置并供控制器请求时读取，实现「保存即生效」：
 * 开关关掉时控制器走原有响应（未命中违规），不另写第二套审核逻辑。</p>
 *
 * <p>键：{@code enabled}（审查开关）、{@code model}（审查模型）、
 * {@code threshold}（触发阈值，仅记录台账，当前实现恒按违规类别判定，改阈值需同步改控制器）。</p>
 */
@Slf4j
@Component
public class AiModerationPolicyModule implements PolicyModule {

    /**
     * 模块键。
     */
    public static final String NAME = "ai-moderation";

    /**
     * 审查开关（默认开启，与现网行为一致）。
     */
    private final AtomicBoolean enabled = new AtomicBoolean(true);

    /**
     * 审查模型（默认 text-moderation-latest）。
     */
    private final AtomicReference<String> model = new AtomicReference<>("text-moderation-latest");

    /**
     * 触发阈值（台账记录，当前仅回显）。
     */
    private volatile double threshold = 0.5d;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String displayName() {
        return "AI 内容审查";
    }

    @Override
    public List<String> keys() {
        return List.of("enabled", "model", "threshold");
    }

    /**
     * 审查是否开启（控制器请求时读）。
     *
     * @return true 表示开启
     */
    public boolean isEnabled() {
        return enabled.get();
    }

    /**
     * 当前审查模型。
     *
     * @return 模型名
     */
    public String getModel() {
        return model.get();
    }

    /**
     * 当前阈值。
     *
     * @return 阈值
     */
    public double getThreshold() {
        return threshold;
    }

    @Override
    public PolicyApplyResult apply(String trigger, Map<String, Object> config) {
        if (config.containsKey("enabled")) {
            enabled.set(PolicyValues.bool(config, "enabled", enabled.get()));
        }
        if (config.containsKey("model")) {
            String next = PolicyValues.text(config, "model", model.get());
            if (next != null && !next.isBlank()) {
                model.set(next.trim());
            }
        }
        if (config.containsKey("threshold")) {
            Object value = config.get("threshold");
            if (value instanceof Number number) {
                threshold = number.doubleValue();
            } else {
                try {
                    threshold = Double.parseDouble(String.valueOf(value).trim());
                } catch (NumberFormatException ex) {
                    log.warn("[policy:ai-moderation] threshold 非法值已忽略: {}", value);
                }
            }
        }
        log.info("[policy:ai-moderation] 已应用: enabled={}, model={}, threshold={}",
                enabled.get(), model.get(), threshold);
        return PolicyApplyResult.ok(NAME);
    }
}
