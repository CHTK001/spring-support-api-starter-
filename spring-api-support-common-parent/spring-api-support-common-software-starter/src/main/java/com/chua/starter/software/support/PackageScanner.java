package com.chua.starter.software.support;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class PackageScanner {
    public static final Set<String> PACKAGE_EXTENSIONS = Set.of("exe", "msi", "msix", "appx", "zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "xz", "dmg", "pkg", "deb", "rpm", "apk", "jar", "iso", "cab");
    public static final Set<String> SKIP_DIRECTORIES = Set.of(".updater", ".git", ".svn", "target", "node_modules", "temp", "tmp", ".cache");
    private static final int MAX_FILES = 200000;

    private PackageScanner() {
    }

    public static List<Path> scan(Path root, boolean recursive) throws IOException {
        if (root == null || !Files.isDirectory(root, new LinkOption[0])) {
            throw new IOException("\u8f6f\u4ef6\u76ee\u5f55\u4e0d\u5b58\u5728\u6216\u4e0d\u662f\u76ee\u5f55: " + String.valueOf(root));
        }
        ArrayList<Path> out = new ArrayList<Path>();
        int depth = recursive ? Integer.MAX_VALUE : 1;
        try (Stream<Path> stream = Files.walk(root, depth, new FileVisitOption[0]);){
            stream.filter(x$0 -> Files.isRegularFile(x$0, new LinkOption[0])).filter(PackageScanner::isPackage).filter(path -> !PackageScanner.inSkippedDirectory(root, path)).sorted().limit(200000L).forEach(out::add);
        }
        return out;
    }

    public static boolean isPackage(Path path) {
        String name = path.getFileName().toString();
        int index = name.lastIndexOf(46);
        if (index <= 0 || index == name.length() - 1) {
            return false;
        }
        String ext = name.substring(index + 1).toLowerCase();
        if (PACKAGE_EXTENSIONS.contains(ext)) {
            return !name.contains(".part") && !name.endsWith(".parts");
        }
        return false;
    }

    public static boolean inSkippedDirectory(Path root, Path path) {
        Path relative;
        try {
            relative = root.relativize(path);
        }
        catch (IllegalArgumentException e) {
            return false;
        }
        for (Path part : relative) {
            if (!SKIP_DIRECTORIES.contains(part.toString().toLowerCase())) {
                continue;
            }
            return true;
        }
        return false;
    }
}

