package com.chua.starter.video.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.video.live.service.LiveChannelService;
import com.chua.starter.video.pojo.VideoCatalogRefreshVO;
import com.chua.starter.video.pojo.VideoCatalogSyncVO;
import com.chua.starter.video.pojo.VideoConfigOverviewVO;
import com.chua.starter.video.pojo.VideoConfigSyncVO;
import com.chua.starter.video.setting.VideoConfigSnapshot;
import com.chua.starter.video.setting.VideoConfigSyncService;
import com.chua.starter.video.setting.VideoSettingService;
import com.chua.starter.video.service.VideoCatalogSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 视频配置接口。
 *
 * <p>视频/直播配置存储于配置数据库（{@code sys_setting}，group=video），由
 * {@code /v2/setting} 管理端维护；本控制器提供当前生效配置的读取与热加载。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@RestController
@RequestMapping("/video/api/config")
@Tag(name = "Video Config", description = "Video configuration read and reload")
@RequiredArgsConstructor
public class VideoConfigController {

    /**
     * 视频配置数据库服务。
     */
    private final VideoSettingService videoSettingService;

    /**
     * 直播频道目录（直播关闭时为空）。
     */
    private final LiveChannelService liveChannelService;

    /**
     * 配置同步服务。
     */
    private final VideoConfigSyncService videoConfigSyncService;

    /**
     * 目录同步服务（本地索引未装配时为空）。
     */
    private final VideoCatalogSyncService catalogSyncService;

    /**
     * 手动触发配置同步（拉取远程快照 + 热加载）。
     *
     * @return 同步结果摘要
     */
    @Operation(summary = "Sync video config (pull remote snapshot + reload)")
    @PostMapping("/sync")
    public ReturnResult<VideoConfigSyncVO> sync() {
        return ReturnResult.ok(videoConfigSyncService.sync());
    }

    /**
     * 手动触发目录同步（资源站最新目录 → 本地索引）。
     *
     * @return 同步结果摘要
     */
    @Operation(summary = "Sync video catalog into local index")
    @PostMapping("/catalog/sync")
    public ReturnResult<VideoCatalogSyncVO> syncCatalog() {
        if (catalogSyncService == null) {
            return ReturnResult.error("本地索引不可用（未引入数据库或 MyBatis-Plus）");
        }
        return ReturnResult.ok(catalogSyncService.sync());
    }

    /**
     * 手动触发连载详情刷新（集数与网盘地址）。
     *
     * @return 刷新结果摘要
     */
    @Operation(summary = "Refresh series detail snapshots")
    @PostMapping("/catalog/detail/refresh")
    public ReturnResult<VideoCatalogRefreshVO> refreshCatalogDetails() {
        if (catalogSyncService == null) {
            return ReturnResult.error("本地索引不可用（未引入数据库或 MyBatis-Plus）");
        }
        return ReturnResult.ok(catalogSyncService.refreshDetails());
    }

    /**
     * 当前生效配置概览。
     *
     * @return 配置概览
     */
    @Operation(summary = "Get effective video config")
    @GetMapping
    public ReturnResult<VideoConfigOverviewVO> current() {
        return ReturnResult.ok(new VideoConfigOverviewVO(
                videoSettingService.available() ? "db" : "json",
                videoSettingService.resolve(VideoSettingService.NAME_CATALOG_URL, null),
                videoSettingService.resolve(VideoSettingService.NAME_DEFAULT_KEYWORD, null),
                videoSettingService.resolveMap(VideoSettingService.NAME_BROWSE_KEYWORDS, Map.of()),
                liveChannelService == null ? 0 : liveChannelService.channels(null, null).size()));
    }

    /**
     * 导出视频配置快照（标量 + 整段直播目录），用于备份或跨环境迁移。
     *
     * @return 配置快照
     */
    @Operation(summary = "Export video config snapshot")
    @GetMapping("/export")
    public ReturnResult<VideoConfigSnapshot> exportConfig() {
        return ReturnResult.ok(videoSettingService.exportConfig());
    }

    /**
     * 导入视频配置快照并热加载。
     *
     * @param snapshot  配置快照
     * @param overwrite 是否覆盖已存在配置项，默认 true
     * @return 是否成功
     */
    @Operation(summary = "Import video config snapshot")
    @PostMapping("/import")
    public ReturnResult<Boolean> importConfig(@RequestBody VideoConfigSnapshot snapshot,
                                              @RequestParam(defaultValue = "true") boolean overwrite) {
        if (!videoSettingService.available()) {
            return ReturnResult.error("配置数据库不可用，无法导入");
        }
        boolean success = videoSettingService.importConfig(snapshot, overwrite);
        if (success && liveChannelService != null) {
            liveChannelService.reload();
        }
        return ReturnResult.ok(success);
    }

    /**
     * 热加载配置（配置数据库变更后调用）。
     *
     * @return 是否成功
     */
    @Operation(summary = "Reload video config from database")
    @PostMapping("/reload")
    public ReturnResult<Boolean> reload() {
        videoSettingService.reload();
        if (liveChannelService != null) {
            liveChannelService.reload();
        }
        return ReturnResult.ok(true);
    }
}
