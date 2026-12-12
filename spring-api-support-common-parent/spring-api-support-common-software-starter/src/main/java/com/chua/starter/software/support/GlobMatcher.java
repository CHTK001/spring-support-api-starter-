package com.chua.starter.software.support;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class GlobMatcher {
    private GlobMatcher() {
    }

    public static boolean anyMatch(List<String> patterns, String text) {
        if (patterns == null || patterns.isEmpty()) {
            return true;
        }
        if (text == null) {
            return false;
        }
        for (String pattern : patterns) {
            if (!GlobMatcher.matches(pattern, text)) {
                continue;
            }
            return true;
        }
        return false;
    }

    public static boolean matches(String pattern, String text) {
        if (pattern == null || pattern.isBlank()) {
            return true;
        }
        return GlobMatcher.compile(pattern).matcher(text.toLowerCase(Locale.ROOT)).matches();
    }

    public static Pattern compile(String pattern) {
        StringBuilder regex = new StringBuilder();
        block4: for (int i = 0; i < pattern.length(); ++i) {
            char c = pattern.charAt(i);
            switch (c) {
                case '*': {
                    regex.append(".*");
                    continue block4;
                }
                case '?': {
                    regex.append('.');
                    continue block4;
                }
                default: {
                    regex.append(Pattern.quote(String.valueOf(c)));
                }
            }
        }
        return Pattern.compile(regex.toString(), 2);
    }
}

