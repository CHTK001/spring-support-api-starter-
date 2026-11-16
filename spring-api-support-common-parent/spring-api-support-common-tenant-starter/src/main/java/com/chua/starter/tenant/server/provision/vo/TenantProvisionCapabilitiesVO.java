package com.chua.starter.tenant.server.provision.vo;

import java.util.List;

/**
 * 租户创建进度能力说明
 *
 * <p>替代 {@code TenantProvisionService#capabilities()} 原先返回的 {@code Map}，
 * 组件顺序沿用原 {@code put} 顺序。前端据此决定是否渲染「取消创建」、是否订阅套接字。</p>
 *
 * @param socket         套接字是否就绪
 * @param socketProtocol 套接字协议，未就绪时为 null
 * @param socketModule   套接字模块名
 * @param socketTopic    套接字主题
 * @param taskPersistence 任务快照持久化方式：redis 或 memory
 * @param socketCluster  跨节点频道是否可用
 * @param cancellable    是否支持取消
 * @param statusApi      进度查询接口路径
 * @param cancelApi      取消接口路径
 * @param steps          步骤定义列表
 *
 * @since 4.0.0.51
 * @author CH
 */
public record TenantProvisionCapabilitiesVO(
        boolean socket,
        String socketProtocol,
        String socketModule,
        String socketTopic,
        String taskPersistence,
        boolean socketCluster,
        boolean cancellable,
        String statusApi,
        String cancelApi,
        List<TenantProvisionStepDefinitionVO> steps
) {
}
