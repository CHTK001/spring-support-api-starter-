package com.chua.starter.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.entity.service.SysSetting;
import com.chua.starter.oauth.client.support.provider.ThirdLoginData;
import com.chua.starter.service.SysSettingService;
import com.chua.starter.service.dto.setting.SysSettingThirdPartyRequest;
import com.chua.starter.sso.service.SsoSettingService;
import com.chua.starter.sso.support.SsoAuthRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 系统设置模块对 SSO 窄契约的默认实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SsoSettingServiceImpl implements SsoSettingService {

    private static final String SSO_GROUP = "sso";

    private final SysSettingService sysSettingService;

    @Override
    public SsoAuthRequest getAuthRequest(ThirdLoginData loginData) {
        SysSettingThirdPartyRequest<?, ?> request = sysSettingService.getAuthRequest(loginData);
        if (request == null) {
            return null;
        }
        return new SsoAuthRequest(
                (me.zhyd.oauth.request.AuthRequest) request.request(),
                (me.zhyd.oauth.cache.AuthStateCache) request.stateCache(),
                request.state()
        );
    }

    @Override
    public boolean isThirdPartyEnabled(String platform) {
        return isEnabled(platform);
    }

    @Override
    public boolean isAutoRegisterEnabled(String platform) {
        return isEnabled(platform + "AutoRegister");
    }

    @Override
    public MiniAppCredential miniAppCredential() {
        var credential = sysSettingService.getThirdPartyCredential("wechat_mini");
        if (credential == null) {
            return null;
        }
        // 只要数据库登记了此平台，就以数据库开关为准。
        boolean configured = sysSettingService.count(Wrappers.<SysSetting>lambdaQuery()
                .eq(SysSetting::getSysSettingGroup, SSO_GROUP)
                .eq(SysSetting::getSysSettingName, "Wechat_mini")) > 0;
        return configured || StringUtils.isNotBlank(credential.clientId())
                || StringUtils.isNotBlank(credential.clientSecret())
                ? new MiniAppCredential(credential.enabled(), credential.clientId(), credential.clientSecret()) : null;
    }

    private boolean isEnabled(String name) {
        try {
            SysSetting setting = sysSettingService.getOne(Wrappers.<SysSetting>lambdaQuery()
                    .eq(SysSetting::getSysSettingGroup, SSO_GROUP)
                    .eq(SysSetting::getSysSettingName, name)
                    .eq(SysSetting::getSysSettingStatus, 1));
            return setting != null && "true".equalsIgnoreCase(StringUtils.trimToEmpty(setting.getSysSettingValue()));
        } catch (Exception e) {
            log.warn("[SSO] 读取开关失败: name={}, error={}", name, e.getMessage());
            return false;
        }
    }
}
