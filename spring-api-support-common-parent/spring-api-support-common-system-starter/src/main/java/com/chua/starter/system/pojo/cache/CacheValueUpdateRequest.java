package com.chua.starter.system.pojo.cache;

/**
 * 缓存值修改请求 DTO
 *
 * <p>替代原先 {@code @RequestBody Map<String, String>} 的请求体。字段名与原 Map 键
 * （key/value/module）保持一致，前端 JSON 契约不变。</p>
 *
 * @param module 模块标识，仅用于回显，可为 null
 * @param key    待修改的缓存 key，必填，为空时由控制器返回参数错误
 * @param value  新值，可为空字符串，null 按空字符串处理
 *
 * @since 4.0.0.43
 * @author CH
 */
public record CacheValueUpdateRequest(
        String module,
        String key,
        String value
) {
}
