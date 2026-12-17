package com.chua.starter.software.support;

import java.nio.charset.StandardCharsets;

/**
 * 软件名规范化：把百分号编码（URL encoding）还原成可读文本。
 *
 * <p>软件名的来源之一是下载文件名/直链末段，若上游给出的是
 * {@code %E8%B0%B7%E6%AD%8C...} 这种编码串，直接落库并上屏就会变成一串百分号。
 * 这里只还原 {@code %HH} 三元组，**不把 {@code +} 当空格**（文件名里的加号是字面量），
 * 也不做任何超出编码还原的改写：无法解码的片段原样保留。</p>
 */
public final class SoftwareNames {

    private SoftwareNames() {
    }

    /** 是否含有可解码的 {@code %HH} 片段。 */
    public static boolean looksEncoded(String value) {
        if (value == null) {
            return false;
        }
        for (int i = 0; i + 2 < value.length(); i++) {
            if (value.charAt(i) == '%' && isHex(value.charAt(i + 1)) && isHex(value.charAt(i + 2))) {
                return true;
            }
        }
        return false;
    }

    /** 把 {@code %HH} 片段按 UTF-8 还原；非编码内容原样保留。 */
    public static String decode(String value) {
        if (value == null || value.isEmpty() || !looksEncoded(value)) {
            return value;
        }
        StringBuilder out = new StringBuilder(value.length());
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        int i = 0;
        while (i < value.length()) {
            char ch = value.charAt(i);
            if (ch == '%' && i + 2 < value.length() && isHex(value.charAt(i + 1)) && isHex(value.charAt(i + 2))) {
                bytes.write(Integer.parseInt(value.substring(i + 1, i + 3), 16));
                i += 3;
                continue;
            }
            flush(bytes, out);
            out.append(ch);
            i++;
        }
        flush(bytes, out);
        return out.toString();
    }

    private static void flush(java.io.ByteArrayOutputStream bytes, StringBuilder out) {
        if (bytes.size() == 0) {
            return;
        }
        out.append(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        bytes.reset();
    }

    private static boolean isHex(char ch) {
        return (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
    }
}
