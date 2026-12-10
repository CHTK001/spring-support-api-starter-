package com.chua.starter.software.dto;

public record SoftwareQuery(int pageNum, int pageSize, String keyword, String platform, String architecture, String tag, Integer status) {
    public SoftwareQuery {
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

