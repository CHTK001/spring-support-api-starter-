package com.chua.starter.geo.pojo;

/**
 * Wayback 下载任务响应
 *
 * <p>替代原先 {@code Map.of("taskId", ..., "tileCount", ...)} 的返回结构，
 * 字段名与前端 {@code { taskId: string; tileCount: number }} 一致。</p>
 *
 * @param taskId    任务标识，格式为 wb_ 前缀加毫秒时间戳
 * @param tileCount 需要下载的瓦片数量，Web 版固定为 0
 *
 * @since 1.0.0
 * @author CH
 */
public record WaybackTaskVO(
        String taskId,
        int tileCount
) {
}
