package com.chua.starter.geo.model;

import java.time.LocalDateTime;

/**
 * 下载历史记录，持久化到 JSON 文件。
 *
 * @param id           记录唯一 标识
 * @param name         任务名称
 * @param source       图源 标识
 * @param sourceName   图源显示名称
 * @param zoom         缩放级别
 * @param format       输出格式
 * @param filePath     输出文件路径
 * @param fileSize     文件大小（字节）
 * @param tileCount    总瓦片数
 * @param failedCount  失败瓦片数
 * @param status       任务状态：完成 / 失败
 * @param createdAt    创建时间
 * @param durationSecs 耗时（秒）
 * @param logFile      日志文件路径
 * @author CH
 * @since 1.0.0
 */
public record DownloadHistoryRecord(
        String id,
        String name,
        String source,
        String sourceName,
        int zoom,
        String format,
        String filePath,
        long fileSize,
        int tileCount,
        int failedCount,
        String status,
        LocalDateTime createdAt,
        Long durationSecs,
        String logFile) {

    /**
     * 返回补齐落库结果后的新记录（状态与创建时间以落库时刻为准）。
     *
     * @param newStatus    任务状态
     * @param newCreatedAt 创建时间
     * @return 新记录
     */
    public DownloadHistoryRecord withResult(String newStatus, LocalDateTime newCreatedAt) {
        return new DownloadHistoryRecord(id, name, source, sourceName, zoom, format, filePath,
                fileSize, tileCount, failedCount, newStatus, newCreatedAt, durationSecs, logFile);
    }
}
