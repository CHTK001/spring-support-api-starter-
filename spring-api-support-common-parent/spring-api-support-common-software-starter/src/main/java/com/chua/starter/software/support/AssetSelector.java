package com.chua.starter.software.support;

import com.chua.starter.software.support.AssetPicker;
import com.chua.starter.software.support.PackageScanner;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class AssetSelector {
    private AssetSelector() {
    }

    public static boolean accepts(String value, List<String> formats, String platform, String architecture) {
        String path = AssetSelector.pathOf(value);
        if (path == null) {
            return false;
        }
        if (AssetSelector.token(path, "source", "sources", "sourcecode", "src", "checksum", "sha256", "amalgamation", "autoconf", "preprocessed", ".asc", ".sig", ".sha")) {
            return false;
        }
        boolean wantsWindows = platform != null && platform.toLowerCase(Locale.ROOT).contains("win");
        boolean wantsLinux = platform != null && platform.toLowerCase(Locale.ROOT).contains("linux");
        boolean wantsMac = platform != null && (platform.toLowerCase(Locale.ROOT).contains("mac") || platform.toLowerCase(Locale.ROOT).contains("darwin") || platform.toLowerCase(Locale.ROOT).equals("osx"));
        boolean assetWindows = AssetSelector.token(path, "win", "windows", "win32", "win64");
        boolean assetLinux = AssetSelector.token(path, "linux", "ubuntu", "debian", "rpm", "deb", "appimage");
        boolean assetMac = AssetSelector.token(path, "mac", "macos", "darwin", "osx", "dmg");
        if (AssetSelector.token(path, "android", "ios") && (wantsWindows || wantsLinux || wantsMac)) {
            return false;
        }
        if (wantsWindows && (assetLinux || assetMac) || wantsLinux && (assetWindows || assetMac) || wantsMac && (assetWindows || assetLinux)) {
            return false;
        }
        if ((wantsLinux || wantsMac) && (path.endsWith(".exe") || path.endsWith(".msi"))) {
            return false;
        }
        String arch = architecture == null ? "" : architecture.toLowerCase(Locale.ROOT);
        boolean wantsArm64 = arch.contains("arm64") || arch.contains("aarch64");
        boolean wantsX64 = arch.contains("x64") || arch.contains("amd64") || arch.contains("x86_64");
        boolean wantsX86 = !wantsX64 && (arch.equals("x86") || arch.contains("i386") || arch.contains("i686"));
        boolean assetArm64 = AssetSelector.token(path, "arm64", "aarch64", "winarm64");
        boolean assetX64 = AssetSelector.token(path, "x64", "amd64", "x86_64", "x86-64", "win64");
        boolean assetX86 = AssetSelector.token(path.replace("x86_64", "x64").replace("x86-64", "x64"), "x86", "win32", "i386", "i686", "ia32");
        boolean universal = AssetSelector.token(path, "universal", "universal2", "noarch", "all");
        if (!universal) {
            if (wantsArm64 && (assetX64 || assetX86)) {
                return false;
            }
            if (wantsX64 && (assetArm64 || assetX86)) {
                return false;
            }
            if (wantsX86 && (assetArm64 || assetX64)) {
                return false;
            }
        }
        if (formats == null || formats.isEmpty()) {
            return PackageScanner.PACKAGE_EXTENSIONS.contains(AssetPicker.extension(path));
        }
        for (String format : formats) {
            if (format == null || format.isBlank()) continue;
            Object normalized = format.toLowerCase(Locale.ROOT).trim();
            if (!((String)normalized).startsWith(".")) {
                normalized = "." + (String)normalized;
            }
            if (!path.endsWith((String)normalized)) continue;
            return true;
        }
        return false;
    }

    public static int score(String value) {
        int score;
        String path = AssetSelector.pathOf(value);
        if (path == null) {
            return Integer.MIN_VALUE;
        }
        int n = score = AssetSelector.token(path, "x64", "amd64", "x86_64", "x86-64", "win64", "arm64", "aarch64") ? 4 : 0;
        if (path.endsWith(".exe") || path.endsWith(".msi")) {
            score += 2;
        }
        if (!AssetSelector.token(path, "debug", "symbols", "pdb")) {
            ++score;
        }
        return score;
    }

    private static String pathOf(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            String path = value.contains("://") ? URI.create(value).getPath() : value;
            return path == null ? null : path.toLowerCase(Locale.ROOT);
        }
        catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean token(String value, String ... tokens) {
        for (String token : tokens) {
            if (!Pattern.compile("(^|[/_.-])" + Pattern.quote(token) + "(?=$|[/_.-])").matcher(value).find()) continue;
            return true;
        }
        return false;
    }
}

