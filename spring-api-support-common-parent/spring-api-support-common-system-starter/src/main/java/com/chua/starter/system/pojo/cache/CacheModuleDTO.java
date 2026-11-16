package com.chua.starter.system.pojo.cache;

/**
 * 缓存模块 DTO
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的缓存模块条目。字段名与原 Map 键
 * （module/name/keyPrefix/description/keyCount）保持一致，前端 JSON 契约不变。</p>
 *
 * @param module      模块标识，如 dict/role/user
 * @param name        模块中文名，用于界面展示
 * @param keyPrefix   该模块对应的 Redis key 匹配前缀
 * @param description 模块用途说明
 * @param keyCount    当前匹配到的 key 数量，可能为 0
 *
 * @since 4.0.0.43
 * @author CH
 */
public record CacheModuleDTO(
        String module,
        String name,
        String keyPrefix,
        String description,
        int keyCount
) {
}
