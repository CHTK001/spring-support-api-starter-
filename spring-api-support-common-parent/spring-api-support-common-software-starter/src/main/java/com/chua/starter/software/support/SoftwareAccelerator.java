package com.chua.starter.software.support;

import com.chua.common.support.network.accelerate.AcceleratePortal;
import com.chua.common.support.network.accelerate.CustomUrlAccelerator;
import com.chua.starter.software.service.SoftwareSettingService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 下载地址加速：GitHub Release 资产走 common-starter 的加速门户。
 *
 * <p>配置项：</p>
 * <ul>
 *   <li>{@code software.download.accelerator}：加速器名，留空或 {@code none} 表示关闭</li>
 *   <li>{@code software.download.accelerator-base}：{@code custom} 时的节点地址（前缀或 {@code {url}} 模板）</li>
 * </ul>
 *
 * <p>{@link #candidates(String)} 返回按优先级排列的候选地址：首选加速地址 → 内置加速链 →
 * 原始地址。下载侧逐个尝试，任一成功即结束；加速节点不可用时仍能回到原始地址，
 * 不会因为配了加速就下载不了。</p>
 *
 * @author 黄月英
 */
@Component
public class SoftwareAccelerator {

    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareAccelerator.class);

    /** 表示关闭加速的取值。 */
    private static final String OFF = "none";

    private static final String CUSTOM = "custom";

    /** CDN 前缀加速：任意下载地址（含 CSDN 文件直链）套一层加速前缀，不走登录态。 */
    private static final String CDN = "cdn";

    private final SoftwareSettingService settingService;

    public SoftwareAccelerator(SoftwareSettingService settingService) {
        this.settingService = settingService;
    }

    /**
     * 当前加速器名（小写），未配置返回空串。
     *
     * @return 名称
     */
    public String name() {
        String value = trim(this.settingService.get(SoftwareSettingService.KEY_ACCELERATOR));
        return value.isEmpty() ? "" : value.toLowerCase(Locale.ROOT);
    }

    /**
     * 自定义节点地址（仅 {@code custom} 使用）。
     *
     * @return 节点地址，未配置返回空串
     */
    public String base() {
        return trim(this.settingService.get(SoftwareSettingService.KEY_ACCELERATOR_BASE));
    }

    /**
     * 是否启用加速。
     *
     * @return true 表示启用
     */
    public boolean enabled() {
        String name = name();
        if (name.isEmpty() || OFF.equals(name) || "off".equals(name)) {
            return false;
        }
        if (CUSTOM.equals(name) || CDN.equals(name)) {
            return !base().isEmpty();
        }
        if (!AcceleratePortal.enabled()) {
            return false;
        }
        return known(name);
    }

    /**
     * 候选下载地址：加速地址在前，原始地址恒在末位。
     *
     * @param url 原始下载地址
     * @return 候选地址列表（至少含原始地址）
     */
    public List<String> candidates(String url) {
        if (url == null || url.isBlank() || !enabled()) {
            return List.of(String.valueOf(url));
        }
        LinkedHashSet<String> out = new LinkedHashSet<>();
        String name = name();
        if (CUSTOM.equals(name) || CDN.equals(name)) {
            addAccelerated(out, new CustomUrlAccelerator(base()), url);
        } else {
            addAccelerated(out, null, url);
            for (String candidate : AcceleratePortal.candidates(url)) {
                if (candidate != null && !candidate.isBlank()) {
                    out.add(candidate);
                }
            }
        }
        out.add(url);
        return new ArrayList<>(out);
    }

    private void addAccelerated(LinkedHashSet<String> out, CustomUrlAccelerator custom, String url) {
        String accelerated;
        if (custom == null) {
            accelerated = AcceleratePortal.accelerate(url, name());
        } else {
            accelerated = custom.accelerate(url);
        }
        if (accelerated != null && !accelerated.isBlank() && !url.equals(accelerated)) {
            out.add(accelerated);
        }
    }

    /**
     * 名称是否可用：{@code custom} 或加速门户已注册的加速器，未知名称按关闭处理（不静默启用默认节点）。
     *
     * @param name 加速器名
     * @return true 表示可用
     */
    private boolean known(String name) {
        if (CUSTOM.equals(name) || CDN.equals(name)) {
            return true;
        }
        for (String registered : AcceleratePortal.names()) {
            if (registered != null && registered.equalsIgnoreCase(name)) {
                return true;
            }
        }
        log.warn("[software-download] 未注册的下载加速节点：{}，按关闭处理", name);
        return false;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
