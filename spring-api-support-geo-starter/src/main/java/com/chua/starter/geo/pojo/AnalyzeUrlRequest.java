package com.chua.starter.geo.pojo;

/**
 * 瓦片 URL 模板分析请求
 *
 * <p>替代原先 {@code @RequestBody Map<String, String>}。同时接受 {@code url} 与
 * {@code rawUrl} 两种字段名：历史后端只读取 {@code url}，而前端
 * {@code apps/vue-support-geo-starter/src/api/sources.ts:47} 发送的是
 * {@code { rawUrl, proxy }}，导致分析结果恒为空。此处并存两个组件，
 * 由 {@link #resolveUrl()} 统一取值，兼容两方调用。</p>
 *
 * @param url    待分析的瓦片 URL 模板，优先级高于 {@code rawUrl}，可为 null
 * @param rawUrl 待分析的瓦片 URL 模板（前端当前使用的字段名），{@code url} 为空时回退使用，可为 null
 * @param proxy  代理地址，当前控制器未使用，可为 null
 *
 * @since 1.0.0
 * @author CH
 */
public record AnalyzeUrlRequest(
        String url,
        String rawUrl,
        String proxy
) {

    /**
     * 解析实际待分析的 URL 模板。
     *
     * <p>取值顺序：{@code url} 非空白 → {@code url}；否则 {@code rawUrl} 非 null →
     * {@code rawUrl}；否则空字符串。</p>
     *
     * @return 待分析 URL，永不为 null
     */
    public String resolveUrl() {
        if (url != null && !url.isBlank()) {
            return url;
        }
        return rawUrl != null ? rawUrl : "";
    }
}
