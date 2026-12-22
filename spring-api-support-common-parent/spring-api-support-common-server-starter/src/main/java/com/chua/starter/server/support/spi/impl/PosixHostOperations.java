package com.chua.starter.server.support.spi.impl;

import com.chua.starter.server.support.enums.ServiceAction;
import com.chua.starter.server.support.model.DeletedFileRowVO;
import com.chua.starter.server.support.model.DeletedFilesVO;
import com.chua.starter.server.support.model.DiskPartitionRowVO;
import com.chua.starter.server.support.model.DeviceRowVO;
import com.chua.starter.server.support.model.ScheduledTaskRowVO;
import com.chua.starter.server.support.model.SystemEventRowVO;
import com.chua.starter.server.support.model.DriverRowVO;
import com.chua.starter.server.support.model.EnvVarVO;
import com.chua.starter.server.support.model.FirewallRuleInputVO;
import com.chua.starter.server.support.model.FirewallRuleRowVO;
import com.chua.starter.server.support.model.FirewallRuleUpdateVO;
import com.chua.starter.server.support.model.HostActionVO;
import com.chua.starter.server.support.model.InodeUsageVO;
import com.chua.starter.server.support.model.MountRowVO;
import com.chua.starter.server.support.model.NetworkConfigVO;
import com.chua.starter.server.support.model.ProcessThreadRowVO;
import com.chua.starter.server.support.model.StartupItemVO;
import com.chua.starter.server.support.model.SystemConfigItemVO;
import com.chua.starter.server.support.spi.HostOperations;
import com.chua.starter.server.support.spi.SectionUnavailableException;
import com.chua.starter.server.support.spi.SystemInfoProvider;
import com.chua.starter.server.support.support.ShellSupport;
import com.chua.starter.server.support.entity.MsServerHost;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Linux / macOS 平台的动作与采集命令。
 *
 * <p>命令按 {@code /bin/sh} 语义拼装：进程存在性用 {@code kill -0} 探测，服务状态用
 * {@code systemctl show} 单查，网络配置走 NetworkManager 的 {@code nmcli}。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
public class PosixHostOperations extends HostOperations {

    private static final DateTimeFormatter JOURNAL_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * @param channel 目标主机所在通道
     * @param host    目标主机
     */
    public PosixHostOperations(SystemInfoProvider channel, MsServerHost host) {
        super(channel, host);
    }

    @Override
    protected boolean processAlive(int pid) {
        String out = run("kill -0 " + pid + " 2>/dev/null && echo ALIVE || echo DEAD").output();
        if (out == null || out.isBlank()) {
            return false;
        }
        String upper = out.toUpperCase(Locale.ROOT);
        return upper.contains("ALIVE") && !upper.contains("DEAD");
    }

    @Override
    protected String killCommand(int pid) {
        return "kill -9 " + pid;
    }

    @Override
    protected String suspendCommand(int pid) {
        return "kill -STOP " + pid;
    }

    @Override
    protected String resumeCommand(int pid) {
        return "kill -CONT " + pid;
    }

    /**
     * 回查挂起态：进程整体被 {@code kill -STOP} 后，{@code ps -o stat=} 会带 {@code T}。
     *
     * <p>返回线程总数或 0 而不是布尔：沿用与 Windows 相同的「挂起线程数」口径，
     * 上层不必分平台判断。-1 表示进程不存在。</p>
     *
     * @param pid 进程 ID
     * @return 挂起态线程数（0 或全部）、-1 表示进程不存在
     */
    @Override
    protected long suspendedThreadCount(int pid) {
        String out = run("ps -o stat= -p " + pid + " 2>/dev/null").output();
        if (out == null || out.isBlank()) {
            return -1L;
        }
        String stat = out.trim();
        if (stat.isEmpty()) {
            return -1L;
        }
        // T = 停止（作业控制），t = 被调试器停止
        boolean stopped = stat.charAt(0) == 'T' || stat.charAt(0) == 't'
                || stat.contains(" T") || stat.contains(" t");
        return stopped ? 1L : 0L;
    }

    /**
     * 设置进程优先级：{@code renice} 修改 nice 值（-20 最高，19 最低）。
     *
     * <p>提高优先级（更小的 nice）通常需要 root，失败时把目标机原文交回上层。</p>
     */
    @Override
    public com.chua.starter.server.support.model.HostActionVO setProcessPriority(int pid, String priority) {
        int nice = niceOf(priority);
        if (nice == Integer.MIN_VALUE) {
            return com.chua.starter.server.support.model.HostActionVO.fail("不支持的优先级: " + priority
                    + "（可用 Idle / BelowNormal / Normal / AboveNormal / High / RealTime）");
        }
        ShellSupport.ProbeResult result = run("renice -n " + nice + " -p " + pid);
        if (result.failed()) {
            return com.chua.starter.server.support.model.HostActionVO.fail(
                    "进程 " + pid + " 优先级设置失败" + detail(result));
        }
        String actual = run("ps -o nice= -p " + pid + " 2>/dev/null").output();
        long got = actual == null ? Long.MIN_VALUE : firstInt(actual);
        if (got == nice) {
            return com.chua.starter.server.support.model.HostActionVO.ok(
                    "进程 " + pid + " nice 已设为 " + nice);
        }
        return com.chua.starter.server.support.model.HostActionVO.fail(
                "进程 " + pid + " 优先级回读不一致（期望 " + nice + "，实际 " + actual + "）"
                        + detail(result));
    }

    /**
     * 设置进程 CPU 亲和：{@code taskset}。
     */
    @Override
    public com.chua.starter.server.support.model.HostActionVO setProcessAffinity(int pid, String cpus) {
        String list = cpus == null ? "" : cpus.trim();
        if (list.isEmpty() || !list.matches("[0-9,\\s]+")) {
            return com.chua.starter.server.support.model.HostActionVO.fail(
                    "非法的处理器列表: " + cpus + "（形如 0,1,2，取值 0 起）");
        }
        ShellSupport.ProbeResult result = run("taskset -pc " + list.replaceAll("\\s+", "") + " " + pid);
        if (result.failed()) {
            return com.chua.starter.server.support.model.HostActionVO.fail(
                    "进程 " + pid + " CPU 亲和设置失败" + detail(result));
        }
        return com.chua.starter.server.support.model.HostActionVO.ok(
                "进程 " + pid + " CPU 亲和已设为 " + list + detail(result));
    }

    /**
     * 优先级类名映射到 POSIX nice 值。
     *
     * @param priority 优先级类名
     * @return nice 值；不支持返回 {@link Integer#MIN_VALUE}
     */
    private static int niceOf(String priority) {
        String key = priority == null ? "" : priority.trim().toLowerCase(Locale.ROOT);
        return switch (key) {
            case "idle" -> 19;
            case "belownormal" -> 10;
            case "normal" -> 0;
            case "abovenormal" -> -5;
            case "high" -> -10;
            case "realtime" -> -20;
            default -> Integer.MIN_VALUE;
        };
    }

    @Override
    protected String serviceCommand(String name, ServiceAction action) {
        return "systemctl " + action.getCode() + " " + name;
    }

    @Override
    protected String serviceState(String name) {
        String out = run("systemctl show -p LoadState,ActiveState --value " + name + " 2>/dev/null").output();
        if (out == null || out.isBlank()) {
            return "UNKNOWN";
        }
        String text = out.trim();
        if (text.contains("not-found") || text.contains("MISSING")) {
            return "MISSING";
        }
        String[] lines = text.split("\\r?\\n");
        String state = lines[lines.length - 1].trim();
        if ("running".equalsIgnoreCase(state) || "active".equalsIgnoreCase(state)) {
            return "RUNNING";
        }
        if ("stopped".equalsIgnoreCase(state) || "inactive".equalsIgnoreCase(state) || "failed".equalsIgnoreCase(state)) {
            return "STOPPED";
        }
        return "UNKNOWN";
    }

    /**
     * 重启进程：从 {@code /proc} 读回命令行与工作目录，杀掉后以原样后台拉起。
     *
     * <p>只回「指令已下发」而不回「已重启」：拉起是分离出去的子进程，通道拿不到它的退出状态，
     * 谎报成功会让操作者以为服务已经恢复。</p>
     */
    @Override
    public HostActionVO restartProcess(int pid) {
        String command = "A=$(tr '\\0' ' ' < /proc/" + pid + "/cmdline); "
                + "D=$(readlink /proc/" + pid + "/cwd); "
                + "kill -9 " + pid + " 2>/dev/null; sleep 1; "
                + "( cd \"$D\" && nohup $A >/dev/null 2>&1 & )";
        ShellSupport.ProbeResult result = run(command);
        return result.failed()
                ? HostActionVO.fail("进程 " + pid + " 重启失败" + detail(result))
                : HostActionVO.ok("进程 " + pid + " 重启指令已下发" + detail(result));
    }

    @Override
    public HostActionVO applyNetworkConfig(NetworkConfigVO config) {
        String ifname = trim(config.ifname());
        if (ifname.isEmpty()) {
            return HostActionVO.fail("缺少网卡名 ifname");
        }
        String command = nmcliCommand(config, ifname);
        if (command == null) {
            return HostActionVO.fail("静态地址缺少 ip");
        }
        ShellSupport.ProbeResult result = run(command);
        return result.failed()
                ? HostActionVO.fail("网络配置未生效" + detail(result))
                : HostActionVO.ok("网络配置已应用" + detail(result));
    }

    @Override
    public List<FirewallRuleRowVO> firewallRules() {
        // iptables 读规则要 root。目标机不给权限时命令退出码非 0，上层会把它报成
        // 「通道不可达」——那句话会让人去查 SSH/网络，而真正缺的是权限。
        try {
            return parseIptables(output("iptables -L -n --line-numbers"));
        } catch (RuntimeException denied) {
            try {
                // 免密 sudo 是 Linux 上最常见的授权方式；-n 不弹密码，失败就失败
                return parseIptables(output("sudo -n iptables -L -n --line-numbers 2>/dev/null"));
            } catch (RuntimeException ignored) {
                throw new SectionUnavailableException(
                        "没有权限读取防火墙规则：目标机当前账号不是 root，且没有免密 sudo。"
                                + "给该账号配置 NOPASSWD 的 iptables，或改用 root 账号接入。"
                                + "原始原因: " + denied.getMessage());
            }
        }
    }

    @Override
    public List<DriverRowVO> drivers() {
        return parseLsmod(output("lsmod"));
    }

    /** PCI 厂商 ID → 厂商名（lspci 的设备串里厂商名不总好拆，常见厂商用 ID 兜底；未知厂商留空不编造） */
    private static final Map<String, String> PCI_VENDORS = Map.ofEntries(
            Map.entry("8086", "Intel"), Map.entry("10de", "NVIDIA"), Map.entry("1002", "AMD"),
            Map.entry("1022", "AMD"), Map.entry("1af4", "Red Hat"), Map.entry("1b36", "Red Hat"),
            Map.entry("15ad", "VMware"), Map.entry("80ee", "Oracle VirtualBox"), Map.entry("1234", "QEMU"),
            Map.entry("14e4", "Broadcom"), Map.entry("10ec", "Realtek"), Map.entry("168c", "Qualcomm"),
            Map.entry("1a2c", "China Mobile"), Map.entry("144d", "Samsung"), Map.entry("1c5c", "SK hynix"),
            Map.entry("1344", "Micron"), Map.entry("15b7", "SanDisk"), Map.entry("1cc1", "ADATA"),
            Map.entry("1987", "Phison"), Map.entry("1d0f", "Amazon"), Map.entry("1ae0", "Google"),
            Map.entry("1414", "Microsoft"), Map.entry("1014", "IBM"), Map.entry("19a2", "Emulex"),
            Map.entry("1077", "QLogic"), Map.entry("1fc1", "QLogic"), Map.entry("1000", "Broadcom/LSI"),
            // 真机 200.200 实测补录：Cirrus Logic GD 5446（1013）、NEC uPD720200 USB3（1033）等常见厂商
            Map.entry("1013", "Cirrus Logic"), Map.entry("1033", "NEC"), Map.entry("1b21", "ASMedia"),
            Map.entry("1b4b", "Marvell"), Map.entry("197b", "JMicron"), Map.entry("105a", "Promise"),
            Map.entry("1095", "Silicon Image"), Map.entry("1001", "Silicon Image"), Map.entry("1912", "Renesas"),
            Map.entry("10db", "Renesas"));

    /** USB bDeviceClass → 可读设备类（00 表示由接口定义；未知原样标注） */
    private static final Map<String, String> USB_CLASS = Map.ofEntries(
            // 00 表示类由接口描述符定义（如 QEMU USB Tablet），不写成「USB 00」
            Map.entry("00", "Interface-defined"),
            Map.entry("02", "CDC Communications"), Map.entry("03", "HID"), Map.entry("05", "Physical"),
            Map.entry("06", "Imaging"), Map.entry("07", "Printer"), Map.entry("08", "Mass Storage"),
            Map.entry("09", "Hub"), Map.entry("0a", "CDC Data"), Map.entry("0b", "Smart Card"),
            Map.entry("0d", "Content Security"), Map.entry("0e", "Video"), Map.entry("0f", "Personal Healthcare"),
            Map.entry("dc", "Diagnostic"), Map.entry("e0", "Wireless Controller"), Map.entry("ef", "Miscellaneous"),
            Map.entry("fe", "Application Specific"), Map.entry("ff", "Vendor Specific"));

    /**
     * 设备清单（POSIX 通道，Linux）：PCI（{@code lspci -Dknn}，含内核驱动）＋ USB（{@code /sys/bus/usb/devices}），
     * 用 sysfs 拓扑（{@code readlink -f} 的父目录）还原父子关系，前端按 parentId 组树。
     *
     * <p>没有 lspci / sysfs 时对应部分为空列表；字段拿不到留空串，不编造。</p>
     */
    @Override
    public List<DeviceRowVO> devices() {
        List<DeviceRowVO> list = new ArrayList<>();
        Map<String, String> pciParent = pciParents();
        String text = output("LC_ALL=C lspci -Dknn 2>/dev/null");
        if (text != null && !text.isBlank()) {
            appendPciDevices(text, pciParent, list);
        }
        appendUsbDevices(list);
        return list;
    }

    /** PCI 设备的父总线号：sysfs 真实路径里父目录名仍是 PCI 地址（如 {@code 0000:00:1c.0}）时即为父设备 */
    private Map<String, String> pciParents() {
        Map<String, String> map = new java.util.HashMap<>();
        String text = output("for d in /sys/bus/pci/devices/*; do p=$(readlink -f $d 2>/dev/null); [ -n $p ] && echo \"P|${d##*/}|${p%/*}\"; done");
        if (text == null) {
            return map;
        }
        for (String line : text.split("\\r?\\n")) {
            if (!line.startsWith("P|")) {
                continue;
            }
            String[] parts = line.split("\\|");
            if (parts.length < 3) {
                continue;
            }
            String parentPath = parts[2];
            int slash = parentPath.lastIndexOf('/');
            String parent = slash >= 0 ? parentPath.substring(slash + 1) : parentPath;
            if (parent.matches("[0-9a-fA-F]{4}:[0-9a-fA-F]{2}:[0-9a-fA-F]{2}\\.[0-7]")) {
                map.put(parts[1], parent);
            }
        }
        return map;
    }

    /**
     * {@code lspci -Dknn} 文本 → 设备行：设备行给出总线号/类/名称，紧随的
     * {@code Kernel driver in use: xxx} 续行回填服务名（驱动），{@code (rev xx)} 与 {@code [vvvv:dddd]} 从名称里剥掉。
     */
    static void appendPciDevices(String text, Map<String, String> parentMap, List<DeviceRowVO> list) {
        List<String[]> rows = new ArrayList<>();
        int index = -1;
        for (String raw : text.split("\\r?\\n")) {
            if (raw.isEmpty()) {
                continue;
            }
            if (Character.isWhitespace(raw.charAt(0))) {
                int k = raw.indexOf("Kernel driver in use:");
                if (k >= 0 && index >= 0) {
                    rows.get(index)[4] = raw.substring(k + "Kernel driver in use:".length()).trim();
                }
                continue;
            }
            int sp = raw.indexOf(' ');
            if (sp <= 0) {
                continue;
            }
            String busId = raw.substring(0, sp);
            if (!busId.matches("[0-9a-fA-F]{4}:[0-9a-fA-F]{2}:[0-9a-fA-F]{2}\\.[0-7]")) {
                continue;
            }
            String rest = raw.substring(sp + 1).trim();
            int colon = rest.indexOf(": ");
            String cls = colon > 0 ? rest.substring(0, colon) : rest;
            int cb = cls.lastIndexOf(" [");
            if (cb > 0) {
                cls = cls.substring(0, cb).trim();
            }
            String name = colon > 0 ? rest.substring(colon + 2).trim() : "";
            String vendorId = "";
            int nb = name.lastIndexOf(" [");
            if (nb > 0) {
                int ne = name.indexOf(']', nb);
                String bracket = ne > nb ? name.substring(nb + 2, ne).trim() : "";
                int bc = bracket.indexOf(':');
                if (bc == 4) {
                    vendorId = bracket.substring(0, 4).toLowerCase(Locale.ROOT);
                    name = name.substring(0, nb).trim();
                }
            }
            name = name.replaceAll("\\s*\\(rev [0-9a-fA-F]+\\)\\s*$", "").trim();
            String manufacturer = PCI_VENDORS.getOrDefault(vendorId, vendorFromName(name));
            // [0]总线号 [1]设备类 [2]名称 [3]厂商ID [4]驱动服务 [5]厂商
            rows.add(new String[]{busId, cls, name, vendorId, "", manufacturer});
            index = rows.size() - 1;
        }
        for (String[] r : rows) {
            list.add(new DeviceRowVO(r[2], r[5], r[4], r[1], "PCI", "", "", r[0], parentMap.getOrDefault(r[0], "")));
        }
    }

    /** 从 lspci 设备名里识别常见厂商（厂商 ID 不在映射表时的兜底；认不出返回空串） */
    private static String vendorFromName(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.contains("intel")) return "Intel";
        if (n.contains("nvidia")) return "NVIDIA";
        if (n.contains("advanced micro devices") || n.equals("amd") || n.startsWith("amd ")) return "AMD";
        if (n.contains("broadcom")) return "Broadcom";
        if (n.contains("realtek")) return "Realtek";
        if (n.contains("qualcomm")) return "Qualcomm";
        if (n.contains("vmware")) return "VMware";
        if (n.contains("red hat")) return "Red Hat";
        if (n.contains("huawei")) return "Huawei";
        if (n.contains("mellanox")) return "Mellanox";
        if (n.contains("samsung")) return "Samsung";
        if (n.contains("marvell")) return "Marvell";
        if (n.contains("toshiba")) return "Toshiba";
        if (n.contains("lite-on")) return "Lite-On";
        if (n.contains("cirrus logic")) return "Cirrus Logic";
        if (n.startsWith("nec ") || n.startsWith("nec corporation")) return "NEC";
        if (n.contains("asmedia")) return "ASMedia";
        if (n.contains("jmicron")) return "JMicron";
        if (n.contains("silicon image")) return "Silicon Image";
        if (n.contains("renesas")) return "Renesas";
        if (n.contains("promise technology")) return "Promise";
        return "";
    }

    /**
     * USB 设备：遍历 {@code /sys/bus/usb/devices/*} 逐台拼一行（{@code USB|id|vid|pid|厂商|产品|bDeviceClass|驱动|真实路径}），
     * 根集线器（{@code usbN}）挂到其 PCI 控制器（真实路径父目录就是 PCI 地址），子设备按端口号推导父端口（{@code 1-1.2} → {@code 1-1}）。
     */
    private void appendUsbDevices(List<DeviceRowVO> list) {
        String text = output("for d in /sys/bus/usb/devices/*; do [ -r $d/idVendor ] || continue; r=$(readlink -f $d); drv=$(readlink -f $d/driver 2>/dev/null); echo \"USB|${d##*/}|$(cat $d/idVendor 2>/dev/null)|$(cat $d/idProduct 2>/dev/null)|$(cat $d/manufacturer 2>/dev/null)|$(cat $d/product 2>/dev/null)|$(cat $d/bDeviceClass 2>/dev/null)|${drv##*/}|$r\"; done");
        parseUsbDevices(text, list);
    }

    /** {@code /sys/bus/usb/devices} 采集文本 → USB 设备行（拆出来便于无 Linux 环境时用样本输出做单测） */
    static void parseUsbDevices(String text, List<DeviceRowVO> list) {
        if (text == null || text.isBlank()) {
            return;
        }
        List<String[]> rows = new ArrayList<>();
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (String line : text.split("\\r?\\n")) {
            if (!line.startsWith("USB|")) {
                continue;
            }
            String[] p = line.split("\\|", -1);
            if (p.length < 9) {
                continue;
            }
            rows.add(new String[]{p[1].trim(), p[2].trim(), p[3].trim(), p[4].trim(), p[5].trim(), p[6].trim(), p[7].trim(), p[8].trim()});
            ids.add(p[1].trim());
        }
        for (String[] r : rows) {
            String id = r[0];
            String vid = r[1];
            String pid = r[2];
            String mfr = r[3];
            String product = r[4];
            String cls = r[5].toLowerCase(Locale.ROOT);
            String drv = r[6];
            String path = r[7];
            boolean rootHub = id.startsWith("usb");
            String deviceClass = USB_CLASS.getOrDefault(cls, cls.isEmpty() ? (rootHub ? "Hub" : "USB") : ("USB " + cls));
            String name = !product.isEmpty() ? product : (rootHub ? "USB 根集线器 " + id : "USB 设备 " + vid + ":" + pid);
            String parent = "";
            if (id.contains(".")) {
                parent = id.substring(0, id.lastIndexOf('.'));
            } else if (id.contains("-")) {
                parent = "usb" + id.substring(0, id.indexOf('-'));
            } else {
                int slash = path.lastIndexOf('/');
                String pp = slash > 0 ? path.substring(0, slash) : "";
                int s2 = pp.lastIndexOf('/');
                String cand = s2 >= 0 ? pp.substring(s2 + 1) : "";
                if (cand.matches("[0-9a-fA-F]{4}:[0-9a-fA-F]{2}:[0-9a-fA-F]{2}\\.[0-7]")) {
                    parent = cand;
                }
            }
            String parentId = "";
            if (!parent.isEmpty()) {
                if (parent.matches("[0-9a-fA-F]{4}:[0-9a-fA-F]{2}:[0-9a-fA-F]{2}\\.[0-7]")) {
                    // 根集线器的父级是 PCI 控制器（PCI 设备的实例标识就是总线号，不加前缀）
                    parentId = parent;
                } else {
                    // USB 端口号（usbN / 1-1 / 1-1.2）→ 对应 USB 设备行
                    parentId = ids.contains(parent) ? "USB/" + parent : "";
                }
            }
            list.add(new DeviceRowVO(name, mfr, drv, deviceClass, "USB", "", "", "USB/" + id, parentId));
        }
    }

    /* ---------------- 任务计划（systemd timers + cron） ---------------- */

    /**
     * 主机计划任务（Linux）：systemd 定时器（{@code systemctl list-timers} + {@code systemctl show '*.timer'}）
     * ＋ cron（{@code /etc/crontab}、{@code /etc/cron.d/*}、当前用户与 root 的 {@code crontab -l}、
     * {@code /etc/cron.{hourly,daily,weekly,monthly}} 脚本）。
     */
    @Override
    public List<ScheduledTaskRowVO> scheduledTasks() {
        List<ScheduledTaskRowVO> rows = new ArrayList<>();
        appendSystemdTimers(rows);
        appendCronTasks(rows);
        return rows;
    }

    /** systemd 定时器：list-timers 给单元与激活目标（行尾两列），systemctl show 一次取全部 timer 的描述/调度/启用态 */
    private void appendSystemdTimers(List<ScheduledTaskRowVO> rows) {
        String timers = output("systemctl list-timers --all --no-legend --no-pager 2>/dev/null");
        if (timers == null || timers.isBlank()) {
            return;
        }
        Map<String, String> activates = new java.util.LinkedHashMap<>();
        for (String line : timers.split("\\r?\\n")) {
            String s = line.trim();
            if (s.isEmpty()) {
                continue;
            }
            String[] p = s.split("\\s+");
            if (p.length < 2) {
                continue;
            }
            String unit = p[p.length - 2];
            if (unit.endsWith(".timer")) {
                activates.putIfAbsent(unit, p[p.length - 1]);
            }
        }
        if (activates.isEmpty()) {
            return;
        }
        String show = output("systemctl show -p Id,Description,ActiveState,UnitFileState,TimersCalendar,TimersMonotonic,FragmentPath -- '*.timer' 2>/dev/null");
        if (show == null || show.isBlank()) {
            return;
        }
        String id = "";
        String desc = "";
        String active = "";
        String fileState = "";
        String cal = "";
        String mono = "";
        String frag = "";
        String[] lines = (show + "\n\n").split("\\r?\\n", -1);
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                if (!id.isEmpty()) {
                    rows.add(timerRow(id, activates.getOrDefault(id, ""), desc, active, fileState, cal, mono, frag));
                }
                id = "";
                desc = "";
                active = "";
                fileState = "";
                cal = "";
                mono = "";
                frag = "";
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String k = line.substring(0, eq);
            String v = line.substring(eq + 1).trim();
            if ("Id".equals(k)) {
                id = v;
            } else if ("Description".equals(k)) {
                desc = v;
            } else if ("ActiveState".equals(k)) {
                active = v;
            } else if ("UnitFileState".equals(k)) {
                fileState = v;
            } else if ("TimersCalendar".equals(k)) {
                cal = v;
            } else if ("TimersMonotonic".equals(k)) {
                mono = v;
            } else if ("FragmentPath".equals(k)) {
                frag = v;
            }
        }
    }

    /** 组装 systemd 定时器行：调度取 TimersCalendar / TimersMonotonic 里的 On* 表达式；UnitFileState=disabled/masked 视为停用 */
    static ScheduledTaskRowVO timerRow(String unit, String activates, String desc, String active, String fileState, String cal, String mono, String frag) {
        String schedule = timerScheduleText(cal, mono);
        Boolean enabled = null;
        if (!fileState.isEmpty()) {
            String fs = fileState.toLowerCase(Locale.ROOT);
            enabled = !("disabled".equals(fs) || "masked".equals(fs) || "masked-runtime".equals(fs));
        }
        String state = !active.isEmpty() ? active : fileState;
        return new ScheduledTaskRowVO(unit, frag, "systemd 定时器", schedule, activates, "", state, enabled, "", "", desc);
    }

    /** {@code TimersCalendar={ OnCalendar=*-*-* 06:00:00 ; next_elapse=... }} → {@code OnCalendar=*-*-* 06:00:00}（多个用「，」连接） */
    static String timerScheduleText(String cal, String mono) {
        List<String> parts = new ArrayList<>();
        for (String src : new String[]{cal, mono}) {
            if (src == null || src.isBlank()) {
                continue;
            }
            String body = src.trim();
            if (body.startsWith("{")) {
                body = body.substring(1);
            }
            if (body.endsWith("}")) {
                body = body.substring(0, body.length() - 1);
            }
            for (String seg : body.split(";")) {
                String t = seg.trim();
                if (t.startsWith("On") && !parts.contains(t)) {
                    parts.add(t);
                }
            }
        }
        return String.join("，", parts);
    }

    /** cron：一次 shell 调用带出系统 crontab 文件、周期脚本目录、当前用户与 root 的 crontab，再由 Java 解析 */
    private void appendCronTasks(List<ScheduledTaskRowVO> rows) {
        String text = output("for f in /etc/crontab /etc/cron.d/*; do [ -f $f ] && echo \"@@F:$f\" && cat $f 2>/dev/null; done; "
                + "for d in hourly daily weekly monthly; do for f in /etc/cron.$d/*; do [ -f $f ] && echo \"@@S:$d|$f\"; done; done; "
                + "echo \"@@U:$(id -un 2>/dev/null)\"; crontab -l 2>/dev/null; "
                + "echo \"@@R:root\"; crontab -l -u root 2>/dev/null");
        parseCronOutput(text, rows);
    }

    /**
     * cron 采集文本 → 计划任务行（拆出来便于无 Linux 环境时用样本输出单测）。
     *
     * <p>段标记：{@code @@F:<文件>} 系统文件（含用户列）、{@code @@U:<用户>} 当前用户 crontab、{@code @@R:root} root crontab、
     * {@code @@S:<周期>|<脚本>} /etc/cron.* 脚本。cron 行：5 个时间字段 +（系统文件多一列用户）+ 命令；{@code @reboot/@daily}
     * 等宏只占一个字段；注释、空行、{@code KEY=VALUE} 环境行跳过。</p>
     */
    static void parseCronOutput(String text, List<ScheduledTaskRowVO> rows) {
        if (text == null || text.isBlank()) {
            return;
        }
        String mode = ""; // F / U / R
        String arg = "";
        int lineNo = 0;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.startsWith("@@F:")) {
                mode = "F";
                arg = line.substring(4).trim();
                lineNo = 0;
                continue;
            }
            if (line.startsWith("@@U:")) {
                mode = "U";
                arg = line.substring(4).trim();
                lineNo = 0;
                continue;
            }
            if (line.startsWith("@@R:")) {
                mode = "R";
                arg = "root";
                lineNo = 0;
                continue;
            }
            if (line.startsWith("@@S:")) {
                String body = line.substring(4);
                int bar = body.indexOf('|');
                String period = bar > 0 ? body.substring(0, bar).trim() : "";
                String script = bar > 0 ? body.substring(bar + 1).trim() : body.trim();
                if (!script.isEmpty()) {
                    String base = script.substring(script.lastIndexOf('/') + 1);
                    rows.add(new ScheduledTaskRowVO(base, script, "cron." + period, "@" + period, script, "root", "", null, "", "", "/etc/cron." + period + " 周期脚本"));
                }
                mode = "";
                continue;
            }
            lineNo++;
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.matches("^[A-Za-z_][A-Za-z0-9_]*\\s*=.*")) {
                continue; // 环境变量行（PATH=... / SHELL=... / MAILTO=...）
            }
            List<String> tok = new ArrayList<>();
            List<Integer> ends = new ArrayList<>();
            int idx = 0;
            while (idx < line.length() && tok.size() < 6) {
                while (idx < line.length() && Character.isWhitespace(line.charAt(idx))) {
                    idx++;
                }
                if (idx >= line.length()) {
                    break;
                }
                int st = idx;
                while (idx < line.length() && !Character.isWhitespace(line.charAt(idx))) {
                    idx++;
                }
                String t = line.substring(st, idx);
                tok.add(t);
                ends.add(idx);
            }
            if (tok.isEmpty()) {
                continue;
            }
            boolean systemFile = "F".equals(mode);
            int schedFields = tok.get(0).startsWith("@") ? 1 : 5;
            if (tok.size() < schedFields) {
                continue;
            }
            int consumed = schedFields + (systemFile ? 1 : 0);
            if (tok.size() < consumed) {
                continue;
            }
            String schedule = String.join(" ", tok.subList(0, schedFields));
            String user = systemFile ? tok.get(schedFields) : arg;
            String cmd = ends.get(consumed - 1) < line.length() ? line.substring(ends.get(consumed - 1)).trim() : "";
            if (cmd.isEmpty()) {
                continue;
            }
            String source;
            if (systemFile) {
                source = arg.startsWith("/etc/cron.d/") ? "cron.d" : "crontab 文件";
            } else {
                source = "crontab";
            }
            String name = systemFile
                    ? arg.substring(arg.lastIndexOf('/') + 1) + " #" + lineNo
                    : "crontab(" + user + ") #" + lineNo;
            String path = systemFile ? arg : "crontab -l" + ("R".equals(mode) ? " -u root" : "");
            rows.add(new ScheduledTaskRowVO(name, path, source, schedule, cmd, user, "", null, "", "", ""));
        }
    }

    /* ---------------- 系统事件 / 日志（journald，回退 syslog / messages / dmesg） ---------------- */

    /** journald JSON 行解析器（避免每行新建 ObjectMapper） */
    private static final com.fasterxml.jackson.databind.ObjectMapper POSIX_EVENT_MAPPER = new com.fasterxml.jackson.databind.ObjectMapper();

    /** syslog 文本行：{@code Dec 21 10:00:00 host process[123]: message} */
    private static final java.util.regex.Pattern SYSLOG_LINE = java.util.regex.Pattern.compile(
            "^([A-Z][a-z]{2}\\s+\\d{1,2}\\s+\\d{2}:\\d{2}:\\d{2})\\s+(\\S+)\\s+([^:\\s\\[]+)(?:\\[\\d+\\])?:\\s*(.*)$");

    /**
     * 系统事件 / 日志（Linux，只读）：{@code journalctl -n 300 --no-pager -o json} 优先（结构化：时间 / PRIORITY / 标识 / 消息），
     * 不可用时按 /var/log/syslog → /var/log/messages → dmesg 顺序回退纯文本（级别按关键字推断，时间保留原始月日）。
     */
    @Override
    public List<SystemEventRowVO> systemEvents() {
        List<SystemEventRowVO> rows = new ArrayList<>();
        String text = output("journalctl -n 300 --no-pager -o json 2>/dev/null || tail -n 300 /var/log/syslog 2>/dev/null || tail -n 300 /var/log/messages 2>/dev/null || dmesg 2>/dev/null | tail -n 300");
        parseLinuxEvents(text, rows);
        return rows;
    }

    /** journald JSON / syslog / dmesg 文本 → 事件行（拆出来便于无 Linux 环境时用样本输出单测） */
    static void parseLinuxEvents(String text, List<SystemEventRowVO> rows) {
        if (text == null || text.isBlank()) {
            return;
        }
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("{") && line.contains("__REALTIME_TIMESTAMP")) {
                SystemEventRowVO row = journalEvent(line);
                if (row != null) {
                    rows.add(row);
                }
            } else {
                rows.add(syslogEvent(line));
            }
        }
    }

    /** journald 单行 JSON → 事件行；PRIORITY 0-2 严重 / 3 错误 / 4 警告 / 5-6 信息 / 7 详细 */
    private static SystemEventRowVO journalEvent(String line) {
        try {
            com.fasterxml.jackson.databind.JsonNode n = POSIX_EVENT_MAPPER.readTree(line);
            String time = "";
            String ts = n.path("__REALTIME_TIMESTAMP").asText("");
            if (!ts.isEmpty()) {
                try {
                    long micros = Long.parseLong(ts);
                    time = java.time.Instant.ofEpochSecond(micros / 1_000_000L).atZone(java.time.ZoneId.systemDefault())
                            .toLocalDateTime().format(JOURNAL_TIME_FORMAT
                                    .withLocale(java.util.Locale.getDefault(java.util.Locale.Category.FORMAT)));
                } catch (RuntimeException ignored) {
                    // 时间戳异常留空，不伪造
                }
            }
            String level = journalLevel(n.path("PRIORITY").asText(""));
            String source = "";
            for (String f : new String[]{"SYSLOG_IDENTIFIER", "_COMM", "_SYSTEMD_UNIT", "_TRANSPORT", "_HOSTNAME"}) {
                String v = n.path(f).asText("");
                if (!v.isEmpty()) {
                    source = v;
                    break;
                }
            }
            String msg = journalText(n.get("MESSAGE")).trim();
            if (msg.isEmpty()) {
                msg = journalText(n.get("MESSAGE_ID")).trim();
            }
            return new SystemEventRowVO(time, level, source, "journald", "", msg);
        } catch (Exception ignored) {
            return null;
        }
    }

    /** journald 字段值：普通文本直接取；字节数组按 UTF-8 还原（MESSAGE 可能是数组） */
    private static String journalText(com.fasterxml.jackson.databind.JsonNode v) {
        if (v == null || v.isNull()) {
            return "";
        }
        if (v.isArray()) {
            byte[] bytes = new byte[v.size()];
            for (int i = 0; i < v.size(); i++) {
                bytes[i] = (byte) v.get(i).asInt(0);
            }
            return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        }
        return v.asText("");
    }

    /** syslog PRIORITY（0 emerg … 7 debug）→ 归一化级别 */
    static String journalLevel(String priority) {
        int p;
        try {
            p = Integer.parseInt(priority.trim());
        } catch (NumberFormatException e) {
            return "info";
        }
        if (p <= 2) {
            return "critical";
        }
        if (p == 3) {
            return "error";
        }
        if (p == 4) {
            return "warning";
        }
        if (p == 7) {
            return "verbose";
        }
        return "info";
    }

    /** syslog / dmesg 文本行 → 事件行（认不出 syslog 结构的按 dmesg/纯文本处理，级别由关键字推断） */
    static SystemEventRowVO syslogEvent(String line) {
        java.util.regex.Matcher m = SYSLOG_LINE.matcher(line);
        if (m.matches()) {
            String content = m.group(4);
            return new SystemEventRowVO(m.group(1), guessLevel(content), m.group(3), "syslog", "", content);
        }
        boolean dmesg = line.startsWith("[");
        String msg = dmesg ? line.replaceFirst("^\\[\\s*[\\d.]+\\]\\s*", "") : line;
        return new SystemEventRowVO("", guessLevel(msg), dmesg ? "kernel" : "syslog", dmesg ? "dmesg" : "syslog", "", msg);
    }

    /** 纯文本日志级别推断（只在拿不到结构化级别的回退路径使用） */
    static String guessLevel(String msg) {
        String s = msg == null ? "" : msg.toLowerCase(Locale.ROOT);
        if (s.contains("panic") || s.contains("fatal") || s.contains("emerg")) {
            return "critical";
        }
        if (s.contains("error") || s.contains("fail") || s.contains("denied") || s.contains("segfault")) {
            return "error";
        }
        if (s.contains("warn")) {
            return "warning";
        }
        if (s.contains("debug") || s.contains("trace")) {
            return "verbose";
        }
        return "info";
    }

    @Override
    public List<ProcessThreadRowVO> processThreads(int pid) {
        return parseThreadRows(output("ps -L -p " + pid + " -o tid,pcpu,rss,stat,comm,time"));
    }

    /**
     * 进程已加载模块：Linux 取 {@code /proc/<pid>/maps} 里的已映射文件，
     * macOS 没有该文件，退回 {@code vmmap -summary} 不可解析，故给「不支持」。
     *
     * <p>maps 的每一行形如 {@code 7f..00-7f..00 r-xp 00000000 08:01 131072 /usr/lib/xxx.so}，
     * 同一模块会被拆成多段（r-xp / r--p / rw-p），这里按路径去重并把首段基址与
     * 覆盖到的最高地址差作为大小。</p>
     */
    @Override
    public List<com.chua.starter.server.support.model.ModuleRowVO> processModules(int pid) {
        if (pid <= 0) {
            return null;
        }
        ShellSupport.ProbeResult probe = run("cat /proc/" + pid + "/maps 2>/dev/null");
        if (probe.failed()) {
            throw new SectionUnavailableException("读取 /proc/" + pid + "/maps 失败: " + reason(probe));
        }
        return parseMapsModules(probe.output());
    }

    /**
     * 进程句柄：Linux 的 {@code /proc/<pid>/fd} 就是打开的句柄表，
     * 每个符号链接指向「文件 / 套接字 / 管道」。
     */
    @Override
    public List<com.chua.starter.server.support.model.HandleRowVO> processHandles(int pid) {
        if (pid <= 0) {
            return null;
        }
        ShellSupport.ProbeResult probe = run("ls -l /proc/" + pid + "/fd 2>/dev/null");
        if (probe.failed()) {
            throw new SectionUnavailableException("读取 /proc/" + pid + "/fd 失败（需要同用户或 root）: " + reason(probe));
        }
        return parseFdHandles(probe.output());
    }

    /**
     * 进程虚拟内存映射：直接来自 {@code /proc/<pid>/maps}。
     */
    @Override
    public List<com.chua.starter.server.support.model.MappingRowVO> processMappings(int pid) {
        if (pid <= 0) {
            return null;
        }
        ShellSupport.ProbeResult probe = run("cat /proc/" + pid + "/maps 2>/dev/null");
        if (probe.failed()) {
            throw new SectionUnavailableException("读取 /proc/" + pid + "/maps 失败: " + reason(probe));
        }
        return parseMapsMappings(probe.output());
    }

    /**
     * 进程凭据：Linux 从 {@code /proc/<pid>/status} 取 Uid / Gid / Groups / CapEff / Seccomp / NoNewPrivs，
     * 正好对应 {@code CredentialVO} 的 POSIX 字段。
     */
    @Override
    public com.chua.starter.server.support.model.CredentialVO processCredential(int pid) {
        if (pid <= 0) {
            return null;
        }
        ShellSupport.ProbeResult probe = run("cat /proc/" + pid + "/status 2>/dev/null");
        if (probe.failed()) {
            throw new SectionUnavailableException("读取 /proc/" + pid + "/status 失败（需要同用户或 root）: " + reason(probe));
        }
        return parseStatusCredential(probe.output());
    }

    /**
     * 进程调用栈：Linux 读 {@code /proc/<pid>/task/<tid>/stack}。
     *
     * <p>该文件给出的是<b>内核态</b>栈（进程阻塞在哪个系统调用），且需要 root / CAP_SYS_ADMIN；
     * 用户态栈需要 libunwind 附加，当前不实现。取不到时返回带原因的空栈，
     * 让前端说「需要 root」而不是「没有栈」。</p>
     */
    @Override
    public com.chua.starter.server.support.model.ProcessStackVO processStack(int pid, Long tid, boolean kernel) {
        if (pid <= 0) {
            return null;
        }
        long thread = tid == null || tid <= 0 ? pid : tid;
        String path = "/proc/" + pid + "/task/" + thread + "/stack";
        ShellSupport.ProbeResult probe = run("cat " + path + " 2>/dev/null");
        if (probe.failed()) {
            // 命令失败与文件不可读同样处理：给原因而不是抛异常
            return new com.chua.starter.server.support.model.ProcessStackVO(
                    pid, tid, true, java.util.List.of(),
                    "读取 " + path + " 失败" + reason(probe));
        }
        java.util.List<com.chua.starter.server.support.model.ProcessStackVO.StackFrameVO> frames =
                parseKernelStack(probe.output());
        String error = frames.isEmpty()
                ? path + " 为空：内核态栈通常需要 root / CAP_SYS_ADMIN"
                : null;
        return new com.chua.starter.server.support.model.ProcessStackVO(pid, tid, true, frames, error);
    }

    /**
     * 解析 {@code /proc/<pid>/task/<tid>/stack} 的文本。
     *
     * <p>每行形如 {@code [<0>] ep_poll+0x4a/0x2a0}：方括号里是帧序号，
     * 其后是符号与模块内偏移。取不到的字段留 null，不臆造。</p>
     *
     * @param output 文件内容
     * @return 栈帧列表（最内层在前）
     */
    private static java.util.List<com.chua.starter.server.support.model.ProcessStackVO.StackFrameVO>
            parseKernelStack(String output) {
        java.util.List<com.chua.starter.server.support.model.ProcessStackVO.StackFrameVO> frames =
                new java.util.ArrayList<>();
        if (output == null) {
            return frames;
        }
        for (String raw : output.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            String symbol = line;
            int close = line.indexOf(']');
            if (line.startsWith("[") && close > 0) {
                symbol = line.substring(close + 1).trim();
            }
            if (symbol.isEmpty()) {
                continue;
            }
            String module = null;
            String offset = null;
            int plus = symbol.indexOf('+');
            if (plus > 0) {
                String tail = symbol.substring(plus + 1);
                symbol = symbol.substring(0, plus);
                int slash = tail.indexOf('/');
                offset = slash > 0 ? tail.substring(0, slash) : tail;
            }
            frames.add(new com.chua.starter.server.support.model.ProcessStackVO.StackFrameVO(
                    null, module, offset, symbol));
        }
        return frames;
    }

    /**
     * 物理内存条：Linux 用 {@code dmidecode -t memory}（需要 root），
     * macOS 用 {@code system_profiler SPMemoryDataType}；两者都拿不到时抛带原因的异常。
     */
    @Override
    public List<com.chua.starter.server.support.model.MemoryModuleRowVO> memoryModules() {
        ShellSupport.ProbeResult dmi = run("dmidecode -t memory 2>/dev/null");
        if (!dmi.failed() && dmi.output() != null && !dmi.output().isBlank()) {
            List<com.chua.starter.server.support.model.MemoryModuleRowVO> rows = parseDmidecodeMemory(dmi.output());
            if (!rows.isEmpty()) {
                return rows;
            }
        }
        ShellSupport.ProbeResult mac = run("system_profiler SPMemoryDataType 2>/dev/null");
        if (!mac.failed() && mac.output() != null && !mac.output().isBlank()) {
            return parseMacMemory(mac.output());
        }
        throw new SectionUnavailableException(
                "读取内存插槽需要 root 执行 dmidecode（Linux）或 system_profiler（macOS），当前采集账户权限不足");
    }

    /**
     * 磁盘 IO：Linux 读 {@code /proc/diskstats}，字段顺序固定。
     *
     * <p>字段口径（内核文档）：第 3 段设备名，第 6 段读完成次数，第 10 段写完成次数，
     * 第 6 段之后的扇区数是 512 字节单位，换算成字节需乘 512。</p>
     */
    @Override
    public List<com.chua.starter.server.support.model.DiskIoRowVO> diskIo() {
        ShellSupport.ProbeResult probe = run("cat /proc/diskstats 2>/dev/null");
        if (probe.failed() || probe.output() == null || probe.output().isBlank()) {
            throw new SectionUnavailableException("读取 /proc/diskstats 失败: "
                    + (probe.failed() ? reason(probe) : "输出为空"));
        }
        return parseDiskstats(probe.output());
    }

    /**
     * 电池：Linux 读 {@code /sys/class/power_supply/BAT*}/，macOS 用 {@code pmset -g batt}。
     *
     * <p>没有电池（台式机 / 服务器）时返回空列表——这是「确实没有」，
     * 与「读不到」不同，前者不该报错。</p>
     */
    @Override
    public List<com.chua.starter.server.support.model.BatteryRowVO> batteries() {
        ShellSupport.ProbeResult probe = run("for d in /sys/class/power_supply/BAT*; do "
                + "[ -d \"$d\" ] || continue; "
                + "n=$(basename $d); c=$(cat $d/capacity 2>/dev/null); s=$(cat $d/status 2>/dev/null); "
                + "echo \"$n|$c|$s\"; done");
        if (!probe.failed() && probe.output() != null && !probe.output().isBlank()) {
            return parseSysfsBatteries(probe.output());
        }
        ShellSupport.ProbeResult mac = run("pmset -g batt 2>/dev/null");
        if (!mac.failed() && mac.output() != null && mac.output().contains("%")) {
            return parsePmsetBatteries(mac.output());
        }
        return List.of();
    }


    /**
     * 进程环境变量：{@code /proc/<pid>/environ} 是 NUL 分隔的 {@code KEY=VALUE} 串。
     *
     * <p>先转成换行再逐行切：按 {@code =} 只切第一处，值里本来就允许出现等号
     * （例如 {@code JAVA_OPTS=-Da=b}），用 split("=") 会把值截断。</p>
     *
     * <p>权限不足时 {@code /proc/<pid>/environ} 读到空串，这里返回空表而不是抛异常：
     * 环境变量只是属性框的一个页签，读不到不该让整个弹框报错。</p>
     */
    @Override
    public List<EnvVarVO> processEnv(int pid) {
        if (pid <= 0) {
            return List.of();
        }
        return parseEnviron(run("tr '\\0' '\\n' < /proc/" + pid + "/environ 2>/dev/null").output());
    }

    /**
     * 解析 {@code /proc/<pid>/environ} 转成换行后的内容。
     *
     * <p>抽成静态方法是为了能在没有 Linux 主机的机器上单测：这条命令只在 POSIX
     * 通道上跑得到，而解析规则（值里含等号、空行、CRLF）是纯文本处理。</p>
     *
     * @param out 以换行分隔的 {@code KEY=VALUE} 文本，可为 null
     * @return 按变量名排序的列表，永不为 null
     */
    static List<EnvVarVO> parseEnviron(String out) {
        if (out == null || out.isBlank()) {
            return List.of();
        }
        List<EnvVarVO> rows = new ArrayList<>();
        for (String line : out.split("\r?\n")) {
            // 只切第一处等号：值里本来就允许出现等号（JAVA_OPTS=-Da=b）
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            rows.add(EnvVarVO.of(line.substring(0, eq), line.substring(eq + 1)));
        }
        rows.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return rows;
    }

    /**
     * 进程工作目录：Linux 走 {@code /proc/<pid>/cwd}，macOS 没有 /proc 时退回
     * {@code lsof -d cwd}（只取字段模式的第一行 {@code n<path>}）。
     */
    @Override
    public String processCwd(int pid) {
        if (pid <= 0) {
            return "";
        }
        String out = run("readlink /proc/" + pid + "/cwd 2>/dev/null").output();
        if (out != null && !out.isBlank()) {
            return out.trim();
        }
        String lsof = run("lsof -a -p " + pid + " -d cwd -Fn 2>/dev/null").output();
        if (lsof == null) {
            return "";
        }
        for (String line : lsof.split("\r?\n")) {
            if (line.startsWith("n") && line.length() > 1) {
                return line.substring(1).trim();
            }
        }
        return "";
    }

    /**
     * 打开文件句柄数：Linux 读 {@code /proc/sys/fs/file-nr} 首列（已分配文件句柄数），
     * macOS 回退 {@code sysctl kern.num_files}。
     */
    @Override
    public long handleCount() {
        return firstInt(output("cat /proc/sys/fs/file-nr 2>/dev/null || sysctl -n kern.num_files 2>/dev/null"));
    }

    /**
     * 根分区 inode 使用情况：Linux 走 {@code df -i}，macOS 同样支持该参数。
     *
     * <p>优先取挂载点为 {@code /} 的一行（页面看的就是根盘）；根盘缺失时退化为使用率最高的一行。
     * {@code tmpfs} 之类的行 inode 数为 {@code -}，解析后 total 为 0，直接跳过。</p>
     */
    @Override
    public InodeUsageVO inodeUsage() {
        return parseInodes(output("df -i 2>/dev/null"));
    }

    /* ---------- 挂载盘（df -T，回退 df -k） ---------- */

    /**
     * 当前挂载列表。
     *
     * <p>优先用 {@code df -kT}：/proc/mounts 只有设备与挂载点，拿不到容量；
     * {@code df} 一行同时给出设备、类型、容量与挂载点，正好是挂载页需要的字段。
     * 老系统 / BSD 没有 {@code -T}，回退 {@code df -k}（文件系统类型留空）。</p>
     */
    @Override
    public List<MountRowVO> mounts() {
        return parseMounts(output("df -kT 2>/dev/null || df -k"));
    }

    @Override
    public HostActionVO mount(String source, String target, String fsType) {
        String src = cleanArg(source);
        String dst = cleanArg(target);
        if (src.isEmpty() || dst.isEmpty()) {
            return HostActionVO.fail("挂载需要设备与挂载点");
        }
        String type = cleanArg(fsType).replaceAll("[^A-Za-z0-9_.+-]", "");
        StringBuilder cmd = new StringBuilder("mkdir -p ").append(shQuote(dst)).append(" && mount");
        if (!type.isEmpty()) {
            cmd.append(" -t ").append(type);
        }
        cmd.append(' ').append(shQuote(src)).append(' ').append(shQuote(dst));
        ShellSupport.ProbeResult result = run(cmd.toString());
        return result.failed()
                ? HostActionVO.fail("挂载失败" + detail(result))
                : HostActionVO.ok("已挂载 " + src + " 到 " + dst + detail(result));
    }

    @Override
    public HostActionVO unmount(String target) {
        String dst = cleanArg(target);
        if (dst.isEmpty()) {
            return HostActionVO.fail("缺少挂载点");
        }
        ShellSupport.ProbeResult result = run("umount " + shQuote(dst));
        return result.failed()
                ? HostActionVO.fail("卸载失败" + detail(result))
                : HostActionVO.ok("已卸载 " + dst + detail(result));
    }

    /* ---------- 已删除但仍被占用的文件（lsof +L1） ---------- */

    /**
     * 用 {@code lsof +L1} 找出 link count 为 0 的打开文件。
     *
     * <p>用 {@code -F} 字段模式而不是默认表格：文件名可能含空格与制表符，
     * 按列切分会把路径切碎；字段模式每行一个 {@code 标识+值}，解析稳定。</p>
     */
    @Override
    public DeletedFilesVO deletedFiles() {
        ShellSupport.ProbeResult result = run("lsof +L1 -n -P -F pRclfns 2>/dev/null");
        String out = result.output();
        if (out == null || out.isBlank()) {
            String why = reason(result);
            if (why.contains("not found") || why.contains("No such file")) {
                return DeletedFilesVO.unsupported("目标机未安装 lsof，无法枚举已删除但仍被占用的文件；"
                        + "安装后重试（apt install lsof / yum install lsof）");
            }
            // lsof 没有任何匹配时退出码非 0，这是「确实没有」而不是失败
            return DeletedFilesVO.of(List.of());
        }
        return DeletedFilesVO.of(parseDeletedFiles(out));
    }

    @Override
    public HostActionVO releaseDeletedFile(long pid, int fd) {
        if (pid <= 0 || fd < 0) {
            return HostActionVO.fail("缺少进程号或文件描述符");
        }
        String path = "/proc/" + pid + "/fd/" + fd;
        ShellSupport.ProbeResult result = run("truncate -s 0 " + path + " 2>/dev/null || : > " + path);
        if (result.failed()) {
            return HostActionVO.fail("释放 " + path + " 失败（进程可能已退出或权限不足）" + detail(result));
        }
        String size = output("stat -L -c %s " + path + " 2>/dev/null");
        if (size != null && !size.isBlank() && !"0".equals(size.trim())) {
            return HostActionVO.fail("已截断但文件仍占用 " + size.trim() + " 字节，进程可能正在持续写入");
        }
        return HostActionVO.ok("已释放 pid " + pid + " 的 fd " + fd + " 所占空间" + detail(result));
    }

    /* ---------- 系统配置（/proc/sys 与 limits.d） ---------- */

    /**
     * 读取本平台全部系统配置项。
     *
     * <p>一次命令拿全量：每个键先打印 {@code key=}，再读对应文件，值里的换行按空格合并。
     * 读不到（文件不存在 / 内核未编入）的键直接跳过，不编造默认值。</p>
     *
     * <p>用户限制（ulimit）不属于 /proc/sys：这里读执行通道当前会话的 soft/hard 值，
     * 并单独标注「新会话生效」——修改写 limits.d，不会改变已经运行的进程。</p>
     */
    @Override
    public List<SystemConfigItemVO> systemConfigs() {
        StringBuilder cmd = new StringBuilder();
        for (SysctlSpec spec : SYSCTL_SPECS) {
            cmd.append("printf '").append(spec.key()).append("='; cat /proc/sys/")
                    .append(spec.key().replace('.', '/')).append(" 2>/dev/null | tr '\\n' ' '; printf '\\n'; ");
        }
        for (LimitSpec spec : LIMIT_SPECS) {
            cmd.append("printf '").append(spec.key()).append("='; sh -c '").append(spec.ulimitFlag())
                    .append("' 2>/dev/null; printf '\\n'; ");
        }
        String out = output(cmd.toString());
        java.util.Map<String, String> values = new java.util.HashMap<>();
        for (String line : out.split("\\r?\\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) {
                values.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        }
        List<SystemConfigItemVO> items = new ArrayList<>();
        for (SysctlSpec spec : SYSCTL_SPECS) {
            String value = values.get(spec.key());
            if (value == null || value.isBlank()) {
                continue;
            }
            items.add(new SystemConfigItemVO(
                    spec.key(),
                    spec.label(),
                    value.trim(),
                    spec.unit(),
                    spec.scope(),
                    "sysctl " + spec.key() + "（/proc/sys/" + spec.key().replace('.', '/') + "）",
                    true,
                    true,
                    spec.confirm(),
                    spec.tip(),
                    spec.group(),
                    spec.type(),
                    spec.options()));
        }
        for (LimitSpec spec : LIMIT_SPECS) {
            String value = values.get(spec.key());
            if (value == null || value.isBlank() || "unlimited".equalsIgnoreCase(value.trim())) {
                value = value == null || value.isBlank() ? null : "unlimited";
            }
            items.add(new SystemConfigItemVO(
                    spec.key(),
                    spec.label(),
                    value == null ? "" : value.trim(),
                    spec.unit(),
                    spec.scope(),
                    "ulimit " + spec.ulimitFlag() + "（/etc/security/limits.d/99-ms-monitor.conf）",
                    true,
                    false,
                    false,
                    spec.tip(),
                    "用户限制（ulimit）",
                    "text",
                    ""));
        }
        return items;
    }

    @Override
    public HostActionVO applySystemConfig(String key, String value) {
        String k = key == null ? "" : key.trim();
        String v = value == null ? "" : value.trim();
        LimitSpec limit = limitSpec(k);
        if (limit != null) {
            return applyLimit(limit, v);
        }
        SysctlSpec spec = sysctlSpec(k);
        if (spec == null) {
            return HostActionVO.fail("不支持的系统配置项: " + key);
        }
        String invalid = validate(spec, v);
        if (invalid != null) {
            return HostActionVO.fail(invalid);
        }
        ShellSupport.ProbeResult result = run("sysctl -w " + spec.key() + "=" + shQuote(v));
        if (result.failed()) {
            return HostActionVO.fail("写入 " + spec.key() + " 失败" + detail(result));
        }
        // 持久化：sysctl -w 只改运行时，重启后丢失
        String file = "/etc/sysctl.d/99-ms-monitor.conf";
        String persist = "mkdir -p /etc/sysctl.d && { grep -v '^" + spec.key().replace(".", "\\.")
                + "[ =]' " + file + " 2>/dev/null; echo " + shQuote(spec.key() + "=" + v) + "; } "
                + "> /tmp/ms-sysctl.conf && mv /tmp/ms-sysctl.conf " + file;
        ShellSupport.ProbeResult persisted = run(persist);
        String suffix = persisted.failed() ? "（本次已生效，但写入 " + file + " 失败，重启后会回退）" : "";
        String got = output("sysctl -n " + spec.key() + " 2>/dev/null");
        if (got == null || !v.equals(got.trim())) {
            return HostActionVO.fail(spec.key() + " 写入后回读不一致（期望 " + v + "，实际 "
                    + (got == null ? "空" : got.trim()) + "）" + detail(result));
        }
        return HostActionVO.ok(spec.key() + " 已改为 " + v + suffix);
    }

    /**
     * 写入 limits.d 并回读确认。
     *
     * <p>只对之后的新登录 / 新会话生效：ulimit 是进程级属性，已运行进程的限制不会被改写。</p>
     *
     * @param spec  用户限制定义
     * @param value 新值（整数或 unlimited）
     * @return 动作结果
     */
    private HostActionVO applyLimit(LimitSpec spec, String value) {
        String v = value;
        if (!"unlimited".equalsIgnoreCase(v) && !v.matches("^\\d{1,12}$")) {
            return HostActionVO.fail(spec.label() + " 必须是整数或 unlimited: " + v);
        }
        String file = "/etc/security/limits.d/99-ms-monitor.conf";
        String line = "* " + spec.limitType() + " " + spec.limitItem() + " " + v;
        String script = "mkdir -p /etc/security/limits.d && { grep -v '^\\*[[:space:]]\\+"
                + spec.limitType() + "[[:space:]]\\+" + spec.limitItem() + "[[:space:]]' " + file
                + " 2>/dev/null; echo " + shQuote(line) + "; } > /tmp/ms-limits.conf && mv /tmp/ms-limits.conf "
                + file + " && grep -c " + shQuote(line) + " " + file;
        ShellSupport.ProbeResult result = run(script);
        if (result.failed()) {
            return HostActionVO.fail("写入 " + file + " 失败" + detail(result));
        }
        String got = output("sh -c '" + spec.ulimitFlag() + "' 2>/dev/null");
        boolean currentMatches = got != null && v.equalsIgnoreCase(got.trim());
        return HostActionVO.ok(spec.label() + " 已写入 " + file + "，新登录会话生效"
                + (currentMatches ? "（当前会话恰好一致）" : "（当前会话仍为 "
                + (got == null ? "未知" : got.trim()) + "）"));
    }

    /**
     * 校验配置值是否满足该项的类型 / 范围约束。
     *
     * @param spec  配置定义
     * @param value 待写入值
     * @return 不合法时的原因，合法返回 null
     */
    private static String validate(SysctlSpec spec, String value) {
        String v = value == null ? "" : value.trim();
        String type = spec.type();
        if ("int".equals(type)) {
            if (!v.matches("^-?\\d{1,12}$")) {
                return spec.label() + " 必须是整数: " + v;
            }
            return null;
        }
        if ("range".equals(type)) {
            return v.matches("^\\d{1,6}\\s+\\d{1,6}$") ? null
                    : spec.label() + " 必须是「起始 结束」两个整数: " + v;
        }
        if ("quad".equals(type)) {
            return v.matches("^\\d{1,10}(\\s+\\d{1,10}){3}$") ? null
                    : spec.label() + " 必须是四个整数: " + v;
        }
        if ("bool".equals(type) || "enum".equals(type)) {
            return spec.options().contains(v + "=") || spec.options().endsWith("=" + v) ? null
                    : spec.label() + " 取值必须是 " + spec.options() + ": " + v;
        }
        return v.matches("^[0-9A-Za-z_.:\\- ]{1,128}$") ? null
                : spec.label() + " 含非法字符（只允许字母、数字、点、下划线、冒号、短横线与空格）";
    }

    /**
     * 按 key 找系统配置定义。
     *
     * @param key 配置键
     * @return 定义，未收录返回 null
     */
    private static SysctlSpec sysctlSpec(String key) {
        if (key == null) {
            return null;
        }
        String k = key.trim();
        for (SysctlSpec spec : SYSCTL_SPECS) {
            if (spec.key().equals(k)) {
                return spec;
            }
        }
        return null;
    }

    /**
     * 按 key 找用户限制定义。
     *
     * @param key 配置键
     * @return 定义，未收录返回 null
     */
    private static LimitSpec limitSpec(String key) {
        if (key == null) {
            return null;
        }
        String k = key.trim();
        for (LimitSpec spec : LIMIT_SPECS) {
            if (spec.key().equals(k)) {
                return spec;
            }
        }
        return null;
    }

    /**
     * {@code df -T} / {@code df -k} 文本 → 挂载行。
     *
     * @param text 命令输出
     * @return 挂载行列表
     */
    private static List<MountRowVO> parseMounts(String text) {
        List<MountRowVO> rows = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return rows;
        }
        String[] lines = text.split("\\r?\\n");
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+", 7);
            if (parts.length >= 7) {
                long total = kbToBytes(parts[2]);
                long used = kbToBytes(parts[3]);
                long avail = kbToBytes(parts[4]);
                rows.add(new MountRowVO(parts[0], parts[6], parts[1], "", total, used, avail,
                        usagePercent(total, used), ""));
                continue;
            }
            // 老系统 / macOS：Filesystem 1024-blocks Used Available Capacity Mounted on
            parts = line.split("\\s+", 6);
            if (parts.length < 6) {
                continue;
            }
            long total = kbToBytes(parts[1]);
            long used = kbToBytes(parts[2]);
            long avail = kbToBytes(parts[3]);
            rows.add(new MountRowVO(parts[0], parts[5], "", "", total, used, avail,
                    usagePercent(total, used), ""));
        }
        return rows;
    }

    /**
     * 1K 块数转字节；非数字返回 -1（表示取不到，而不是 0）。
     *
     * @param text 文本
     * @return 字节数
     */
    private static long kbToBytes(String text) {
        try {
            return Long.parseLong(text.trim()) * 1024L;
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /**
     * 计算使用率（保留一位小数）。
     *
     * @param total 总量
     * @param used  已用
     * @return 百分比，取不到返回 -1
     */
    private static double usagePercent(long total, long used) {
        if (total <= 0 || used < 0) {
            return -1D;
        }
        return Math.round(used * 1000.0 / total) / 10.0;
    }

    /**
     * {@code lsof -F} 字段输出 → 已删除文件行。
     *
     * <p>字段含义：{@code p} 进程号、{@code R} 父进程号、{@code c} 命令名、
     * {@code l} 登录名、{@code f} 描述符、{@code s} 大小、{@code n} 路径。
     * 一个进程下有多个描述符，因此在遇到下一个 {@code f} / {@code p} 时才落上一行。</p>
     *
     * @param text 命令输出
     * @return 行列表
     */
    private static List<DeletedFileRowVO> parseDeletedFiles(String text) {
        List<DeletedFileRowVO> rows = new ArrayList<>();
        long pid = -1L;
        long ppid = -1L;
        String process = "";
        String user = "";
        int fd = -1;
        long size = 0L;
        String path = "";
        for (String raw : text.split("\\r?\\n")) {
            if (raw.isEmpty()) {
                continue;
            }
            char tag = raw.charAt(0);
            String value = raw.substring(1);
            switch (tag) {
                case 'p' -> {
                    // 上一个进程的最后一个描述符在这里落行：p 之后字段全部重置，
                    // 不在重置前收尾就会丢掉每个进程的最后一条记录
                    rows.add(deletedRow(pid, ppid, process, user, fd, path, size));
                    pid = parseLong(value);
                    ppid = -1L;
                    process = "";
                    user = "";
                    fd = -1;
                    size = 0L;
                    path = "";
                }
                case 'R' -> ppid = parseLong(value);
                case 'c' -> process = value.trim();
                case 'l' -> user = value.trim();
                case 'f' -> {
                    rows.add(deletedRow(pid, ppid, process, user, fd, path, size));
                    fd = numericFd(value);
                    size = 0L;
                    path = "";
                }
                case 's' -> size = parseLong(value);
                case 'n' -> path = stripDeletedSuffix(value);
                default -> {
                    // 其余字段本次未请求，忽略
                }
            }
        }
        rows.add(deletedRow(pid, ppid, process, user, fd, path, size));
        rows.removeIf(java.util.Objects::isNull);
        return rows;
    }

    /**
     * 组装一条已删除文件行；字段不全时返回 null。
     *
     * @param pid     进程号
     * @param ppid    父进程号
     * @param process 命令名
     * @param user    登录名
     * @param fd      描述符
     * @param path    路径
     * @param size    大小
     * @return 行，无法成行返回 null
     */
    private static DeletedFileRowVO deletedRow(long pid, long ppid, String process, String user,
                                               int fd, String path, long size) {
        if (pid <= 0 || fd < 0 || path == null || path.isBlank()) {
            return null;
        }
        long safeSize = Math.max(0L, size);
        return new DeletedFileRowVO(pid, ppid, process, user, fd, path, safeSize, bytesText(safeSize));
    }

    /**
     * 取描述符编号：{@code 3} / {@code 3u} / {@code 3w} 取数字，{@code cwd} 等非数字返回 -1。
     *
     * @param raw 字段值
     * @return 描述符编号
     */
    private static int numericFd(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[^0-9].*$", "");
        if (digits.isEmpty()) {
            return -1;
        }
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * 去掉 lsof 在已删除路径后追加的 {@code " (deleted)"}。
     *
     * @param path 原始路径
     * @return 原始文件路径
     */
    private static String stripDeletedSuffix(String path) {
        String suffix = " (deleted)";
        return path != null && path.endsWith(suffix)
                ? path.substring(0, path.length() - suffix.length())
                : path;
    }

    /**
     * 字节数转可读容量。
     *
     * @param bytes 字节数
     * @return 形如 {@code 12.3 MiB}
     */
    private static String bytesText(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }
        double value = bytes;
        String[] units = {"B", "KiB", "MiB", "GiB", "TiB"};
        int unit = 0;
        while (value >= 1024D && unit < units.length - 1) {
            value /= 1024D;
            unit++;
        }
        return String.format(Locale.ROOT, "%.1f %s", value, units[unit]);
    }

    /**
     * 清洗作为命令参数的原始文本：去掉控制字符，其余由 {@code shQuote} 保底。
     *
     * @param raw 原始文本
     * @return 清洗后的文本
     */
    private static String cleanArg(String raw) {
        return raw == null ? "" : raw.replaceAll("[\\r\\n\\u0000-\\u001F]", "").trim();
    }

    /**
     * 可热更新的 sysctl 配置定义。
     *
     * @param key     配置键
     * @param label   展示名
     * @param unit    单位
     * @param scope   作用域
     * @param confirm 修改前是否需要二次确认
     * @param tip     操作提示
     */
    private record SysctlSpec(String key, String label, String unit, String scope, boolean confirm,
                              String tip, String group, String type, String options) {
    }

    /**
     * 用户限制（ulimit / limits.d）定义。
     *
     * @param key       配置键
     * @param label     展示名
     * @param unit      单位
     * @param scope     作用域
     * @param tip       操作提示
     * @param limitType soft / hard
     * @param limitItem nofile / nproc
     * @param ulimitFlag 读取当前会话的 ulimit 参数
     */
    private record LimitSpec(String key, String label, String unit, String scope, String tip,
                             String limitType, String limitItem, String ulimitFlag) {
    }

    /**
     * 系统配置白名单：只收录真实存在、可写、且改动风险可控的项。
     *
     * <p>分组覆盖句柄 / 进程 / 网络 / 内存 / 共享内存 / 安全 / 诊断七类，
     * 常见项之外也收录 kptr_restrict、perf_event_paranoid 这类不常改但排障常用的项。</p>
     */
    private static final List<SysctlSpec> SYSCTL_SPECS = List.of(
            new SysctlSpec("fs.file-max", "全局文件句柄上限", "个", "内核", true,
                    "系统级最大打开文件数。改大立即生效；过小会让新进程拿不到句柄。"
                            + "回退：改回原值，或编辑 /etc/sysctl.d/99-ms-monitor.conf 删除对应行。",
                    "文件与句柄", "int", ""),
            new SysctlSpec("fs.nr_open", "单进程文件句柄上限", "个", "内核", true,
                    "单进程可分配的文件描述符上限，必须不小于 limits.conf 里的 nofile 硬限制。",
                    "文件与句柄", "int", ""),
            new SysctlSpec("fs.inotify.max_user_watches", "inotify 监视上限", "个", "内核", false,
                    "单个用户可注册的文件监视数。前端构建 / 日志采集报 ENOSPC 时调大，立即生效。",
                    "文件与句柄", "int", ""),
            new SysctlSpec("fs.inotify.max_user_instances", "inotify 实例上限", "个", "内核", false,
                    "单个用户可创建的 inotify 实例数，文件监听类服务过多时调大。",
                    "文件与句柄", "int", ""),
            new SysctlSpec("fs.inotify.max_queued_events", "inotify 队列长度", "个", "内核", false,
                    "事件队列长度，瞬时大量文件变更时过小会丢事件。",
                    "文件与句柄", "int", ""),
            new SysctlSpec("fs.aio-max-nr", "异步 IO 请求上限", "个", "内核", false,
                    "全系统 AIO 事件数上限，数据库类服务报 EAGAIN 时调大。",
                    "文件与句柄", "int", ""),
            new SysctlSpec("fs.pipe-max-size", "管道最大容量", "字节", "内核", false,
                    "单个管道的最大缓冲字节数，日志管道瓶颈时可调大。",
                    "文件与句柄", "int", ""),
            new SysctlSpec("kernel.pid_max", "进程号上限", "个", "内核", true,
                    "系统可分配的最大 PID。调小不会回收已存在的进程，重启后才完全生效。",
                    "进程与调度", "int", ""),
            new SysctlSpec("kernel.threads-max", "线程总数上限", "个", "内核", true,
                    "全系统可创建的内核线程数上限，改小可能让新线程创建失败。",
                    "进程与调度", "int", ""),
            new SysctlSpec("kernel.sched_autogroup_enabled", "自动分组调度", "开关", "内核", false,
                    "桌面交互场景下按会话分组调度；服务器压测时可关闭以降低调度切换。",
                    "进程与调度", "enum", "0=关闭;1=开启"),
            new SysctlSpec("kernel.numa_balancing", "NUMA 自动均衡", "开关", "内核", false,
                    "自动把任务迁移到本地内存节点；NUMA 机器上数据库类负载常关闭。",
                    "进程与调度", "enum", "0=关闭;1=开启"),
            new SysctlSpec("kernel.watchdog_thresh", "软锁检测阈值", "秒", "内核", false,
                    "软锁 / 硬锁检测的时间阈值，排障时调大可减少误报。",
                    "进程与调度", "int", ""),
            new SysctlSpec("kernel.hung_task_timeout_secs", "任务挂起告警阈值", "秒", "内核", false,
                    "任务 D 状态超过该秒数会打印告警；0 表示关闭该告警。",
                    "进程与调度", "int", ""),
            new SysctlSpec("net.core.somaxconn", "监听队列上限", "个", "内核", false,
                    "已完成握手的连接排队上限。高并发服务调大可减少连接被丢弃。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.core.netdev_max_backlog", "网卡收包队列", "个", "内核", false,
                    "网卡中断到协议栈之间的 backlog，高pps 场景丢包时调大。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.core.rmem_max", "接收缓冲上限", "字节", "内核", false,
                    "单 socket 接收缓冲最大值；高带宽长肥管道场景调大。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.core.wmem_max", "发送缓冲上限", "字节", "内核", false,
                    "单 socket 发送缓冲最大值；大数据量传输场景调大。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.core.optmem_max", "附加缓冲上限", "字节", "内核", false,
                    "每个 socket 的附加缓冲上限，影响 cmsg / 控制消息。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.ipv4.tcp_max_syn_backlog", "SYN 队列上限", "个", "内核", false,
                    "未完成三次握手的半连接队列上限，抗 SYN Flood 与高并发建连时调大。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.ipv4.tcp_fin_timeout", "FIN_WAIT2 超时", "秒", "内核", false,
                    "主动关闭方等待对端 FIN 的时长，短连接多时调小可加速端口回收。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.ipv4.tcp_tw_reuse", "TIME_WAIT 复用", "开关", "内核", false,
                    "允许复用 TIME_WAIT 状态的连接发起新连接，短连接场景常用。",
                    "网络与端口", "enum", "0=关闭;1=开启"),
            new SysctlSpec("net.ipv4.ip_local_port_range", "临时端口范围", "起始 结束", "内核", false,
                    "本机主动连接可用的端口区间，形如「32768 60999」；扩大可提高并发出站能力。",
                    "网络与端口", "range", ""),
            new SysctlSpec("net.ipv4.tcp_keepalive_time", "保活起始时间", "秒", "内核", false,
                    "连接空闲多久后开始发保活探测，默认 7200；长连接场景常调小。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.ipv4.tcp_keepalive_intvl", "保活探测间隔", "秒", "内核", false,
                    "两次保活探测之间的间隔。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.ipv4.tcp_keepalive_probes", "保活探测次数", "次", "内核", false,
                    "连续探测失败多少次后判定连接断开。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.ipv4.tcp_syncookies", "SYN Cookie", "开关", "内核", false,
                    "半连接队列溢出时启用 SYN Cookie 防御 SYN Flood。",
                    "网络与端口", "enum", "0=关闭;1=开启"),
            new SysctlSpec("net.ipv4.ip_forward", "IP 转发", "开关", "内核", true,
                    "开启后本机可作为路由器 / 网关转发流量；普通服务器应保持关闭。",
                    "网络与端口", "enum", "0=关闭;1=开启"),
            new SysctlSpec("net.ipv4.conf.all.rp_filter", "反向路径校验", "级别", "内核", false,
                    "0 关闭 / 1 严格 / 2 宽松；多网卡与负载均衡场景常需要宽松或关闭。",
                    "网络与端口", "enum", "0=关闭;1=严格;2=宽松"),
            new SysctlSpec("net.ipv4.tcp_slow_start_after_idle", "空闲后慢启动", "开关", "内核", false,
                    "空闲连接恢复后是否重新慢启动；长连接高吞吐场景常关闭。",
                    "网络与端口", "enum", "0=关闭;1=开启"),
            new SysctlSpec("net.ipv4.tcp_mtu_probing", "MTU 探测", "级别", "内核", false,
                    "0 关闭 / 1 检测到黑洞时开启 / 2 始终开启，解决 PMTU 黑洞导致的卡死。",
                    "网络与端口", "enum", "0=关闭;1=黑洞时开启;2=始终开启"),
            new SysctlSpec("net.ipv6.conf.all.disable_ipv6", "禁用 IPv6", "开关", "内核", false,
                    "1 表示全系统禁用 IPv6；关闭后需确认业务没有依赖 IPv6 监听。",
                    "网络与端口", "enum", "0=启用;1=禁用"),
            new SysctlSpec("vm.swappiness", "交换倾向", "0-100", "内核", false,
                    "内核把匿名页换出到 swap 的倾向：0 更倾向保留内存，100 更积极换出。",
                    "内存与交换", "int", ""),
            new SysctlSpec("vm.overcommit_memory", "内存超额分配策略", "模式", "内核", true,
                    "0 启发式 / 1 总是允许 / 2 严格限制；Redis 等常设置为 1。",
                    "内存与交换", "enum", "0=启发式;1=总是允许;2=严格限制"),
            new SysctlSpec("vm.overcommit_ratio", "超额分配比例", "百分比", "内核", false,
                    "overcommit_memory=2 时，允许分配的内存比例。",
                    "内存与交换", "int", ""),
            new SysctlSpec("vm.max_map_count", "内存映射区上限", "个", "内核", false,
                    "单进程 mmap 区域数上限；Elasticsearch 等常要求调大到 262144。",
                    "内存与交换", "int", ""),
            new SysctlSpec("vm.dirty_ratio", "脏页回写阈值", "百分比", "内核", false,
                    "脏页占总内存比例达到该值时，进程写操作被阻塞等待回写。",
                    "内存与交换", "int", ""),
            new SysctlSpec("vm.dirty_background_ratio", "后台回写阈值", "百分比", "内核", false,
                    "脏页达到该比例后后台开始回写，通常小于 dirty_ratio。",
                    "内存与交换", "int", ""),
            new SysctlSpec("vm.min_free_kbytes", "保留空闲内存", "KB", "内核", false,
                    "为内核保留的最小空闲内存，过小会触发直接回收导致卡顿。",
                    "内存与交换", "int", ""),
            new SysctlSpec("vm.vfs_cache_pressure", "VFS 缓存回收倾向", "百分比", "内核", false,
                    "越高越积极回收 inode / dentry 缓存，100 为均衡值。",
                    "内存与交换", "int", ""),
            new SysctlSpec("vm.panic_on_oom", "OOM 时 panic", "开关", "内核", true,
                    "1 表示内存耗尽时直接 panic 而不是杀进程；生产环境默认为 0。",
                    "内存与交换", "enum", "0=关闭;1=开启"),
            new SysctlSpec("kernel.shmmax", "共享内存段上限", "字节", "内核", false,
                    "单个 System V 共享内存段的最大字节数，数据库部署常要求大于物理内存一半。",
                    "IPC 与共享内存", "int", ""),
            new SysctlSpec("kernel.shmall", "共享内存总页数", "页", "内核", false,
                    "全系统可分配的共享内存页总数。",
                    "IPC 与共享内存", "int", ""),
            new SysctlSpec("kernel.shmmni", "共享内存段数量", "个", "内核", false,
                    "系统级共享内存段数量上限。",
                    "IPC 与共享内存", "int", ""),
            new SysctlSpec("kernel.sem", "信号量参数", "四个整数", "内核", false,
                    "形如「250 32000 32 128」：每信号量集上限 / 系统总信号量 / 每次操作数 / 信号量集数。",
                    "IPC 与共享内存", "quad", ""),
            new SysctlSpec("kernel.msgmax", "单条消息上限", "字节", "内核", false,
                    "System V 消息队列单条消息的最大字节数。",
                    "IPC 与共享内存", "int", ""),
            new SysctlSpec("kernel.msgmnb", "消息队列容量", "字节", "内核", false,
                    "单个消息队列的默认最大字节数。",
                    "IPC 与共享内存", "int", ""),
            new SysctlSpec("kernel.msgmni", "消息队列数量", "个", "内核", false,
                    "系统级消息队列数量上限。",
                    "IPC 与共享内存", "int", ""),
            new SysctlSpec("kernel.kptr_restrict", "内核指针隐藏", "级别", "内核", false,
                    "0 不隐藏 / 1 非特权用户隐藏 / 2 全部隐藏；排障时可能需要降到 0。",
                    "安全与权限", "enum", "0=不隐藏;1=非特权隐藏;2=全部隐藏"),
            new SysctlSpec("kernel.dmesg_restrict", "dmesg 访问限制", "开关", "内核", false,
                    "1 表示仅特权用户可读内核环形缓冲区。",
                    "安全与权限", "enum", "0=允许;1=仅特权"),
            new SysctlSpec("kernel.perf_event_paranoid", "perf 权限级别", "级别", "内核", false,
                    "控制非特权用户使用 perf 的权限，排障时需要放宽。",
                    "安全与权限", "enum", "-1=全部允许;0=限制原始跟踪;1=仅内核追踪;2=更严格;3=禁止"),
            new SysctlSpec("kernel.randomize_va_space", "地址空间随机化", "级别", "内核", true,
                    "0 关闭 / 1 部分 / 2 完全；关闭会显著降低安全性，仅用于复现崩溃。",
                    "安全与权限", "enum", "0=关闭;1=部分;2=完全"),
            new SysctlSpec("kernel.yama.ptrace_scope", "ptrace 限制", "级别", "内核", false,
                    "控制进程能否 ptrace 非子进程，排障 / 调试时按需放宽。",
                    "安全与权限", "enum", "0=不限制;1=仅子进程;2=仅管理员;3=禁止"),
            new SysctlSpec("kernel.unprivileged_bpf_disabled", "非特权 BPF", "开关", "内核", false,
                    "1 表示禁止非特权用户加载 eBPF 程序，采集类工具可能受影响。",
                    "安全与权限", "enum", "0=允许;1=禁止"),
            new SysctlSpec("net.core.bpf_jit_enable", "BPF JIT", "开关", "内核", false,
                    "开启后 eBPF 程序编译为本地指令，采集开销更低。",
                    "安全与权限", "enum", "0=关闭;1=开启"),
            new SysctlSpec("kernel.sysrq", "SysRq 功能位", "位掩码", "内核", true,
                    "控制哪些 SysRq 组合键可用；排障常设为 1，服务器安全加固时常设为 0。",
                    "崩溃与诊断", "int", ""),
            new SysctlSpec("kernel.panic", "panic 后重启等待", "秒", "内核", false,
                    "内核 panic 后等待多少秒自动重启，0 表示不自动重启。",
                    "崩溃与诊断", "int", ""),
            new SysctlSpec("kernel.panic_on_oops", "Oops 时 panic", "开关", "内核", true,
                    "1 表示发生 Oops 时直接 panic，便于 kdump 抓取现场，但会中断服务。",
                    "崩溃与诊断", "enum", "0=关闭;1=开启"),
            new SysctlSpec("kernel.core_uses_pid", "core 文件名带 PID", "开关", "内核", false,
                    "生成的 core 文件名是否追加进程号，避免并发崩溃互相覆盖。",
                    "崩溃与诊断", "enum", "0=关闭;1=开启"),
            // ===== 追加：高频运维项（按 group 归入上面的分组） =====
            new SysctlSpec("net.ipv4.tcp_congestion_control", "拥塞控制算法", "算法", "内核", false,
                    "整机默认拥塞控制算法。BBR 需要内核 4.9+ 且 tcp_bbr 模块可用（modprobe tcp_bbr）；"
                            + "内核不认识时会直接拒绝写入，报错原样回显。",
                    "网络与端口", "enum", "cubic=cubic（默认）;bbr=BBR;reno=reno"),
            new SysctlSpec("net.core.default_qdisc", "默认队列算法", "算法", "内核", false,
                    "网卡默认排队规则，BBR 通常搭配 fq；改完对新连接生效。",
                    "网络与端口", "enum", "fq_codel=fq_codel（默认）;fq=fq;cake=cake;pfifo_fast=pfifo_fast"),
            new SysctlSpec("net.ipv4.tcp_max_tw_buckets", "TIME_WAIT 上限", "个", "内核", false,
                    "同时存在的 TIME_WAIT 连接上限，超过会被直接销毁并打内核日志；短连接高并发时调大。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.ipv4.tcp_fastopen", "TCP Fast Open", "位掩码", "内核", false,
                    "0 关闭 / 1 客户端 / 2 服务端 / 3 双向；需要应用同时支持才真正生效。",
                    "网络与端口", "enum", "0=关闭;1=客户端;2=服务端;3=双向"),
            new SysctlSpec("net.ipv4.tcp_rmem", "TCP 接收缓冲（三值）", "最小 默认 最大", "内核", false,
                    "形如「4096 87380 6291456」；长肥管道（高带宽高延迟）调大最大值可提升单连接吞吐。",
                    "网络与端口", "quad", ""),
            new SysctlSpec("net.ipv4.tcp_wmem", "TCP 发送缓冲（三值）", "最小 默认 最大", "内核", false,
                    "形如「4096 16384 4194304」；大文件传输与高并发上行常常调大最大值。",
                    "网络与端口", "quad", ""),
            new SysctlSpec("net.ipv4.neigh.default.gc_thresh3", "ARP 表硬上限", "个", "内核", false,
                    "邻居表最大条目数；容器 / 大二层网络出现「neighbour table overflow」时调大。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.netfilter.nf_conntrack_max", "连接跟踪上限", "个", "内核", false,
                    "conntrack 表容量；网关 / NAT / 容器宿主机打满后新连接会被丢弃。"
                            + "内核未加载 nf_conntrack 时本项不会出现。",
                    "网络与端口", "int", ""),
            new SysctlSpec("net.ipv4.ping_group_range", "允许 ping 的组范围", "起始 结束", "内核", false,
                    "允许创建 ICMP socket 的组 ID 区间，形如「0 2147483647」表示所有组；容器里 ping 不通常调它。",
                    "网络与端口", "range", ""),
            new SysctlSpec("vm.nr_hugepages", "大页数量", "页", "内核", false,
                    "预留的 2MB 大页数量；数据库 / DPDK 类应用按需预留，改大立即占用内存。",
                    "内存与交换", "int", ""),
            new SysctlSpec("vm.zone_reclaim_mode", "NUMA 回收模式", "级别", "内核", false,
                    "0 关闭（默认）/ 1 优先本地回收 / 2 回收+回写 / 3 再叠加 swap；多数负载应保持 0。",
                    "内存与交换", "enum", "0=关闭;1=优先本地回收;2=回收+回写;3=回收+回写+swap"),
            new SysctlSpec("kernel.io_uring_disabled", "io_uring 开关", "级别", "内核", false,
                    "0 允许 / 1 仅特权 / 2 禁止；安全加固常设 2，但会影响使用 io_uring 的服务。"
                            + "老内核没有该项，此时它不会出现在列表里。",
                    "安全与权限", "enum", "0=允许;1=仅特权;2=禁止")
    );

    /**
     * 用户限制白名单：写入 limits.d，只对之后的新登录 / 新会话生效。
     */
    private static final List<LimitSpec> LIMIT_SPECS = List.of(
            new LimitSpec("limits.nofile.soft", "打开文件数（软限制）", "个", "用户会话",
                    "soft 限制是进程实际可用值；改大后需重新登录。已有进程不会变化。",
                    "soft", "nofile", "ulimit -Sn"),
            new LimitSpec("limits.nofile.hard", "打开文件数（硬限制）", "个", "用户会话",
                    "hard 限制是 soft 的上限；普通用户只能降低、不能提高。",
                    "hard", "nofile", "ulimit -Hn"),
            new LimitSpec("limits.nproc.soft", "进程数（软限制）", "个", "用户会话",
                    "单用户可创建进程 / 线程的软限制；容器与构建机常需要调大。",
                    "soft", "nproc", "ulimit -Su"),
            new LimitSpec("limits.nproc.hard", "进程数（硬限制）", "个", "用户会话",
                    "单用户可创建进程 / 线程的硬限制。",
                    "hard", "nproc", "ulimit -Hu"),
            new LimitSpec("limits.memlock.soft", "锁定内存（软限制）", "KB", "用户会话",
                    "允许 mlock 锁定的内存量；Elasticsearch / 大页 / 实时类服务常需要 unlimited。",
                    "soft", "memlock", "ulimit -Sl"),
            new LimitSpec("limits.memlock.hard", "锁定内存（硬限制）", "KB", "用户会话",
                    "memlock 的硬上限；写入 limits.d 后对新登录会话生效。",
                    "hard", "memlock", "ulimit -Hl")
    );

    /* ---------- 启动项（开机自启的服务） ---------- */

    /**
     * 启动项列表：已启用的 systemd 服务单元 + {@code /etc/init.d} 脚本。
     *
     * <p>两者的可用性都是目标机的真实情况：{@code systemctl} 不存在（macOS、精简容器）时该来源
     * 直接缺席；{@code /etc/init.d} 不存在时同样是空，不报错。init.d 脚本是否开机自启由发行版
     * 工具（chkconfig / update-rc.d）登记，本通道读不到，{@code enabled} 给 {@code null}。</p>
     */
    @Override
    public List<StartupItemVO> startupItems() {
        List<StartupItemVO> rows = new ArrayList<>();
        ShellSupport.ProbeResult units = run(
                "systemctl list-unit-files --type=service --state=enabled --no-pager --no-legend 2>/dev/null");
        if (!units.failed() && units.output() != null) {
            for (String raw : units.output().split("\\r?\\n")) {
                String line = raw.trim();
                if (line.isEmpty()) {
                    continue;
                }
                String unit = line.split("\\s+")[0];
                if (unit.isBlank() || !unit.endsWith(".service")) {
                    continue;
                }
                // systemctl enable 生成的启用符号链接落在该目录
                rows.add(new StartupItemVO(unit, "", "systemd 服务", Boolean.TRUE, "system",
                        "/etc/systemd/system", "", Boolean.FALSE));
            }
        }
        ShellSupport.ProbeResult initd = run("ls -1 /etc/init.d 2>/dev/null");
        if (!initd.failed() && initd.output() != null) {
            for (String raw : initd.output().split("\\r?\\n")) {
                String script = raw.trim();
                if (script.isEmpty()) {
                    continue;
                }
                rows.add(new StartupItemVO(script, "/etc/init.d/" + script, "init.d 脚本", null, "system",
                        "/etc/init.d", "", Boolean.FALSE));
            }
        }
        return rows;
    }

    /**
     * 启用 / 禁用启动项：systemd 服务走 {@code systemctl enable/disable}，写后用
     * {@code systemctl is-enabled} 回读确认。
     *
     * <p>init.d 脚本不在本通道代为修改：它们的开机自启由 chkconfig / update-rc.d 维护，
     * 直接改 rc*.d 链接的风险高于收益，因此如实返回可照做的命令而不是硬试一把。</p>
     */
    @Override
    public HostActionVO setStartupEnabled(StartupItemVO item, boolean enabled) {
        if (item == null || item.name() == null || item.name().isBlank()) {
            return HostActionVO.fail("缺少启动项名称");
        }
        String name = item.name().trim();
        String verb = enabled ? "启用" : "禁用";
        if (trim(item.source()).startsWith("init.d")) {
            return HostActionVO.fail("init.d 脚本 " + name + " 的开机自启由发行版工具维护，当前通道不代为修改；"
                    + "请在该主机执行 chkconfig " + name + " " + (enabled ? "on" : "off")
                    + " 或 update-rc.d " + name + " " + (enabled ? "enable" : "disable"));
        }
        String unit = name.contains(".") ? name : name + ".service";
        if (!unit.matches("^[A-Za-z0-9_.@:\\-]+\\.service$")) {
            return HostActionVO.fail("非法的 systemd 单元名: " + name);
        }
        ShellSupport.ProbeResult result = run("systemctl " + (enabled ? "enable" : "disable") + " " + unit);
        if (result.failed()) {
            return HostActionVO.fail("服务 " + unit + " " + verb + "失败（需要 root 权限）" + detail(result));
        }
        String state = run("systemctl is-enabled " + unit + " 2>/dev/null").output();
        String now = state == null ? "" : state.trim();
        boolean ok = enabled ? now.startsWith("enabled") : now.startsWith("disabled");
        if (ok) {
            return HostActionVO.ok("服务 " + unit + " 已" + verb + "（is-enabled " + now + "）");
        }
        return HostActionVO.fail("服务 " + unit + " " + verb + "未生效（is-enabled "
                + (now.isEmpty() ? "无输出" : now) + "）" + detail(result));
    }

    @Override
    public List<DiskPartitionRowVO> diskPartitions() {
        return parsePartitions(output("df -hT"));
    }

    /* ---------- 环境变量（/etc/environment，Linux/macOS 通用） ---------- */

    @Override
    protected String envSetCommand(String name, String value) {
        String line = name + "='" + value + "'";
        return "touch /etc/environment; (grep -v '^" + name + "=' /etc/environment || true) "
                + "> /etc/environment.tmp; mv /etc/environment.tmp /etc/environment; "
                + "echo " + shQuote(line) + " >> /etc/environment";
    }

    @Override
    protected String envDeleteCommand(String name) {
        return "touch /etc/environment; (grep -v '^" + name + "=' /etc/environment || true) "
                + "> /etc/environment.tmp; mv /etc/environment.tmp /etc/environment";
    }

    @Override
    protected String readEnvValue(String name) {
        String line = output("grep '^" + name + "=' /etc/environment 2>/dev/null | tail -n 1");
        if (line == null || line.isBlank()) {
            return null;
        }
        String text = line.trim();
        String prefix = name + "=";
        if (!text.startsWith(prefix)) {
            return null;
        }
        String val = text.substring(prefix.length());
        if (val.length() >= 2
                && ((val.startsWith("'") && val.endsWith("'"))
                || (val.startsWith("\"") && val.endsWith("\"")))) {
            val = val.substring(1, val.length() - 1);
        }
        return val;
    }

    /* ---------- 防火墙（iptables；macOS 为 pf，此处按 iptables 口径） ---------- */

    @Override
    public HostActionVO addFirewallRule(FirewallRuleInputVO rule) {
        String chain = "out".equalsIgnoreCase(trim(rule.direction())) ? "OUTPUT" : "INPUT";
        String target = "block".equalsIgnoreCase(trim(rule.action())) ? "DROP" : "ACCEPT";
        StringBuilder cmd = new StringBuilder("iptables -I ").append(chain).append(" 1");
        String proto = trim(rule.protocol()).toLowerCase(Locale.ROOT);
        boolean useProto = "tcp".equals(proto) || "udp".equals(proto);
        String port = trim(rule.localPort());
        if (useProto) {
            cmd.append(" -p ").append(proto);
        }
        if (useProto && !port.isEmpty()) {
            cmd.append(" --dport ").append(port.replaceAll("[^0-9,\\-:]", ""));
        }
        cmd.append(" -j ").append(target);
        ShellSupport.ProbeResult result = run(cmd.toString());
        return result.failed()
                ? HostActionVO.fail("iptables 规则添加失败" + detail(result))
                : HostActionVO.ok("iptables 规则已下发到 " + chain + "（运行时生效，重启后不保留；"
                        + "如需持久化请执行 iptables-save / netfilter-persistent）" + detail(result));
    }

    @Override
    public HostActionVO updateFirewallRule(FirewallRuleUpdateVO rule) {
        if (rule == null) {
            return HostActionVO.fail("缺少修改参数");
        }
        String chain = trim(rule.chain()).toUpperCase(Locale.ROOT);
        Integer num = rule.num();
        if (chain.isEmpty() || !chain.matches("^[A-Za-z0-9_]+$") || num == null || num <= 0) {
            return HostActionVO.fail("Linux 防火墙需按「链 + 序号」修改，缺少合法的 chain/num");
        }
        String dir = trim(rule.direction()).toLowerCase(Locale.ROOT);
        if (!"in".equals(dir) && !"out".equals(dir)) {
            return HostActionVO.fail("缺少方向：in 或 out");
        }
        String act = trim(rule.action()).toLowerCase(Locale.ROOT);
        if (!"allow".equals(act) && !"block".equals(act)) {
            return HostActionVO.fail("缺少动作：allow 或 block");
        }
        String newChain = "out".equals(dir) ? "OUTPUT" : "INPUT";
        String target = "block".equals(act) ? "DROP" : "ACCEPT";
        StringBuilder spec = new StringBuilder();
        String proto = trim(rule.protocol()).toLowerCase(Locale.ROOT);
        boolean useProto = "tcp".equals(proto) || "udp".equals(proto);
        String port = trim(rule.localPort()).replaceAll("[^0-9,\\-:]", "");
        if (useProto) {
            spec.append(" -p ").append(proto);
            if (!port.isEmpty()) {
                spec.append(" --dport ").append(port);
            }
        }
        spec.append(" -j ").append(target);
        if (newChain.equals(chain)) {
            ShellSupport.ProbeResult result = run("iptables -R " + chain + " " + num + spec);
            return result.failed()
                    ? HostActionVO.fail("iptables 规则修改失败" + detail(result))
                    : HostActionVO.ok("iptables 规则 " + chain + " #" + num + " 已更新（运行时生效，重启后不保留）" + detail(result));
        }
        // 跨链修改：先在目标链顶部插入新规则，成功后再按原序号删除旧链规则；删除失败则回滚刚插入的规则
        ShellSupport.ProbeResult insert = run("iptables -I " + newChain + " 1" + spec);
        if (insert.failed()) {
            return HostActionVO.fail("iptables 规则修改失败（写入 " + newChain + " 失败）" + detail(insert));
        }
        ShellSupport.ProbeResult remove = run("iptables -D " + chain + " " + num);
        if (remove.failed()) {
            run("iptables -D " + newChain + " 1");
            return HostActionVO.fail("iptables 规则修改失败（删除原规则 " + chain + " #" + num + " 失败，已回滚）" + detail(remove));
        }
        return HostActionVO.ok("iptables 规则已从 " + chain + " #" + num + " 移动到 " + newChain + " #1 并更新（运行时生效，重启后不保留）" + detail(insert));
    }

    @Override
    public HostActionVO deleteFirewallRule(String name, String chain, Integer num) {
        String ch = trim(chain);
        if (ch.isEmpty() || num == null || num <= 0) {
            return HostActionVO.fail("Linux 防火墙需按「链 + 序号」删除，缺少 chain/num");
        }
        ShellSupport.ProbeResult result = run("iptables -D " + ch + " " + num);
        return result.failed()
                ? HostActionVO.fail("iptables 规则删除失败" + detail(result))
                : HostActionVO.ok("iptables 规则 " + ch + " #" + num + " 已删除（运行时生效）" + detail(result));
    }

    /**
     * 把字符串包成单引号 shell 字面量，内部单引号按 {@code '\''} 转义。
     *
     * @param s 原始字符串
     * @return 如 {@code 'a b'\''c'}
     */
    private static String shQuote(String s) {
        return "'" + (s == null ? "" : s.replace("'", "'\\''")) + "'";
    }

    /**
     * 组装 NetworkManager 配置命令。
     *
     * @param config 配置项
     * @param ifname 已归一的网卡名
     * @return 命令行；静态模式缺 ip 时返回 null
     */
    private static String nmcliCommand(NetworkConfigVO config, String ifname) {
        String con = "'" + ifname.replace("'", "") + "'";
        StringBuilder cmd = new StringBuilder();
        if (config.staticMode()) {
            String ip = trim(config.ip());
            if (ip.isEmpty()) {
                return null;
            }
            cmd.append("nmcli con mod ").append(con).append(" ipv4.addresses '").append(ip)
                    .append('/').append(toPrefix(config.mask())).append("' ipv4.method manual");
            String gateway = trim(config.gateway());
            if (!gateway.isEmpty()) {
                cmd.append(" ipv4.gateway '").append(gateway).append("'");
            }
            String dns = joinNonEmpty(" ", trim(config.dns1()), trim(config.dns2()));
            if (!dns.isEmpty()) {
                cmd.append(" ipv4.dns '").append(dns).append("' ipv4.ignore-auto-dns yes");
            }
        } else {
            cmd.append("nmcli con mod ").append(con).append(" ipv4.method auto");
        }
        return cmd.append(" && nmcli con up ").append(con).toString();
    }

    /**
     * 子网掩码转前缀长度。
     *
     * @param mask 点分掩码，空表示 24
     * @return 前缀长度
     */
    private static int toPrefix(String mask) {
        if (mask == null || mask.isBlank()) {
            return 24;
        }
        if (mask.matches("^\\d{1,2}$")) {
            return Integer.parseInt(mask);
        }
        int prefix = 0;
        for (String part : mask.split("\\.")) {
            prefix += Integer.bitCount(Integer.parseInt(part) & 0xFF);
        }
        return prefix == 0 ? 24 : prefix;
    }

    /**
     * 用分隔符拼接非空片段。
     *
     * @param sep   分隔符
     * @param parts 片段
     * @return 拼接结果
     */
    private static String joinNonEmpty(String sep, String... parts) {
        List<String> kept = new ArrayList<>();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                kept.add(part);
            }
        }
        return String.join(sep, kept);
    }

    /**
     * {@code iptables -L -n --line-numbers} 文本 → 规则视图。
     *
     * @param output 命令输出
     * @return 规则列表
     */
    private static List<FirewallRuleRowVO> parseIptables(String output) {
        List<FirewallRuleRowVO> rules = new ArrayList<>();
        String chain = "";
        for (String line : output.split("\\r?\\n")) {
            if (line.startsWith("Chain")) {
                chain = line.split("\\s+")[1];
                continue;
            }
            if (!line.matches("^\\d+.*")) {
                continue;
            }
            String[] parts = line.trim().split("\\s+", 7);
            rules.add(new FirewallRuleRowVO(
                    null,
                    chain,
                    null,
                    null,
                    null,
                    null,
                    (int) parseLong(parts[0]),
                    part(parts, 2),
                    null,
                    null,
                    part(parts, 1),
                    part(parts, 4),
                    part(parts, 5),
                    part(parts, 6)));
        }
        return rules;
    }

    /**
     * {@code lsmod} 文本 → 驱动视图（首行是表头，跳过）。
     *
     * @param output 命令输出
     * @return 驱动列表
     */
    private static List<DriverRowVO> parseLsmod(String output) {
        List<DriverRowVO> drivers = new ArrayList<>();
        String[] lines = output.split("\\r?\\n");
        for (int i = 1; i < lines.length; i++) {
            String[] parts = lines[i].trim().split("\\s+", 4);
            if (parts.length < 3) {
                continue;
            }
            drivers.add(new DriverRowVO(
                    parts[0],
                    null,
                    parseLong(parts[1]),
                    (int) parseLong(parts[2]),
                    part(parts, 3),
                    null,
                    null,
                    null,
                    null,
                    null));
        }
        return drivers;
    }

    /**
     * {@code ps -L} 文本 → 线程视图（首行是表头，跳过）。
     *
     * <p>字段顺序：tid、CPU%、RSS（KB）、状态、线程名、累计 CPU 时间；
     * RSS 在这里折算成 MB，和进程行的 {@code memory} 单位保持一致。</p>
     *
     * @param output 命令输出
     * @return 线程列表
     */
    private static List<ProcessThreadRowVO> parseThreadRows(String output) {
        List<ProcessThreadRowVO> threads = new ArrayList<>();
        String[] lines = output.split("\\r?\\n");
        for (int i = 1; i < lines.length; i++) {
            String[] parts = lines[i].trim().split("\\s+", 6);
            if (parts.length < 5) {
                continue;
            }
            threads.add(new ProcessThreadRowVO(
                    parseLong(parts[0]),
                    parseDouble(parts[1]),
                    parseDouble(parts[2]) / 1024.0,
                    parts[3],
                    parts.length > 4 ? parts[4] : "",
                    "",
                    "",
                    parts.length > 5 ? parts[5] : ""));
        }
        return threads;
    }

    /**
     * {@code df -hT} 文本 → 分区视图（首行是表头，跳过）。
     *
     * @param output 命令输出
     * @return 分区列表
     */
    private static List<DiskPartitionRowVO> parsePartitions(String output) {
        List<DiskPartitionRowVO> partitions = new ArrayList<>();
        String[] lines = output.split("\\r?\\n");
        for (int i = 1; i < lines.length; i++) {
            String[] parts = lines[i].trim().split("\\s+", 7);
            if (parts.length < 7) {
                continue;
            }
            partitions.add(new DiskPartitionRowVO(
                    parts[0],
                    parts[1],
                    parts[2],
                    parts[3],
                    parts[4],
                    parts[5],
                    parts[6]));
        }
        return partitions;
    }

    /**
     * {@code df -i} 文本 → 根分区 inode 使用情况。
     *
     * @param output 命令输出
     * @return inode 使用情况，解析失败时为 unknown
     */
    private static InodeUsageVO parseInodes(String output) {
        if (output == null || output.isBlank()) {
            return InodeUsageVO.unknown();
        }
        InodeUsageVO root = null;
        InodeUsageVO highest = null;
        String[] lines = output.split("\\r?\\n");
        for (int i = 1; i < lines.length; i++) {
            String[] parts = lines[i].trim().split("\\s+", 6);
            if (parts.length < 6) {
                continue;
            }
            long total = parseLong(parts[1]);
            long used = parseLong(parts[2]);
            if (total <= 0) {
                continue;
            }
            double percent = Math.round(used * 1000.0 / total) / 10.0;
            InodeUsageVO row = new InodeUsageVO(used, total, percent, parts[5]);
            if ("/".equals(parts[5])) {
                root = row;
            }
            if (highest == null || row.percent() > highest.percent()) {
                highest = row;
            }
        }
        if (root != null) {
            return root;
        }
        return highest == null ? InodeUsageVO.unknown() : highest;
    }

    /**
     * 安全取数组片段。
     *
     * @param parts 片段数组
     * @param index 下标
     * @return 值，越界返回空串
     */
    private static String part(String[] parts, int index) {
        return parts.length > index ? parts[index] : "";
    }

    /**
     * 宽松 long 解析。
     *
     * @param value 数字字符串
     * @return 解析结果，非法时返回 0
     */
    private static long parseLong(String value) {
        try {
            return value == null ? 0L : Long.parseLong(value.trim());
        } catch (Exception e) {
            return 0L;
        }
    }

    /**
     * 宽松 double 解析。
     *
     * @param value 数字字符串
     * @return 解析结果，非法时返回 0
     */
    private static double parseDouble(String value) {
        try {
            return value == null ? 0.0 : Double.parseDouble(value.trim());
        } catch (Exception e) {
            return 0.0;
        }
    }

    /* ---------- 进程深度内省的 POSIX 解析 ---------- */

    /**
     * {@code /proc/<pid>/maps} → 模块列表（按路径去重）。
     *
     * <p>同一共享库会出现多段（r-xp / r--p / rw-p），路径相同即同一模块；
     * 基址取首段的起始地址，大小取该路径覆盖到的最高结束地址与首段起始地址之差，
     * 与 {@code smaps} 的 VmSize 口径接近，足以用于「这个进程加载了哪些 DLL」的判断。</p>
     *
     * @param output maps 文本
     * @return 模块列表
     */
    private static List<com.chua.starter.server.support.model.ModuleRowVO> parseMapsModules(String output) {
        java.util.LinkedHashMap<String, long[]> ranges = new java.util.LinkedHashMap<>();
        if (output != null) {
            for (String line : output.split("\\r?\\n")) {
                String[] parts = line.trim().split("\\s+", 6);
                if (parts.length < 6 || !parts[5].startsWith("/")) {
                    continue;
                }
                String[] range = parts[0].split("-");
                if (range.length != 2) {
                    continue;
                }
                long start = parseHex(range[0]);
                long end = parseHex(range[1]);
                if (start <= 0 || end <= start) {
                    continue;
                }
                long[] span = ranges.get(parts[5]);
                if (span == null) {
                    ranges.put(parts[5], new long[]{start, end});
                } else {
                    span[0] = Math.min(span[0], start);
                    span[1] = Math.max(span[1], end);
                }
            }
        }
        List<com.chua.starter.server.support.model.ModuleRowVO> rows = new ArrayList<>(ranges.size());
        for (Map.Entry<String, long[]> entry : ranges.entrySet()) {
            String path = entry.getKey();
            long size = entry.getValue()[1] - entry.getValue()[0];
            rows.add(new com.chua.starter.server.support.model.ModuleRowVO(
                    path.substring(path.lastIndexOf('/') + 1),
                    path,
                    "0x" + Long.toHexString(entry.getValue()[0]),
                    size,
                    null,
                    null,
                    null));
        }
        return rows;
    }

    /**
     * {@code /proc/<pid>/maps} → 内存映射（逐段，保留权限位）。
     *
     * @param output maps 文本
     * @return 映射列表
     */
    private static List<com.chua.starter.server.support.model.MappingRowVO> parseMapsMappings(String output) {
        List<com.chua.starter.server.support.model.MappingRowVO> rows = new ArrayList<>();
        if (output == null) {
            return rows;
        }
        for (String line : output.split("\\r?\\n")) {
            String[] parts = line.trim().split("\\s+", 6);
            if (parts.length < 5) {
                continue;
            }
            String[] range = parts[0].split("-");
            if (range.length != 2) {
                continue;
            }
            long start = parseHex(range[0]);
            long end = parseHex(range[1]);
            if (end <= start) {
                continue;
            }
            String path = parts.length >= 6 ? parts[5] : "";
            rows.add(new com.chua.starter.server.support.model.MappingRowVO(
                    "0x" + Long.toHexString(start),
                    end - start,
                    parts[1],
                    path.startsWith("/") ? "file" : "anon",
                    path));
        }
        return rows;
    }

    /**
     * {@code ls -l /proc/<pid>/fd} → 句柄列表。
     *
     * <p>输出形如 {@code lrwx------ 1 root root 64 Jan 1 00:00 0 -> /dev/null}：
     * 段数是 11 左右，用最后两段拿「fd 号」与「目标」比按空白切更稳。</p>
     *
     * @param output ls 输出
     * @return 句柄列表
     */
    private static List<com.chua.starter.server.support.model.HandleRowVO> parseFdHandles(String output) {
        List<com.chua.starter.server.support.model.HandleRowVO> rows = new ArrayList<>();
        if (output == null) {
            return rows;
        }
        for (String line : output.split("\\r?\\n")) {
            int arrow = line.indexOf("-> ");
            if (arrow < 0) {
                continue;
            }
            String target = line.substring(arrow + 3).trim();
            String head = line.substring(0, arrow).trim();
            String[] parts = head.split("\\s+");
            String fd = parts.length == 0 ? "" : parts[parts.length - 1];
            String kind = target.startsWith("socket:") ? "socket"
                    : target.startsWith("pipe:") ? "pipe"
                    : target.startsWith("anon_inode:") ? "anon_inode"
                    : target.startsWith("/dev/") ? "device"
                    : "file";
            rows.add(new com.chua.starter.server.support.model.HandleRowVO(fd, kind, target, "", null));
        }
        return rows;
    }

    /**
     * {@code /proc/<pid>/status} → 进程凭据。
     *
     * <p>只映射 POSIX 侧真实存在的字段：Uid/Gid/Groups/CapEff/Seccomp/NoNewPrivs。
     * Windows 的令牌类型、完整性级别在 Linux 上本来就没有，留 null 而不是编造。</p>
     *
     * @param output status 文本
     * @return 凭据；输入为空返回 null
     */
    private static com.chua.starter.server.support.model.CredentialVO parseStatusCredential(String output) {
        if (output == null || output.isBlank()) {
            return null;
        }
        Long uid = null;
        Long gid = null;
        List<String> groups = new ArrayList<>();
        List<String> capabilities = new ArrayList<>();
        String seccomp = null;
        Boolean noNewPrivs = null;
        for (String line : output.split("\\r?\\n")) {
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String key = line.substring(0, colon).trim();
            String value = line.substring(colon + 1).trim();
            if (value.isEmpty()) {
                continue;
            }
            switch (key) {
                case "Uid" -> uid = parseLong(value.split("\\s+")[0]);
                case "Gid" -> gid = parseLong(value.split("\\s+")[0]);
                case "Groups" -> {
                    for (String g : value.split("\\s+")) {
                        if (!g.isBlank()) {
                            groups.add(g.trim());
                        }
                    }
                }
                case "CapEff" -> {
                    // CapEff 是十六进制位掩码，逐位置位解析成可读能力列表
                    Long mask = parseHex(value);
                    if (mask != null && mask > 0) {
                        for (int bit = 0; bit < 64; bit++) {
                            if ((mask & (1L << bit)) != 0) {
                                capabilities.add("cap_" + bit);
                            }
                        }
                    }
                }
                case "Seccomp" -> seccomp = "0".equals(value) ? "disabled" : value;
                case "NoNewPrivs" -> noNewPrivs = "1".equals(value);
                default -> { }
            }
        }
        return new com.chua.starter.server.support.model.CredentialVO(
                null, null, null, null, null,
                groups,
                List.of(),
                capabilities,
                seccomp,
                noNewPrivs,
                null,
                List.of());
    }

    /**
     * {@code dmidecode -t memory} → 内存条。
     *
     * <p>每个 {@code Memory Device} 块里取 Size / Type / Speed / Manufacturer / Serial Number，
     * {@code Size: No Module Installed} 的空插槽跳过（不是「0 容量内存条」）。</p>
     *
     * @param output dmidecode 文本
     * @return 插槽列表
     */
    private static List<com.chua.starter.server.support.model.MemoryModuleRowVO> parseDmidecodeMemory(String output) {
        List<com.chua.starter.server.support.model.MemoryModuleRowVO> rows = new ArrayList<>();
        String locator = null;
        String type = null;
        String manufacturer = null;
        String serial = null;
        Integer speed = null;
        Long capacity = null;
        boolean inDevice = false;
        for (String raw : output.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.startsWith("Memory Device")) {
                if (inDevice) {
                    addMemoryRow(rows, locator, capacity, type, speed, manufacturer, serial);
                }
                locator = null;
                type = null;
                manufacturer = null;
                serial = null;
                speed = null;
                capacity = null;
                inDevice = true;
                continue;
            }
            if (!inDevice || !line.contains(":")) {
                continue;
            }
            String key = line.substring(0, line.indexOf(':')).trim();
            String value = line.substring(line.indexOf(':') + 1).trim();
            switch (key) {
                case "Size" -> capacity = parseSizeToBytes(value);
                case "Locator" -> locator = value;
                case "Type" -> type = value.startsWith("Unknown") || value.startsWith("<") ? null : value;
                case "Speed" -> speed = (int) parseLong(value.replaceAll("[^0-9].*$", ""));
                case "Manufacturer" -> manufacturer = value.startsWith("Unknown") ? null : value;
                case "Serial Number" -> serial = value.startsWith("Unknown") ? null : value;
                default -> { }
            }
        }
        if (inDevice) {
            addMemoryRow(rows, locator, capacity, type, speed, manufacturer, serial);
        }
        return rows;
    }

    /**
     * 追加一条内存条；容量为 0 / 空插槽时跳过。
     */
    private static void addMemoryRow(List<com.chua.starter.server.support.model.MemoryModuleRowVO> rows,
                                     String locator, Long capacity, String type, Integer speed,
                                     String manufacturer, String serial) {
        if (capacity == null || capacity <= 0) {
            return;
        }
        rows.add(new com.chua.starter.server.support.model.MemoryModuleRowVO(
                locator, capacity, type, speed, manufacturer, serial));
    }

    /**
     * DMI 的容量文本转字节。
     *
     * @param value 形如 {@code 32 GB} / {@code 16384 MB} / {@code No Module Installed}
     * @return 字节数，无法解析返回 0
     */
    private static Long parseSizeToBytes(String value) {
        if (value == null) {
            return 0L;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^\\s*(\\d+)\\s*(TB|GB|MB|KB)\\s*$", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(value);
        if (!m.find()) {
            return 0L;
        }
        long n = parseLong(m.group(1));
        return switch (m.group(2).toUpperCase(Locale.ROOT)) {
            case "TB" -> n * 1024L * 1024L * 1024L * 1024L;
            case "GB" -> n * 1024L * 1024L * 1024L;
            case "MB" -> n * 1024L * 1024L;
            default -> n * 1024L;
        };
    }

    /**
     * {@code system_profiler SPMemoryDataType} → 内存条（macOS）。
     *
     * @param output 命令输出
     * @return 插槽列表
     */
    private static List<com.chua.starter.server.support.model.MemoryModuleRowVO> parseMacMemory(String output) {
        List<com.chua.starter.server.support.model.MemoryModuleRowVO> rows = new ArrayList<>();
        String slot = null;
        String type = null;
        String manufacturer = null;
        Integer speed = null;
        Long capacity = null;
        for (String raw : output.split("\\r?\\n")) {
            String line = raw.trim();
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String key = line.substring(0, colon).trim();
            String value = line.substring(colon + 1).trim();
            if ("BANK".equalsIgnoreCase(key) || "BANK /DEVICE".equalsIgnoreCase(key)) {
                addMacMemoryRow(rows, slot, capacity, type, speed, manufacturer);
                slot = value;
                type = null;
                manufacturer = null;
                speed = null;
                capacity = null;
            } else if ("Size".equalsIgnoreCase(key)) {
                capacity = parseSizeToBytes(value);
            } else if ("Type".equalsIgnoreCase(key)) {
                type = value;
            } else if ("Speed".equalsIgnoreCase(key)) {
                speed = (int) parseLong(value.replaceAll("[^0-9].*$", ""));
            } else if ("Manufacturer".equalsIgnoreCase(key)) {
                manufacturer = value;
            }
        }
        addMacMemoryRow(rows, slot, capacity, type, speed, manufacturer);
        return rows;
    }

    /**
     * 追加一条 macOS 内存条；容量无效时跳过。
     */
    private static void addMacMemoryRow(List<com.chua.starter.server.support.model.MemoryModuleRowVO> rows,
                                        String slot, Long capacity, String type, Integer speed,
                                        String manufacturer) {
        if (capacity == null || capacity <= 0) {
            return;
        }
        rows.add(new com.chua.starter.server.support.model.MemoryModuleRowVO(
                slot, capacity, type, speed, manufacturer, null));
    }

    /**
     * {@code /proc/diskstats} → 磁盘 IO 累计计数。
     *
     * <p>只取整盘（sda / nvme0n1 / vda），跳过分区（sda1 / nvme0n1p1），
     * 否则同一份 IO 会被分区与整盘各算一次。判断依据是设备名末尾是否跟随数字：
     * nvme0n1 本身以数字结尾，需单独处理——含 {@code p} 前缀的数字结尾视为分区。</p>
     *
     * @param output diskstats 文本
     * @return 设备列表
     */
    private static List<com.chua.starter.server.support.model.DiskIoRowVO> parseDiskstats(String output) {
        List<com.chua.starter.server.support.model.DiskIoRowVO> rows = new ArrayList<>();
        if (output == null) {
            return rows;
        }
        for (String line : output.split("\\r?\\n")) {
            String[] parts = line.trim().split("\\s+");
            if (parts.length < 14) {
                continue;
            }
            String name = parts[2];
            if (!isWholeDisk(name)) {
                continue;
            }
            // 第 6 段（下标 5）读完成次数、第 7 段（6）读扇区、第 10 段（9）写完成次数、第 11 段（10）写扇区
            long readCount = parseLong(parts[3]);
            long readSectors = parseLong(parts[5]);
            long writeCount = parseLong(parts[7]);
            long writeSectors = parseLong(parts[9]);
            rows.add(new com.chua.starter.server.support.model.DiskIoRowVO(
                    name,
                    readSectors * 512L,
                    writeSectors * 512L,
                    readCount,
                    writeCount,
                    null));
        }
        return rows;
    }

    /**
     * 判断 {@code /proc/diskstats} 里的设备名是不是整盘。
     *
     * @param name 设备名
     * @return 整盘返回 true
     */
    private static boolean isWholeDisk(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        if (name.startsWith("nvme")) {
            // nvme0n1 是整盘，nvme0n1p1 是分区
            return !name.matches(".*p\\d+$");
        }
        if (name.startsWith("mmcblk")) {
            return !name.matches(".*p\\d+$");
        }
        // sda / vda / xvda / hda 是整盘，sda1 是分区
        return !Character.isDigit(name.charAt(name.length() - 1));
    }

    /**
     * {@code /sys/class/power_supply/BAT*} → 电池列表。
     *
     * @param output 形如 {@code BAT0|95|Charging} 的行
     * @return 电池列表
     */
    private static List<com.chua.starter.server.support.model.BatteryRowVO> parseSysfsBatteries(String output) {
        List<com.chua.starter.server.support.model.BatteryRowVO> rows = new ArrayList<>();
        if (output == null) {
            return rows;
        }
        for (String line : output.split("\\r?\\n")) {
            String[] parts = line.trim().split("\\|");
            if (parts.length < 2 || parts[0].isBlank()) {
                continue;
            }
            String state = parts.length >= 3 ? parts[2].trim().toLowerCase(Locale.ROOT) : "unknown";
            rows.add(new com.chua.starter.server.support.model.BatteryRowVO(
                    parts[0].trim(),
                    parseLong(parts[1]) > 0 ? (double) parseLong(parts[1]) : null,
                    switch (state) {
                        case "charging" -> "charging";
                        case "discharging" -> "discharging";
                        case "full" -> "full";
                        default -> "unknown";
                    },
                    null,
                    null));
        }
        return rows;
    }

    /**
     * {@code pmset -g batt} → 电池列表（macOS）。
     *
     * @param output 命令输出
     * @return 电池列表
     */
    private static List<com.chua.starter.server.support.model.BatteryRowVO> parsePmsetBatteries(String output) {
        List<com.chua.starter.server.support.model.BatteryRowVO> rows = new ArrayList<>();
        if (output == null) {
            return rows;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(\\d{1,3})%;\\s*([a-zA-Z ]+);")
                .matcher(output);
        if (m.find()) {
            String state = m.group(2).trim().toLowerCase(Locale.ROOT);
            rows.add(new com.chua.starter.server.support.model.BatteryRowVO(
                    "InternalBattery",
                    (double) parseLong(m.group(1)),
                    state.contains("charging") ? "charging"
                            : state.contains("discharging") ? "discharging"
                            : state.contains("charged") ? "full" : "unknown",
                    null,
                    null));
        }
        return rows;
    }

    /**
     * 十六进制解析，容错。
     *
     * @param value 十六进制文本（可带 0x 前缀）
     * @return 数值，非法返回 0
     */
    private static long parseHex(String value) {
        if (value == null) {
            return 0L;
        }
        String text = value.trim();
        if (text.startsWith("0x") || text.startsWith("0X")) {
            text = text.substring(2);
        }
        try {
            return Long.parseUnsignedLong(text, 16);
        } catch (Exception e) {
            return 0L;
        }
    }
}
