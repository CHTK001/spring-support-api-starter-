package com.chua.starter.software.support;

import com.chua.starter.software.support.ParsedPackage;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FileNameParser {
    private static final Pattern DOTTED_VERSION = Pattern.compile("(?i)(?:^|[\\s_\\-.(])(v?\\d+(?:\\.\\d+){1,3})(?=$|[\\s_\\-.)])");
    private static final Pattern COMPACT_VERSION = Pattern.compile("(?i)(?:^|[\\s_\\-.(])(v?(\\d{3,})(?![\\d.]))(?=$|[\\s_\\-.)])");
    private static final String[][] ARCHITECTURES = new String[][]{{"x86_64", "x64"}, {"amd64", "x64"}, {"aarch64", "arm64"}, {"arm64", "arm64"}, {"win64", "x64"}, {"win32", "x86"}, {"x86", "x86"}, {"i386", "x86"}, {"i686", "x86"}, {"64bit", "x64"}, {"32bit", "x86"}, {"universal", "any"}};
    private static final String[][] PLATFORMS = new String[][]{{"windows", "windows"}, {"win64", "windows"}, {"win32", "windows"}, {"win", "windows"}, {"linux", "linux"}, {"ubuntu", "linux"}, {"debian", "linux"}, {"macos", "macos"}, {"osx", "macos"}, {"darwin", "macos"}, {"mac", "macos"}, {"android", "android"}, {"ios", "ios"}};
    private static final Pattern EDGE_SEPARATORS = Pattern.compile("^[\\s_.\\-+()\\[\\]]+|[\\s_.\\-+()\\[\\]]+$");
    private static final Pattern BLANKS = Pattern.compile("\\s{2,}");

    private FileNameParser() {
    }

    public static ParsedPackage parse(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return new ParsedPackage("", null, "windows", "any", "");
        }
        // 上游可能给百分号编码的文件名（%E8%B0%B7...），先还原再解析，否则软件名会以编码串落库
        String base = FileNameParser.stripExtension(SoftwareNames.decode(fileName.trim()));
        String lower = base.toLowerCase();
        String platform = null;
        for (String[] entry : PLATFORMS) {
            if (!FileNameParser.containsToken(lower, entry[0])) {
                continue;
            }
            platform = entry[1];
            break;
        }
        String architecture = null;
        for (String[] entry : ARCHITECTURES) {
            if (!FileNameParser.containsToken(lower, entry[0])) {
                continue;
            }
            architecture = entry[1];
            break;
        }
        String version = null;
        String tag = null;
        int versionStart = -1;
        int versionEnd = -1;
        Matcher dotted = DOTTED_VERSION.matcher(base);
        if (dotted.find()) {
            tag = dotted.group(1);
            version = FileNameParser.normalize(tag);
            versionStart = dotted.start(1);
            versionEnd = dotted.end(1);
        } else {
            Matcher compact = COMPACT_VERSION.matcher(base);
            if (compact.find()) {
                tag = compact.group(1);
                version = FileNameParser.normalize(tag);
                versionStart = compact.start(1);
                versionEnd = compact.end(1);
            }
        }
        String namePart = versionStart >= 0 ? base.substring(0, versionStart) : base;
        String name = FileNameParser.cleanName(namePart, platform, architecture);
        if (name.isEmpty()) {
            name = FileNameParser.cleanName(base, platform, architecture);
        }
        if (name.isEmpty()) {
            name = base;
        }
        String remainder = versionEnd >= 0 && versionEnd < base.length() ? base.substring(versionEnd) : "";
        return new ParsedPackage(name, version, platform == null ? "windows" : platform, architecture == null ? "any" : architecture, remainder);
    }

    public static String stripExtension(String fileName) {
        int index = fileName.lastIndexOf(46);
        return index > 0 ? fileName.substring(0, index) : fileName;
    }

    public static String normalize(String version) {
        if (version == null) {
            return null;
        }
        String value = version.trim();
        if ((value.startsWith("v") || value.startsWith("V")) && value.length() > 1 && Character.isDigit(value.charAt(1))) {
            value = value.substring(1);
        }
        return value;
    }

    private static String cleanName(String raw, String platform, String architecture) {
        String value = raw;
        for (String[] entry : PLATFORMS) {
            value = FileNameParser.replaceToken(value, entry[0], " ");
        }
        for (String[] entry : ARCHITECTURES) {
            value = FileNameParser.replaceToken(value, entry[0], " ");
        }
        value = value.replaceAll("(?i)\\b(setup|installer|install|portable|full|bin)\\b", " ");
        value = EDGE_SEPARATORS.matcher(value).replaceAll("");
        value = BLANKS.matcher(value).replaceAll(" ").trim();
        return value;
    }

    private static boolean containsToken(String lower, String token) {
        int index = lower.indexOf(token);
        while (index >= 0) {
            boolean endOk;
            int end = index + token.length();
            boolean startOk = index == 0 || !Character.isLetterOrDigit(lower.charAt(index - 1));
            boolean bl = endOk = end >= lower.length() || !Character.isLetterOrDigit(lower.charAt(end));
            if (startOk && endOk) {
                return true;
            }
            index = lower.indexOf(token, index + 1);
        }
        return false;
    }

    private static String replaceToken(String value, String token, String replacement) {
        Pattern pattern = Pattern.compile("(?i)(?<![a-z0-9])" + Pattern.quote(token) + "(?![a-z0-9])");
        return pattern.matcher(value).replaceAll(replacement);
    }
}

