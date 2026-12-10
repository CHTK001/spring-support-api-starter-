/*
 * Decompiled with CFR 0.152.
 */
package com.chua.starter.server.support.model;

import java.util.List;

public record ProcessDetailVO(int pid, Integer ppid, String name, Integer sessionId, String user, Integer uid, Integer gid, String status, Integer priority, String priorityClass, Long startTimeMs, Long runTimeSec, Boolean wow64, Boolean elevated, Boolean protectedProcess, Double cpuUsage, Long rss, Long virtualMemory, Long privateBytes, Long sharedBytes, Integer threadCount, Integer handleCount, Long ioReadBytes, Long ioWrittenBytes, Long ioReadCount, Long ioWriteCount, String commandLine, List<String> args, String exePath, String cwd) {
}

