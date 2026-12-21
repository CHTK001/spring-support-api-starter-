package com.chua.starter.server.support.perf.collector;

import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 性能采集器公用小工具（脚本单引号转义 / 摘要 / 错误摘要）。
 *
 * @author CH
 * @since 4.0.0.52
 */
final class PerfCollectSupport {

    private PerfCollectSupport() {
    }

    /**
     * POSIX 单引号转义。
     *
     * @param text 原文
     * @return 可安全拼进 sh 命令的片段（含外层单引号）
     */
    static String shQuote(String text) {
        String s = text == null ? "" : text;
        return "'" + s.replace("'", "'\\''") + "'";
    }

    /**
     * SHA-1 摘要（前 12 位十六进制），用于探针脚本文件名防缓存。
     *
     * @param bytes 字节
     * @return 12 位摘要
     */
    static String shortDigest(byte[] bytes) {
        try {
            String hex = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
            return hex.substring(0, 12);
        } catch (Exception e) {
            return "000000000000";
        }
    }

    /**
     * 异常一行的简短描述。
     *
     * @param e 异常
     * @return 描述
     */
    static String brief(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.isBlank()) {
            return e.getClass().getSimpleName();
        }
        return msg.length() > 180 ? msg.substring(0, 180) + "…" : msg;
    }

    /**
     * 文本首行（截断 160 字符）。
     *
     * @param text 文本
     * @return 首行；无内容返回空串
     */
    static String firstLine(String text) {
        if (text == null) {
            return "";
        }
        for (String line : text.split("\\r?\\n")) {
            if (!line.isBlank()) {
                String t = line.trim();
                return t.length() > 160 ? t.substring(0, 160) + "…" : t;
            }
        }
        return "";
    }
}
