/*
 * Decompiled with CFR 0.152.
 */
package com.chua.starter.server.support.model;

public record FindQuery(String keyword, String kind, Integer limit) {
    public static final int DEFAULT_LIMIT = 200;
    public static final int MAX_LIMIT = 500;

    public FindQuery {
        keyword = keyword == null ? "" : keyword.trim();
        String string = kind = kind == null || kind.isBlank() ? "all" : kind.trim();
        if (limit == null || limit <= 0) {
            limit = 200;
        } else if (limit > 500) {
            limit = 500;
        }
    }
}

