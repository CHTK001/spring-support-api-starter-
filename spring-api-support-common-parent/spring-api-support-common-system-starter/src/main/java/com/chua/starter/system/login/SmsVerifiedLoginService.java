package com.chua.starter.system.login;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.user.UserResume;
import org.springframework.stereotype.Service;

/**
 * 短信身份完成验证后的远程签发入口，拒绝手机号或用户 ID 裸换令牌。
 * @author CH
 */
@Service
@Spi("SMS")
public class SmsVerifiedLoginService extends UserLoginService {
    @Override
    public UserResume checkLogin(String principal, String credential, String address, Object ext) {
        return verifiedLogin(principal, credential, address, AuthType.SMS);
    }
}
