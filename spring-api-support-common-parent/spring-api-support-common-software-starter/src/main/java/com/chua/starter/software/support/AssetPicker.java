package com.chua.starter.software.support;

import com.chua.starter.software.support.PackageScanner;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AssetPicker {
    private AssetPicker() {
    }

    public static Candidate pick(List<Candidate> candidates, List<String> formats, String platform, String architecture) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        Candidate best = null;
        int bestScore = Integer.MIN_VALUE;
        for (Candidate candidate : candidates) {
            int score = AssetPicker.score(candidate, formats, platform, architecture);
            if (score <= bestScore) {
                continue;
            }
            bestScore = score;
            best = candidate;
        }
        return best;
    }

    public static int score(Candidate candidate, List<String> formats, String platform, String architecture) {
        if (candidate == null || candidate.name() == null) {
            return Integer.MIN_VALUE;
        }
        String name = candidate.name().toLowerCase(Locale.ROOT);
        int score = 0;
        String ext = AssetPicker.extension(name);
        if (formats != null && !formats.isEmpty()) {
            score += formats.contains(ext) ? 40 : -20;
        } else if (PackageScanner.PACKAGE_EXTENSIONS.contains(ext)) {
            score += 20;
        }
        if (platform != null && !platform.isBlank()) {
            for (String token : AssetPicker.platformTokens(platform)) {
                if (!name.contains(token)) {
                    continue;
                }
                score += 15;
                break;
            }
        }
        if (architecture != null && !architecture.isBlank()) {
            for (String token : AssetPicker.architectureTokens(architecture)) {
                if (!name.contains(token)) {
                    continue;
                }
                score += 15;
                break;
            }
        }
        if (name.contains("source") || name.contains("src") || name.endsWith(".sha256") || name.endsWith(".asc") || name.endsWith(".sig")) {
            score -= 60;
        }
        if (name.contains("debug") || name.contains("symbols")) {
            score -= 30;
        }
        return score;
    }

    public static String extension(String name) {
        int index = name.lastIndexOf(46);
        if (index < 0 || index == name.length() - 1) {
            return "";
        }
        return name.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private static List<String> platformTokens(String platform) {
        ArrayList<String> tokens = new ArrayList<String>();
        switch (platform.toLowerCase(Locale.ROOT)) {
            case "windows": {
                tokens.addAll(List.of("win", "windows", "exe", "msi"));
                break;
            }
            case "linux": {
                tokens.addAll(List.of("linux", "deb", "rpm", "tar.gz", "appimage"));
                break;
            }
            case "macos": 
            case "mac": {
                tokens.addAll(List.of("mac", "macos", "osx", "dmg", "darwin"));
                break;
            }
            case "android": {
                tokens.add("android");
                break;
            }
            default: {
                tokens.add(platform.toLowerCase(Locale.ROOT));
            }
        }
        return tokens;
    }

    private static List<String> architectureTokens(String architecture) {
        ArrayList<String> tokens = new ArrayList<String>();
        switch (architecture.toLowerCase(Locale.ROOT)) {
            case "x64": {
                tokens.addAll(List.of("x64", "amd64", "win64", "x86_64", "64"));
                break;
            }
            case "x86": {
                tokens.addAll(List.of("x86", "win32", "i386", "i686", "32"));
                break;
            }
            case "arm64": {
                tokens.addAll(List.of("arm64", "aarch64"));
                break;
            }
            default: {
                tokens.add(architecture.toLowerCase(Locale.ROOT));
            }
        }
        return tokens;
    }

    public record Candidate(String name, String url, long size) {
    }
}

