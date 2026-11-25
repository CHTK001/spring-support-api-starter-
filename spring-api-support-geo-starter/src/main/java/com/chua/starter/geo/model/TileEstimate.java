package com.chua.starter.geo.model;

import java.util.List;

/**
 * 瓦片下载估算结果，包含瓦片数量和预估文件大小。
 *
 * @param tileCount         瓦片总数
 * @param cols              横向瓦片列数
 * @param rows              纵向瓦片行数
 * @param rawSizeMb         原始大小（MB，未压缩）
 * @param estimatedOutputMb 预估输出大小（MB，含压缩）
 * @param zoom              缩放级别
 * @param zoomMax           最大缩放级别（可为 空）
 * @param levels            各级别明细（仅多级别下载时有值）
 * @param message           错误消息（估算失败时）
 * @author CH
 * @since 1.0.0
 */
public record TileEstimate(
        int tileCount,
        int cols,
        int rows,
        double rawSizeMb,
        Double estimatedOutputMb,
        int zoom,
        Integer zoomMax,
        List<LevelEstimate> levels,
        String message) {

    /**
     * 单级别瓦片估算明细。
     *
     * @param zoom            缩放级别
     * @param tileCount       该级别瓦片数量
     * @param estimatedSizeMb 该级别预估大小（MB）
     * @author CH
     * @since 4.0.0
     */
    public record LevelEstimate(
            int zoom,
            int tileCount,
            Double estimatedSizeMb) {
    }

    /**
     * 创建单级别估算结果（未填充行列与级别明细）。
     *
     * @param tileCount         瓦片总数
     * @param zoom              缩放级别
     * @param estimatedOutputMb 预估输出大小（MB）
     * @return 估算结果
     */
    public static TileEstimate of(int tileCount, int zoom, Double estimatedOutputMb) {
        return new TileEstimate(tileCount, 0, 0, 0d, estimatedOutputMb, zoom, null, null, null);
    }

    /**
     * 创建估算失败结果。
     *
     * @param message 错误消息
     * @return 估算结果（tileCount = -1）
     */
    public static TileEstimate error(String message) {
        return new TileEstimate(-1, 0, 0, 0d, null, 0, null, null, message);
    }
}
