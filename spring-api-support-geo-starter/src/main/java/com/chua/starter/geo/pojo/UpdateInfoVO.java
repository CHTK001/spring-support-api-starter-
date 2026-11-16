package com.chua.starter.geo.pojo;

/**
 * 应用更新信息
 *
 * <p>替代原先 {@code Map.of(currentVersion, latestVersion, hasUpdate, downloadUrl, releaseNotes)}，
 * 组件顺序与前端 {@code UpdateInfo}（apps/vue-support-geo-starter/src/api/update.ts）一致。
 * Web 版把最新版本回填为当前版本，并置 {@code hasUpdate=false}。</p>
 *
 * @param currentVersion 当前版本号
 * @param latestVersion  最新版本号，Web 版与当前版本相同
 * @param hasUpdate      是否存在可用更新，Web 版恒为 false
 * @param downloadUrl    更新包下载地址，Web 版为空字符串
 * @param releaseNotes   更新说明，Web 版为空字符串
 *
 * @since 1.0.0
 * @author CH
 */
public record UpdateInfoVO(
        String currentVersion,
        String latestVersion,
        boolean hasUpdate,
        String downloadUrl,
        String releaseNotes
) {
}
