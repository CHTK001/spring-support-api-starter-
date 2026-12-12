package com.chua.starter.software.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.starter.common.support.software.SoftwareLogo;
import com.chua.starter.common.support.software.SoftwareProviderConfig;
import com.chua.starter.common.support.software.SoftwareVersionInfo;
import com.chua.starter.software.dto.SoftwareOption;
import com.chua.starter.software.entity.SwDirectory;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.entity.SwProvider;
import com.chua.starter.software.entity.SwSoftware;
import com.chua.starter.software.entity.SwVersion;
import com.chua.starter.software.event.SoftwareEventService;
import com.chua.starter.software.http.SoftwareHttpClient;
import com.chua.starter.software.mapper.SwSoftwareMapper;
import com.chua.starter.software.mapper.SwVersionMapper;
import com.chua.starter.software.provider.SoftwareProviderResolver;
import com.chua.starter.software.service.SoftwareDirectoryService;
import com.chua.starter.software.service.SoftwareDownloadService;
import com.chua.starter.software.service.SoftwareJobService;
import com.chua.starter.software.service.SoftwareProviderService;
import com.chua.starter.software.support.VersionComparator;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SoftwareCatalogService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareCatalogService.class);
    private final SwSoftwareMapper softwareMapper;
    private final SwVersionMapper versionMapper;
    private final SoftwareProviderService providerService;
    private final SoftwareProviderResolver providerResolver;
    private final SoftwareDirectoryService directoryService;
    private final SoftwareDownloadService downloadService;
    private final SoftwareJobService jobService;
    private final SoftwareEventService eventService;
    private final SoftwareHttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SoftwareCatalogService(SwSoftwareMapper softwareMapper, SwVersionMapper versionMapper, SoftwareProviderService providerService, SoftwareProviderResolver providerResolver, SoftwareDirectoryService directoryService, SoftwareDownloadService downloadService, SoftwareJobService jobService, SoftwareEventService eventService, SoftwareHttpClient httpClient) {
        this.softwareMapper = softwareMapper;
        this.versionMapper = versionMapper;
        this.providerService = providerService;
        this.providerResolver = providerResolver;
        this.directoryService = directoryService;
        this.downloadService = downloadService;
        this.jobService = jobService;
        this.eventService = eventService;
        this.httpClient = httpClient;
    }

    public Page<SwSoftware> pageSoftware(int pageNum, int pageSize, String keyword, String platform, String architecture, String tag, Integer status) {
        Page<SwSoftware> page = (Page)this.softwareMapper.selectPage((IPage)new Page((long)pageNum, (long)pageSize), ((((((Wrappers.<SwSoftware>lambdaQuery().and(keyword != null && !keyword.isBlank(), wrapper -> ((wrapper.like(SwSoftware::getName, (Object)keyword)).or()).like(SwSoftware::getDisplayName, (Object)keyword))).eq(platform != null && !platform.isBlank(), SwSoftware::getPlatform, (Object)platform)).eq(architecture != null && !architecture.isBlank(), SwSoftware::getArchitecture, (Object)architecture)).like(tag != null && !tag.isBlank(), SwSoftware::getTags, (Object)("\"" + tag + "\""))).eq(status != null, SwSoftware::getStatus, (Object)status)).orderByAsc(SwSoftware::getName)).orderByAsc(SwSoftware::getPlatform));
        this.fillLatestDownloaded(page.getRecords());
        return page;
    }

    /**
     * 填充版本数与「最新版本是否已下载」：卡片据此显示「版本数 / 可升级 / 已备份」。
     *
     * <p>单条 SQL 取本页软件的全部版本键与下载标记、文件路径，内存里聚合版本数并逐行判定：
     * 版本数 = 该软件在 `sw_version` 里的行数（不是下载文件数）；已备份 = 最新版本已下载
     * 且落盘文件仍存在（文件被删/路径失效时纠正为可升级，避免假阳性）。</p>
     *
     * @param records 当前页软件
     */
    private void fillLatestDownloaded(List<SwSoftware> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<Long> ids = new ArrayList<>();
        for (SwSoftware row : records) {
            if (row.getId() != null) {
                ids.add(row.getId());
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        List<SwVersion> versions = this.versionMapper.selectList(Wrappers.<SwVersion>lambdaQuery()
                .select(SwVersion::getSoftwareId, SwVersion::getVersion, SwVersion::getDownloaded, SwVersion::getFilePath)
                .in(SwVersion::getSoftwareId, ids));
        Map<Long, Integer> versionCounts = new HashMap<>();
        Map<String, SwVersion> byKey = new HashMap<>();
        for (SwVersion version : versions) {
            versionCounts.merge(version.getSoftwareId(), 1, Integer::sum);
            byKey.put(version.getSoftwareId() + ":" + version.getVersion(), version);
        }
        for (SwSoftware row : records) {
            row.setFileCount(versionCounts.getOrDefault(row.getId(), 0));
            String latest = row.getLatestVersion();
            boolean downloaded = false;
            if (latest != null && !latest.isBlank()) {
                SwVersion matched = byKey.get(row.getId() + ":" + latest);
                downloaded = matched != null && matched.getDownloaded() != null && matched.getDownloaded() == 1
                        && matched.getFilePath() != null && !matched.getFilePath().isBlank()
                        && Files.isRegularFile(Path.of(matched.getFilePath()));
            }
            row.setLatestDownloaded(downloaded);
        }
    }

    public SwSoftware getSoftware(Long id) {
        SwSoftware software = (SwSoftware)this.softwareMapper.selectById(id);
        if (software == null) {
            throw new IllegalArgumentException("\u8f6f\u4ef6\u4e0d\u5b58\u5728: " + id);
        }
        return software;
    }

    @Transactional(rollbackFor={Exception.class})
    public SwSoftware updateSoftware(Long id, SwSoftware form) {
        SwSoftware software = this.getSoftware(id);
        if (form.getDisplayName() != null) {
            software.setDisplayName(form.getDisplayName().isBlank() ? software.getName() : form.getDisplayName().trim());
        }
        if (form.getTags() != null) {
            software.setTags(this.normalizeTags(form.getTags()));
        }
        if (form.getNote() != null) {
            software.setNote(form.getNote());
        }
        if (form.getStatus() != null) {
            software.setStatus(form.getStatus());
        }
        this.softwareMapper.updateById(software);
        this.eventService.publishCatalog("software-update");
        return software;
    }

    @Transactional(rollbackFor={Exception.class})
    public boolean deleteSoftware(Long id) {
        SwSoftware software = this.getSoftware(id);
        this.versionMapper.delete(Wrappers.<SwVersion>lambdaQuery().eq(SwVersion::getSoftwareId, (Object)id));
        this.softwareMapper.deleteById(id);
        this.eventService.publishCatalog("software-delete:" + software.getName());
        return true;
    }

    public List<SwVersion> listVersions(Long softwareId) {
        this.getSoftware(softwareId);
        List<SwVersion> versions = this.versionMapper.selectList(Wrappers.<SwVersion>lambdaQuery().eq(SwVersion::getSoftwareId, (Object)softwareId));
        versions.sort((left, right) -> VersionComparator.INSTANCE.compare(right.getVersion(), left.getVersion()));
        return versions;
    }

    public Page<SwVersion> pageVersions(int pageNum, int pageSize, String keyword, String platform, String architecture, Integer downloaded, Long softwareId) {
        boolean hasPlatform = platform != null && !platform.isBlank();
        boolean hasArchitecture = architecture != null && !architecture.isBlank();
        String platformSql = hasPlatform ? "select id from sw_software where platform = '" + platform.replace("'", "") + "'" : "";
        String architectureSql = hasArchitecture ? "select id from sw_software where architecture = '" + architecture.replace("'", "") + "'" : "";
        Page page = (Page)this.versionMapper.selectPage((IPage)new Page((long)pageNum, (long)pageSize), (((((Wrappers.<SwVersion>lambdaQuery().eq(softwareId != null, SwVersion::getSoftwareId, (Object)softwareId)).and(keyword != null && !keyword.isBlank(), wrapper -> ((((wrapper.like(SwVersion::getVersion, (Object)keyword)).or()).like(SwVersion::getFileName, (Object)keyword)).or()).like(SwVersion::getSource, (Object)keyword))).eq(downloaded != null, SwVersion::getDownloaded, (Object)downloaded)).inSql(hasPlatform, SwVersion::getSoftwareId, platformSql)).inSql(hasArchitecture, SwVersion::getSoftwareId, architectureSql)).orderByDesc(SwVersion::getId));
        this.fillSoftwareInfo(page.getRecords());
        return page;
    }

    private void fillSoftwareInfo(List<SwVersion> versions) {
        if (versions == null || versions.isEmpty()) {
            return;
        }
        List<Long> softwareIds = versions.stream().map(SwVersion::getSoftwareId).filter(Objects::nonNull).distinct().toList();
        if (softwareIds.isEmpty()) {
            return;
        }
        LinkedHashMap<Long, SwSoftware> softwareMap = new LinkedHashMap<Long, SwSoftware>();
        for (SwSoftware software : this.softwareMapper.selectBatchIds(softwareIds)) {
            softwareMap.put(software.getId(), software);
        }
        for (SwVersion version : versions) {
            SwSoftware software = (SwSoftware)softwareMap.get(version.getSoftwareId());
            if (software == null) {
                continue;
            }
            String name = software.getDisplayName() == null || software.getDisplayName().isBlank() ? software.getName() : software.getDisplayName();
            version.setSoftwareName(name);
            version.setPlatform(software.getPlatform());
            version.setArchitecture(software.getArchitecture());
        }
    }

    public List<String> listPlatforms() {
        return this.distinctColumn(SwSoftware::getPlatform);
    }

    public List<String> listArchitectures() {
        return this.distinctColumn(SwSoftware::getArchitecture);
    }

    private List<String> distinctColumn(SFunction<SwSoftware, String> column) {
        LinkedHashMap<String, Boolean> values = new LinkedHashMap<String, Boolean>();
        for (SwSoftware software : this.softwareMapper.selectList(Wrappers.<SwSoftware>lambdaQuery().select(column))) {
            String value = column.apply(software);
            if (value == null || value.isBlank()) {
                continue;
            }
            values.putIfAbsent(value.trim(), Boolean.TRUE);
        }
        ArrayList<String> result = new ArrayList<String>(values.keySet());
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    public SwJob checkAllAsync(boolean download, Long directoryId) {
        List<SwProvider> providers = this.providerService.listEnabled();
        return this.jobService.submit("check", "\u68c0\u67e5\u5168\u90e8\u63d0\u4f9b\u5546\uff08" + providers.size() + " \u4e2a\uff09", "{\"providerId\":null,\"download\":" + download + "}", ctx -> {
            ctx.setTotal(providers.size());
            CheckSummary summary = new CheckSummary();
            for (SwProvider provider : providers) {
                ctx.checkCancelled();
                ctx.step("\u68c0\u67e5\uff1a" + provider.getName());
                try {
                    CheckResult result = this.checkOne(provider);
                    summary.merge(result);
                }
                catch (Exception e) {
                    ++summary.failed;
                    log.debug("[software-check] \u63d0\u4f9b\u5546 {} \u68c0\u67e5\u5931\u8d25: {}", (Object)provider.getName(), (Object)e.getMessage());
                    ctx.note("\u68c0\u67e5\u5931\u8d25\uff1a" + provider.getName() + " - " + e.getMessage());
                }
            }
            if (download) {
                summary.downloaded = this.downloadPending(ctx, providers, directoryId);
            }
            ctx.result(summary.toJson());
            this.eventService.publishCatalog("check-all");
        });
    }

    public SwJob checkProviderAsync(Long providerId, boolean download, Long directoryId) {
        SwProvider provider = this.providerService.get(providerId);
        if (provider == null) {
            throw new IllegalArgumentException("\u63d0\u4f9b\u5546\u4e0d\u5b58\u5728: " + providerId);
        }
        return this.jobService.submit("check", "\u68c0\u67e5\u63d0\u4f9b\u5546\uff1a" + provider.getName(), "{\"providerId\":" + providerId + ",\"download\":" + download + "}", ctx -> {
            ctx.setTotal(1L);
            CheckResult result = this.checkOne(provider);
            ctx.step("\u68c0\u67e5\u5b8c\u6210\uff1a" + provider.getName());
            CheckSummary summary = new CheckSummary();
            summary.merge(result);
            if (download) {
                summary.downloaded = this.downloadPending(ctx, List.of(provider), directoryId);
            }
            ctx.result(summary.toJson());
            this.eventService.publishCatalog("check-provider:" + provider.getName());
        });
    }

    public SwJob checkSoftwareAsync(Long softwareId, boolean download, Long directoryId) {
        SwSoftware software = this.getSoftware(softwareId);
        SwProvider provider = this.providerService.match(software.getName());
        if (provider == null) {
            throw new IllegalArgumentException("\u672a\u627e\u5230\u5339\u914d\u7684\u63d0\u4f9b\u5546: " + software.getName());
        }
        return this.jobService.submit("check", "\u68c0\u67e5\u8f6f\u4ef6\uff1a" + software.getName(), "{\"softwareId\":" + softwareId + ",\"providerId\":" + provider.getId() + "}", ctx -> {
            ctx.setTotal(1L);
            CheckResult result = this.checkOne(provider);
            ctx.step("\u68c0\u67e5\u5b8c\u6210\uff1a" + software.getName());
            CheckSummary summary = new CheckSummary();
            summary.merge(result);
            if (download) {
                summary.downloaded = this.downloadPending(ctx, List.of(provider), directoryId);
            }
            ctx.result(summary.toJson());
            this.eventService.publishCatalog("check-software:" + software.getName());
        });
    }

    @Transactional(rollbackFor={Exception.class})
    public CheckResult checkOne(SwProvider provider) {
        SoftwareProviderConfig config = this.providerService.toConfig(provider);
        CheckResult result = new CheckResult();
        result.providerName = provider.getName();
        List<SoftwareVersionInfo> versions = this.providerResolver.listVersions(config, this.httpClient);
        result.found = versions.size();
        if (versions.isEmpty()) {
            return result;
        }
        SwSoftware software = this.findOrCreateSoftware(provider);
        for (SoftwareVersionInfo info : versions) {
            SwVersion exist = (SwVersion)this.versionMapper.selectOne(((Wrappers.<SwVersion>lambdaQuery().eq(SwVersion::getSoftwareId, (Object)software.getId())).eq(SwVersion::getVersion, (Object)info.version())).last("limit 1"));
            if (exist == null) {
                SwVersion row = new SwVersion();
                row.setSoftwareId(software.getId());
                row.setVersion(info.version());
                row.setTag(info.tag());
                row.setDownloadUrl(info.downloadUrl());
                row.setFileName(info.fileName());
                row.setSizeBytes(info.sizeBytes() <= 0L ? -1L : info.sizeBytes());
                row.setSha256(info.sha256());
                row.setPublishedAt(info.publishedAt());
                row.setPrerelease(info.prerelease());
                row.setDownloaded(0);
                row.setSource(info.source());
                this.versionMapper.insert(row);
                ++result.created;
                continue;
            }
            exist.setDownloadUrl(info.downloadUrl());
            if (exist.getSizeBytes() == null || exist.getSizeBytes() <= 0L) {
                exist.setSizeBytes(info.sizeBytes() <= 0L ? -1L : info.sizeBytes());
            }
            if (exist.getFileName() == null || exist.getFileName().isBlank()) {
                exist.setFileName(info.fileName());
            }
            if (exist.getTag() == null || exist.getTag().isBlank()) {
                exist.setTag(info.tag());
            }
            if (exist.getPublishedAt() == null || exist.getPublishedAt().isBlank()) {
                exist.setPublishedAt(info.publishedAt());
            }
            if (exist.getPrerelease() == null) {
                exist.setPrerelease(info.prerelease());
            }
            if (exist.getSource() == null || exist.getSource().isBlank()) {
                exist.setSource(info.source());
            }
            this.versionMapper.updateById(exist);
            ++result.updated;
        }
        if (provider.getLogoUrl() == null || provider.getLogoUrl().isBlank()) {
            Optional<String> logo = this.providerResolver.resolveLogo(config, this.httpClient).map(SoftwareLogo::url);
            logo.ifPresent(url -> this.providerService.saveLogo(provider.getId(), (String)url));
        }
        this.refreshSoftwareLatest(software.getId());
        return result;
    }

    /**
     * 下载某软件的最新版本（文件不存在时由后端按直链抓取）。
     *
     * @param softwareId  软件主键
     * @param directoryId 目标目录
     * @return 下载任务
     */
    public SwJob downloadLatestAsync(Long softwareId, Long directoryId) {
        SwSoftware software = this.getSoftware(softwareId);
        String latest = software.getLatestVersion();
        if (latest == null || latest.isBlank()) {
            throw new IllegalArgumentException("该软件还没有可下载的版本，请先执行「检查更新」");
        }
        SwVersion version = (SwVersion)this.versionMapper.selectOne(Wrappers.<SwVersion>lambdaQuery()
                .eq(SwVersion::getSoftwareId, softwareId)
                .eq(SwVersion::getVersion, latest)
                .last("limit 1"));
        if (version == null) {
            throw new IllegalArgumentException("未找到最新版本记录，请先执行「检查更新」");
        }
        return this.downloadAsync(List.of(version.getId()), directoryId);
    }

    /**
     * 静默检查全部已启用提供商（时间轮调度用，不生成任务记录）。
     *
     * @return 命中版本总数
     */
    public int checkAllQuiet() {
        List<SwProvider> providers = this.providerService.listEnabled();
        int found = 0;
        for (SwProvider provider : providers) {
            try {
                found += this.checkOne(provider).found;
            } catch (Exception e) {
                log.debug("[software-check] 定时检查失败: provider={}, error={}", provider.getName(), e.getMessage());
            }
        }
        this.eventService.publishCatalog("check-scheduled");
        return found;
    }

    public SwJob downloadAsync(List<Long> versionIds, Long directoryId) {
        if (versionIds == null || versionIds.isEmpty()) {
            throw new IllegalArgumentException("\u8bf7\u9009\u62e9\u8981\u4e0b\u8f7d\u7684\u7248\u672c");
        }
        ArrayList<SwVersion> versions = new ArrayList<SwVersion>();
        for (Long versionId : versionIds) {
            SwVersion version = (SwVersion)this.versionMapper.selectById(versionId);
            if (version == null) {
                throw new IllegalArgumentException("\u7248\u672c\u4e0d\u5b58\u5728: " + versionId);
            }
            versions.add(version);
        }
        SwDirectory dir = this.resolveDirectory(directoryId);
        String title = versions.size() == 1 ? "\u4e0b\u8f7d\uff1a" + ((SwVersion)versions.get(0)).getVersion() : "\u6279\u91cf\u4e0b\u8f7d\uff08" + versions.size() + " \u4e2a\u7248\u672c\uff09";
        StringBuilder params = new StringBuilder("{\"versionIds\":[");
        for (int i = 0; i < versionIds.size(); ++i) {
            if (i > 0) {
                params.append(',');
            }
            params.append(versionIds.get(i));
        }
        params.append("],\"directoryId\":").append(dir.getId()).append('}');
        return this.jobService.submit("download", title, params.toString(), ctx -> {
            DownloadSummary summary = new DownloadSummary();
            if (versions.size() > 1) {
                ctx.beginItems(versions.size());
            } else {
                ctx.setUnit("bytes");
            }
            for (SwVersion version : versions) {
                ctx.checkCancelled();
                SwSoftware software = (SwSoftware)this.softwareMapper.selectById(version.getSoftwareId());
                String label = software == null ? String.valueOf(version.getSoftwareId()) : software.getName();
                ctx.note("\u4e0b\u8f7d\uff1a" + label + " " + version.getVersion());
                try {
                    SoftwareDownloadService.DownloadOutcome outcome = this.downloadService.download(software, version, dir, ctx);
                    this.applyDownloaded(version, outcome);
                    ++summary.succeeded;
                    if (versions.size() <= 1) {
                        continue;
                    }
                    ctx.itemDone("\u5b8c\u6210\uff1a" + label + " " + version.getVersion());
                }
                catch (Exception e) {
                    ++summary.failed;
                    summary.failures.add(label + " " + version.getVersion() + "\uff1a" + e.getMessage());
                    log.info("[software-download] \u4e0b\u8f7d\u5931\u8d25: version={}, error={}", (Object)version.getVersion(), (Object)e.getMessage());
                    if (versions.size() <= 1) {
                        continue;
                    }
                    ctx.itemDone("\u5931\u8d25\uff1a" + label + " " + version.getVersion());
                }
            }
            ctx.result(summary.toJson());
            this.eventService.publishCatalog("download");
            if (summary.succeeded == 0 && summary.failed > 0) {
                throw new IllegalStateException("\u4e0b\u8f7d\u5931\u8d25\uff1a" + String.join("\uff1b", summary.failures));
            }
        });
    }

    @Transactional(rollbackFor={Exception.class})
    public boolean deleteVersionFile(Long versionId) {
        SwVersion version = (SwVersion)this.versionMapper.selectById(versionId);
        if (version == null) {
            throw new IllegalArgumentException("\u7248\u672c\u4e0d\u5b58\u5728: " + versionId);
        }
        if (version.getFilePath() == null || version.getFilePath().isBlank()) {
            return false;
        }
        try {
            Files.deleteIfExists(Path.of(version.getFilePath(), new String[0]));
        }
        catch (IOException e) {
            throw new IllegalStateException("\u5220\u9664\u6587\u4ef6\u5931\u8d25: " + e.getMessage());
        }
        version.setDownloaded(0);
        version.setFilePath(null);
        this.versionMapper.updateById(version);
        this.refreshSoftwareLatest(version.getSoftwareId());
        this.eventService.publishCatalog("version-file-delete");
        return true;
    }

    @Transactional(rollbackFor={Exception.class})
    public boolean deleteVersion(Long versionId) {
        SwVersion version = (SwVersion)this.versionMapper.selectById(versionId);
        if (version == null) {
            throw new IllegalArgumentException("\u7248\u672c\u4e0d\u5b58\u5728: " + versionId);
        }
        this.versionMapper.deleteById(versionId);
        this.refreshSoftwareLatest(version.getSoftwareId());
        this.eventService.publishCatalog("version-delete");
        return true;
    }

    private int downloadPending(SoftwareJobService.JobContext ctx, List<SwProvider> providers, Long directoryId) throws InterruptedException {
        SwDirectory dir;
        try {
            dir = this.resolveDirectory(directoryId);
        }
        catch (RuntimeException e) {
            ctx.note("\u672a\u914d\u7f6e\u8f6f\u4ef6\u76ee\u5f55\uff0c\u8df3\u8fc7\u81ea\u52a8\u4e0b\u8f7d");
            return 0;
        }
        int succeeded = 0;
        for (SwProvider provider : providers) {
            ctx.checkCancelled();
            SwSoftware software = this.findSoftwareByProvider(provider);
            if (software == null) {
                continue;
            }
            List<SwVersion> pending = this.versionMapper.selectList(((Wrappers.<SwVersion>lambdaQuery().eq(SwVersion::getSoftwareId, (Object)software.getId())).eq(SwVersion::getDownloaded, (Object)0)).isNotNull(SwVersion::getDownloadUrl));
            for (SwVersion version : pending) {
                ctx.checkCancelled();
                if (version.getPrerelease() != null && version.getPrerelease().booleanValue()) {
                    continue;
                }
                ctx.note("\u4e0b\u8f7d\uff1a" + software.getName() + " " + version.getVersion());
                try {
                    SoftwareDownloadService.DownloadOutcome outcome = this.downloadService.download(software, version, dir, ctx);
                    this.applyDownloaded(version, outcome);
                    ++succeeded;
                }
                catch (Exception e) {
                    log.info("[software-check] \u81ea\u52a8\u4e0b\u8f7d\u5931\u8d25: software={}, version={}, error={}", new Object[]{software.getName(), version.getVersion(), e.getMessage()});
                }
            }
        }
        return succeeded;
    }

    private void applyDownloaded(SwVersion version, SoftwareDownloadService.DownloadOutcome outcome) {
        version.setDownloaded(1);
        version.setFilePath(outcome.filePath());
        if (outcome.size() > 0L) {
            version.setSizeBytes(outcome.size());
        }
        this.versionMapper.updateById(version);
        this.refreshSoftwareLatest(version.getSoftwareId());
    }

    private SwDirectory resolveDirectory(Long directoryId) {
        SwDirectory dir;
        if (directoryId != null) {
            dir = this.directoryService.get(directoryId);
            if (dir == null) {
                throw new IllegalArgumentException("\u76ee\u5f55\u4e0d\u5b58\u5728: " + directoryId);
            }
        } else {
            List<SwDirectory> dirs = this.directoryService.listEnabled();
            if (dirs.isEmpty()) {
                throw new IllegalStateException("\u5c1a\u672a\u914d\u7f6e\u53ef\u7528\u7684\u8f6f\u4ef6\u76ee\u5f55");
            }
            dir = dirs.get(0);
        }
        this.ensureDirectory(dir);
        return dir;
    }

    /**
     * 目录配置指向的磁盘路径不存在时按配置自动创建（首次备份无需先去服务器建目录）。
     *
     * @param dir 目录配置
     */
    private void ensureDirectory(SwDirectory dir) {
        String path = dir.getPath();
        if (path == null || path.isBlank()) {
            throw new IllegalStateException("\u8f6f\u4ef6\u76ee\u5f55\u672a\u586b\u5199\u8def\u5f84: " + dir.getName());
        }
        try {
            Files.createDirectories(Path.of(path));
        } catch (IOException e) {
            throw new IllegalStateException("\u8f6f\u4ef6\u76ee\u5f55\u4e0d\u53ef\u7528: " + path + "\uff08" + e.getMessage() + "\uff09");
        }
    }

    private SwSoftware findOrCreateSoftware(SwProvider provider) {
        SwSoftware software = this.findSoftwareByProvider(provider);
        if (software != null) {
            return software;
        }
        software = new SwSoftware();
        software.setName(provider.getName());
        software.setDisplayName(provider.getName());
        software.setProviderId(provider.getId());
        software.setPlatform(provider.getPlatform() == null ? "windows" : provider.getPlatform());
        software.setArchitecture(provider.getArchitecture() == null ? "any" : provider.getArchitecture());
        software.setTags(this.normalizeTags(null));
        software.setFileCount(0);
        software.setStatus(1);
        software.setNote("\u6765\u6e90\u63d0\u4f9b\u5546\uff1a" + provider.getName());
        this.softwareMapper.insert(software);
        return software;
    }

    private SwSoftware findSoftwareByProvider(SwProvider provider) {
        return (SwSoftware)this.softwareMapper.selectOne((((Wrappers.<SwSoftware>lambdaQuery().eq(SwSoftware::getName, (Object)provider.getName())).eq(SwSoftware::getPlatform, (Object)(provider.getPlatform() == null ? "windows" : provider.getPlatform()))).eq(SwSoftware::getArchitecture, (Object)(provider.getArchitecture() == null ? "any" : provider.getArchitecture()))).last("limit 1"));
    }

    private void refreshSoftwareLatest(Long softwareId) {
        SwSoftware software = (SwSoftware)this.softwareMapper.selectById(softwareId);
        if (software == null) {
            return;
        }
        List<SwVersion> versions = this.versionMapper.selectList(Wrappers.<SwVersion>lambdaQuery().eq(SwVersion::getSoftwareId, (Object)softwareId));
        String latest = null;
        String latestDownloaded = null;
        int fileCount = 0;
        for (SwVersion version : versions) {
            if (latest == null || VersionComparator.INSTANCE.compare(version.getVersion(), latest) > 0) {
                latest = version.getVersion();
            }
            if (version.getDownloaded() == null || version.getDownloaded() != 1) {
                continue;
            }
            ++fileCount;
            if (latestDownloaded != null && VersionComparator.INSTANCE.compare(version.getVersion(), latestDownloaded) <= 0) {
                continue;
            }
            latestDownloaded = version.getVersion();
        }
        software.setLatestVersion(latestDownloaded == null ? latest : latestDownloaded);
        software.setFileCount(fileCount);
        this.softwareMapper.updateById(software);
    }

    private String normalizeTags(String raw) {
        ArrayList<String> tags = new ArrayList<String>();
        if (raw != null && !raw.isBlank()) {
            String value = raw.trim();
            if (value.startsWith("[")) {
                try {
                    List<String> list = this.objectMapper.readValue(value, new TypeReference<List<String>>() {});
                    tags.addAll(list);
                }
                catch (IOException e) {
                    tags.clear();
                }
            } else {
                for (String item : value.split("[,;]")) {
                    if (item.isBlank()) {
                        continue;
                    }
                    tags.add(item.trim());
                }
            }
        }
        try {
            return this.objectMapper.writeValueAsString(tags);
        }
        catch (IOException e) {
            return "[]";
        }
    }

    public List<String> listTags() {
        LinkedHashMap<String, Boolean> tags = new LinkedHashMap<String, Boolean>();
        for (SwSoftware software : this.softwareMapper.selectList(Wrappers.<SwSoftware>lambdaQuery().select(SwSoftware::getTags))) {
            String value = software.getTags();
            if (value == null || value.isBlank() || !value.trim().startsWith("[")) {
                continue;
            }
            try {
                List<String> list = this.objectMapper.readValue(value, new TypeReference<List<String>>() {});
                for (String tag : list) {
                    if (tag.isBlank()) {
                        continue;
                    }
                    tags.put(tag.trim(), Boolean.TRUE);
                }
            }
            catch (IOException e) {
                log.debug("[software] \u6807\u7b7e\u89e3\u6790\u5931\u8d25: {}", (Object)value);
            }
        }
        return new ArrayList<String>(tags.keySet());
    }

    public List<SoftwareOption> listOptions() {
        List<SwSoftware> softwares = this.softwareMapper.selectList(Wrappers.<SwSoftware>lambdaQuery().select(SwSoftware::getId, SwSoftware::getName, SwSoftware::getDisplayName, SwSoftware::getPlatform, SwSoftware::getArchitecture).orderByAsc(SwSoftware::getName));
        ArrayList<SoftwareOption> options = new ArrayList<SoftwareOption>(softwares.size());
        for (SwSoftware software : softwares) {
            String label = software.getDisplayName() == null || software.getDisplayName().isBlank() ? software.getName() : software.getDisplayName();
            options.add(new SoftwareOption(software.getId(), software.getName(), label, software.getPlatform(), software.getArchitecture()));
        }
        return options;
    }

    public static final class CheckResult {
        private String providerName;
        private int found;
        private int created;
        private int updated;
    }

    private static final class DownloadSummary {
        private int succeeded;
        private int failed;
        private final List<String> failures = new ArrayList<String>();

        private DownloadSummary() {
        }

        private String toJson() {
            StringBuilder sb = new StringBuilder("{\"succeeded\":");
            sb.append(this.succeeded).append(",\"failed\":").append(this.failed).append(",\"failures\":[");
            int limit = Math.min(this.failures.size(), 20);
            for (int i = 0; i < limit; ++i) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append('\"').append(this.failures.get(i).replace("\\", "\\\\").replace("\"", "\\\"")).append('\"');
            }
            sb.append("]}");
            return sb.toString();
        }
    }

    public static final class CheckSummary {
        private int found;
        private int created;
        private int updated;
        private int failed;
        private int downloaded;

        private void merge(CheckResult result) {
            this.found += result.found;
            this.created += result.created;
            this.updated += result.updated;
        }

        private String toJson() {
            return "{\"found\":" + this.found + ",\"created\":" + this.created + ",\"updated\":" + this.updated + ",\"failed\":" + this.failed + ",\"downloaded\":" + this.downloaded + "}";
        }

        public int found() {
            return this.found;
        }

        public int created() {
            return this.created;
        }

        public int downloaded() {
            return this.downloaded;
        }

        public int failed() {
            return this.failed;
        }
    }
}

