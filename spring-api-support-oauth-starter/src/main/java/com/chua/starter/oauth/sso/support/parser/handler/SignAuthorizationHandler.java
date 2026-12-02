package com.chua.starter.oauth.sso.support.parser.handler;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import com.chua.starter.oauth.sso.support.information.OauthAuthInformation;
import com.chua.starter.oauth.sso.support.validator.HmacSha256AppIdValidator;

/**
 * 显式 sign 模式使用密钥 HMAC 校验，与默认关闭的传输摘要开关独立。
 * @author CH
 */
@Spi("sign")
public class SignAuthorizationHandler extends AppKeyAuthorizationHandler {
    private final HmacSha256AppIdValidator validator = new HmacSha256AppIdValidator();

    @Override
    protected boolean verifyCredential(OauthAuthInformation information, SysAccountAppKey record) {
        return validator.validate(information, record).isValid();
    }

    @Override
    public boolean supports(String subProtocol, String token, String userCode) {
        return false;
    }
}
