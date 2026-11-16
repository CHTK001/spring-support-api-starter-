package com.chua.starter.geo.pojo;

import com.chua.starter.geo.model.DownloadHistoryRecord;

import java.util.List;

/**
 * 下载历史分页结果
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的分页结构。字段名与原 Map 键
 * （records/total/page/pageSize）保持一致，前端
 * {@code DownloadHistoryPage}（apps/vue-support-geo-starter/src/types/index.ts）可直接反序列化。</p>
 *
 * @param records  当前页下载历史记录，空页时为空列表
 * @param total    历史记录总条数
 * @param page     当前页码，从 1 开始
 * @param pageSize 每页条数
 *
 * @since 1.0.0
 * @author CH
 */
public record DownloadHistoryPageVO(
        List<DownloadHistoryRecord> records,
        long total,
        int page,
        int pageSize
) {
}
