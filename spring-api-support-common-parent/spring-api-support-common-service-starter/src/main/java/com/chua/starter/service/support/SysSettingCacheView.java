package com.chua.starter.service.support;

import com.chua.starter.entity.service.SysSetting;
import com.chua.starter.service.SysSettingService;
import com.chua.starter.service.impl.SysSettingServiceImpl;
import com.chua.starter.service.pojo.setting.SysSettingUpdate;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

import static com.chua.starter.common.support.constant.CacheConstant.REDIS_CACHE_ALWAYS;

/**
 * 系统设置缓存视图：承载 {@code /v2/setting/default}、{@code /v2/setting/list} 的数据库查询缓存。
 *
 * <p>缓存下沉到本组件后，控制器在<b>缓存取出之后</b>才执行派生项组装、管理员过滤与
 * SocketUrl 存活实例覆盖——这类随运行状态变化的信息不进缓存，避免随缓存陈旧。</p>
 *
 * <p>缓存内容为<b>已做敏感掩码</b>的实体列表：敏感值不出缓存层；控制器后续只做只读
 * 过滤与非敏感字段（SocketUrl）的副本覆盖，不改写缓存内元素。</p>
 */
@Component
@RequiredArgsConstructor
public class SysSettingCacheView {

    private final SysSettingService sysSettingService;

    /**
     * 默认设置聚合（default、sso、config 三个用户可见分组）。
     *
     * @return 已掩码的设置列表
     */
    @Cacheable(cacheManager = REDIS_CACHE_ALWAYS, cacheNames = REDIS_CACHE_ALWAYS,
            key = "T(com.chua.starter.service.controller.SysSettingController).SETTING_DEFAULT_CACHE_KEY"
                    + " + T(com.chua.starter.service.controller.SysSettingController).tenantCacheSegment()")
    public List<SysSetting> loadDefaultSettings() {
        List<SysSetting> list = sysSettingService.list(new SysSettingUpdate(
                String.join(",", SysSettingService.USER_FACING_GROUPS), null), Collections.emptySet());
        list.forEach(this::maskSensitive);
        return list;
    }

    /**
     * 按分组查询设置列表。
     *
     * @param group 分组（可空=全部分组；可逗号分隔多组）
     * @return 已掩码的设置列表
     */
    @Cacheable(cacheManager = REDIS_CACHE_ALWAYS, cacheNames = REDIS_CACHE_ALWAYS,
            key = "T(com.chua.starter.service.controller.SysSettingController).SETTING_LIST_CACHE_KEY_PREFIX"
                    + " + T(com.chua.starter.service.controller.SysSettingController).tenantCacheSegment() + #group")
    public List<SysSetting> loadSettings(String group) {
        List<SysSetting> list = sysSettingService.list(new SysSettingUpdate(group, null), Collections.emptySet());
        list.forEach(this::maskSensitive);
        return list;
    }

    /**
     * 敏感配置掩码：sysSettingIsSensitive=1 时将配置值替换为掩码占位符。
     *
     * @param setting 配置
     */
    private void maskSensitive(SysSetting setting) {
        if (null != setting && null != setting.getSysSettingIsSensitive() && setting.getSysSettingIsSensitive() == 1) {
            setting.setSysSettingValue(SysSettingServiceImpl.SENSITIVE_MASK);
        }
    }
}
