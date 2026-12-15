package com.chua.starter.system.support.verify;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.service.VerifyCodeService;
import lombok.extern.slf4j.Slf4j;

/**
 * 短信二次方式适配：目标取已绑定手机号，码型纯数字。
 *
 * @author CH
 */
@Slf4j
@Spi("SMS")
public class SmsSecondFactorChannel implements SecondFactorChannel {

    public static final String METHOD = "SMS";

    @Override
    public String method() {
        return METHOD;
    }

    @Override
    public boolean configured() {
        VerifyCodeService svc = service();
        return svc != null && svc.configured(METHOD);
    }

    @Override
    public boolean readyFor(SysUser user) {
        return user != null && user.getSysUserPhone() != null
                && user.getSysUserPhone().matches("^1[3-9]\\d{9}$");
    }

    @Override
    public String maskedTarget(SysUser user) {
        if (!readyFor(user)) {
            return "****";
        }
        String phone = user.getSysUserPhone();
        return "****" + phone.substring(phone.length() - 4);
    }

    @Override
    public void send(SysUser user, String bizType) throws Exception {
        VerifyCodeService svc = service();
        if (svc == null) {
            throw new IllegalStateException("二次认证服务不可用");
        }
        var result = svc.send(METHOD, bizType, user.getSysUserPhone(), false);
        if (!result.isOk()) {
            throw new IllegalStateException(result.getMsg() == null ? "短信发送失败" : result.getMsg());
        }
    }

    @Override
    public boolean verify(SysUser user, String bizType, String code) {
        VerifyCodeService svc = service();
        if (svc == null || user == null || code == null) {
            return false;
        }
        return svc.verify(METHOD, bizType, user.getSysUserPhone(), code.trim());
    }

    private VerifyCodeService service() {
        try {
            return SpringBeanUtils.getBean(VerifyCodeService.class);
        } catch (RuntimeException e) {
            log.debug("[second-factor] 取验证码服务失败: {}", e.getMessage());
            return null;
        }
    }
}
