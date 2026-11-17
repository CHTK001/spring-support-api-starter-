package com.chua.starter.oauth.sso.support.vo;

/**
 * OAuth 服务端运行时内存指标
 *
 * <p>替代 {@code AdminController#getMetrics()} 原先返回的四键 {@code Map}，
 * 组件顺序沿用原 {@code put} 顺序：availableMemory、totalMemory、maxMemory、processors。
 * 内存值保持原有的「MB 字符串」形式，便于控制台直接展示。</p>
 *
 * @param availableMemory JVM 空闲内存，形如 {@code 123MB}
 * @param totalMemory     JVM 已申请内存，形如 {@code 456MB}
 * @param maxMemory       JVM 最大可用内存，形如 {@code 789MB}
 * @param processors      可用处理器核数
 *
 * @since 4.0.0.51
 * @author CH
 */
public record AdminMetricsVO(
        String availableMemory,
        String totalMemory,
        String maxMemory,
        int processors
) {
}
