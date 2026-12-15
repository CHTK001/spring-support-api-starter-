package com.chua.starter.signin.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 签到配置审计分页结果（管理员端）。
 *
 * @param records 当前页审计行（按创建时间倒序）
 * @param total 总条数
 * @param page 当前页码，从 1 开始
 * @param pageSize 每页条数
 *
 * @since 4.0.0.42
 */
public record SignInConfigAuditPageDTO(
        List<SignInConfigAuditDTO> records,
        long total,
        int page,
        int pageSize
) {
    public SignInConfigAuditPageDTO {
        records = records == null ? List.of() : List.copyOf(records);
        page = Math.max(1, page);
        pageSize = Math.max(1, pageSize);
    }

    /**
     * 单条配置审计行。
     *
     * @param id 审计行标识
     * @param operatorId 操作人用户ID（宿主鉴权解析，缺失时为空）
     * @param operatorName 操作人用户名
     * @param action 动作：LEVEL_CONFIG / POINTS_RULE
     * @param targetId 目标规则ID（积分规则时有值）
     * @param beforeJson 变更前快照JSON
     * @param afterJson 变更后快照JSON
     * @param createTime 审计时间
     */
    public record SignInConfigAuditDTO(
            Long id,
            Long operatorId,
            String operatorName,
            String action,
            Long targetId,
            String beforeJson,
            String afterJson,
            LocalDateTime createTime
    ) {
    }
}
