package com.chua.starter.service.event;

import org.springframework.context.ApplicationEvent;

import java.util.Set;
import java.util.stream.Collectors;
import com.chua.common.support.utils.CollectionUtils;

/**
 * 热更新配置变更事件。
 *
 * <p>配置中心某个设置项落库并提交事务后发布，携带变更项的标识、值与需要感知的运行时消费者集合，
 * 由 {@code HotReloadChangedListener} 负责分发给对应的消费者。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class HotReloadChangedEvent extends ApplicationEvent {

    private final String group;
    private final Integer settingId;
    private final String name;
    private final String code;
    private final String value;
    private final String valueType;
    private final Integer status;
    private final Set<String> runtimeConsumers;

    /**
     * 构造热更新变更事件。
     *
     * @param source           事件来源
     * @param settingId        设置项 ID
     * @param name             设置项名称
     * @param code             设置项编码
     * @param value            变更后的值
     * @param valueType        值类型
     * @param status           状态
     * @param runtimeConsumers 需要感知的运行时消费者集合
     */
    public HotReloadChangedEvent(Object source, Integer settingId, String name, String code,
                                 String value, String valueType, Integer status,
                                 Set<String> runtimeConsumers) {
        super(source);
        this.settingId = settingId;
        this.name = name;
        this.code = code;
        this.value = value;
        this.valueType = valueType;
        this.status = status;
        this.group = "hot_reload";
        this.runtimeConsumers = CollectionUtils.isEmpty(runtimeConsumers)
                ? Set.of()
                : runtimeConsumers.stream().filter(item -> item != null && !item.isBlank())
                .map(String::trim)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * 取分组名。
     *
     * @return 分组名
     */
    public String getGroup() {
        return group;
    }

    /**
     * 取设置项 ID。
     *
     * @return 设置项 ID
     */
    public Integer getSettingId() {
        return settingId;
    }

    /**
     * 取设置项名称。
     *
     * @return 设置项名称
     */
    public String getName() {
        return name;
    }

    /**
     * 取设置项编码。
     *
     * @return 设置项编码
     */
    public String getCode() {
        return code;
    }

    /**
     * 取变更后的值。
     *
     * @return 变更后的值
     */
    public String getValue() {
        return value;
    }

    /**
     * 取值类型。
     *
     * @return 值类型
     */
    public String getValueType() {
        return valueType;
    }

    /**
     * 取状态。
     *
     * @return 状态
     */
    public Integer getStatus() {
        return status;
    }

    /**
     * 取运行时消费者集合。
     *
     * @return 消费者集合（只读）
     */
    public Set<String> getRuntimeConsumers() {
        return runtimeConsumers;
    }

    /**
     * 判断指定消费者是否需感知本变更。
     *
     * @param consumerId 消费者 ID
     * @return true 表示需要感知
     */
    public boolean isForConsumer(String consumerId) {
        return runtimeConsumers.contains(consumerId);
    }
}
