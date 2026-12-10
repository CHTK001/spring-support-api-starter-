/*
 * Decompiled with CFR 0.152.
 */
package com.chua.starter.server.support.model;

public record DiskIoRowVO(String name, Long readBytes, Long writtenBytes, Long readCount, Long writeCount, Long queueDepth) {
}

