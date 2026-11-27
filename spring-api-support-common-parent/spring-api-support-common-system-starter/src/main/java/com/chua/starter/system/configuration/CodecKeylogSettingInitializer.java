// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.system.configuration;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.common.support.api.decode.KeyLogServerKeyProvider;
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
 * keylog 编解码与接口强制签名的设置初始化。
 *
 * <p>幂等补齐 group=config 的三行（均可在设置页修改，inSystem=0）：</p>
 * <ul>
 *     <li>{@code CodecType}：请求/响应 codec 算法类型，默认 {@code keylog}
 *         （X25519 临时密钥交换 + HKDF + AES-256-GCM），另支持共享密钥 AES。</li>
 *     <li>{@code CodecServerPublicKey}：keylog 服务端长期公钥（X.509 hex），
 *         公钥可公开下发（isSensitive=0），前端据此与临时私钥共同派生请求密钥；
 *         服务端私钥只存本地密钥文件，绝不进设置表。行值与服务端实际密钥不一致时
 *         以服务端为准自愈更新，避免前端加密到失效公钥。</li>
 *     <li>{@code ApiSignOpen}：接口强制签名开关，默认 {@code false}
 *         （开启后缺签名头/坏签名一律 403，白名单除外）。</li>
 * </ul>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CodecKeylogSettingInitializer implements ApplicationRunner {

    /**
     * 配置组：全局连接/安全配置
     */
    private static final String GROUP_CONFIG = "config";

    private final SysSettingService sysSettingService;
    private final Map<String, CacheManager> cacheManagers;
    private final KeyLogServerKeyProvider keyLogServerKeyProvider;

    @Override
    public void run(ApplicationArguments args) {
        try {
            upsert("CodecType", "keylog", "String", 5,
                    "请求/响应 codec 算法类型（keylog/aes，默认 keylog）", 0, false);
            upsert("CodecServerPublicKey", keyLogServerKeyProvider.getPublicKeyHex(), "String", 6,
                    "keylog 服务端长期公钥（X.509 hex，前端加密用；私钥不出服务器）", 0, true);
            upsert("ApiSignOpen", "false", "Boolean", 7,
                    "接口强制签名开关（开启后缺签名头/坏签名一律 403，默认关闭）", 0, false);
        } catch (Exception e) {
            log.warn("[CodecKeylog] init skipped: {}", e.getMessage());
        }
    }

    /**
     * 幂等补默认设置行：缺失才插入；已存在的行若被误标为内置（inSystem=1）则修复为可编辑。
     *
     * <p>{@code followProvider} 为 true 时（服务端密钥派生值），行值与服务端不一致时
     * 以服务端为准更新——公钥必须与本地私钥配对，否则前端加密服务端无法解密。</p>
     *
     * @param name           设置名
     * @param value          默认值
     * @param valueType      值类型（String/Boolean 等）
     * @param sort           排序
     * @param remark         说明
     * @param isSensitive    是否敏感（1=列表掩码；公钥必须传 0 以便前端可读）
     * @param followProvider 行值是否跟随服务端密钥自愈
     */
    private void upsert(String name, String value, String valueType, int sort,
                        String remark, int isSensitive, boolean followProvider) {
        SysSetting existed = sysSettingService.getOne(
                Wrappers.<SysSetting>lambdaQuery()
                        .eq(SysSetting::getSysSettingGroup, GROUP_CONFIG)
                        .eq(SysSetting::getSysSettingName, name)
                        .last("limit 1")
        );
        if (existed != null) {
            boolean changed = false;
            if ("CodecType".equals(name)) {
                String currentType = existed.getSysSettingValue();
                if (!"aes".equalsIgnoreCase(currentType) && !"keylog".equalsIgnoreCase(currentType)) {
                    existed.setSysSettingValue(value);
                    changed = true;
                    log.info("[CodecKeylog] unsupported codec type migrated to default: {}", name);
                }
                if (!remark.equals(existed.getSysSettingRemark())) {
                    existed.setSysSettingRemark(remark);
                    changed = true;
                }
            }
            if (existed.getSysSettingInSystem() != null && existed.getSysSettingInSystem() == 1) {
                existed.setSysSettingInSystem(0);
                changed = true;
            }
            if (followProvider && null != value && !value.equals(existed.getSysSettingValue())) {
                existed.setSysSettingValue(value);
                changed = true;
                log.info("[CodecKeylog] setting value healed to server key: {}", name);
            }
            if (changed) {
                sysSettingService.updateById(existed);
                clearCache();
                log.info("[CodecKeylog] setting repaired: {}", name);
            }
            return;
        }
        SysSetting setting = new SysSetting();
        setting.setSysSettingName(name);
        setting.setSysSettingGroup(GROUP_CONFIG);
        setting.setSysSettingValue(value);
        setting.setSysSettingRemark(remark);
        setting.setSysSettingValueType(valueType);
        setting.setSysSettingSort(sort);
        setting.setSysSettingStatus(1);
        setting.setSysSettingAdmin(1);
        setting.setSysSettingCollect(0);
        setting.setSysSettingInSystem(0);
        setting.setSysSettingAppInner(0);
        setting.setSysSettingIsSensitive(isSensitive);
        sysSettingService.save(setting);
        clearCache();
        log.info("[CodecKeylog] setting inited: {}={}", name,
                "CodecServerPublicKey".equals(name) ? "<pub>" : value);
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
