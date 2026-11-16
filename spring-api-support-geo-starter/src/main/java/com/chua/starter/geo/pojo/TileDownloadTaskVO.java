package com.chua.starter.geo.pojo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 瓦片下载任务创建结果。
 *
 * <p>替代原先 {@code POST /v1/geo/tile/download} 以 {@code Map<String, Object>} 返回的结构。
 * 成功分支只有 {@code taskId}、{@code tileCount} 两个键，组件顺序与原 {@code put} 顺序一致，
 * 前端 {@code CreateTaskResult}（apps/vue-support-geo-starter/src/types/index.ts）
 * 按 {@code { taskId: string; tileCount: number }} 反序列化。</p>
 *
 * <p>图源无法识别时该接口仍返回 HTTP 400，响应体保持原先的 {@code {"error": "..."}} 单键结构，
 * 故以一个 {@code error} 组件承载该分支；标注 {@link JsonInclude.Include#NON_NULL} 后，
 * 取值为 {@code null} 的组件不进入 JSON，成功分支输出 {@code {"taskId":"...","tileCount":123}}，
 * 错误分支输出 {@code {"error":"..."}}，与改造前保持一致。</p>
 *
 * @param taskId    任务标识，成功分支非空；错误分支为 {@code null}，此时不会序列化该键
 * @param tileCount 本次任务预计下载的瓦片总数，成功分支非空；错误分支为 {@code null}，此时不会序列化该键
 * @param error     错误提示文案，仅图源无法识别时非空；成功分支为 {@code null}，此时不会序列化该键
 *
 * @since 1.0.0
 * @author CH
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TileDownloadTaskVO(
        String taskId,
        Integer tileCount,
        String error
) {
}
