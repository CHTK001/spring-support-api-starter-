// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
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
 * 嗅探（bot 挑战）配置初始化
 *
 * <p>为嗅探开关 {@code CodecSniffOpen} 幂等补默认行（group=config，默认关闭）。
 * 该行被读取后经 {@code GlobalSettingFactory} 映射到
 * {@code ApiRequestDecodeSetting#codecSniffOpen}，是嗅探过滤器的<b>唯一开关</b>——
 * 与 {@code CodecRequestOpen} / {@code CodecTraceOpen} 完全同口径：过滤器缺省即装配，
 * 打开本行即生效，不需要改 yaml（yaml 只保留 {@code enabled=false} 硬关与调参）。</p>
 *
 * @since 2026/11/26
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CodecSniffSettingInitializer implements ApplicationRunner {

    /**
     * 配置组：全局连接/安全配置
     */
    private static final String GROUP_CONFIG = "config";

    /**
     * 设置项：嗅探（bot 挑战）开关
     */
    private static final String SETTING_NAME = "CodecSniffOpen";

    private final SysSettingService sysSettingService;
    private final Map<String, CacheManager> cacheManagers;

    @Override
    public void run(ApplicationArguments args) {
        try {
            doRun();
        } catch (Exception e) {
            log.warn("[CodecSniff] init skipped: {}", e.getMessage());
        }
    }

    /**
     * 幂等补默认设置行：缺失才插入；已存在的行若被误标为内置（inSystem=1）则修复为可编辑，
     * 与 CodecRequestOpen / CodecResponseOpen / CodecTraceOpen 口径一致。
     */
    private void doRun() {
        SysSetting existed = sysSettingService.getOne(
                Wrappers.<SysSetting>lambdaQuery()
                        .eq(SysSetting::getSysSettingGroup, GROUP_CONFIG)
                        .eq(SysSetting::getSysSettingName, SETTING_NAME)
                        .last("limit 1")
        );
        if (existed != null) {
            if (existed.getSysSettingInSystem() != null && existed.getSysSettingInSystem() == 1) {
                existed.setSysSettingInSystem(0);
                sysSettingService.updateById(existed);
                clearCache();
                log.info("[CodecSniff] setting repaired to editable: {}", SETTING_NAME);
            }
            return;
        }
        SysSetting setting = new SysSetting();
        setting.setSysSettingName(SETTING_NAME);
        setting.setSysSettingGroup(GROUP_CONFIG);
        setting.setSysSettingValue("false");
        setting.setSysSettingRemark("嗅探（bot 挑战）开关（默认关闭）");
        setting.setSysSettingValueType("Boolean");
        setting.setSysSettingSort(5);
        setting.setSysSettingStatus(1);
        setting.setSysSettingAdmin(1);
        setting.setSysSettingCollect(0);
        setting.setSysSettingInSystem(0);
        setting.setSysSettingAppInner(0);
        sysSettingService.save(setting);
        clearCache();
        log.info("[CodecSniff] setting inited: {}", SETTING_NAME);
    }

    /**
     * 清空设置相关缓存，保证新行立即可见。
     */
    private void clearCache() {
        cacheManagers.forEach((cacheName, manager) -> {
            Cache namedCache = manager.getCache(cacheName);
            if (namedCache != null) {
                namedCache.clear();
            }
        });
    }
}
