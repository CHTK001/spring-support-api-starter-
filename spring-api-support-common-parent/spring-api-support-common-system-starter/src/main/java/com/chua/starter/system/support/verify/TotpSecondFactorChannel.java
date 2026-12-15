package com.chua.starter.system.support.verify;

import com.chua.common.support.lang.algorithm.otp.DefaultTotpGenerator;
import com.chua.common.support.lang.algorithm.otp.TotpGenerator;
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
            TotpGenerator totp = new DefaultTotpGenerator(
                    com.chua.common.support.lang.algorithm.crypto.Base32.decode(user.getSysUserTotpCode()));
            String submitted = code.trim();
            if (totp.verify(submitted)) {
                return true;
            }
            long now = System.currentTimeMillis();
            long interval = 30 * 1000L;
            for (int i = 1; i <= TIME_WINDOW_TOLERANCE; i++) {
                if (totp.at(now - i * interval).equals(submitted)
                        || totp.at(now + i * interval).equals(submitted)) {
                    return true;
                }
            }
            return false;
        } catch (RuntimeException e) {
            log.warn("[second-factor] TOTP 校验异常: {}", e.getClass().getSimpleName());
            return false;
        }
    }
}
