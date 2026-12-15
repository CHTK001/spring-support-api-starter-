package com.chua.starter.system.support.verify;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.service.VerifyCodeService;
import lombok.extern.slf4j.Slf4j;

/**
 * 邮箱二次方式适配：目标取已绑定且已验证的邮箱，字母数字混排码。
 *
 * @author CH
 */
@Slf4j
@Spi("EMAIL")
public class EmailSecondFactorChannel implements SecondFactorChannel {

    public static final String METHOD = "EMAIL";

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
        if (user == null || user.getSysUserEmail() == null) {
            return false;
        }
        if (user.getSysUserEmailVerified() == null || user.getSysUserEmailVerified() != 1) {
            return false;
        }
        return user.getSysUserEmail().trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    @Override
    public String maskedTarget(SysUser user) {
        if (user == null || user.getSysUserEmail() == null) {
            return "****";
        }
        String email = user.getSysUserEmail().trim();
        int at = email.indexOf('@');
        return at <= 0 ? "****" : email.charAt(0) + "****" + email.substring(at);
    }

    @Override
    public void send(SysUser user, String bizType) throws Exception {
        VerifyCodeService svc = service();
        if (svc == null) {
            throw new IllegalStateException("二次认证服务不可用");
        }
        var result = svc.send(METHOD, bizType, user.getSysUserEmail().trim(), true);
        if (!result.isOk()) {
            throw new IllegalStateException(result.getMsg() == null ? "邮箱验证码发送失败" : result.getMsg());
        }
    }

    @Override
    public boolean verify(SysUser user, String bizType, String code) {
        VerifyCodeService svc = service();
        if (svc == null || user == null || code == null) {
            return false;
        }
        String submitted = code.trim().toUpperCase(java.util.Locale.ROOT);
        return svc.verify(METHOD, bizType, user.getSysUserEmail().trim(), submitted);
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
