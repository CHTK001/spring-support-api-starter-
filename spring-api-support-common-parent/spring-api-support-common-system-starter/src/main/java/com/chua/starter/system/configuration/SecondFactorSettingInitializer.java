package com.chua.starter.system.configuration;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.entity.service.SysSetting;
import com.chua.starter.service.SysSettingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 二次验证全局总闸配置初始化。
 *
 * <p>为 {@code other.secondFactor.enable}（config 分组，默认关闭）幂等补默认行。
 * 该行是二次验证的<b>唯一全局开关</b>：关闭时全部放行（含已选用户），
 * 开启时仅对已选方式且就绪的用户发挑战。渠道与有效期不再走 properties。</p>
 *
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SecondFactorSettingInitializer implements ApplicationRunner {

    private static final String GROUP_CONFIG = "config";
    private static final String SETTING_NAME = "SecondFactorOpen";
    public static final String SETTING_CODE = "other.secondFactor.enable";

    private final SysSettingService sysSettingService;
    private final Map<String, CacheManager> cacheManagers;

    @Override
    public void run(ApplicationArguments args) {
        try {
            doRun();
        } catch (Exception e) {
            log.warn("[SecondFactor] init skipped: {}", e.getMessage());
        }
    }

    private void doRun() {
        SysSetting existed = sysSettingService.getOne(
                Wrappers.<SysSetting>lambdaQuery()
                        .eq(SysSetting::getSysSettingGroup, GROUP_CONFIG)
                        .eq(SysSetting::getSysSettingName, SETTING_NAME)
                        .last("limit 1")
        );
        if (existed != null) {
            boolean changed = false;
            if (existed.getSysSettingInSystem() != null && existed.getSysSettingInSystem() == 1) {
                existed.setSysSettingInSystem(0);
                changed = true;
            }
            // 存量行可能只有名字没有 code：总闸按 code 匹配，缺 code 会让开关永久失效
            if (existed.getSysSettingCode() == null || existed.getSysSettingCode().isBlank()) {
                existed.setSysSettingCode(SETTING_CODE);
                changed = true;
            }
            if (changed) {
                sysSettingService.updateById(existed);
                clearCache();
                log.info("[SecondFactor] setting repaired: {} code={}", SETTING_NAME, SETTING_CODE);
            }
            return;
        }
        SysSetting setting = new SysSetting();
        setting.setSysSettingName(SETTING_NAME);
        setting.setSysSettingCode(SETTING_CODE);
        setting.setSysSettingGroup(GROUP_CONFIG);
        setting.setSysSettingValue("false");
        setting.setSysSettingRemark("二次验证全局总闸（默认关闭；关闭时全部放行）");
        setting.setSysSettingValueType("Boolean");
        setting.setSysSettingSort(6);
        setting.setSysSettingStatus(1);
        setting.setSysSettingAdmin(1);
        setting.setSysSettingCollect(0);
        setting.setSysSettingInSystem(0);
        setting.setSysSettingAppInner(0);
        sysSettingService.save(setting);
        clearCache();
        log.info("[SecondFactor] setting inited: {}", SETTING_NAME);
    }

    private void clearCache() {
        cacheManagers.forEach((cacheName, manager) -> {
            Cache namedCache = manager.getCache(cacheName);
            if (namedCache != null) {
                namedCache.clear();
            }
        });
    }
}
