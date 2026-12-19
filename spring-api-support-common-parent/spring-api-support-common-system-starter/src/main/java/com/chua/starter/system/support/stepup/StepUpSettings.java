package com.chua.starter.system.support.stepup;

import com.chua.common.support.utils.StringUtils;
import com.chua.starter.service.SysSettingService;
import com.chua.starter.service.pojo.setting.SysSettingUpdate;
import com.chua.starter.system.properties.StepUpProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 二次验证运行时开关：系统配置优先，yml 兜底。
 *
 * <p>配置键 {@code security.step-up.enabled}（参数配置 group=config）默认 {@code false}；
 * 未配置时回落 {@code plugin.security.step-up.enabled}。只在标注了 {@code @RequireStepUp}
 * 的请求上读取，普通请求不查配置。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepUpSettings {

    /** 系统配置键。 */
    public static final String ENABLED_KEY = "security.step-up.enabled";

    /** 系统配置服务（宿主未装配时只用 yml）。 */
    private final ObjectProvider<SysSettingService> settingService;

    /** yml 兜底。 */
    private final StepUpProperties properties;

    /**
     * 当前是否启用二次验证。
     *
     * @return true 表示启用
     */
    public boolean enabled() {
        SysSettingService service = settingService.getIfAvailable();
        if (service == null) {
            return properties.isEnabled();
        }
        try {
            var rows = service.list(new SysSettingUpdate(), null);
            if (rows != null) {
                for (var row : rows) {
                    if (ENABLED_KEY.equals(row.getSysSettingCode()) && StringUtils.isNotBlank(row.getSysSettingValue())) {
                        return Boolean.parseBoolean(row.getSysSettingValue().trim());
                    }
                }
            }
        } catch (RuntimeException e) {
            log.debug("[step-up] 读取系统配置失败，回落 yml: {}", e.getMessage());
        }
        return properties.isEnabled();
    }
}
