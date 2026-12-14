package com.chua.starter.signin.dto;

import java.util.List;

/**
 * 签到积分流水分页结果。
 *
 * @param records 当前页流水（按创建时间降序）
 * @param total 总条数
 * @param page 当前页码，从 1 开始
 * @param pageSize 每页条数
 *
 * @since 4.0.0.42
 */
public record SignInPointsPageDTO(
        List<SignInPointsRecordDTO> records,
        long total,
        int page,
        int pageSize
) {
    public SignInPointsPageDTO {
        records = records == null ? List.of() : List.copyOf(records);
    }
}
