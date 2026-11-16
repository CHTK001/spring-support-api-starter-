package com.chua.starter.system.pojo.cache;

/**
 * 缓存统计概览 DTO
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的缓存统计结果。字段名与原 Map 键
 * （cacheCount/totalKeys/usedMemoryBytes/usedMemory/hitRateAvailable/hitRate）保持一致，
 * 前端 JSON 契约不变。</p>
 *
 * @param cacheCount         Spring Cache 管理的缓存实例数
 * @param totalKeys          Redis 中当前 key 总数
 * @param usedMemoryBytes    Redis 已用内存字节数，取 INFO 的 used_memory
 * @param usedMemory         已用内存的可读文本，如 「1.2 MB」
 * @param hitRateAvailable   是否可计算命中率（keyspace_hits + keyspace_misses > 0）
 * @param hitRate            命中率百分比，保留两位小数；不可计算时为 0.0
 *
 * @since 4.0.0.43
 * @author CH
 */
public record CacheStatsDTO(
        int cacheCount,
        int totalKeys,
        long usedMemoryBytes,
        String usedMemory,
        boolean hitRateAvailable,
        double hitRate
) {
}
