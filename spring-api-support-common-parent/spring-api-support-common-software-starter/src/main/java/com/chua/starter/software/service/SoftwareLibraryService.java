package com.chua.starter.software.service;

import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.entity.SwProvider;
import com.chua.starter.software.entity.SwVersion;
import com.chua.starter.software.support.OsLibraryPaths;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 动态库管理：库目录配置（默认当前操作系统 lib）、本机动态库查询与在线库下载编排。
 *
 * <p>下载复用 {@link SoftwareCatalogService} 的下载链路（目标目录 = 配置的库目录，默认当前 OS lib）；
 * 目录推导只认 {@link OsLibraryPaths}，禁止在本服务重写一套。</p>
 */
@Service
public class SoftwareLibraryService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareLibraryService.class);
    private final SoftwareSettingService settingService;
    private final SoftwareProviderService providerService;
    private final SoftwareCatalogService catalogService;

    public SoftwareLibraryService(SoftwareSettingService settingService,
                                  SoftwareProviderService providerService,
                                  SoftwareCatalogService catalogService) {
        this.settingService = settingService;
        this.providerService = providerService;
        this.catalogService = catalogService;
    }

    /** 动态库配置视图：dir 为已配置值（空串=自动），resolvedDir 为生效目录，osLibPaths 为当前 OS 候选。 */
    public LibraryConfigView config() {
        String configured = this.settingService.get(SoftwareSettingService.KEY_LIBRARY_DIR);
        String os = System.getProperty("os.name", "").trim();
        return new LibraryConfigView(os, configured == null ? "" : configured.trim(),
                this.catalogService.resolveLibraryDir(), OsLibraryPaths.defaultPaths());
    }

    /** 保存库目录：空串表示自动指向当前操作系统 lib。 */
    public LibraryConfigView setDir(String dir) {
        Map<String, String> values = new HashMap<>();
        values.put(SoftwareSettingService.KEY_LIBRARY_DIR, dir == null ? "" : dir.trim());
        this.settingService.save(values);
        return this.config();
    }

    /** 扫描生效库目录下的动态库文件（.dll / .so / .dylib），可关键字过滤。 */
    public List<LocalLibrary> scanLocal(String keyword) {
        String dir = this.catalogService.resolveLibraryDir();
        String keywordText = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        Path base = Path.of(dir);
        if (!Files.isDirectory(base)) {
            return List.of();
        }
        ArrayList<LocalLibrary> out = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(base)) {
            for (Path path : stream) {
                if (Files.isDirectory(path)) {
                    continue;
                }
                String name = path.getFileName().toString();
                if (!isLibraryFile(name)) {
                    continue;
                }
                if (!keywordText.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(keywordText)) {
                    continue;
                }
                long size = -1L;
                try {
                    size = Files.size(path);
                }
                catch (IOException ignored) {
                    // 文件被占用等：大小仍展示为未知
                }
                String modified = "";
                try {
                    modified = Files.getLastModifiedTime(path).toInstant().toString();
                }
                catch (IOException ignored) {
                    // 修改时间取不到则留空
                }
                out.add(new LocalLibrary(name, path.toString(), size, modified));
            }
        }
        catch (IOException e) {
            log.debug("[software-library] 扫描动态库目录失败: {} ({})", base, e.getMessage());
        }
        out.sort(Comparator.comparing(LocalLibrary::name, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    /** 列出已启用的在线动态库提供商（category=library）。 */
    public List<SwProvider> listOnline(String keyword) {
        String keywordText = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        ArrayList<SwProvider> out = new ArrayList<>();
        for (SwProvider provider : this.providerService.listEnabled()) {
            if (!"library".equalsIgnoreCase(provider.getCategory())) {
                continue;
            }
            if (!keywordText.isEmpty() && provider.getName() != null
                    && !provider.getName().toLowerCase(Locale.ROOT).contains(keywordText)) {
                continue;
            }
            out.add(provider);
        }
        out.sort(Comparator.comparing(SwProvider::getSort, Comparator.nullsLast(Comparator.naturalOrder())));
        return out;
    }

    /** 下载选中的动态库版本到配置的库目录（异步任务）。 */
    public SwJob download(List<Long> versionIds) {
        return this.catalogService.downloadLibrariesAsync(versionIds);
    }

    /** 列出一个在线动态库提供商名下软件的版本清单（先「检查更新」生成）。 */
    public List<SwVersion> listProviderVersions(Long providerId) {
        return this.catalogService.listProviderVersions(providerId);
    }

    private static boolean isLibraryFile(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".dll") || lower.endsWith(".so") || lower.endsWith(".dylib");
    }

    public record LibraryConfigView(String os, String dir, String resolvedDir, List<String> osLibPaths) {
        public LibraryConfigView {
            os = os == null ? "" : os;
            dir = dir == null ? "" : dir;
            resolvedDir = resolvedDir == null ? "" : resolvedDir;
            osLibPaths = osLibPaths == null ? List.of() : List.copyOf(osLibPaths);
        }
    }

    public record LocalLibrary(String name, String path, long sizeBytes, String modifiedAt) {
    }
}
