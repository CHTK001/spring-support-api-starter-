package com.chua.starter.system.support.verify;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.entity.system.SysUser;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;

/**
 * TOTP 二次方式适配：无下发，校验时按密钥实时生成比对（含时间窗口容差）。
 *
 * @author CH
 */
@Slf4j
@Spi("TOTP")
public class TotpSecondFactorChannel implements SecondFactorChannel {

    public static final String METHOD = "TOTP";
    private static final int TIME_WINDOW_TOLERANCE = 1;

    @Override
    public String method() {
        return METHOD;
    }

    @Override
    public boolean configured() {
        return true;
    }

    @Override
    public boolean readyFor(SysUser user) {
        return user != null && StringUtils.isNotBlank(user.getSysUserTotpCode());
    }

    @Override
    public String maskedTarget(SysUser user) {
        return "验证器 App";
    }

    @Override
    public void send(SysUser user, String bizType) {
        // TOTP 无下发：挑战仅作校验窗，验证码由验证器 App 本地生成
    }

    @Override
    public boolean verify(SysUser user, String bizType, String code) {
        if (user == null || StringUtils.isBlank(user.getSysUserTotpCode()) || StringUtils.isBlank(code)) {
            return false;
        }
        try {
            return com.chua.captcha.verify.Verifications.verify(
                    "totp",
                    com.chua.captcha.verify.VerificationRequest.totp(user.getSysUserTotpCode(), code),
                    new com.chua.captcha.verify.VerificationConfig(
                            java.util.Map.of(com.chua.captcha.verify.VerificationConfig.KEY_TOTP_WINDOW,
                                    String.valueOf(TIME_WINDOW_TOLERANCE)), null))
                    .success();
        } catch (RuntimeException e) {
            log.warn("[second-factor] TOTP 校验异常: {}", e.getClass().getSimpleName());
            return false;
        }
    }
}
