package com.chua.starter.attendance.dto;

import java.util.List;

/**
 * 打卡统计分页结果（管理员端）。
 *
 * <p>替代原先全量列表：前端按 {@code page/pageSize} 拉页，后端仍按区间
 * 聚合后分页返回，避免前端本地切片掩盖总数不一致。</p>
 *
 * @param records 当前页统计行（按缺卡降序）
 * @param total 总条数
 * @param page 当前页码，从 1 开始
 * @param pageSize 每页条数
 *
 * @since 4.0.0.42
 */
public record AttStatsPageDTO(
        List<AttStatsDTO> records,
        long total,
        int page,
        int pageSize
) {
    public AttStatsPageDTO {
        records = records == null ? List.of() : List.copyOf(records);
        page = Math.max(1, page);
        pageSize = Math.max(1, pageSize);
    }
}
