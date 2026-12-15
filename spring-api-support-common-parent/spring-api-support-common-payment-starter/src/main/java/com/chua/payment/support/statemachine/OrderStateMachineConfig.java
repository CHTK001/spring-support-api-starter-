package com.chua.payment.support.statemachine;

import com.chua.payment.support.enums.OrderEvent;
import com.chua.payment.support.enums.OrderState;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * 订单状态机配置类。
 *
 * <p>转移关系是固定的枚举到枚举映射，用静态表表达，不再依赖 Spring Statemachine 的
 * 构建器装配：后者在 AOT 代码生成阶段无法生成构造器参数为构建器对象的 Bean 定义
 * （{@code UnsupportedTypeValueCodeGenerationException}），会直接阻断 GraalVM Native
 * 打包；而静态表在 JVM 与 Native 下行为一致，且无反射依赖。</p>
 *
 * @since 2026-03-18
 * @author CH
 */
@Component
public class OrderStateMachineConfig {

    /** 按当前状态索引的转移表：第一层键为当前状态，第二层键为事件，值为目标状态。 */
    private static final Map<OrderState, Map<OrderEvent, OrderState>> TRANSITIONS = buildTransitions();

    /**
     * 按「当前状态 + 事件」查目标状态，未定义转移时返回空。
     *
     * @param fromState 当前状态
     * @param event     触发事件
     * @return 目标状态，未定义转移时为空
     */
    public Optional<OrderState> nextState(OrderState fromState, OrderEvent event) {
        if (fromState == null || event == null) {
            return Optional.empty();
        }
        Map<OrderEvent, OrderState> byEvent = TRANSITIONS.get(fromState);
        if (byEvent == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(byEvent.get(event));
    }

    /** 初始状态：订单创建后的待支付状态。 */
    public OrderState initialState() {
        return OrderState.PENDING;
    }

    private static Map<OrderState, Map<OrderEvent, OrderState>> buildTransitions() {
        Map<OrderState, Map<OrderEvent, OrderState>> transitions = new EnumMap<>(OrderState.class);
        // 待支付 -> 支付中
        put(transitions, OrderState.PENDING, OrderEvent.PAY, OrderState.PAYING);
        // 支付中 -> 支付成功
        put(transitions, OrderState.PAYING, OrderEvent.PAY_SUCCESS, OrderState.PAID);
        // 支付中 -> 支付失败
        put(transitions, OrderState.PAYING, OrderEvent.PAY_FAIL, OrderState.FAILED);
        // 支付成功 -> 已完成
        put(transitions, OrderState.PAID, OrderEvent.COMPLETE, OrderState.COMPLETED);
        // 支付成功 -> 退款中
        put(transitions, OrderState.PAID, OrderEvent.REFUND, OrderState.REFUNDING);
        // 已完成 -> 退款中
        put(transitions, OrderState.COMPLETED, OrderEvent.REFUND, OrderState.REFUNDING);
        // 退款中 -> 已退款
        put(transitions, OrderState.REFUNDING, OrderEvent.REFUND_SUCCESS, OrderState.REFUNDED);
        // 退款中 -> 支付成功（退款失败回退）
        put(transitions, OrderState.REFUNDING, OrderEvent.REFUND_FAIL, OrderState.PAID);
        // 待支付 -> 支付超时
        put(transitions, OrderState.PENDING, OrderEvent.TIMEOUT, OrderState.TIMEOUT);
        // 待支付 -> 已取消
        put(transitions, OrderState.PENDING, OrderEvent.CANCEL, OrderState.CANCELLED);
        // 支付中 -> 已取消
        put(transitions, OrderState.PAYING, OrderEvent.CANCEL, OrderState.CANCELLED);
        return transitions;
    }

    private static void put(Map<OrderState, Map<OrderEvent, OrderState>> transitions,
                            OrderState fromState, OrderEvent event, OrderState toState) {
        transitions.computeIfAbsent(fromState, key -> new EnumMap<>(OrderEvent.class)).put(event, toState);
    }
}
