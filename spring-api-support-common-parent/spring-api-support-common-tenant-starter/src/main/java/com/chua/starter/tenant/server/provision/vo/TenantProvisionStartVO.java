package com.chua.starter.tenant.server.provision.vo;

import java.util.List;

/**
 * 租户创建任务启动结果
 *
 * <p>替代 {@code TenantProvisionService#start(SysTenant)} 原先返回的
 * {@code {taskId, status, steps}} 三键 {@code Map}；前端拿 {@code taskId}
 * 订阅套接字并作为 {@code status} 接口的查询参数。</p>
 *
 * @param taskId 任务标识
 * @param status 任务状态枚举名，启动时为 RUNNING
 * @param steps  初始步骤列表（全部为等待状态）
 *
 * @since 4.0.0.51
 * @author CH
 */
public record TenantProvisionStartVO(
        String taskId,
        String status,
        List<TenantProvisionStepVO> steps
) {
}
