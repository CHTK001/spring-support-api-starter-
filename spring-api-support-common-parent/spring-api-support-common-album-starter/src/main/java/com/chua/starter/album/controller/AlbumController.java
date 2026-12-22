package com.chua.starter.album.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.album.dto.AlbumDTO;
import com.chua.starter.album.dto.AlbumDateGroupDTO;
import com.chua.starter.album.dto.AlbumPhotoAddRequest;
import com.chua.starter.album.dto.AlbumPhotoDTO;
import com.chua.starter.album.dto.AlbumPhotoTagRequest;
import com.chua.starter.album.dto.AlbumSaveRequest;
import com.chua.starter.album.service.AlbumService;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * 相册控制器（用户端，owner 隔离）。
 *
 * <p>本人数据：所有端点按 {@code userId} 校验「本人或管理员」。存储只做元数据，
 * 文件本体由宿主 /v2/file/upload 承载；AI 标注端点经
 * {@code AlbumAiTagCapability}（utils 的 ChatClient 契约）触发，未启用时明确降级。</p>
 *
 * @since 4.0.0.52
 */
@RestController
@RequestMapping("/album")
@Tag(name = "Album", description = "相册：相册/照片元数据、按日期分组、标签与 AI 标注")
@RequiredArgsConstructor
public class AlbumController {

    private static final String ERROR_LOGIN_REQUIRED = "请先登录";
    private static final String ERROR_OTHER_USER_FORBIDDEN = "无权访问他人的相册数据";

    private final AlbumService albumService;
    private final ObjectProvider<AuthService> authServiceProvider;

    /** 相册列表（本人）。 */
    @Operation(summary = "相册列表")
    @GetMapping("/list/{userId}")
    public ReturnResult<List<AlbumDTO>> listAlbums(@PathVariable Long userId) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(albumService.listAlbums(userId));
    }

    /** 新建相册。 */
    @Operation(summary = "新建相册")
    @PostMapping("/{userId}")
    public ReturnResult<Long> createAlbum(@PathVariable Long userId, @RequestBody AlbumSaveRequest request) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(albumService.createAlbum(userId, request));
    }

    /** 更新相册。 */
    @Operation(summary = "更新相册")
    @PutMapping("/{userId}")
    public ReturnResult<Void> updateAlbum(@PathVariable Long userId, @RequestBody AlbumSaveRequest request) {
        requireSelfOrAdmin(userId);
        albumService.updateAlbum(userId, request);
        return ReturnResult.ok(null);
    }

    /** 删除相册（含照片元数据，文件本体留在存储）。 */
    @Operation(summary = "删除相册")
    @DeleteMapping("/{userId}/{albumId}")
    public ReturnResult<Void> deleteAlbum(@PathVariable Long userId, @PathVariable Long albumId) {
        requireSelfOrAdmin(userId);
        albumService.deleteAlbum(userId, albumId);
        return ReturnResult.ok(null);
    }

    /** 照片列表（本人），支持按日期与标签过滤。 */
    @Operation(summary = "照片列表（按日期/标签过滤）")
    @GetMapping("/{userId}/{albumId}/photos")
    public ReturnResult<List<AlbumPhotoDTO>> listPhotos(
            @PathVariable Long userId,
            @PathVariable Long albumId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String tag) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(albumService.listPhotos(userId, albumId, date, tag));
    }

    /** 按日期分组（本人）。 */
    @Operation(summary = "按日期分组")
    @GetMapping("/{userId}/{albumId}/by-date")
    public ReturnResult<List<AlbumDateGroupDTO>> groupByDate(
            @PathVariable Long userId, @PathVariable Long albumId) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(albumService.groupByDate(userId, albumId));
    }

    /** 批量登记照片元数据（本人）。 */
    @Operation(summary = "批量登记照片元数据")
    @PostMapping("/{userId}/{albumId}/photos")
    public ReturnResult<Void> addPhotos(@PathVariable Long userId, @RequestBody AlbumPhotoAddRequest request) {
        requireSelfOrAdmin(userId);
        albumService.addPhotos(userId, request);
        return ReturnResult.ok(null);
    }

    /** 删除照片元数据行（本人）。 */
    @Operation(summary = "删除照片")
    @DeleteMapping("/{userId}/photo/{photoId}")
    public ReturnResult<Void> deletePhoto(@PathVariable Long userId, @PathVariable Long photoId) {
        requireSelfOrAdmin(userId);
        albumService.deletePhoto(userId, photoId);
        return ReturnResult.ok(null);
    }

    /** 覆盖式写入手动标签（本人）。 */
    @Operation(summary = "写入手动标签")
    @PutMapping("/{userId}/photo/{photoId}/tags")
    public ReturnResult<Void> setManualTags(@PathVariable Long userId,
                                            @PathVariable Long photoId,
                                            @RequestBody AlbumPhotoTagRequest request) {
        requireSelfOrAdmin(userId);
        albumService.setManualTags(userId, photoId, request);
        return ReturnResult.ok(null);
    }

    /** AI 标注单张照片（本人，同步触发）。 */
    @Operation(summary = "AI 标注单张照片")
    @PostMapping("/{userId}/photo/{photoId}/ai-tag")
    public ReturnResult<AlbumPhotoDTO> aiTagPhoto(@PathVariable Long userId, @PathVariable Long photoId) {
        requireSelfOrAdmin(userId);
        return ReturnResult.ok(albumService.aiTagPhoto(userId, photoId));
    }

    private CurrentUser currentUser() {
        AuthService authService = authServiceProvider.getIfAvailable();
        return authService == null ? null : authService.getCurrentUser();
    }

    private CurrentUser requireLogin() {
        CurrentUser user = currentUser();
        if (user == null || user.getUserId() == null || user.getUserId().isBlank() || "0".equals(user.getUserId())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ERROR_LOGIN_REQUIRED);
        }
        return user;
    }

    private void requireSelfOrAdmin(Long userId) {
        CurrentUser user = requireLogin();
        if (isAdmin(user) || String.valueOf(userId).equals(user.getUserId())) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, ERROR_OTHER_USER_FORBIDDEN);
    }

    private static boolean isAdmin(CurrentUser user) {
        return user.hasRole(new String[]{PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN});
    }
}
