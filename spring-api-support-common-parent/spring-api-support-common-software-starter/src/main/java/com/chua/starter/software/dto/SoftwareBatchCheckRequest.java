package com.chua.starter.software.dto;

import java.util.List;

/**
 * 软件批量检查请求（按软件集合一次提交一个检查任务）。
 *
 * @param softwareIds 软件主键集合（去重保序由服务端收口）
 * @param download 是否在检查后下载新增/待下载版本（默认 false）
 * @param directoryId 目标目录（download 时用，空表示后端默认已启用目录）
 */
public record SoftwareBatchCheckRequest(List<Long> softwareIds, Boolean download, Long directoryId) {
    public SoftwareBatchCheckRequest {
        softwareIds = softwareIds == null ? List.of() : List.copyOf(softwareIds);
        download = download == null ? Boolean.FALSE : download;
    }
}
