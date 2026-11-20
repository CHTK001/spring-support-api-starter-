// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.system.configuration;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.entity.service.SysSetting;
import com.chua.starter.service.mapper.SysSettingMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * codec 分段传输配置初始化
 *
 * <p>为「traceId 分片传输」开关 {@code CodecTraceOpen} 幂等补默认行（group=config，
 * 默认关闭）。与既有 AES 整包加密开关（CodecRequestOpen / CodecResponseOpen）并存，
 * 开启后前端把同一逻辑请求的密文按 traceId 分片上传、并分片拉取响应。</p>
 *
 * @since 2026/11/20
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CodecTraceSettingInitializer implements ApplicationRunner {

    /**
     * 配置组：全局连接/安全配置
     */
    private static final String GROUP_CONFIG = "config";

    /**
     * 设置项：codec 分段传输开关
     */
    private static final String SETTING_NAME = "CodecTraceOpen";

    private final SysSettingMapper sysSettingMapper;
    private final Map<String, CacheManager> cacheManagers;

    @Override
    public void run(ApplicationArguments args) {
        try {
            doRun();
        } catch (Exception e) {
            log.warn("[CodecTrace] init skipped: {}", e.getMessage());
        }
    }

    /**
     * 幂等补默认设置行：缺失才插入；已存在的行若被误标为内置（inSystem=1）则修复为可编辑，
     * 与 CodecRequestOpen / CodecResponseOpen 口径一致（均 inSystem=0，可在设置页修改）。
     */
    private void doRun() {
        SysSetting existed = sysSettingMapper.selectOne(
                Wrappers.<SysSetting>lambdaQuery()
                        .eq(SysSetting::getSysSettingGroup, GROUP_CONFIG)
                        .eq(SysSetting::getSysSettingName, SETTING_NAME)
                        .last("limit 1")
        );
        if (existed != null) {
            if (existed.getSysSettingInSystem() != null && existed.getSysSettingInSystem() == 1) {
                existed.setSysSettingInSystem(0);
                sysSettingMapper.updateById(existed);
                clearCache();
                log.info("[CodecTrace] setting repaired to editable: {}", SETTING_NAME);
            }
            return;
        }
        SysSetting setting = new SysSetting();
        setting.setSysSettingName(SETTING_NAME);
        setting.setSysSettingGroup(GROUP_CONFIG);
        setting.setSysSettingValue("false");
        setting.setSysSettingRemark("codec 分段传输开关（traceId 分片，默认关闭）");
        setting.setSysSettingValueType("Boolean");
        setting.setSysSettingSort(4);
        setting.setSysSettingStatus(1);
        setting.setSysSettingAdmin(1);
        setting.setSysSettingCollect(0);
        setting.setSysSettingInSystem(0);
        setting.setSysSettingAppInner(0);
        sysSettingMapper.insert(setting);
        clearCache();
        log.info("[CodecTrace] setting inited: {}", SETTING_NAME);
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
