package com.chua.starter.account.manage.controller;

import com.chua.starter.account.common.ApiResult;
import com.chua.starter.account.manage.support.AccountApiCredentialFilter;
import com.chua.starter.common.support.api.annotations.ApiReturnFormatIgnore;
import com.chua.starter.common.support.api.annotation.TokenForIgnore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 外部 API 凭据探针。
 *
 * <p>用于验证 AK/SK 与 AppKey 的接入链路：返回本次请求实际命中的凭据类型与归属。
 * 端点豁免 OAuth 令牌鉴权（{@link TokenForIgnore}），由
 * {@link AccountApiCredentialFilter} 按配置的 {@code /api/open/**} 前缀校验凭据。</p>
 *
 * @author CH
 * @since 4.0.0.60
 */
@ApiReturnFormatIgnore
@TokenForIgnore
@RestController
@RequestMapping("/api/open")
public class AccountOpenApiProbeController {

    /**
     * 当前请求的凭据视图。
     *
     * @param request 请求
     * @return 凭据类型与归属
     */
    @GetMapping("/probe")
    public ApiResult<Map<String, Object>> probe(HttpServletRequest request) {
        Map<String, Object> body = new LinkedHashMap<>(2);
        Object type = request.getAttribute(AccountApiCredentialFilter.ATTR_TYPE);
        Object owner = request.getAttribute(AccountApiCredentialFilter.ATTR_OWNER);
        body.put("credentialType", type == null ? "anonymous" : type);
        body.put("owner", owner == null ? "" : owner);
        return ApiResult.ok(body);
    }
}
