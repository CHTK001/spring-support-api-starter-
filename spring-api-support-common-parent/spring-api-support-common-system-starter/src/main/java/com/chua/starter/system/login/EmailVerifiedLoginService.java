package com.chua.starter.system.login;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.user.UserResume;
import org.springframework.stereotype.Service;

/**
 * 邮箱身份完成验证后的远程签发入口，凭证必须来自统一登录流程。
 * @author CH
 */
@Service
@Spi("EMAIL")
public class EmailVerifiedLoginService extends UserLoginService {
    @Override
    public UserResume checkLogin(String principal, String credential, String address, Object ext) {
        return verifiedLogin(principal, credential, address, AuthType.EMAIL);
    }
}
