package com.chua.starter.system.pojo.cache;

/**
 * 缓存值详情 DTO
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的单 key 缓存详情。字段名与原 Map 键
 * （key/module/type/editable/ttl/value/plainValue/size/rootType）保持一致，
 * 前端 JSON 契约不变。</p>
 *
 * @param key        缓存 key，非空
 * @param module     模块标识，仅用于回显，可为 null
 * @param type       Redis 类型码：none/string/hash/list/set/zset
 * @param editable   是否允许编辑，仅 string 类型为 true
 * @param ttl        剩余过期秒数，-1 表示永久，-2 表示 key 不存在，key 不存在时可为 null
 * @param value      按类型生成的展示文本，多值类型为条目数摘要
 * @param plainValue 原始字符串值，多值类型与 value 相同
 * @param size       值的 UTF-8 字节长度
 * @param rootType   值的原始类型描述，string 类型为 java.lang.String
 *
 * @since 4.0.0.43
 * @author CH
 */
public record CacheValueDTO(
        String key,
        String module,
        String type,
        boolean editable,
        Long ttl,
        String value,
        String plainValue,
        int size,
        String rootType
) {
}
