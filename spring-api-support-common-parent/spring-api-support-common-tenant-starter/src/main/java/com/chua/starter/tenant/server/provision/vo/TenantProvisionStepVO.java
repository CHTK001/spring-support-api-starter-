package com.chua.starter.tenant.server.provision.vo;

/**
 * 租户创建步骤快照
 *
 * <p>替代 {@code TenantProvisionTask.Step#toMap()} 原先拼装的 {@code Map}，
 * 组件顺序沿用原 {@code put} 顺序：key / title / description / status /
 * statusLabel / detail / startTime / endTime。</p>
 *
 * @param key         步骤标识
 * @param title       步骤标题
 * @param description 步骤说明
 * @param status      步骤状态枚举名：WAIT / RUNNING / SUCCESS / SKIPPED / ERROR / CANCELLED
 * @param statusLabel 步骤状态中文标签
 * @param detail      结果明细，未执行时为 null
 * @param startTime   开始时间（毫秒时间戳），未开始时为 null
 * @param endTime     结束时间（毫秒时间戳），未结束时为 null
 *
 * @since 4.0.0.51
 * @author CH
 */
public record TenantProvisionStepVO(
        String key,
        String title,
        String description,
        String status,
        String statusLabel,
        String detail,
        Long startTime,
        Long endTime
) {
}
