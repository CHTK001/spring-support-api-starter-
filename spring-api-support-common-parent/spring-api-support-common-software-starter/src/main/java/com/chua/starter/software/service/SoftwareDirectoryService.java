package com.chua.starter.software.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.software.entity.SwDirectory;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.entity.SwSoftware;
import com.chua.starter.software.entity.SwVersion;
import com.chua.starter.software.event.SoftwareEventService;
import com.chua.starter.software.mapper.SwDirectoryMapper;
import com.chua.starter.software.mapper.SwSoftwareMapper;
import com.chua.starter.software.mapper.SwVersionMapper;
import com.chua.starter.software.service.SoftwareJobService;
import com.chua.starter.software.support.FileNameParser;
import com.chua.starter.software.support.PackageScanner;
import com.chua.starter.software.support.ParsedPackage;
import com.chua.starter.software.support.SoftwareNames;
import com.chua.starter.software.support.VersionComparator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SoftwareDirectoryService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareDirectoryService.class);
    private final SwDirectoryMapper directoryMapper;
    private final SwSoftwareMapper softwareMapper;
    private final SwVersionMapper versionMapper;
    private final SoftwareEventService eventService;

    public List<SwDirectory> list() {
        return this.directoryMapper.selectList(Wrappers.<SwDirectory>lambdaQuery().orderByAsc(SwDirectory::getId));
    }

    public List<SwDirectory> listEnabled() {
        return this.directoryMapper.selectList((Wrappers.<SwDirectory>lambdaQuery().eq(SwDirectory::getEnabled, (Object)1)).orderByAsc(SwDirectory::getId));
    }

    public SwDirectory get(Long id) {
        return (SwDirectory)this.directoryMapper.selectById(id);
    }

    @Transactional(rollbackFor={Exception.class})
    public SwDirectory create(SwDirectory form) {
        String path = SoftwareDirectoryService.normalizePath(form.getPath());
        this.requireNotDuplicated(path, null);
        form.setId(null);
        form.setPath(path);
        if (form.getName() == null || form.getName().isBlank()) {
            form.setName(Path.of(path, new String[0]).getFileName() == null ? path : Path.of(path, new String[0]).getFileName().toString());
        }
        form.setRecursive(form.getRecursive() == null ? Boolean.FALSE : form.getRecursive());
        form.setEnabled(form.getEnabled() == null ? 1 : form.getEnabled());
        form.setFileCount(0);
        this.directoryMapper.insert(form);
        this.eventService.publishDirectory(form);
        return form;
    }

    @Transactional(rollbackFor={Exception.class})
    public SwDirectory update(Long id, SwDirectory form) {
        SwDirectory exist = this.require(id);
        if (form.getPath() != null && !form.getPath().isBlank()) {
            String path = SoftwareDirectoryService.normalizePath(form.getPath());
            this.requireNotDuplicated(path, id);
            exist.setPath(path);
        }
        if (form.getName() != null && !form.getName().isBlank()) {
            exist.setName(form.getName().trim());
        }
        if (form.getRecursive() != null) {
            exist.setRecursive(form.getRecursive());
        }
        if (form.getEnabled() != null) {
            exist.setEnabled(form.getEnabled());
        }
        if (form.getNote() != null) {
            exist.setNote(form.getNote());
        }
        this.directoryMapper.updateById(exist);
        this.eventService.publishDirectory(exist);
        return exist;
    }

    @Transactional(rollbackFor={Exception.class})
    public boolean delete(Long id) {
        SwDirectory exist = this.require(id);
        this.directoryMapper.deleteById(exist.getId());
        this.eventService.publishDirectory(Map.of("deleted", exist.getId()));
        return true;
    }

    public Map<String, Object> probe(Long id) throws IOException {
        SwDirectory dir = this.require(id);
        Path root = Path.of(dir.getPath(), new String[0]);
        List<Path> files = PackageScanner.scan(root, Boolean.TRUE.equals(dir.getRecursive()));
        LinkedHashMap<String, Object> result = new LinkedHashMap<String, Object>(6);
        result.put("path", root.toString());
        result.put("exists", Files.isDirectory(root, new LinkOption[0]));
        result.put("fileCount", files.size());
        result.put("sample", files.stream().limit(10L).map(path -> path.getFileName().toString()).toList());
        return result;
    }

    public SwJob scanAsync(SoftwareJobService jobService, Long directoryId) {
        SwDirectory dir = this.require(directoryId);
        String title = "扫描目录：" + dir.getName();
        return jobService.submitPlan(new SoftwareJobService.JobPlan("scan", title, "{\"directoryId\":" + dir.getId() + "}", ctx -> this.scanOne(ctx, dir)));
    }

    /** 按历史扫描任务 params 重建计划（进程重启后内存计划丢失时用）。 */
    SoftwareJobService.JobPlan rebuildScanPlan(SwJob source) {
        if (source == null || !"scan".equals(source.getType())) {
            return null;
        }
        String params = source.getParams() == null ? "{}" : source.getParams();
        Long directoryId = scanLongParam(params, "directoryId");
        if (directoryId == null) {
            // scan-all：params 为 {"directoryId":null}，重放为全部已启用目录扫描
            List<SwDirectory> dirs = this.listEnabled();
            return new SoftwareJobService.JobPlan("scan", source.getTitle(), params, ctx -> {
                ctx.setTotal(dirs.size());
                ScanSummary summary = new ScanSummary();
                for (SwDirectory dir : dirs) {
                    ctx.checkCancelled();
                    ctx.step("扫描：" + dir.getName());
                    try {
                        summary.add(this.scanOne(ctx, dir));
                    } catch (Exception e) {
                        ++summary.failed;
                        ctx.note("扫描失败：" + dir.getName() + " - " + e.getMessage());
                    }
                }
                ctx.result(summary.toJson());
                this.eventService.publishCatalog("scan-all");
            });
        }
        SwDirectory dir = this.get(directoryId);
        if (dir == null) {
            return null;
        }
        return new SoftwareJobService.JobPlan("scan", source.getTitle(), params, ctx -> this.scanOne(ctx, dir));
    }

    private static Long scanLongParam(String json, String key) {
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

    public SwJob scanAllAsync(SoftwareJobService jobService) {
        List<SwDirectory> dirs = this.listEnabled();
        String title = "扫描全部目录（" + dirs.size() + " 个）";
        return jobService.submitPlan(new SoftwareJobService.JobPlan("scan", title, "{\"directoryId\":null}", ctx -> {
            ctx.setTotal(dirs.size());
            ScanSummary summary = new ScanSummary();
            for (SwDirectory dir : dirs) {
                ctx.checkCancelled();
                ctx.step("扫描：" + dir.getName());
                try {
                    summary.add(this.scanOne(ctx, dir));
                }
                catch (Exception e) {
                    ++summary.failed;
                    ctx.note("扫描失败：" + dir.getName() + " - " + e.getMessage());
                }
            }
            ctx.result(summary.toJson());
            this.eventService.publishCatalog("scan-all");
        }));
    }

    public ScanSummary scanOne(SoftwareJobService.JobContext ctx, SwDirectory dir) throws IOException, InterruptedException {
        Path root = Path.of(dir.getPath(), new String[0]);
        List<Path> files = PackageScanner.scan(root, Boolean.TRUE.equals(dir.getRecursive()));
        this.repairEncodedNames();
        ctx.setTotal(files.size());
        HashMap<String, SwSoftware> softwareCache = new HashMap<String, SwSoftware>();
        HashMap<String, SwVersion> versionCache = new HashMap<String, SwVersion>();
        HashSet<Long> touchedSoftware = new HashSet<Long>();
        HashSet<String> seenFiles = new HashSet<String>();
        int created = 0;
        int updated = 0;
        int skipped = 0;
        for (Path path : files) {
            long size;
            ctx.checkCancelled();
            String fileName = path.getFileName().toString();
            ParsedPackage parsed = FileNameParser.parse(fileName);
            if (parsed.name() == null || parsed.name().isBlank()) {
                ++skipped;
                ctx.step("\u8df3\u8fc7\uff1a" + fileName);
                continue;
            }
            if (!parsed.hasVersion()) {
                ++skipped;
                ctx.step("\u65e0\u7248\u672c\uff1a" + fileName);
                continue;
            }
            seenFiles.add(path.toAbsolutePath().toString());
            SwSoftware software = softwareCache.computeIfAbsent(parsed.mergeKey(), key -> this.findOrCreateSoftware(parsed, dir));
            touchedSoftware.add(software.getId());
            String versionKey = software.getId() + "|" + parsed.version();
            SwVersion version = (SwVersion)versionCache.get(versionKey);
            if (version == null) {
                version = this.findVersion(software.getId(), parsed.version());
                if (version == null) {
                    version = new SwVersion();
                    version.setSoftwareId(software.getId());
                    version.setVersion(parsed.version());
                    version.setTag(null);
                    version.setSource("directory");
                    version.setPrerelease(SoftwareDirectoryService.isPrerelease(parsed.version()));
                    version.setDownloaded(0);
                    version.setSizeBytes(-1L);
                }
                versionCache.put(versionKey, version);
            }
            boolean existed = version.getId() != null;
            try {
                size = Files.size(path);
            }
            catch (IOException e) {
                size = -1L;
            }
            version.setFileName(fileName);
            version.setSizeBytes(size);
            version.setDownloaded(1);
            version.setFilePath(path.toAbsolutePath().toString());
            if (version.getSource() == null || version.getSource().isBlank()) {
                version.setSource("directory");
            }
            if (existed) {
                this.versionMapper.updateById(version);
                ++updated;
            } else {
                this.versionMapper.insert(version);
                ++created;
            }
            ctx.step("\u8bc6\u522b\uff1a" + fileName + " \u2192 " + parsed.name() + " " + parsed.version());
        }
        int missing = this.markMissingVersions(dir, seenFiles);
        for (Long softwareId : touchedSoftware) {
            this.refreshSoftwareSummary(softwareId);
        }
        dir.setLastScanAt(LocalDateTime.now());
        dir.setFileCount(files.size());
        this.directoryMapper.updateById(dir);
        ScanSummary scanSummary = new ScanSummary();
        scanSummary.directoryId = dir.getId();
        scanSummary.directoryName = dir.getName();
        scanSummary.files = files.size();
        scanSummary.created = created;
        scanSummary.updated = updated;
        scanSummary.skipped = skipped;
        scanSummary.missing = missing;
        this.eventService.publishCatalog("scan");
        log.info("[software-scan] \u76ee\u5f55 {} \u626b\u63cf\u5b8c\u6210: files={}, created={}, updated={}, missing={}", new Object[]{dir.getName(), files.size(), created, updated, missing});
        return scanSummary;
    }

    private int markMissingVersions(SwDirectory dir, Set<String> seenFiles) {
        String prefix = dir.getPath();
        List<SwVersion> downloaded = this.versionMapper.selectList(Wrappers.<SwVersion>lambdaQuery().eq(SwVersion::getDownloaded, (Object)1));
        int affected = 0;
        for (SwVersion version : downloaded) {
            String filePath = version.getFilePath();
            if (filePath == null || filePath.isBlank() || !SoftwareDirectoryService.normalizeForCompare(filePath).startsWith(SoftwareDirectoryService.normalizeForCompare(prefix)) || seenFiles.contains(filePath)) {
                continue;
            }
            version.setDownloaded(0);
            version.setFilePath(null);
            this.versionMapper.updateById(version);
            ++affected;
        }
        return affected;
    }

    private void refreshSoftwareSummary(Long softwareId) {
        SwSoftware software = (SwSoftware)this.softwareMapper.selectById(softwareId);
        if (software == null) {
            return;
        }
        List<SwVersion> versions = this.versionMapper.selectList(Wrappers.<SwVersion>lambdaQuery().eq(SwVersion::getSoftwareId, (Object)softwareId));
        String latest = null;
        int fileCount = 0;
        for (SwVersion version : versions) {
            if (version.getDownloaded() == null || version.getDownloaded() != 1) {
                continue;
            }
            ++fileCount;
            if (latest != null && VersionComparator.INSTANCE.compare(version.getVersion(), latest) <= 0) {
                continue;
            }
            latest = version.getVersion();
        }
        software.setLatestVersion(latest);
        software.setFileCount(fileCount);
        this.softwareMapper.updateById(software);
    }

    /**
     * 修复存量脏名：历史扫描可能把百分号编码的文件名当成软件名落库（如
     * {@code %E8%B0%B7...}）。这里一次性把 name/displayName 还原成可读文本；
     * 若还原后的名字已被另一行占用，只修 displayName 避免主键语义冲突。
     */
    private void repairEncodedNames() {
        List<SwSoftware> all;
        try {
            all = this.softwareMapper.selectList(null);
        } catch (Exception e) {
            log.warn("[software-scan] 读取软件清单失败，跳过脏名修复: {}", e.getMessage());
            return;
        }
        if (all == null || all.isEmpty()) {
            return;
        }
        HashSet<String> taken = new HashSet<String>();
        for (SwSoftware row : all) {
            if (row.getName() != null) {
                taken.add(row.getName());
            }
        }
        for (SwSoftware row : all) {
            String name = row.getName();
            String display = row.getDisplayName();
            String decodedName = SoftwareNames.decode(name);
            String decodedDisplay = SoftwareNames.decode(display);
            boolean nameDirty = name != null && !name.equals(decodedName);
            boolean displayDirty = display != null && !display.equals(decodedDisplay);
            if (!nameDirty && !displayDirty) {
                continue;
            }
            SwSoftware patch = new SwSoftware();
            patch.setId(row.getId());
            if (displayDirty) {
                patch.setDisplayName(decodedDisplay);
                row.setDisplayName(decodedDisplay);
            }
            if (nameDirty && !taken.contains(decodedName)) {
                patch.setName(decodedName);
                taken.remove(name);
                taken.add(decodedName);
                row.setName(decodedName);
            }
            try {
                this.softwareMapper.updateById(patch);
                log.info("[software-scan] 修复编码软件名: id={} {} -> {}", row.getId(), name, row.getName());
            } catch (Exception e) {
                log.warn("[software-scan] 修复编码软件名失败: id={} error={}", row.getId(), e.getMessage());
            }
        }
    }

    private SwSoftware findOrCreateSoftware(ParsedPackage parsed, SwDirectory dir) {        SwSoftware exist = (SwSoftware)this.softwareMapper.selectOne((((Wrappers.<SwSoftware>lambdaQuery().eq(SwSoftware::getName, (Object)parsed.name())).eq(SwSoftware::getPlatform, (Object)parsed.platform())).eq(SwSoftware::getArchitecture, (Object)parsed.architecture())).last("limit 1"));
        if (exist != null) {
            return exist;
        }
        SwSoftware software = new SwSoftware();
        software.setName(SoftwareNames.decode(parsed.name()));
        software.setDisplayName(SoftwareNames.decode(parsed.name()));
        software.setPlatform(parsed.platform());
        software.setArchitecture(parsed.architecture());
        software.setTags("[]");
        software.setFileCount(0);
        software.setStatus(1);
        software.setNote("\u6765\u6e90\u76ee\u5f55\uff1a" + dir.getName());
        this.softwareMapper.insert(software);
        return software;
    }

    private SwVersion findVersion(Long softwareId, String version) {
        return (SwVersion)this.versionMapper.selectOne(((Wrappers.<SwVersion>lambdaQuery().eq(SwVersion::getSoftwareId, (Object)softwareId)).eq(SwVersion::getVersion, (Object)version)).last("limit 1"));
    }

    private static boolean isPrerelease(String version) {
        if (version == null) {
            return false;
        }
        String lower = version.toLowerCase();
        return lower.contains("alpha") || lower.contains("beta") || lower.contains("rc") || lower.contains("preview") || lower.contains("snapshot");
    }

    private static String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("\u76ee\u5f55\u8def\u5f84\u4e0d\u80fd\u4e3a\u7a7a");
        }
        try {
            return Path.of(path.trim(), new String[0]).toAbsolutePath().normalize().toString();
        }
        catch (Exception e) {
            throw new IllegalArgumentException("\u76ee\u5f55\u8def\u5f84\u4e0d\u5408\u6cd5: " + path);
        }
    }

    private static String normalizeForCompare(String path) {
        return path.replace('\\', '/').toLowerCase();
    }

    private void requireNotDuplicated(String path, Long excludeId) {
        SwDirectory exist = (SwDirectory)this.directoryMapper.selectOne((Wrappers.<SwDirectory>lambdaQuery().eq(SwDirectory::getPath, (Object)path)).last("limit 1"));
        if (exist != null && !exist.getId().equals(excludeId)) {
            throw new IllegalArgumentException("\u76ee\u5f55\u5df2\u5b58\u5728: " + path);
        }
    }

    private SwDirectory require(Long id) {
        SwDirectory dir = (SwDirectory)this.directoryMapper.selectById(id);
        if (dir == null) {
            throw new IllegalArgumentException("\u76ee\u5f55\u4e0d\u5b58\u5728: " + id);
        }
        return dir;
    }

    @Generated
    public SoftwareDirectoryService(SwDirectoryMapper directoryMapper, SwSoftwareMapper softwareMapper, SwVersionMapper versionMapper, SoftwareEventService eventService) {
        this.directoryMapper = directoryMapper;
        this.softwareMapper = softwareMapper;
        this.versionMapper = versionMapper;
        this.eventService = eventService;
    }

    public static final class ScanSummary {
        private Long directoryId;
        private String directoryName;
        private int files;
        private int created;
        private int updated;
        private int skipped;
        private int missing;
        private int failed;

        void add(ScanSummary other) {
            this.files += other.files;
            this.created += other.created;
            this.updated += other.updated;
            this.skipped += other.skipped;
            this.missing += other.missing;
        }

        String toJson() {
            return "{\"files\":" + this.files + ",\"created\":" + this.created + ",\"updated\":" + this.updated + ",\"skipped\":" + this.skipped + ",\"missing\":" + this.missing + ",\"failed\":" + this.failed + "}";
        }

        public int files() {
            return this.files;
        }

        public int created() {
            return this.created;
        }

        public int updated() {
            return this.updated;
        }

        public int missing() {
            return this.missing;
        }

        public List<String> directories() {
            return new ArrayList<String>();
        }
    }
}

