package com.chua.starter.datalake.api;

import com.chua.common.support.ai.chat.DecisionsClient;
import com.chua.common.support.reflection.ReflectUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 编排决策客户端供给（API 部署壳）。
 *
 * <p>宿主装了 ai-starter 的决策注册表时，用第一个可用决策渠道建一个
 * {@link DecisionsClient} Bean 供数据湖编排决策段使用；没有 ai-starter 时
 * 整体不注册，决策段 fail-closed。渠道可用性与协议由账号模块的决策服务判定，
 * 本类只做候选选择与客户端构建，不拼装渠道配置。</p>
 *
 * <p>注册表类型经反射取用（{@code candidates()}/{@code client(id, model)}），
 * 避免部署壳在编译期硬依赖 ai 业务模块；运行期缺该类时本配置整体跳过。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Configuration
@ConditionalOnClass(name = "com.chua.starter.ai.support.chat.DecisionClientRegistry")
public class DatalakeDecisionConfiguration {

    /**
     * 决策注册表全限定名（反射取用，避免硬依赖）。
     */
    static final String REGISTRY_CLASS = "com.chua.starter.ai.support.chat.DecisionClientRegistry";

    /**
     * 决策配置里的渠道选择键：宿主可用 {@code datalake.decision.provider-id} 指定渠道。
     */
    public static final String PROVIDER_PROPERTY = "datalake.decision.provider-id";

    /**
     * 决策配置里的模型选择键。
     */
    public static final String MODEL_PROPERTY = "datalake.decision.model";

    /**
     * 构建决策客户端 Bean（仅当容器里还没有时）。
     *
     * @param context     应用上下文（按类型名取注册表 Bean）
     * @param environment 环境（读渠道/模型选择）
     * @return 决策客户端；无可用渠道时返回 null（编排决策段 fail-closed）
     */
    @Bean
    @ConditionalOnMissingBean(DecisionsClient.class)
    public DecisionsClient datalakeDecisionsClient(
            ApplicationContext context,
            org.springframework.core.env.Environment environment) {
        Object registry = registryBean(context);
        if (registry == null) {
            return null;
        }
        String providerId = environment.getProperty(PROVIDER_PROPERTY);
        String model = environment.getProperty(MODEL_PROPERTY);
        if (providerId != null && !providerId.isBlank()) {
            return clientOf(registry, providerId, blank(model) ? null : model);
        }
        for (Map<String, Object> candidate : candidatesOf(registry)) {
            Object id = candidate.get("provider_id");
            if (id == null || String.valueOf(id).isBlank()) {
                continue;
            }
            Object candidateModel = candidate.get("model");
            String useModel = blank(model) ? stringOf(candidateModel) : model;
            DecisionsClient client = clientOf(registry, String.valueOf(id), blank(useModel) ? null : useModel);
            if (client != null) {
                return client;
            }
        }
        return null;
    }

    /**
     * 按类型名取注册表 Bean。
     *
     * @param context 应用上下文
     * @return 注册表实例；缺失返回 null
     */
    private static Object registryBean(ApplicationContext context) {
        try {
            Class<?> type = ReflectUtils.loadClass(REGISTRY_CLASS);
            return context.getBean(type);
        } catch (BeansException | ClassNotFoundException e) {
            return null;
        }
    }

    /**
     * 反射读候选渠道清单。
     *
     * @param registry 注册表实例
     * @return 候选清单；不可用返回空表
     */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> candidatesOf(Object registry) {
        try {
            Object result = ReflectUtils.invoke(registry, "candidates", Object.class);
            if (result instanceof Collection<?> collection) {
                return (List<Map<String, Object>>) (List<?>) collection;
            }
        } catch (RuntimeException ignored) {
            // 无候选时返回空表，由调用方判 fail-closed
        }
        return List.of();
    }

    /**
     * 反射按渠道建客户端。
     *
     * @param registry 注册表实例
     * @param providerId 渠道
     * @param model    模型，可为 null
     * @return 客户端；不可用返回 null
     */
    private static DecisionsClient clientOf(Object registry, String providerId, String model) {
        try {
            Object result = ReflectUtils.invoke(registry, "client", Object.class, providerId, model);
            return result instanceof DecisionsClient client ? client : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String stringOf(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
