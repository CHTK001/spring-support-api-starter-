package com.chua.starter.geo.pojo;

import com.chua.starter.geo.model.WaybackVersion;

import java.util.List;

/**
 * Wayback 历史影像版本列表响应
 *
 * <p>替代原先 {@code Map.of("versions", ..., "count", ...)} 的返回结构，
 * 字段名与前端 {@code WaybackVersionsResponse}（apps/vue-support-geo-starter/src/types/index.ts）一致。</p>
 *
 * @param versions 历史版本列表，无数据时为空列表
 * @param count    版本数量，等于 versions 的元素个数
 *
 * @since 1.0.0
 * @author CH
 */
public record WaybackVersionsVO(
        List<WaybackVersion> versions,
        int count
) {
}
