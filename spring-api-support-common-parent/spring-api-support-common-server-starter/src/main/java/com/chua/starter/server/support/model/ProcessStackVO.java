/*
 * Decompiled with CFR 0.152.
 */
package com.chua.starter.server.support.model;

import java.util.List;

public record ProcessStackVO(int pid, Long tid, boolean kernel, List<StackFrameVO> frames, String error) {

    public record StackFrameVO(String address, String module, String moduleOffset, String symbol) {
    }
}

