package com.chua.starter.server.support.spi.impl;

import com.chua.starter.server.support.model.DeviceRowVO;
import com.chua.starter.server.support.model.ScheduledTaskRowVO;
import com.chua.starter.server.support.model.SystemEventRowVO;
import com.chua.starter.server.support.model.DiskPartitionRowVO;
import com.chua.starter.server.support.model.DriverRowVO;
import com.chua.starter.server.support.model.FirewallRuleRowVO;
import com.chua.starter.server.support.model.MountRowVO;
import com.chua.starter.server.support.model.ProcessThreadRowVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Windows PowerShell {@code ConvertTo-Json} 输出 → 行视图。
 *
 * <p>与 {@link WindowsProfileScripts} 一样按通道共用：本机/Agent 走 cmd 承载的 powershell.exe、
 * SSH/WinRM 走 PowerShell 管道，回传的都是同一份 JSON，解析必须同源。</p>
 *
 * <p>PowerShell 只有一条记录时 {@code ConvertTo-Json} 不带方括号，单对象也要按一行处理，
 * 否则「这台机器只有一条规则」会解析成空列表。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
final class WindowsProfileRows {

    /**
     * JSON 解析器
     */
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 一 GiB 的字节数
     */
    private static final double GIB_BYTES = 1024.0 * 1024.0 * 1024.0;

    private WindowsProfileRows() {
    }

    /**
     * {@code Get-NetFirewallRule} + {@code Get-NetFirewallPortFilter} → 规则视图。
     *
     * <p>协议 / 本地端口 / 远端端口取自关联的端口筛选器；端口值为 {@code Any}（不限定端口）时归一为空串，
     * 多端口已由脚本以英文逗号连接（如 {@code 80,443}），动态端口关键字（{@code RPC} / {@code RPC-EPMap} 等）原样保留。</p>
     *
     * @param json 命令输出
     * @return 规则列表，解析失败为空列表
     */
    static List<FirewallRuleRowVO> firewallRules(String json) {
        return rows(json, node -> {
            String ruleName = text(node, "DisplayName");
            return new FirewallRuleRowVO(
                    ruleName,
                    ruleName,
                    text(node, "Direction"),
                    text(node, "Action"),
                    text(node, "Enabled"),
                    text(node, "Profile"),
                    null,
                    text(node, "Protocol"),
                    portValue(node, "LocalPort"),
                    portValue(node, "RemotePort"),
                    null,
                    null,
                    null,
                    null);
        });
    }

    /**
     * 取端口字段；{@code Any}（不限定）视为没有端口约束，返回空串；数组按英文逗号连接并剔除 {@code Any}。
     *
     * @param node  JSON 节点
     * @param field 字段名
     * @return 端口文本，取不到或为 Any 返回空串
     */
    private static String portValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return "";
        }
        if (value.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode item : value) {
                String part = item.asText("").trim();
                if (part.isEmpty() || "any".equalsIgnoreCase(part)) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(part);
            }
            return sb.toString();
        }
        String text = value.asText("").trim();
        return "any".equalsIgnoreCase(text) ? "" : text;
    }

    /**
     * {@code Get-WindowsDriver} → 驱动视图。
     *
     * @param json 命令输出
     * @return 驱动列表，解析失败为空列表
     */
    static List<DriverRowVO> drivers(String json) {
        return rows(json, node -> {
            return new DriverRowVO(
                    text(node, "Driver"),
                    text(node, "OriginalFileName"),
                    null,
                    null,
                    null,
                    text(node, "ProviderName"),
                    text(node, "Version"),
                    text(node, "Date"),
                    text(node, "ClassName"),
                    "true".equalsIgnoreCase(text(node, "BootCritical")));
        });
    }

    /**
     * {@code Win32_PnPEntity} → 设备视图（主机画像「设备管理」页）。
     *
     * <p>枚举器取 {@code PNPDeviceID} 反斜杠前的前缀（ROOT / SWD / PCI / USB / NET …）；
     * 缺失字段一律空串，不编造。</p>
     *
     * @param json 命令输出
     * @return 设备列表，解析失败为空列表
     */
    static List<DeviceRowVO> devices(String json) {
        return rows(json, node -> {
            String instanceId = text(node, "PNPDeviceID");
            String enumerator = "";
            if (!instanceId.isEmpty()) {
                int cut = instanceId.indexOf('\\');
                enumerator = (cut > 0 ? instanceId.substring(0, cut) : instanceId).toUpperCase(Locale.ROOT);
                // 软件设备（SWD）的 PNPDeviceID 以 {GUID} 开头，真实枚举器是 SWD
                if (enumerator.startsWith("{")) {
                    enumerator = "SWD";
                }
            }
            return new DeviceRowVO(
                    text(node, "Name"),
                    text(node, "Manufacturer"),
                    text(node, "Service"),
                    text(node, "PNPClass"),
                    enumerator,
                    text(node, "Installed"),
                    text(node, "Status"),
                    instanceId,
                    text(node, "Parent"));
        });
    }

    /**
     * {@code Get-ScheduledTask} → 计划任务视图。
     *
     * <p>State 为 {@code Disabled} 视为停用，其余（Ready / Running / Queued / Unknown）视为启用；
     * 下次 / 上次运行时间当前通道不取，留空串由界面显示「—」。</p>
     *
     * @param json 命令输出
     * @return 计划任务列表，解析失败为空列表
     */
    static List<ScheduledTaskRowVO> scheduledTasks(String json) {
        return rows(json, node -> {
            String state = text(node, "State");
            Boolean enabled = state.isEmpty() ? null : !"Disabled".equalsIgnoreCase(state);
            return new ScheduledTaskRowVO(
                    text(node, "Name"),
                    text(node, "Path"),
                    "Windows 任务计划",
                    text(node, "Trigger"),
                    text(node, "Action"),
                    text(node, "UserId"),
                    state,
                    enabled,
                    text(node, "NextRun"),
                    text(node, "LastRun"),
                    text(node, "Description"));
        });
    }

    /**
     * Windows 事件通道（{@code Get-WinEvent}）→ 系统事件视图。
     *
     * <p>级别按 {@code Level} 数值归一（1 关键 / 2 错误 / 3 警告 / 4 信息 / 0 信息 / 5 详细），
     * 数值缺失时按 {@code LevelDisplayName} 中英文关键字兜底。</p>
     *
     * @param json 命令输出
     * @return 事件列表，解析失败为空列表
     */
    static List<SystemEventRowVO> systemEvents(String json) {
        return rows(json, node -> new SystemEventRowVO(
                text(node, "Time"),
                eventLevel((int) number(node, "LevelNum"), text(node, "Level")),
                text(node, "Source"),
                text(node, "Channel"),
                text(node, "Id"),
                text(node, "Message")));
    }

    /** 事件级别归一：critical / error / warning / info / verbose */
    static String eventLevel(int levelNum, String display) {
        switch (levelNum) {
            case 1:
                return "critical";
            case 2:
                return "error";
            case 3:
                return "warning";
            case 4:
            case 0:
                return "info";
            case 5:
                return "verbose";
            default:
                break;
        }
        String d = display == null ? "" : display.trim().toLowerCase(Locale.ROOT);
        if (d.contains("critical") || d.contains("关键")) {
            return "critical";
        }
        if (d.contains("error") || d.contains("错误")) {
            return "error";
        }
        if (d.contains("warning") || d.contains("警告")) {
            return "warning";
        }
        if (d.contains("verbose") || d.contains("详细")) {
            return "verbose";
        }
        return "info";
    }

    /**
     * PowerShell {@code ThreadObject} → 线程视图。
     *
     * <p>字段取自 {@link WindowsProfileScripts#threads(int)} 的投影结果；Windows 没有线程名，
     * {@code name} 整列留空，Linux 侧才给 {@code comm}。</p>
     *
     * @param json 命令输出
     * @return 线程列表，解析失败为空列表
     */
    static List<ProcessThreadRowVO> threads(String json) {
        return rows(json, node -> {
            return new ProcessThreadRowVO(
                    number(node, "Id"),
                    decimal(node, "Cpu"),
                    0,
                    text(node, "ThreadState"),
                    "",
                    text(node, "Priority"),
                    text(node, "WaitReason"),
                    clockText(number(node, "CpuMs")));
        });
    }

    /**
     * {@code Get-Volume} → 分区视图（容量统一为 GiB 文本）。
     *
     * @param json 命令输出
     * @return 分区列表，解析失败为空列表
     */
    static List<DiskPartitionRowVO> partitions(String json) {
        return rows(json, node -> {
            long size = number(node, "Size");
            long remaining = number(node, "SizeRemaining");
            String letter = text(node, "DriveLetter");
            String label = text(node, "FileSystemLabel");
            return new DiskPartitionRowVO(
                    letter.isEmpty() ? label : letter + ":\\",
                    text(node, "FileSystem"),
                    gibText(size),
                    gibText(size - remaining),
                    gibText(remaining),
                    size <= 0 ? "" : Math.round((size - remaining) * 100.0 / size) + "%",
                    label);
        });
    }

    /**
     * {@code Win32_LogicalDisk} → 挂载行（盘符即挂载点）。
     *
     * <p>Windows 没有 Linux 那种「设备挂到目录」的挂载表，盘符就是挂载点，
     * 因此 source 用设备号（{@code C:}），target 用 {@code C:\} 形式。
     * 没有盘符的卷 target 留空，页面显示为未挂载。</p>
     *
     * @param json 命令输出
     * @return 挂载行列表，解析失败为空列表
     */
    static List<MountRowVO> logicalDisks(String json) {
        return rows(json, node -> {
            String device = text(node, "DeviceID");
            String label = text(node, "VolumeName");
            long size = number(node, "Size");
            long free = number(node, "FreeSpace");
            long used = size <= 0 ? -1L : Math.max(0L, size - free);
            double usage = size <= 0 ? -1D : Math.round(used * 1000.0 / size) / 10.0;
            return new MountRowVO(
                    device.isEmpty() ? label : device,
                    device.isEmpty() ? "" : device + "\\",
                    text(node, "FileSystem"),
                    driveTypeText(number(node, "DriveType")),
                    size,
                    used,
                    free,
                    usage,
                    device);
        });
    }

    /**
     * 盘类型数字转可读文本。
     *
     * @param type {@code Win32_LogicalDisk.DriveType}
     * @return 0=未知 / 2=可移动 / 3=本地固定 / 4=网络 / 5=光驱 / 6=内存盘
     */
    private static String driveTypeText(long type) {
        return switch ((int) type) {
            case 2 -> "可移动";
            case 3 -> "本地固定";
            case 4 -> "网络驱动器";
            case 5 -> "光驱";
            case 6 -> "内存盘";
            default -> "未知类型";
        };
    }

    /**
     * 进程模块（DLL）清单。
     *
     * @param json PowerShell 输出
     * @return 模块列表，解析失败为空列表
     */
    static List<com.chua.starter.server.support.model.ModuleRowVO> modules(String json) {
        return rows(json, node -> new com.chua.starter.server.support.model.ModuleRowVO(
                text(node, "Name"),
                text(node, "Path"),
                text(node, "BaseAddress"),
                number(node, "Size"),
                text(node, "Version"),
                text(node, "Company"),
                ""));
    }

    /**
     * 进程句柄（可枚举的部分）。
     *
     * @param json PowerShell 输出
     * @return 句柄列表，解析失败为空列表
     */
    static List<com.chua.starter.server.support.model.HandleRowVO> handles(String json) {
        return rows(json, node -> new com.chua.starter.server.support.model.HandleRowVO(
                text(node, "Id"),
                text(node, "Kind"),
                text(node, "Name"),
                text(node, "Access"),
                null));
    }

    /**
     * 进程内存映射（模块级）。
     *
     * @param json PowerShell 输出
     * @return 映射列表，解析失败为空列表
     */
    static List<com.chua.starter.server.support.model.MappingRowVO> mappings(String json) {
        return rows(json, node -> new com.chua.starter.server.support.model.MappingRowVO(
                text(node, "BaseAddress"),
                number(node, "Size"),
                text(node, "Protection"),
                text(node, "Kind"),
                text(node, "Path")));
    }

    /**
     * 进程令牌 / 凭据。
     *
     * @param json PowerShell 输出
     * @return 凭据；解析失败返回 null（调用方按「取不到」处理）
     */
    static com.chua.starter.server.support.model.CredentialVO credential(String json) {
        List<com.chua.starter.server.support.model.CredentialVO> list = rows(json, node ->
                new com.chua.starter.server.support.model.CredentialVO(
                        text(node, "Owner"),
                        text(node, "TokenType"),
                        text(node, "ImpersonationLevel"),
                        text(node, "IntegrityLevel"),
                        null,
                        List.of(),
                        List.of(),
                        List.of(),
                        text(node, "Seccomp"),
                        null,
                        text(node, "SecurityLabel"),
                        List.of()));
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 内存条（SMBIOS）。
     *
     * @param json PowerShell 输出
     * @return 插槽列表，解析失败为空列表
     */
    static List<com.chua.starter.server.support.model.MemoryModuleRowVO> memoryModules(String json) {
        return rows(json, node -> new com.chua.starter.server.support.model.MemoryModuleRowVO(
                text(node, "Slot"),
                number(node, "Capacity"),
                memoryTypeText(text(node, "MemoryType")),
                (int) number(node, "Speed"),
                text(node, "Manufacturer"),
                text(node, "Serial")));
    }

    /**
     * 磁盘 IO 累计计数。
     *
     * @param json PowerShell 输出
     * @return 设备列表，解析失败为空列表
     */
    static List<com.chua.starter.server.support.model.DiskIoRowVO> diskIo(String json) {
        return rows(json, node -> new com.chua.starter.server.support.model.DiskIoRowVO(
                text(node, "Name"),
                number(node, "ReadBytes"),
                number(node, "WrittenBytes"),
                number(node, "ReadCount"),
                number(node, "WriteCount"),
                null));
    }

    /**
     * 电池。
     *
     * @param json PowerShell 输出
     * @return 电池列表，解析失败为空列表
     */
    static List<com.chua.starter.server.support.model.BatteryRowVO> batteries(String json) {
        return rows(json, node -> new com.chua.starter.server.support.model.BatteryRowVO(
                text(node, "Name"),
                node.hasNonNull("Percentage") ? decimal(node, "Percentage") : null,
                text(node, "State"),
                null,
                null));
    }

    /**
     * SMBIOS 内存类型编码转可读文本。
     *
     * <p>PowerShell 5.1 的 {@code Win32_PhysicalMemory.SMBIOSMemoryType} 是数字编码，
     * 直接展示会出现「MemoryType=26」这种无法解读的值。</p>
     *
     * @param raw 原始编码文本
     * @return 可读类型；未知编码原样返回
     */
    private static String memoryTypeText(String raw) {
        String text = raw == null ? "" : raw.trim();
        return switch (text) {
            case "20" -> "DDR";
            case "21" -> "DDR2";
            case "22" -> "DDR2 FB-DIMM";
            case "24" -> "DDR3";
            case "26" -> "DDR4";
            case "27" -> "LPDDR";
            case "28" -> "LPDDR2";
            case "29" -> "LPDDR3";
            case "30" -> "LPDDR4";
            case "34" -> "DDR5";
            case "35" -> "LPDDR5";
            case "" -> "";
            default -> text;
        };
    }

    /**
     * 把 JSON 解析成结构化行。
     *
     * @param json   JSON 文本
     * @param mapper 节点 → 行视图
     * @param <R>    行类型
     * @return 行列表，解析失败为空列表
     */
    private static <R> List<R> rows(String json, Function<JsonNode, R> mapper) {        List<R> rows = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return rows;
        }
        try {
            JsonNode root = MAPPER.readTree(json);
            if (root.isArray()) {
                for (JsonNode node : root) {
                    rows.add(mapper.apply(node));
                }
            } else if (root.isObject()) {
                rows.add(mapper.apply(root));
            }
        } catch (Exception e) {
            log.warn("解析 PowerShell JSON 失败: {}", e.getMessage());
        }
        return rows;
    }

    /**
     * 取文本字段；PowerShell 把枚举序列化成对象时取其 DisplayValue。
     *
     * @param node  JSON 节点
     * @param field 字段名
     * @return 文本，取不到返回空串
     */
    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return "";
        }
        if (value.isObject()) {
            JsonNode display = value.get("DisplayValue");
            return display == null ? value.toString() : display.asText();
        }
        return value.asText();
    }

    /**
     * 取数值字段。
     *
     * @param node  JSON 节点
     * @param field 字段名
     * @return 数值，取不到返回 0
     */
    private static long number(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || !value.isNumber() ? 0L : value.asLong();
    }

    /**
     * 取小数字段（线程 CPU 占用是采样出来的百分比）。
     *
     * @param node  JSON 节点
     * @param field 字段名
     * @return 数值，取不到返回 0
     */
    private static double decimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || !value.isNumber() ? 0D : value.asDouble();
    }

    /**
     * 毫秒数转 {@code 时:分:秒.毫秒} 展示文本。
     *
     * @param millis 毫秒数
     * @return 形如 {@code 0:12:34.560}
     */
    private static String clockText(long millis) {
        long ms = Math.max(0L, millis);
        return String.format(Locale.ROOT, "%d:%02d:%02d.%03d",
                ms / 3_600_000L, (ms / 60_000L) % 60L, (ms / 1_000L) % 60L, ms % 1_000L);
    }

    /**
     * 字节数转 GiB 展示文本。
     *
     * @param bytes 字节数
     * @return 形如 {@code 12.3G}
     */
    private static String gibText(long bytes) {
        return String.format(Locale.ROOT, "%.1fG", bytes / GIB_BYTES);
    }
}