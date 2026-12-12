package com.chua.starter.software.dto;

import java.util.List;

/**
 * 版本批量操作请求（批量下载 / 批量删文件 / 批量删记录共用）。
 *
 * @param versionIds  版本主键集合
 * @param directoryId 目标目录（批量下载时用，空表示后端默认已启用目录）
 */
public record VersionBatchRequest(List<Long> versionIds, Long directoryId) {
    public VersionBatchRequest {
        versionIds = versionIds == null ? List.of() : List.copyOf(versionIds);
    }
}
