package com.chua.starter.system.handler;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.utils.CookieUtil;
import com.chua.starter.oauth.client.support.credential.CredentialProvider;
import com.chua.starter.oauth.client.support.credential.CredentialRequest;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.provider.LoginData;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.sso.pojo.LoginResult;
import com.chua.starter.system.constant.SystemConstant;
import com.chua.starter.system.service.impl.SysLoginServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

import static com.chua.common.support.lang.code.ReturnCode.REQUEST_PARAM_ERROR;

/**
 * 将账号来源凭据转换成系统登录响应，业务模块只实现 OAuth 凭据契约。
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
public final class CredentialLoginHandler implements LoginHandler {

    private final String accountType;
    private final CredentialProvider provider;

    /**
     * @param accountType 账号来源
     * @param provider 已解析的凭据实现
     */
    public CredentialLoginHandler(String accountType, CredentialProvider provider) {
        this.accountType = accountType;
        this.provider = provider;
    }

    @Override
    public ReturnResult<LoginResult> login(SysLoginServiceImpl sysLoginService, LoginData loginData,
            HttpServletRequest request, HttpServletResponse response, String fingerprint) {
        long startTime = System.currentTimeMillis();
        var credential = new CredentialRequest(loginData.getUsername(), loginData.getPassword(),
                AuthType.fromCode(accountType), accountType, null, 0);
        LoginAuthResult authResult;
        try {
            authResult = provider.authenticate(credential);
        } catch (Exception e) {
            log.error("登录校验异常 - 账号来源: {}, 账号: {}", accountType, loginData.getUsername(), e);
            sysLoginService.publishLoginLog(loginData, request, fingerprint, null, "登录校验异常",
                    System.currentTimeMillis() - startTime);
            return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "系统处理异常，请稍后重试");
        }
        if (authResult == null || authResult.getCode() != SystemConstant.HTTP_STATUS_OK) {
            String message = authResult == null || authResult.getMessage() == null
                    ? "账号或口令不正确" : authResult.getMessage();
            sysLoginService.publishLoginLog(loginData, request, fingerprint, null, message,
                    System.currentTimeMillis() - startTime);
            return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), message);
        }
        if (StringUtils.isBlank(authResult.getToken())) {
            sysLoginService.publishLoginLog(loginData, request, fingerprint, null, "登录凭据签发失败",
                    System.currentTimeMillis() - startTime);
            return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "登录凭据签发失败，请稍后重试");
        }
        LoginResult result = LoginResult.builder()
                .userInfo(authResult.getUserResume() != null
                        ? sysLoginService.buildUserInfo(authResult.getUserResume()) : null)
                .tokenType("Bearer")
                .accessToken(authResult.getToken())
                .refreshToken(authResult.getRefreshToken())
                .expires(authResult.getUserResume() != null ? authResult.getUserResume().getExpireTime() : null)
                .build();
        CookieUtil.set(response, "x-oauth-cookie", authResult.getToken(), true);
        sysLoginService.publishLoginLog(loginData, request, fingerprint, authResult, null,
                System.currentTimeMillis() - startTime);
        return ReturnResult.ok(result);
    }
}
