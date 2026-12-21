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
import com.chua.starter.software.support.OsLibraryPaths;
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
import java.util.LinkedHashSet;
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
    private final SoftwareSettingService settingService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SoftwareCatalogService(SwSoftwareMapper softwareMapper, SwVersionMapper versionMapper, SoftwareProviderService providerService, SoftwareProviderResolver providerResolver, SoftwareDirectoryService directoryService, SoftwareDownloadService downloadService, SoftwareJobService jobService, SoftwareEventService eventService, SoftwareHttpClient httpClient, SoftwareSettingService settingService) {
        this.softwareMapper = softwareMapper;
        this.versionMapper = versionMapper;
        this.providerService = providerService;
        this.providerResolver = providerResolver;
        this.directoryService = directoryService;
        this.downloadService = downloadService;
        this.jobService = jobService;
        this.eventService = eventService;
        this.httpClient = httpClient;
        this.settingService = settingService;
        // 重启后内存计划丢失时按 params 重建执行体（重试链与历史任务共用）。
        jobService.setPlanRebuilder(this::rebuildPlanFromParams);
    }

    /** 按历史任务 params 重建可重放计划（scan 由目录服务重建，check/download 在此重建）。 */
    SoftwareJobService.JobPlan rebuildPlanFromParams(SwJob source) {
        String type = source.getType();
        String params = source.getParams() == null ? "{}" : source.getParams();
        if ("check".equals(type)) {
            Long providerId = longParam(params, "providerId");
            Long softwareId = longParam(params, "softwareId");
            List<Long> softwareIds = longListParam(params, "softwareIds");
            boolean download = boolParam(params, "download");
            Long directoryId = longParam(params, "directoryId");
            if (softwareIds != null && !softwareIds.isEmpty()) {
                return new SoftwareJobService.JobPlan(type, source.getTitle(), params,
                        ctx -> runCheckSoftwares(ctx, softwareIds, download, directoryId));
            }
            if (softwareId != null) {
                return new SoftwareJobService.JobPlan(type, source.getTitle(), params,
                        ctx -> runCheckSoftware(ctx, softwareId, download, directoryId));
            }
            if (providerId != null) {
                SwProvider provider = this.providerService.get(providerId);
                if (provider == null) {
                    return null;
                }
                return new SoftwareJobService.JobPlan(type, source.getTitle(), params,
                        ctx -> runCheckProviders(ctx, List.of(provider), download, directoryId, "check-provider:" + provider.getName()));
            }
            return new SoftwareJobService.JobPlan(type, source.getTitle(), params,
                    ctx -> runCheckProviders(ctx, this.providerService.listEnabled(), download, directoryId, "check-all"));
        }
        if ("download".equals(type)) {
            List<Long> versionIds = longListParam(params, "versionIds");
            Long directoryId = longParam(params, "directoryId");
            if (versionIds == null || versionIds.isEmpty()) {
                return null;
            }
            return new SoftwareJobService.JobPlan(type, source.getTitle(), params,
                    ctx -> runDownload(ctx, versionIds, directoryId));
        }
        if ("library-download".equals(type)) {
            List<Long> versionIds = longListParam(params, "versionIds");
            if (versionIds == null || versionIds.isEmpty()) {
                return null;
            }
            return new SoftwareJobService.JobPlan(type, source.getTitle(), params,
                    ctx -> runLibraryDownload(ctx, versionIds));
        }
        return directoryService.rebuildScanPlan(source);
    }

    private void runCheckProviders(SoftwareJobService.JobContext ctx, List<SwProvider> providers,
                                   boolean download, Long directoryId, String catalogReason) throws Exception {
        ctx.setTotal(providers.size());
        CheckSummary summary = new CheckSummary();
        for (SwProvider provider : providers) {
            ctx.checkCancelled();
            ctx.step("检查：" + provider.getName());
            try {
                CheckResult result = this.checkOne(provider);
                summary.merge(result);
            } catch (Exception e) {
                ++summary.failed;
                log.debug("[software-check] 提供商 {} 检查失败: {}", (Object)provider.getName(), (Object)e.getMessage());
                ctx.note("检查失败：" + provider.getName() + " - " + e.getMessage());
            }
        }
        if (download) {
            summary.downloaded = this.downloadPending(ctx, providers, directoryId);
        }
        ctx.result(summary.toJson());
        this.eventService.publishCatalog(catalogReason);
    }

    private void runCheckSoftware(SoftwareJobService.JobContext ctx, Long softwareId, boolean download, Long directoryId) throws Exception {
        SwSoftware software = this.getSoftware(softwareId);
        SwProvider provider = this.providerService.match(software.getName());
        if (provider == null) {
            throw new IllegalArgumentException("未找到匹配的提供商: " + software.getName());
        }
        ctx.setTotal(1L);
        CheckResult result = this.checkOne(provider);
        ctx.step("检查完成：" + software.getName());
        CheckSummary summary = new CheckSummary();
        summary.merge(result);
        if (download) {
            summary.downloaded = this.downloadPending(ctx, List.of(provider), directoryId);
        }
        ctx.result(summary.toJson());
        this.eventService.publishCatalog("check-software:" + software.getName());
    }

    private static Long longParam(String json, String key) {
        if (json == null) {
            return null;
        }
        String needle = "\"" + key + "\"";
        int at = json.indexOf(needle);
        if (at < 0) {
            return null;
        }
        int colon = json.indexOf(':', at + needle.length());
        if (colon < 0) {
            return null;
        }
        int start = colon + 1;
        while (start < json.length() && (json.charAt(start) == ' ' || json.charAt(start) == '\t')) {
            start++;
        }
        if (json.startsWith("null", start)) {
            return null;
        }
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '-')) {
            end++;
        }
        if (end <= start) {
            return null;
        }
        try {
            return Long.parseLong(json.substring(start, end));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean boolParam(String json, String key) {
        if (json == null) {
            return false;
        }
        String needle = "\"" + key + "\"";
        int at = json.indexOf(needle);
        if (at < 0) {
            return false;
        }
        int colon = json.indexOf(':', at + needle.length());
        if (colon < 0) {
            return false;
        }
        String rest = json.substring(colon + 1).trim();
        return rest.startsWith("true");
    }

    private static List<Long> longListParam(String json, String key) {
        if (json == null) {
            return null;
        }
        String needle = "\"" + key + "\"";
        int at = json.indexOf(needle);
        if (at < 0) {
            return null;
        }
        int open = json.indexOf('[', at + needle.length());
        if (open < 0) {
            return null;
        }
        int close = json.indexOf(']', open);
        if (close < 0) {
            return null;
        }
        String body = json.substring(open + 1, close).trim();
        if (body.isEmpty()) {
            return List.of();
        }
        ArrayList<Long> ids = new ArrayList<>();
        for (String part : body.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                try {
                    ids.add(Long.parseLong(trimmed));
                } catch (NumberFormatException ignored) {
                    // 非数字片段跳过（宁可少下也不猜）
                }
            }
        }
        return ids;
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
        String params = "{\"providerId\":null,\"download\":" + download + ",\"directoryId\":" + directoryId + "}";
        return this.jobService.submitPlan(new SoftwareJobService.JobPlan("check",
                "检查全部提供商（" + providers.size() + " 个）", params,
                ctx -> runCheckProviders(ctx, providers, download, directoryId, "check-all")));
    }

    public SwJob checkProviderAsync(Long providerId, boolean download, Long directoryId) {
        SwProvider provider = this.providerService.get(providerId);
        if (provider == null) {
            throw new IllegalArgumentException("提供商不存在: " + providerId);
        }
        String params = "{\"providerId\":" + providerId + ",\"download\":" + download + ",\"directoryId\":" + directoryId + "}";
        return this.jobService.submitPlan(new SoftwareJobService.JobPlan("check",
                "检查提供商：" + provider.getName(), params,
                ctx -> runCheckProviders(ctx, List.of(provider), download, directoryId, "check-provider:" + provider.getName())));
    }

    public SwJob checkSoftwareAsync(Long softwareId, boolean download, Long directoryId) {
        SwSoftware software = this.getSoftware(softwareId);
        SwProvider provider = this.providerService.match(software.getName());
        if (provider == null) {
            throw new IllegalArgumentException("未找到匹配的提供商: " + software.getName());
        }
        String params = "{\"softwareId\":" + softwareId + ",\"providerId\":" + provider.getId()
                + ",\"download\":" + download + ",\"directoryId\":" + directoryId + "}";
        return this.jobService.submitPlan(new SoftwareJobService.JobPlan("check",
                "检查软件：" + software.getName(), params,
                ctx -> runCheckSoftware(ctx, softwareId, download, directoryId)));
    }

    /**
     * 批量检查选中的软件：只对请求集合内的软件对应提供商执行既有检查编排，
     * 不扩大到全部已启用提供商。重复 ID 去重保序；未匹配提供商记失败不中断整批。
     */
    public SwJob checkSoftwaresAsync(List<Long> softwareIds, boolean download, Long directoryId) {
        if (softwareIds == null || softwareIds.isEmpty()) {
            throw new IllegalArgumentException("请选择要检查的软件");
        }
        LinkedHashSet<Long> distinct = new LinkedHashSet<>();
        for (Long softwareId : softwareIds) {
            if (softwareId != null) {
                distinct.add(softwareId);
            }
        }
        if (distinct.isEmpty()) {
            throw new IllegalArgumentException("请选择要检查的软件");
        }
        List<Long> ids = List.copyOf(distinct);
        StringBuilder idsJson = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                idsJson.append(',');
            }
            idsJson.append(ids.get(i));
        }
        String params = "{\"softwareIds\":[" + idsJson + "],\"download\":" + download + ",\"directoryId\":" + directoryId + "}";
        return this.jobService.submitPlan(new SoftwareJobService.JobPlan("check",
                "批量检查软件（" + ids.size() + " 个）", params,
                ctx -> runCheckSoftwares(ctx, ids, download, directoryId)));
    }

    private void runCheckSoftwares(SoftwareJobService.JobContext ctx, List<Long> softwareIds,
                                   boolean download, Long directoryId) throws Exception {
        ctx.setTotal(softwareIds.size());
        CheckSummary summary = new CheckSummary();
        List<SwProvider> providers = new ArrayList<>();
        for (Long softwareId : softwareIds) {
            ctx.checkCancelled();
            SwSoftware software = null;
            try {
                software = this.getSoftware(softwareId);
                SwProvider provider = this.providerService.match(software.getName());
                if (provider == null) {
                    throw new IllegalArgumentException("未找到匹配的提供商: " + software.getName());
                }
                ctx.step("检查：" + software.getName());
                summary.merge(this.checkOne(provider));
                if (!providers.contains(provider)) {
                    providers.add(provider);
                }
            } catch (Exception e) {
                ++summary.failed;
                String label = software == null ? String.valueOf(softwareId) : software.getName();
                log.debug("[software-check] 批量检查失败: software={}, error={}", label, e.getMessage());
                ctx.note("检查失败：" + label + " - " + e.getMessage());
            }
        }
        if (download) {
            summary.downloaded = this.downloadPending(ctx, providers, directoryId);
        }
        ctx.result(summary.toJson());
        this.eventService.publishCatalog("check-softwares-batch");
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
            throw new IllegalArgumentException("请选择要下载的版本");
        }
        ArrayList<SwVersion> versions = new ArrayList<SwVersion>();
        for (Long versionId : versionIds) {
            SwVersion version = (SwVersion)this.versionMapper.selectById(versionId);
            if (version == null) {
                throw new IllegalArgumentException("版本不存在: " + versionId);
            }
            versions.add(version);
        }
        SwDirectory dir = this.resolveDirectory(directoryId);
        String title = versions.size() == 1 ? "下载：" + ((SwVersion)versions.get(0)).getVersion() : "批量下载（" + versions.size() + " 个版本）";
        StringBuilder params = new StringBuilder("{\"versionIds\":[");
        for (int i = 0; i < versionIds.size(); ++i) {
            if (i > 0) {
                params.append(',');
            }
            params.append(versionIds.get(i));
        }
        params.append("],\"directoryId\":").append(dir.getId()).append('}');
        return this.jobService.submitPlan(new SoftwareJobService.JobPlan("download", title, params.toString(),
                ctx -> this.runDownload(ctx, versionIds, dir.getId())));
    }

    private void runDownload(SoftwareJobService.JobContext ctx, List<Long> versionIds, Long directoryId) throws Exception {
        ArrayList<SwVersion> versions = new ArrayList<SwVersion>();
        for (Long versionId : versionIds) {
            SwVersion version = (SwVersion)this.versionMapper.selectById(versionId);
            if (version == null) {
                throw new IllegalArgumentException("版本不存在: " + versionId);
            }
            versions.add(version);
        }
        SwDirectory dir = this.resolveDirectory(directoryId);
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
            ctx.note("下载：" + label + " " + version.getVersion());
            try {
                SoftwareDownloadService.DownloadOutcome outcome = this.downloadService.download(software, version, dir, ctx);
                this.applyDownloaded(version, outcome);
                ++summary.succeeded;
                if (versions.size() <= 1) {
                    continue;
                }
                ctx.itemDone("完成：" + label + " " + version.getVersion());
            }
            catch (Exception e) {
                ++summary.failed;
                summary.failures.add(label + " " + version.getVersion() + "：" + e.getMessage());
                log.info("[software-download] 下载失败: version={}, error={}", (Object)version.getVersion(), (Object)e.getMessage());
                if (versions.size() <= 1) {
                    continue;
                }
                ctx.itemDone("失败：" + label + " " + version.getVersion());
            }
        }
        ctx.result(summary.toJson());
        this.eventService.publishCatalog("download");
        if (summary.succeeded == 0 && summary.failed > 0) {
            throw new IllegalStateException("下载失败：" + String.join("；", summary.failures));
        }
    }

    /**
     * 下载动态库到「动态库目录」（默认当前操作系统 lib）。
     *
     * @param versionIds 动态库对应的版本主键
     * @return 下载任务
     */
    public SwJob downloadLibrariesAsync(List<Long> versionIds) {
        if (versionIds == null || versionIds.isEmpty()) {
            throw new IllegalArgumentException("请选择要下载的动态库版本");
        }
        for (Long versionId : versionIds) {
            SwVersion version = this.versionMapper.selectById(versionId);
            if (version == null) {
                throw new IllegalArgumentException("版本不存在: " + versionId);
            }
        }
        String title = versionIds.size() == 1 ? "下载动态库到库目录" : "批量下载动态库（" + versionIds.size() + " 个）";
        StringBuilder params = new StringBuilder("{\"versionIds\":[");
        for (int i = 0; i < versionIds.size(); ++i) {
            if (i > 0) {
                params.append(',');
            }
            params.append(versionIds.get(i));
        }
        params.append("]}");
        return this.jobService.submitPlan(new SoftwareJobService.JobPlan("library-download", title, params.toString(),
                ctx -> this.runLibraryDownload(ctx, versionIds)));
    }

    /**
     * 列出一个提供商名下软件的全部版本（动态库在线列表使用：先「检查更新」生成
     * 版本清单，再直接选版本下载；版本按创建时间升序）。提供商不存在抛可读异常。
     */
    public List<SwVersion> listProviderVersions(Long providerId) {
        if (providerId == null) {
            throw new IllegalArgumentException("请选择动态库提供商");
        }
        SwProvider provider = this.providerService.get(providerId);
        if (provider == null) {
            throw new IllegalArgumentException("提供商不存在: " + providerId);
        }
        SwSoftware software = this.findSoftwareByProvider(provider);
        if (software == null) {
            return List.of();
        }
        return this.versionMapper.selectList(Wrappers.<SwVersion>lambdaQuery()
                .eq(SwVersion::getSoftwareId, software.getId())
                .orderByAsc(SwVersion::getCreatedAt));
    }

    /**
     * 解析动态库目录：配置了 {@code software.library.dir} 用它，否则默认当前操作系统 lib。
     */
    public String resolveLibraryDir() {
        String configured = this.settingService.get(SoftwareSettingService.KEY_LIBRARY_DIR);
        if (configured != null && !configured.isBlank()) {
            String trim = configured.trim();
            while ((trim.endsWith("/") || trim.endsWith("\\")) && trim.length() > 1) {
                trim = trim.substring(0, trim.length() - 1);
            }
            return trim;
        }
        return OsLibraryPaths.firstExistingOrFirst();
    }

    private SwDirectory libraryDirectory() {
        String path = this.resolveLibraryDir();
        SwDirectory dir = new SwDirectory();
        dir.setName("动态库目录");
        dir.setPath(path);
        dir.setRecursive(Boolean.FALSE);
        dir.setEnabled(1);
        try {
            Files.createDirectories(Path.of(path));
        }
        catch (IOException e) {
            throw new IllegalStateException("动态库目录不可用: " + path + "（" + e.getMessage() + "）");
        }
        return dir;
    }

    private void runLibraryDownload(SoftwareJobService.JobContext ctx, List<Long> versionIds) throws Exception {
        ArrayList<SwVersion> versions = new ArrayList<SwVersion>();
        for (Long versionId : versionIds) {
            SwVersion version = this.versionMapper.selectById(versionId);
            if (version == null) {
                throw new IllegalArgumentException("版本不存在: " + versionId);
            }
            versions.add(version);
        }
        SwDirectory dir = this.libraryDirectory();
        DownloadSummary summary = new DownloadSummary();
        if (versions.size() > 1) {
            ctx.beginItems(versions.size());
        } else {
            ctx.setUnit("bytes");
        }
        for (SwVersion version : versions) {
            ctx.checkCancelled();
            SwSoftware software = this.softwareMapper.selectById(version.getSoftwareId());
            String label = software == null ? String.valueOf(version.getSoftwareId()) : software.getName();
            ctx.note("下载动态库到库目录：" + label + " " + version.getVersion());
            try {
                SoftwareDownloadService.DownloadOutcome outcome = this.downloadService.download(software, version, dir, ctx);
                this.applyDownloaded(version, outcome);
                ++summary.succeeded;
                if (versions.size() > 1) {
                    ctx.itemDone("完成：" + label + " " + version.getVersion());
                }
            }
            catch (Exception e) {
                ++summary.failed;
                summary.failures.add(label + " " + version.getVersion() + "：" + e.getMessage());
                log.info("[software-library-download] 下载失败: version={}, error={}", (Object)version.getVersion(), (Object)e.getMessage());
                if (versions.size() > 1) {
                    ctx.itemDone("失败：" + label + " " + version.getVersion());
                }
            }
        }
        ctx.result(summary.toJson());
        this.eventService.publishCatalog("library-download");
        if (summary.succeeded == 0 && summary.failed > 0) {
            throw new IllegalStateException("下载失败：" + String.join("；", summary.failures));
        }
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
            throw new IllegalArgumentException("版本不存在: " + versionId);
        }
        this.versionMapper.deleteById(versionId);
        this.refreshSoftwareLatest(version.getSoftwareId());
        this.eventService.publishCatalog("version-delete");
        return true;
    }

    /**
     * 批量删除已下载文件（只删落盘文件，保留版本记录）。
     *
     * @param versionIds 版本主键集合
     * @return 实际清掉文件状态的行数
     */
    @Transactional(rollbackFor={Exception.class})
    public int deleteVersionFiles(List<Long> versionIds) {
        if (versionIds == null || versionIds.isEmpty()) {
            return 0;
        }
        int affected = 0;
        Set<Long> touched = new HashSet<>();
        for (Long versionId : versionIds) {
            SwVersion version = (SwVersion)this.versionMapper.selectById(versionId);
            if (version == null) {
                continue;
            }
            if (version.getFilePath() != null && !version.getFilePath().isBlank()) {
                try {
                    Files.deleteIfExists(Path.of(version.getFilePath(), new String[0]));
                } catch (IOException e) {
                    throw new IllegalStateException("删除文件失败: " + e.getMessage());
                }
                version.setDownloaded(0);
                version.setFilePath(null);
                this.versionMapper.updateById(version);
                touched.add(version.getSoftwareId());
                ++affected;
            }
        }
        for (Long softwareId : touched) {
            this.refreshSoftwareLatest(softwareId);
        }
        if (affected > 0) {
            this.eventService.publishCatalog("version-file-delete-batch");
        }
        return affected;
    }

    /**
     * 批量删除版本记录（只删记录，不动落盘文件；需删文件请先批量删文件）。
     *
     * @param versionIds 版本主键集合
     * @return 实际删除行数
     */
    @Transactional(rollbackFor={Exception.class})
    public int deleteVersions(List<Long> versionIds) {
        if (versionIds == null || versionIds.isEmpty()) {
            return 0;
        }
        Set<Long> touched = new HashSet<>();
        int affected = 0;
        for (Long versionId : versionIds) {
            SwVersion version = (SwVersion)this.versionMapper.selectById(versionId);
            if (version == null) {
                continue;
            }
            touched.add(version.getSoftwareId());
            this.versionMapper.deleteById(versionId);
            ++affected;
        }
        for (Long softwareId : touched) {
            this.refreshSoftwareLatest(softwareId);
        }
        if (affected > 0) {
            this.eventService.publishCatalog("version-delete-batch");
        }
        return affected;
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
        String expected = version.getSha256() == null ? "" : version.getSha256().trim().toLowerCase(java.util.Locale.ROOT);
        if (expected.startsWith("sha256:")) {
            expected = expected.substring("sha256:".length());
        }
        boolean hasExpected = expected.matches("[0-9a-f]{64}");
        String actual = outcome.sha256() == null ? "" : outcome.sha256().trim().toLowerCase(java.util.Locale.ROOT);
        if (hasExpected && !expected.equals(actual)) {
            throw new IllegalStateException("下载文件摘要校验失败: " + version.getVersion() + "（期望 " + expected + "，实际 " + (actual.isBlank() ? "未知" : actual) + "）");
        }
        version.setDownloaded(1);
        version.setFilePath(outcome.filePath());
        if (outcome.size() > 0L) {
            version.setSizeBytes(outcome.size());
        }
        if (!actual.isBlank()) {
            version.setSha256(actual);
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

