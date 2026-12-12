package com.chua.starter.software.support;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VersionComparator
implements Comparator<String> {
    public static final VersionComparator INSTANCE = new VersionComparator();
    private static final Pattern SEGMENT = Pattern.compile("\\d+|[^\\d]+");

    private VersionComparator() {
    }

    @Override
    public int compare(String left, String right) {
        String r;
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return -1;
        }
        if (right == null) {
            return 1;
        }
        String l = left.trim();
        if (l.equalsIgnoreCase(r = right.trim())) {
            return 0;
        }
        List<String> ls = VersionComparator.segments(l);
        List<String> rs = VersionComparator.segments(r);
        int size = Math.max(ls.size(), rs.size());
        for (int i = 0; i < size; ++i) {
            String a = i < ls.size() ? ls.get(i) : "0";
            String b = i < rs.size() ? rs.get(i) : "0";
            boolean an = VersionComparator.isNumber(a);
            boolean bn = VersionComparator.isNumber(b);
            int result = an && bn ? VersionComparator.compareNumber(a, b) : (an ? 1 : (bn ? -1 : a.compareToIgnoreCase(b)));
            if (result == 0) {
                continue;
            }
            return result;
        }
        return 0;
    }

    private static int compareNumber(String left, String right) {
        String a = VersionComparator.stripLeadingZeros(left);
        String b = VersionComparator.stripLeadingZeros(right);
        if (a.length() != b.length()) {
            return Integer.compare(a.length(), b.length());
        }
        return a.compareTo(b);
    }

    private static String stripLeadingZeros(String value) {
        int index;
        for (index = 0; index < value.length() - 1 && value.charAt(index) == '0'; ++index) {
        }
        return value.substring(index);
    }

    private static boolean isNumber(String value) {
        for (int i = 0; i < value.length(); ++i) {
            if (Character.isDigit(value.charAt(i))) {
                continue;
            }
            return false;
        }
        return !value.isEmpty();
    }

    private static List<String> segments(String value) {
        ArrayList<String> out = new ArrayList<String>();
        Matcher matcher = SEGMENT.matcher(value.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String segment = matcher.group();
            if (segment.isBlank()) {
                continue;
            }
            out.add(segment);
        }
        return out;
    }
}

