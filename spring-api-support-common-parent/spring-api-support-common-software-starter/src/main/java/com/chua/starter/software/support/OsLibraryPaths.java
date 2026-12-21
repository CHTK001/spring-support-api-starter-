package com.chua.starter.software.support;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 当前操作系统的动态库目录推导。
 *
 * <p>「配置默认指向当前操作系统的 lib」的唯一实现：Windows 取 {@code SystemRoot\System32} /
 * {@code SysWOW64} / {@code java.home\bin}；Linux 取 {@code /usr/lib} 等；macOS 取 {@code /usr/lib} 等。
 * 供 {@code SoftwareLibraryService} 与下载链路共同使用，禁止各写一份推导。</p>
 */
public final class OsLibraryPaths {

    private OsLibraryPaths() {
    }

    /** 当前 OS 的候选动态库目录（顺序即优先级）。 */
    public static List<String> defaultPaths() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        ArrayList<String> paths = new ArrayList<>();
        if (os.contains("win")) {
            String systemRoot = System.getenv("SystemRoot");
            String base = systemRoot == null || systemRoot.isBlank() ? "C:\\Windows" : systemRoot;
            paths.add(Path.of(base, "System32").toString());
            paths.add(Path.of(base, "SysWOW64").toString());
            paths.add(Path.of(System.getProperty("java.home"), "bin").toString());
            return List.copyOf(paths);
        }
        if (os.contains("mac") || os.contains("darwin")) {
            paths.add("/usr/lib");
            paths.add("/usr/local/lib");
            paths.add(Path.of(System.getProperty("java.home"), "lib").toString());
            return List.copyOf(paths);
        }
        paths.add("/usr/lib");
        paths.add("/usr/lib64");
        paths.add("/lib");
        paths.add("/usr/local/lib");
        paths.add(Path.of(System.getProperty("java.home"), "lib").toString());
        return List.copyOf(paths);
    }

    /**
     * 取第一个真实存在的默认目录；全部不存在时回落到第一个候选，
     * 保证配置未填时也始终有可用的「当前 OS lib」指向。
     */
    public static String firstExistingOrFirst() {
        List<String> all = defaultPaths();
        for (String path : all) {
            if (Files.isDirectory(Path.of(path))) {
                return path;
            }
        }
        return all.get(0);
    }
}
