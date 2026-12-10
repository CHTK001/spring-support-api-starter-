package com.chua.starter.software.dto;

import java.util.List;

public record DownloadRequest(List<Long> versionIds, Long directoryId) {
    public DownloadRequest {
        versionIds = versionIds == null ? List.of() : List.copyOf(versionIds);
    }
}

