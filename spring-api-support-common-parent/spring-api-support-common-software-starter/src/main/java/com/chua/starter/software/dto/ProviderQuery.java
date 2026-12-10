package com.chua.starter.software.dto;

public record ProviderQuery(int pageNum, int pageSize, String keyword, String category, Integer enabled) {
    public ProviderQuery {
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
        if (pageSize > 200) {
            pageSize = 200;
        }
    }
}

