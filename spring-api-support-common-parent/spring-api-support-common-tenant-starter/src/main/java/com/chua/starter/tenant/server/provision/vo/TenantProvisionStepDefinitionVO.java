package com.chua.starter.tenant.server.provision.vo;

/**
 * 租户创建步骤定义
 *
 * <p>替代 {@code TenantProvisionService#stepDefinitions()} 原先的
 * {@code Map<String, Object>} 元素，用于能力接口向前端说明共有哪些步骤。</p>
 *
 * @param key         步骤标识
 * @param title       步骤标题
 * @param description 步骤说明
 *
 * @since 4.0.0.51
 * @author CH
 */
public record TenantProvisionStepDefinitionVO(
        String key,
        String title,
        String description
) {
}
