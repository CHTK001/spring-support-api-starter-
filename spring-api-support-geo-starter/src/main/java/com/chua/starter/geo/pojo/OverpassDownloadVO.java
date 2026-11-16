package com.chua.starter.geo.pojo;

/**
 * Overpass 下载任务创建结果
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的任务响应，组件顺序沿用原
 * {@code put} 顺序：taskId / elementCount / estimateSizeMb / message。</p>
 *
 * @param taskId        任务标识，形如 osm_{时间戳}
 * @param elementCount  查询到的元素数量
 * @param estimateSizeMb 预估数据大小，已格式化为两位小数的字符串
 * @param message       提示信息，说明导出功能尚未实现
 *
 * @since 1.0.0
 * @author CH
 */
public record OverpassDownloadVO(
        String taskId,
        long elementCount,
        String estimateSizeMb,
        String message
) {
}
