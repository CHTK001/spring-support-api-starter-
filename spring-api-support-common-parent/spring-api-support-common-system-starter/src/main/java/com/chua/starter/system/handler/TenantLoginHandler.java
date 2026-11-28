package com.chua.starter.system.handler;

import com.chua.common.support.spi.annotations.Spi;

/**
 * 租户登录复用统一口令、动态码、二次认证及租户上下文清理流程。
 *
 * @author CH
 * @since 2024/12/2
 */
@Spi("TENANT")
public class TenantLoginHandler extends DefaultLoginHandler {
}
