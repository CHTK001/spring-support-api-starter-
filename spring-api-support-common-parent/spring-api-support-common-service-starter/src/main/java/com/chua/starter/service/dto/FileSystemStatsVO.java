package com.chua.starter.service.dto;

/**
 * 文件系统统计信息
 *
 * <p>替代 {@code SysFileSystemController#getStatsForFileSystem} 原先返回的
 * {@code HashMap}，组件顺序沿用原 {@code put} 顺序：totalCount / pendingMergeCount /
 * errorCount / completedCount / uploadingCount。</p>
 *
 * @param totalCount        文件总数
 * @param pendingMergeCount 待合并数量
 * @param errorCount        上传失败数量
 * @param completedCount    已完成数量
 * @param uploadingCount    上传中数量（含待上传、上传中、合并中）
 *
 * @since 4.0.0
 * @author CH
 */
public record FileSystemStatsVO(
        long totalCount,
        long pendingMergeCount,
        long errorCount,
        long completedCount,
        long uploadingCount
) {
}
