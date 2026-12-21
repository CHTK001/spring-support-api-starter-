package com.chua.starter.server.support.model;

/**
 * 设备行视图（主机画像「设备管理」页）。
 *
 * <p>字段口径对齐 System Informer「Devices」页：名称 / 厂商 / 服务 / 类 / 枚举器 / 安装时间，
 * 并按设备父子关系（{@code parentId}）呈现为设备树：</p>
 * <ul>
 *   <li>Windows：{@code Win32_PnPEntity} + {@code DEVPKEY_Device_Parent}（批量取父设备实例标识），
 *       {@code PNPClass}=设备类、{@code PNPDeviceID} 前缀=枚举器；</li>
 *   <li>Linux：{@code lspci -Dnn}（PCI 设备，父设备由 sysfs 拓扑推导）+ {@code lsusb}（USB 设备）+ sysfs 块设备；</li>
 *   <li>macOS：{@code system_profiler -json}（USB / PCI / 显示 / 网络 / 音频 / 蓝牙 / 存储 的嵌套树）。</li>
 * </ul>
 * <p>没有对应概念的列留空串，不编造。</p>
 *
 * @param name         设备名称
 * @param manufacturer 厂商
 * @param service      驱动服务名（Windows 内核驱动服务 / Linux 内核驱动模块 / macOS 驱动名，取不到为空串）
 * @param deviceClass  设备类（Display / Net / System / SoftwareDevice / Audio / Storage 等）
 * @param enumerator   枚举器（ROOT / SWD / PCI / USB / ACPI / Display / Net 等）
 * @param installed    安装时间展示文本（取不到为空串）
 * @param status       设备状态（Windows OK / Error / Unknown 等；Linux 空串；macOS 空串）
 * @param instanceId   设备实例标识（PNPDeviceID / PCI 总线号 / USB 端口路径 / system_profiler 节点路径）
 * @param parentId     父设备实例标识（顶层设备为空串或指向不在清单里的根，如 {@code HTREE\ROOT\0}）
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
        String instanceId,
        String parentId) {
}
