package com.chua.starter.software.service;

import com.chua.common.support.network.download.DownloadResult;
import com.chua.common.support.network.download.Downloader;
import com.chua.starter.software.entity.SwDirectory;
import com.chua.starter.software.entity.SwSoftware;
import com.chua.starter.software.entity.SwVersion;
import com.chua.starter.software.service.SoftwareJobService;
import com.chua.starter.software.service.SoftwareSettingService;
import com.chua.starter.software.support.FileNameParser;
import com.chua.starter.software.support.SoftwareAccelerator;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SoftwareDownloadService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareDownloadService.class);
    private final SoftwareSettingService settingService;
    private final SoftwareAccelerator accelerator;

    public SoftwareDownloadService(SoftwareSettingService settingService, SoftwareAccelerator accelerator) {
        this.settingService = settingService;
        this.accelerator = accelerator;
    }

    public DownloadOutcome download(SwSoftware software, SwVersion version, SwDirectory dir, SoftwareJobService.JobContext ctx) throws IOException {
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
        List<String> candidates = this.accelerator.candidates(url);
        IOException failure = null;
        for (int index = 0; index < candidates.size(); index++) {
            String candidate = candidates.get(index);
            try {
                DownloadOutcome outcome = this.downloadOne(software, version, targetDir, fileName, candidate, ctx);
                if (index > 0) {
                    log.info("[software-download] \u5df2\u6539\u7528\u5019\u9009\u5730\u5740\u5b8c\u6210\u4e0b\u8f7d: {} {}", version.getVersion(), SoftwareDownloadService.hostOf(candidate));
                    ctx.note("\u52a0\u901f\u56de\u9000\u540e\u4e0b\u8f7d\u6210\u529f\uff1a" + version.getVersion());
                }
                return outcome;
            }
            catch (IOException e) {
                failure = e;
                if (ctx.cancelled()) {
                    throw e;
                }
                this.cleanup(targetDir, fileName);
                if (index + 1 < candidates.size()) {
                    log.warn("[software-download] \u4e0b\u8f7d\u5730\u5740\u5931\u8d25\uff0c\u6539\u7528\u4e0b\u4e00\u4e2a\u5019\u9009: {} ({})", SoftwareDownloadService.hostOf(candidate), e.getMessage());
                }
            }
        }
        throw failure == null ? new IOException("\u4e0b\u8f7d\u5931\u8d25: \u65e0\u53ef\u7528\u5730\u5740") : failure;
    }

    /**
     * 按单一地址下载一次；失败抛出 {@link IOException}，由调用方决定是否换下一个候选地址。
     *
     * @param software 软件
     * @param version  版本
     * @param targetDir 目标目录
     * @param fileName  落盘文件名
     * @param url       本次使用的下载地址
     * @param ctx       任务上下文（进度与取消）
     * @return 下载结果
     * @throws IOException 下载失败
     */
    private DownloadOutcome downloadOne(SwSoftware software, SwVersion version, Path targetDir, String fileName, String url, SoftwareJobService.JobContext ctx) throws IOException {
        long size;
        int segments = this.settingService.getBoolean("software.download.segmented")
                ? Math.min(this.settingService.getInt("software.download.segments"), 2)
                : 1;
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
        String actualSha256 = this.sha256Hex(file, ctx);
        String expectedSha256 = normalizeSha256(version.getSha256());
        if (expectedSha256 != null && !expectedSha256.equals(actualSha256)) {
            this.cleanup(targetDir, fileName);
            throw new IOException("下载文件摘要校验失败: " + version.getVersion() + "（期望 " + expectedSha256 + "，实际 " + actualSha256 + "）");
        }
        if (expectedSha256 == null && actualSha256 != null) {
            ctx.note("已记录下载文件摘要：" + version.getVersion());
        }
        return new DownloadOutcome(file.toAbsolutePath().toString(), size, result.isSkipped(), actualSha256);
    }

    /**
     * 候选地址切换前清理上一轮残留：目标文件与分片临时文件，避免「半截文件被当成已存在」跳过下载。
     *
     * @param targetDir 目标目录
     * @param fileName  目标文件名
     */
    /**
     * 计算落盘文件 SHA-256（流式读取，不把整文件读入内存）；取消时中止。
     *
     * @param file 待校验文件
     * @param ctx 任务上下文（取消检查）
     * @return 小写十六进制摘要；文件不可读时返回 null（由调用方按无摘要处理）
     */
    private String sha256Hex(Path file, SoftwareJobService.JobContext ctx) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        }
        catch (NoSuchAlgorithmException e) {
            throw new IOException("JVM 不支持 SHA-256", e);
        }
        byte[] buffer = new byte[8192];
        try (InputStream input = Files.newInputStream(file)) {
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (ctx.cancelled()) {
                    throw new IOException("任务已取消");
                }
                if (read > 0) {
                    digest.update(buffer, 0, read);
                }
            }
        }
        catch (IOException e) {
            if (ctx.cancelled()) {
                throw e;
            }
            log.warn("[software-download] 计算文件摘要失败: {} ({})", file, e.getMessage());
            return null;
        }
        return HexFormat.of().formatHex(digest.digest()).toLowerCase(Locale.ROOT);
    }

    private static String normalizeSha256(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("sha256:")) {
            normalized = normalized.substring("sha256:".length());
        }
        return normalized.matches("[0-9a-f]{64}") ? normalized : null;
    }

    private void cleanup(Path targetDir, String fileName) {
        String prefix = this.settingService.get("software.download.part-prefix");
        if (prefix == null) {
            prefix = "temp_";
        }
        this.deleteWithRetry(targetDir.resolve(fileName));
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(targetDir)) {
            for (Path path : stream) {
                String name = path.getFileName().toString();
                if (name.startsWith(prefix) && name.contains(fileName)) {
                    this.deleteWithRetry(path);
                }
            }
        }
        catch (IOException e) {
            log.debug("[software-download] \u6e05\u7406\u5206\u7247\u6b8b\u7559\u5931\u8d25: {}", e.getMessage());
        }
    }

    /**
     * 删除失败（文件被占用）时短暂重试：上一次分片下载的线程可能还在收尾，立即删会撞文件锁。
     *
     * @param path 待删文件
     */
    private void deleteWithRetry(Path path) {
        for (int attempt = 0; attempt < 6; attempt++) {
            try {
                Files.deleteIfExists(path);
                return;
            }
            catch (IOException e) {
                if (attempt == 5) {
                    log.debug("[software-download] \u5220\u9664\u6b8b\u7559\u6587\u4ef6\u5931\u8d25: {} ({})", path, e.getMessage());
                    return;
                }
                try {
                    Thread.sleep(300L);
                }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private static String hostOf(String url) {
        try {
            String host = java.net.URI.create(url).getHost();
            return host == null ? url : host;
        }
        catch (RuntimeException e) {
            return url;
        }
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

    public record DownloadOutcome(String filePath, long size, boolean skipped, String sha256) {

        public DownloadOutcome(String filePath, long size, boolean skipped) {
            this(filePath, size, skipped, null);
        }
    }
}

