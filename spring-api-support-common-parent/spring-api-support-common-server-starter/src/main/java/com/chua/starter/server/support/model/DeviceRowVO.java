package com.chua.starter.server.support.model;

/**
 * 设备行视图（主机画像「设备管理」页）。
 *
 * <p>字段口径对齐 System Informer「Devices」页：名称 / 厂商 / 服务 / 类 / 枚举器 / 安装时间。
 * Windows 来自 {@code Win32_PnPEntity}（PNPClass=设备类、PNPDeviceID 前缀=枚举器）；
 * POSIX 来自 {@code lspci}（枚举器固定 PCI、服务与安装时间留空），没有对应概念的列留空串，不编造。</p>
 *
 * @param name         设备名称
 * @param manufacturer 厂商
 * @param service      驱动服务名（Windows 内核驱动服务，取不到为空串）
 * @param deviceClass  设备类（Display / Net / System / SoftwareDevice 等）
 * @param enumerator   枚举器（ROOT / SWD / PCI / USB / NET 等）
 * @param installed    安装时间展示文本（Windows 有 InstallDate 时给出，否则空串）
 * @param status       设备状态（Windows OK / Error / Unknown 等；POSIX 为空串）
 * @param instanceId   设备实例标识（PNPDeviceID / PCI 总线号）
 * @author CH
 * @since 4.0.0.61
 */
public record DeviceRowVO(
        String name,
        String manufacturer,
        String service,
        String deviceClass,
        String enumerator,
        String installed,
        String status,
        String instanceId) {
}
