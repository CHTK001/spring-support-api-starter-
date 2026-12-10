package com.chua.starter.software.dto;

public record JobQuery(int pageNum, int pageSize, String type, String state) {
    public JobQuery {
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 20;
        }
        if (pageSize > 200) {
            pageSize = 200;
        }
    }
}

