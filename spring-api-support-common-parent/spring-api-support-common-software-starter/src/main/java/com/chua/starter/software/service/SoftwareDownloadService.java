package com.chua.starter.software.service;

import com.chua.common.support.network.download.DownloadResult;
import com.chua.common.support.network.download.Downloader;
import com.chua.starter.software.entity.SwDirectory;
import com.chua.starter.software.entity.SwSoftware;
import com.chua.starter.software.entity.SwVersion;
import com.chua.starter.software.service.SoftwareJobService;
import com.chua.starter.software.service.SoftwareSettingService;
import com.chua.starter.software.support.FileNameParser;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SoftwareDownloadService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareDownloadService.class);
    private final SoftwareSettingService settingService;

    public SoftwareDownloadService(SoftwareSettingService settingService) {
        this.settingService = settingService;
    }

    public DownloadOutcome download(SwSoftware software, SwVersion version, SwDirectory dir, SoftwareJobService.JobContext ctx) throws IOException {
        long size;
        String url = version.getDownloadUrl();
        if (url == null || url.isBlank()) {
            throw new IOException("\u7248\u672c\u7f3a\u5c11\u4e0b\u8f7d\u76f4\u94fe: " + version.getVersion());
        }
        Path targetDir = Path.of(dir.getPath(), new String[0]);
        if (!Files.isDirectory(targetDir, new LinkOption[0])) {
            throw new IOException("\u8f6f\u4ef6\u76ee\u5f55\u4e0d\u5b58\u5728: " + String.valueOf(targetDir));
        }
        String remoteName = SoftwareDownloadService.resolveFileName(version, url);
        String fileName = this.applyNameStyle(software, version, remoteName);
        int segments = this.settingService.getBoolean("software.download.segmented") ? this.settingService.getInt("software.download.segments") : 1;
        Downloader downloader = Downloader.create().url(url).target(targetDir).filename(fileName).concurrency(segments).partPrefix(this.settingService.get("software.download.part-prefix")).connectTimeout(this.settingService.getInt("software.http.connect-timeout-seconds") * 1000).readTimeout(this.settingService.getInt("software.http.read-timeout-seconds") * 1000).forceDownload(false).showProgress(false).progressListener((downloaded, total) -> ctx.progress(downloaded, total)).cancelCheck(() -> ctx.cancelled());
        Proxy proxy = this.resolveProxy();
        if (proxy != null) {
            downloader.proxy(proxy);
        }
        long timeoutMillis = this.settingService.getLong("software.download.timeout-seconds") * 1000L;
        long expireAt = System.currentTimeMillis() + timeoutMillis;
        downloader.cancelCheck(() -> ctx.cancelled() || System.currentTimeMillis() > expireAt);
        DownloadResult result = downloader.execute();
        if (result == null || !result.isSuccess()) {
            String reason;
            String string = reason = result == null ? "\u4e0b\u8f7d\u5668\u672a\u8fd4\u56de\u7ed3\u679c" : result.getReason();
            if (ctx.cancelled()) {
                throw new IOException("\u4efb\u52a1\u5df2\u53d6\u6d88");
            }
            if (System.currentTimeMillis() > expireAt) {
                throw new IOException("\u4e0b\u8f7d\u8d85\u65f6\uff08\u8d85\u8fc7 " + this.settingService.getLong("software.download.timeout-seconds") + " \u79d2\uff09");
            }
            throw new IOException("\u4e0b\u8f7d\u5931\u8d25: " + (reason == null ? "\u672a\u77e5\u539f\u56e0" : reason));
        }
        Path file = result.getFile() == null ? targetDir.resolve(fileName) : result.getFile();
        try {
            size = Files.size(file);
        }
        catch (IOException e) {
            size = -1L;
        }
        return new DownloadOutcome(file.toAbsolutePath().toString(), size, result.isSkipped());
    }

    private static String resolveFileName(SwVersion version, String url) {
        int slash;
        if (version.getFileName() != null && !version.getFileName().isBlank()) {
            return version.getFileName().trim();
        }
        String path = url;
        int query = path.indexOf(63);
        if (query >= 0) {
            path = path.substring(0, query);
        }
        String name = (slash = path.lastIndexOf(47)) >= 0 ? path.substring(slash + 1) : path;
        return name.isBlank() ? "software-" + version.getVersion() : name;
    }

    private String applyNameStyle(SwSoftware software, SwVersion version, String remoteName) {
        String style = this.settingService.get("software.download.name-style");
        if (!"parsed".equalsIgnoreCase(style)) {
            return remoteName;
        }
        String extension = "";
        int dot = remoteName.lastIndexOf(46);
        if (dot > 0 && dot < remoteName.length() - 1) {
            extension = remoteName.substring(dot);
        }
        String name = software == null || software.getName() == null ? "software" : software.getName();
        String platform = software == null ? "windows" : software.getPlatform();
        String architecture = software == null ? "any" : software.getArchitecture();
        String base = FileNameParser.normalize(name) + "-" + version.getVersion() + "-" + platform + "-" + architecture;
        return base.replaceAll("[\\\\/:*?\"<>|\\s]+", "-") + extension;
    }

    private Proxy resolveProxy() {
        String value = this.settingService.get("software.http.proxy");
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        int index = text.lastIndexOf(58);
        if (index <= 0 || index == text.length() - 1) {
            return null;
        }
        try {
            String host = text.substring(0, index);
            int port = Integer.parseInt(text.substring(index + 1).trim());
            return new Proxy(Proxy.Type.HTTP, new InetSocketAddress(host, port));
        }
        catch (RuntimeException e) {
            log.warn("[software-download] \u4ee3\u7406\u914d\u7f6e\u4e0d\u5408\u6cd5: {}", (Object)text);
            return null;
        }
    }

    public record DownloadOutcome(String filePath, long size, boolean skipped) {
    }
}

