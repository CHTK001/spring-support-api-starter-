package com.chua.starter.system.pojo.policy;

/**
 * 热重载执行结果
 *
 * <p>替代原先 {@code Map<String, Object>} 拼装的 reloaded / enabledCount / reloadTime，
 * 字段名与前端 {@code HotReloadRuntimeResult} 一致。</p>
 *
 * @param reloaded     是否已执行重载
 * @param enabledCount 重载后处于启用状态的热更新配置条数
 * @param reloadTime   重载时间，ISO-8601 字符串
 *
 * @since 4.0.0
 * @author CH
 */
public record HotReloadReloadVO(
        boolean reloaded,
        long enabledCount,
        String reloadTime
) {
}
