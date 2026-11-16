package com.chua.starter.video.pojo;

import java.util.Map;

/**
 * 视频配置概览
 *
 * <p>替代 {@code VideoConfigController#current()} 原先拼装的 {@code Map}，组件顺序
 * 沿用原 {@code put} 顺序，与前端 {@code VideoConfigOverview}
 * （apps/vue-support-video-starter/src/types/config.ts）一致。</p>
 *
 * @param storage          配置存储模式：db（配置数据库）或 json（本地文件）
 * @param catalogUrl       资源站目录地址，未配置时为 null
 * @param defaultKeyword   默认搜索关键词，未配置时为 null
 * @param browseKeywords   浏览关键词映射，键由配置内容决定，因此该层仍为 Map
 * @param liveChannelCount 当前生效的直播频道数量，直播模块未装配时为 0
 *
 * @since 4.0.0.42
 * @author CH
 */
public record VideoConfigOverviewVO(
        String storage,
        String catalogUrl,
        String defaultKeyword,
        Map<String, String> browseKeywords,
        int liveChannelCount
) {
}
