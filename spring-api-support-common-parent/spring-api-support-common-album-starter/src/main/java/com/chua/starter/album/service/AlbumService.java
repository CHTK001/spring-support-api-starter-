package com.chua.starter.album.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.lang.json.Json5;
import com.chua.starter.album.dto.AlbumDTO;
import com.chua.starter.album.dto.AlbumDateGroupDTO;
import com.chua.starter.album.dto.AlbumPhotoAddRequest;
import com.chua.starter.album.dto.AlbumPhotoDTO;
import com.chua.starter.album.dto.AlbumPhotoItem;
import com.chua.starter.album.dto.AlbumPhotoTagRequest;
import com.chua.starter.album.dto.AlbumSaveRequest;
import com.chua.starter.album.mapper.SysAlbumMapper;
import com.chua.starter.album.mapper.SysAlbumPhotoMapper;
import com.chua.starter.album.model.SysAlbum;
import com.chua.starter.album.model.SysAlbumPhoto;
import com.chua.starter.album.support.ai.AlbumAiTagCapability;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 相册业务服务。
 *
 * <p>只持有相册/照片元数据与业务规则（按 owner 隔离、按日期分组、标签与 AI 标注状态），
 * 文件本体由宿主 /v2/file/upload（filesystem FileStorage）承载，本服务只存
 * fileKey/fileUrl 引用。AI 标注经 {@link AlbumAiTagCapability} 消费 utils 的
 * {@code ChatClient} 契约，未装配时降级（标注不可用，不影响其它功能）。</p>
 *
 * @since 4.0.0.52
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlbumService {

    private static final String AI_STATUS_NONE = "NONE";
    private static final String AI_STATUS_PENDING = "PENDING";
    private static final String AI_STATUS_DONE = "DONE";
    private static final String AI_STATUS_FAILED = "FAILED";

    private final SysAlbumMapper albumMapper;
    private final SysAlbumPhotoMapper photoMapper;
    private final AlbumAiTagCapability aiTagCapability;

    // ------------------------------------------------------------ 相册

    /**
     * 相册列表（本人）。
     *
     * @param owner 归属用户ID
     * @return 相册视图（含照片数，按创建时间倒序）
     */
    public List<AlbumDTO> listAlbums(Long owner) {
        List<SysAlbum> albums = albumMapper.selectList(Wrappers.<SysAlbum>lambdaQuery()
                .eq(SysAlbum::getOwner, owner)
                .orderByDesc(SysAlbum::getCreateTime));
        Map<Long, Long> counts = photoCountByAlbum(owner);
        return albums.stream().map(a -> {
            Integer count = counts.containsKey(a.getId()) ? counts.get(a.getId()).intValue() : 0;
            return toAlbumDTO(a, count);
        }).toList();
    }

    /**
     * 新建相册（同 owner 下名称判重）。
     *
     * @param owner   归属用户ID
     * @param request 相册入参
     * @return 新相册ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createAlbum(Long owner, AlbumSaveRequest request) {
        String name = requireName(request);
        ensureNameUnique(owner, name, null);
        SysAlbum album = new SysAlbum();
        album.setOwner(owner);
        album.setAlbumName(name);
        album.setCoverKey(request.coverKey());
        album.setCoverUrl(request.coverUrl());
        album.setRemark(request.remark());
        album.setStatus(1);
        album.setCreateTime(LocalDateTime.now());
        album.setUpdateTime(LocalDateTime.now());
        albumMapper.insert(album);
        return album.getId();
    }

    /**
     * 更新相册（本人 + 名称判重）。
     *
     * @param owner   归属用户ID
     * @param request 相册入参（id 必填）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateAlbum(Long owner, AlbumSaveRequest request) {
        if (request.id() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少相册ID");
        }
        SysAlbum album = requireAlbum(owner, request.id());
        String name = requireName(request);
        ensureNameUnique(owner, name, album.getId());
        album.setAlbumName(name);
        album.setCoverKey(request.coverKey());
        album.setCoverUrl(request.coverUrl());
        album.setRemark(request.remark());
        album.setUpdateTime(LocalDateTime.now());
        albumMapper.updateById(album);
    }

    /**
     * 删除相册：删除相册行与其照片元数据行。
     * 文件本体留在宿主存储（由文件管理侧统一清理），不在本模块删除。
     *
     * @param owner   归属用户ID
     * @param albumId 相册ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAlbum(Long owner, Long albumId) {
        requireAlbum(owner, albumId);
        photoMapper.delete(Wrappers.<SysAlbumPhoto>lambdaQuery().eq(SysAlbumPhoto::getAlbumId, albumId));
        albumMapper.deleteById(albumId);
    }

    // ------------------------------------------------------------ 照片

    /**
     * 照片列表（本人），支持按日期与标签关键字过滤。
     *
     * @param owner   归属用户ID
     * @param albumId 相册ID
     * @param date    按拍摄日期过滤（可空）
     * @param tag     标签关键字过滤（命中手动标签或 AI 标签，可空）
     * @return 照片视图，按 拍摄/上传 时间倒序
     */
    public List<AlbumPhotoDTO> listPhotos(Long owner, Long albumId, LocalDate date, String tag) {
        requireAlbum(owner, albumId);
        List<SysAlbumPhoto> rows = photoMapper.selectList(Wrappers.<SysAlbumPhoto>lambdaQuery()
                .eq(SysAlbumPhoto::getAlbumId, albumId)
                .orderByDesc(SysAlbumPhoto::getShootTime)
                .orderByDesc(SysAlbumPhoto::getUploadTime));
        List<AlbumPhotoDTO> photos = rows.stream().map(this::toPhotoDTO).toList();
        if (date != null) {
            photos = photos.stream().filter(p -> dateOf(p).equals(date)).toList();
        }
        if (tag != null && !tag.isBlank()) {
            String keyword = tag.trim();
            photos = photos.stream().filter(p -> matchesTag(p, keyword)).toList();
        }
        return photos;
    }

    /**
     * 按日期分组（本人）。优先按拍摄日期，缺失按上传日期。
     *
     * @param owner   归属用户ID
     * @param albumId 相册ID
     * @return 日期分组（日期倒序、组内时间倒序）
     */
    public List<AlbumDateGroupDTO> groupByDate(Long owner, Long albumId) {
        requireAlbum(owner, albumId);
        List<SysAlbumPhoto> rows = photoMapper.selectList(Wrappers.<SysAlbumPhoto>lambdaQuery()
                .eq(SysAlbumPhoto::getAlbumId, albumId)
                .orderByDesc(SysAlbumPhoto::getShootTime)
                .orderByDesc(SysAlbumPhoto::getUploadTime));
        Map<LocalDate, List<AlbumPhotoDTO>> grouped = new LinkedHashMap<>();
        for (SysAlbumPhoto row : rows) {
            AlbumPhotoDTO dto = toPhotoDTO(row);
            grouped.computeIfAbsent(dateOf(dto), k -> new ArrayList<>()).add(dto);
        }
        return grouped.entrySet().stream()
                .map(e -> new AlbumDateGroupDTO(e.getKey(), List.copyOf(e.getValue())))
                .toList();
    }

    /**
     * 批量登记照片元数据（本人）。同一相册同一 fileKey 重复登记幂等跳过。
     *
     * @param owner   归属用户ID
     * @param request 入参（albumId + 照片列表）
     */
    @Transactional(rollbackFor = Exception.class)
    public void addPhotos(Long owner, AlbumPhotoAddRequest request) {
        Long albumId = request.albumId();
        if (albumId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少相册ID");
        }
        requireAlbum(owner, albumId);
        List<AlbumPhotoItem> items = request.photos();
        if (items.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未选择照片");
        }
        LocalDateTime now = LocalDateTime.now();
        int added = 0;
        for (AlbumPhotoItem item : items) {
            if (item.fileKey() == null || item.fileKey().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "照片 fileKey 不能为空");
            }
            SysAlbumPhoto row = new SysAlbumPhoto();
            row.setAlbumId(albumId);
            row.setOwner(owner);
            row.setFileKey(item.fileKey());
            row.setFileUrl(item.fileUrl());
            row.setShootTime(item.shootTime());
            row.setUploadTime(now);
            row.setAiStatus(AI_STATUS_NONE);
            row.setCreateTime(now);
            try {
                photoMapper.insert(row);
                added++;
            } catch (DuplicateKeyException e) {
                // (album_id, file_key) 唯一键：重复上传幂等跳过
                if (log.isDebugEnabled()) {
                    log.debug("[album] 重复照片已跳过: albumId={}, fileKey={}", albumId, item.fileKey());
                }
            }
        }
        if (added == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "所选照片均已存在");
        }
    }

    /**
     * 删除照片元数据行（本人）。文件本体留在宿主存储。
     *
     * @param owner   归属用户ID
     * @param photoId 照片ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deletePhoto(Long owner, Long photoId) {
        SysAlbumPhoto photo = requirePhoto(owner, photoId);
        photoMapper.deleteById(photo.getId());
    }

    /**
     * 覆盖式写入手动标签（本人）。
     *
     * @param owner   归属用户ID
     * @param photoId 照片ID
     * @param request 标签列表
     */
    @Transactional(rollbackFor = Exception.class)
    public void setManualTags(Long owner, Long photoId, AlbumPhotoTagRequest request) {
        SysAlbumPhoto photo = requirePhoto(owner, photoId);
        photo.setTags(toJson(request == null ? List.of() : request.tags()));
        photoMapper.updateById(photo);
    }

    /**
     * AI 标注单张照片（本人，同步触发）：置 PENDING → 调用标注门面 → 回填 / 置失败。
     *
     * @param owner   归属用户ID
     * @param photoId 照片ID
     * @return 更新后的照片视图
     */
    @Transactional(rollbackFor = Exception.class)
    public AlbumPhotoDTO aiTagPhoto(Long owner, Long photoId) {
        SysAlbumPhoto photo = requirePhoto(owner, photoId);
        if (!aiTagCapability.available()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI 标注未启用（未装配可用的 AI 客户端）");
        }
        if (photo.getFileUrl() == null || photo.getFileUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "照片缺少可访问地址，无法标注");
        }
        photo.setAiStatus(AI_STATUS_PENDING);
        photoMapper.updateById(photo);
        try {
            List<String> tags = aiTagCapability.tag(photo.getFileUrl());
            photo.setAiTags(toJson(tags));
            photo.setAiModel(aiTagCapability.model());
            photo.setAiStatus(AI_STATUS_DONE);
            photoMapper.updateById(photo);
            return toPhotoDTO(photo);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            photo.setAiStatus(AI_STATUS_FAILED);
            photoMapper.updateById(photo);
            log.warn("[album] AI 标注失败已置 FAILED, photoId={}: {}", photoId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI 标注失败：" + e.getMessage());
        }
    }

    // ------------------------------------------------------------ 内部

    private String requireName(AlbumSaveRequest request) {
        if (request == null || request.albumName() == null || request.albumName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "相册名称不能为空");
        }
        return request.albumName().trim();
    }

    private void ensureNameUnique(Long owner, String name, Long excludeId) {
        SysAlbum exists = albumMapper.selectOne(Wrappers.<SysAlbum>lambdaQuery()
                .eq(SysAlbum::getOwner, owner)
                .eq(SysAlbum::getAlbumName, name)
                .last("LIMIT 1"));
        if (exists != null && (excludeId == null || !exists.getId().equals(excludeId))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "同名相册已存在");
        }
    }

    private SysAlbum requireAlbum(Long owner, Long albumId) {
        if (albumId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少相册ID");
        }
        SysAlbum album = albumMapper.selectById(albumId);
        if (album == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "相册不存在");
        }
        if (!owner.equals(album.getOwner())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问他人的相册");
        }
        return album;
    }

    private SysAlbumPhoto requirePhoto(Long owner, Long photoId) {
        if (photoId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少照片ID");
        }
        SysAlbumPhoto photo = photoMapper.selectById(photoId);
        if (photo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "照片不存在");
        }
        if (!owner.equals(photo.getOwner())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问他人的照片");
        }
        return photo;
    }

    private Map<Long, Long> photoCountByAlbum(Long owner) {
        List<SysAlbumPhoto> rows = photoMapper.selectList(Wrappers.<SysAlbumPhoto>lambdaQuery()
                .select(SysAlbumPhoto::getAlbumId)
                .eq(SysAlbumPhoto::getOwner, owner));
        Map<Long, Long> counts = new LinkedHashMap<>();
        for (SysAlbumPhoto row : rows) {
            counts.merge(row.getAlbumId(), 1L, Long::sum);
        }
        return counts;
    }

    private LocalDate dateOf(AlbumPhotoDTO dto) {
        LocalDateTime time = dto.shootTime() != null ? dto.shootTime() : dto.uploadTime();
        return time == null ? null : time.toLocalDate();
    }

    private boolean matchesTag(AlbumPhotoDTO photo, String keyword) {
        return (photo.tags() != null && photo.tags().stream().anyMatch(t -> t != null && t.contains(keyword)))
                || (photo.aiTags() != null && photo.aiTags().stream().anyMatch(t -> t != null && t.contains(keyword)));
    }

    private AlbumDTO toAlbumDTO(SysAlbum album, Integer photoCount) {
        return new AlbumDTO(album.getId(), album.getAlbumName(), album.getCoverKey(), album.getCoverUrl(),
                album.getRemark(), album.getStatus(), album.getCreateTime(), photoCount);
    }

    private AlbumPhotoDTO toPhotoDTO(SysAlbumPhoto p) {
        return new AlbumPhotoDTO(p.getId(), p.getAlbumId(), p.getFileKey(), p.getFileUrl(),
                p.getShootTime(), p.getUploadTime(),
                fromJson(p.getTags()), fromJson(p.getAiTags()),
                p.getAiStatus(), p.getAiModel(), p.getCreateTime());
    }

    private List<String> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> values = Json5.fromJsonList(json, String.class);
            return values == null ? List.of() : List.copyOf(values);
        } catch (Exception e) {
            return List.of();
        }
    }

    private String toJson(List<String> tags) {
        List<String> clean = tags == null ? List.of()
                : tags.stream().filter(t -> t != null && !t.isBlank()).map(String::trim).toList();
        return clean.isEmpty() ? null : Json5.toJson(clean);
    }
}
