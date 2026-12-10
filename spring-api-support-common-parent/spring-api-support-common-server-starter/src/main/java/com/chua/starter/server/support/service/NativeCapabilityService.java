package com.chua.starter.server.support.service;

import com.chua.common.support.nativeapi.NativeServices;
import com.chua.common.support.nativeapi.SysInformerSpi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 本机原生能力探测。
 *
 * <p>「能力页签」与「原生分区是否可用」都靠它回答一个问题：System Informer 原生产物
 * 在当前主机上到底能不能用。探测本身要加载动态库并跑一次快照，代价不低，所以结果
 * 缓存 {@link #CAPABILITY_TTL_MS}；原生库重装或替换后调 {@link #invalidate()} 强制重探。</p>
 *
 * <p>三种失败要分开表达，因为运维处置完全不同：库没装、库在但当前不可用、库可用但调用失败。
 * 一律笼统回「不可用」会让用户无法判断该重装还是该查权限。</p>
 *
 * @author CH
 * @since 4.0.0.56
 */
@Service
public class NativeCapabilityService {

    private static final Logger log = LoggerFactory.getLogger(NativeCapabilityService.class);

    /**
     * 探测结果缓存时长（毫秒）
     */
    private static final long CAPABILITY_TTL_MS = 60_000L;

    /**
     * 缓存的探测结果
     */
    private volatile SysInformerCapability sysInformer;

    /**
     * 缓存写入时刻
     */
    private volatile long sysInformerAt;

    /**
     * 取 System Informer 能力，带 60 秒缓存。
     *
     * <p>双重检查 + 两个 volatile 字段：并发首次调用只探测一次，后续命中缓存直接返回。</p>
     *
     * @return 能力描述，永不为 {@code null}
     */
    public SysInformerCapability sysInformer() {
        SysInformerCapability cached = this.sysInformer;
        if (cached != null && System.currentTimeMillis() - this.sysInformerAt < CAPABILITY_TTL_MS) {
            return cached;
        }
        synchronized (this) {
            if (this.sysInformer != null && System.currentTimeMillis() - this.sysInformerAt < CAPABILITY_TTL_MS) {
                return this.sysInformer;
            }
            this.sysInformer = probeSysInformer();
            this.sysInformerAt = System.currentTimeMillis();
            return this.sysInformer;
        }
    }

    /**
     * System Informer 原生产物是否可用。
     *
     * @return 可用返回 {@code true}
     */
    public boolean sysInformerAvailable() {
        return sysInformer().available();
    }

    /**
     * 真实探测一次：加载 SPI、取平台标识、跑一次快照看是否返回数据。
     *
     * @return 探测结果
     */
    private SysInformerCapability probeSysInformer() {
        SysInformerSpi spi = NativeServices.get(SysInformerSpi.class);
        if (spi == null) {
            return SysInformerCapability.unavailable(
                    "未加载 System Informer 原生库（未安装 utils-support-native-sysinformer 或动态库加载失败）");
        }
        if (!spi.available()) {
            return SysInformerCapability.unavailable("System Informer 原生库存在但当前不可用");
        }
        int bytes;
        try {
            String envelope = spi.call("system.snapshot", "{}");
            bytes = envelope == null ? 0 : envelope.length();
        } catch (Throwable e) {
            return SysInformerCapability.unavailable(
                    "System Informer 原生库可加载但调用失败: " + e.getMessage());
        }
        if (bytes <= 0) {
            return SysInformerCapability.unavailable("System Informer 原生库可加载但调用返回空");
        }
        String platform;
        try {
            platform = spi.platform();
        } catch (Throwable ignored) {
            platform = "";
        }
        log.info("[native] System Informer 可用: platform={}, snapshotBytes={}", platform, bytes);
        return new SysInformerCapability(true, platform == null ? "" : platform, bytes, "");
    }

    /**
     * 清空缓存，下次调用重新探测。
     *
     * <p>原生库重装、替换或权限变化后由运维/管理端点触发。</p>
     */
    public void invalidate() {
        synchronized (this) {
            this.sysInformer = null;
            this.sysInformerAt = 0L;
        }
    }

    /**
     * System Informer 能力描述。
     *
     * @param available     是否可用
     * @param platform      原生产物报告的平台标识，不可用时为空串
     * @param snapshotBytes 一次快照的字节数，用于说明「能跑但返回空」
     * @param reason        不可用原因，可读文案
     */
    public record SysInformerCapability(boolean available, String platform, int snapshotBytes, String reason) {

        /**
         * 构造一个「不可用」结果。
         *
         * @param reason 不可用原因
         * @return 不可用结果
         */
        public static SysInformerCapability unavailable(String reason) {
            return new SysInformerCapability(false, "", 0, reason == null ? "" : reason);
        }
    }
}
