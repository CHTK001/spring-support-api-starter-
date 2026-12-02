package com.chua.starter.oauth.sso.support.parser.handler;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.account.manage.service.SysAccountAppKeyService;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import com.chua.starter.oauth.sso.support.information.OauthAuthInformation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * AK/SK 双凭据认证；AK 对应 appKey，SK 对应 secret，只在显式 aksk 模式启用。
 * @author CH
 */
@Spi("aksk")
public class AkSkAuthorizationHandler extends AppKeyAuthorizationHandler {
    @Override
    protected boolean verifyCredential(OauthAuthInformation information, SysAccountAppKey record) {
        String supplied = credential(information, "secret");
        if (StringUtils.isBlank(supplied)) {
            supplied = credential(information, "sk");
        }
        SysAccountAppKeyService service = information.getApplicationContext()
                .getBean(SysAccountAppKeyService.class);
        String expected = service.revealSecret(record);
        return StringUtils.isNotBlank(supplied) && StringUtils.isNotBlank(expected)
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                supplied.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public boolean supports(String subProtocol, String token, String userCode) {
        return false;
    }
}
