package com.chua.starter.video.pojo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 视频配置同步结果
 *
 * <p>替代 {@code VideoConfigSyncService#sync()} 原先返回的 {@code Map}。原实现有
 * 三种形状：配置库不可用时 {@code {storage, pulled, message}}、正常时
 * {@code {storage, url, pulled, liveChannelCount}}、拉取异常时额外带 {@code error}。
 * 用可空组件 + {@link JsonInclude.Include#NON_NULL} 统一表达，保证各分支的 JSON
 * 与改造前一致。</p>
 *
 * @param storage          配置存储模式：db 或 json
 * @param pulled           是否成功拉取并导入远程快照；配置库不可用时为 false
 * @param message          跳过同步的说明，仅在配置库不可用时出现
 * @param url              配置同步地址，未配置或未走到该分支时为 null
 * @param liveChannelCount 同步后生效的直播频道数量，未走到该分支时为 null
 * @param error            拉取失败的异常信息，仅在异常时出现
 *
 * @since 4.0.0.42
 * @author CH
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record VideoConfigSyncVO(
        String storage,
        Boolean pulled,
        String message,
        String url,
        Integer liveChannelCount,
        String error
) {
}
