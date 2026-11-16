package com.chua.starter.signin.dto;

import java.util.List;

/**
 * 用户签到汇总分页 DTO
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的分页结果，
 * 字段名与原 Map 键（records/total/page/pageSize）保持一致，前端 JSON 契约不变。</p>
 *
 * @param records  当前页用户签到汇总列表，空页时为空列表而非 null
 * @param total    用户签到汇总总条数
 * @param page     当前页码，从 1 开始
 * @param pageSize 每页条数
 *
 * @since 4.0.0.42
 * @author CH
 */
public record SignInUserPageDTO(
        List<UserSignInSummaryDTO> records,
        long total,
        int page,
        int pageSize
) {
}
