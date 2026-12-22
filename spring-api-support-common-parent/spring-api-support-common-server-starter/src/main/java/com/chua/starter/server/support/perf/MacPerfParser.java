package com.chua.starter.server.support.perf;

import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * macOS 性能探针（{@link MacPerfScript}）解析器。
 *
 * <p>把探针输出的 {@code @@SECTION} 原始文本解析为 {@link PerfSnapshotVO}：CPU（sysctl /
 * top / ps / powermetrics）、内存（vm_stat / vm.swapusage）、磁盘（diskutil / df / ioreg
 * IOBlockStorageDriver / smartctl）、GPU（system_profiler SPDisplaysDataType）、电池（pmset /
 * ioreg AppleSmartBattery）、网卡吞吐（netstat -ibn 两次采样）。取不到的字段保持 {@code null}
 * （前端显示「—」），不填 0 冒充。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public final class MacPerfParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern CPU_USAGE = Pattern.compile("CPU usage:\\s*([\\d.]+)%\\s*user,\\s*([\\d.]+)%\\s*sys,\\s*([\\d.]+)%\\s*idle");
    private static final Pattern SMART_BYTES = Pattern.compile("\\(([\\d,]+)\\s*bytes\\)");
    private static final Pattern IOREG_NODE = Pattern.compile("^\\+-o\\s+(\\S+)");
    private static final Pattern PAGE_SIZE = Pattern.compile("page size of\\s+(\\d+)");
    private static final Pattern BATTERY_PERCENTAGE = Pattern.compile("(\\d+(?:\\.\\d+)?)%");
    private static final Pattern BATTERY_REMAINING = Pattern.compile("(\\d+):(\\d+)\\s+remaining");

    private MacPerfParser() {
    }

    /**
     * 解析一份 macOS 探针输出。
     *
     * @param dump   探针 stdout 文本
     * @param source 数据来源标识（local-macos / remote-macos）
     * @return 性能快照；输入为空时返回只带来源与时间的空快照
     */
    public static PerfSnapshotVO parse(String dump, String source) {
        PerfSnapshotVO snap = new PerfSnapshotVO();
        snap.setSource(source);
        snap.setCollectedAt(LocalDateTime.now().withNano(0).toString());
        if (dump == null || dump.isBlank()) {
            return snap;
        }
        Map<String, List<String>> sec = splitSections(dump);
        Map<String, String> sysctl = parseSysctl(lines(sec, "SYSCTL"));
        snap.setCpu(parseCpu(sec, sysctl));
        snap.setMemory(parseMemory(sec, sysctl));
        snap.setDisks(parseDisks(sec));
        snap.setGpus(parseGpus(lines(sec, "GPU")));
        snap.setBatteries(parseBatteries(sec));
        snap.setNets(parseNets(sec));
        return snap;
    }

    /* ==================== 分区 / 基础 ==================== */

    static Map<String, List<String>> splitSections(String dump) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        List<String> cur = null;
        for (String raw : dump.split("\r?\n", -1)) {
            String line = raw.replace("\uFEFF", "");
            String t = line.trim();
            if (t.startsWith("@@")) {
                cur = new ArrayList<>();
                map.put(t.substring(2).trim(), cur);
            } else if (cur != null) {
                cur.add(line);
            }
        }
        return map;
    }

    private static List<String> lines(Map<String, List<String>> sec, String name) {
        List<String> l = sec.get(name);
        return l == null ? List.of() : l;
    }

    private static Map<String, String> parseSysctl(List<String> lines) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : lines) {
            if (!line.startsWith("K|")) {
                continue;
            }
            String[] p = line.split("\\|", 3);
            if (p.length >= 3) {
                map.put(p[1].trim(), p[2].trim());
            }
        }
        return map;
    }

    private static Long longOf(Map<String, String> m, String key) {
        String v = m.get(key);
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return (long) Double.parseDouble(v.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static Double doubleOf(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        if (t.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(t);
        } catch (Exception e) {
            return null;
        }
    }

    private static Double round1(Double v) {
        return v == null ? null : Math.round(v * 10.0) / 10.0;
    }

    private static Double round2(Double v) {
        return v == null ? null : Math.round(v * 100.0) / 100.0;
    }

    /* ==================== CPU ==================== */

    private static String hexOf(String dec) {
        if (dec == null || dec.isBlank()) {
            return null;
        }
        try {
            return "0x" + Long.toHexString(Long.parseLong(dec.trim())).toUpperCase(Locale.ROOT);
        } catch (Exception e) {
            return dec.trim();
        }
    }

    private static PerfSnapshotVO.Cpu parseCpu(Map<String, List<String>> sec, Map<String, String> sysctl) {
        PerfSnapshotVO.Cpu cpu = new PerfSnapshotVO.Cpu();
        String brand = sysctl.get("machdep.cpu.brand_string");
        String vendor = sysctl.get("machdep.cpu.vendor");
        if ((vendor == null || vendor.isBlank()) && brand != null && brand.toLowerCase(Locale.ROOT).contains("apple")) {
            vendor = "Apple";
        }
        cpu.setVendor(blankToNull(vendor));
        cpu.setFamily(hexOf(sysctl.get("machdep.cpu.family")));
        cpu.setModel(hexOf(sysctl.get("machdep.cpu.model")));
        cpu.setStepping(blankToNull(sysctl.get("machdep.cpu.stepping")));
        Long phys = longOf(sysctl, "hw.physicalcpu");
        Long logical = longOf(sysctl, "hw.logicalcpu");
        cpu.setPhysicalCores(phys == null ? null : phys.intValue());
        cpu.setLogicalCores(logical == null ? null : logical.intValue());
        Long pkgs = longOf(sysctl, "hw.packages");
        cpu.setSockets(pkgs == null ? 1 : pkgs.intValue());
        Long freq = longOf(sysctl, "hw.cpufrequency");
        Long freqMax = longOf(sysctl, "hw.cpufrequency_max");
        Double baseMhz = freq == null ? null : round1(freq / 1_000_000.0);
        cpu.setBaseMhz(baseMhz);
        cpu.setCurrentMhz(baseMhz);
        cpu.setAvgFreqMhz(baseMhz);
        cpu.setMaxFreqMhz(freqMax == null ? null : round1(freqMax / 1_000_000.0));
        Long l1i = longOf(sysctl, "hw.l1icachesize");
        Long l1d = longOf(sysctl, "hw.l1dcachesize");
        if (l1i != null || l1d != null) {
            cpu.setL1Kb(((l1i == null ? 0 : l1i) + (l1d == null ? 0 : l1d)) / 1024);
        }
        Long l2 = longOf(sysctl, "hw.l2cachesize");
        Long l3 = longOf(sysctl, "hw.l3cachesize");
        if (l2 != null && l2 > 0) {
            cpu.setL2Kb(l2 / 1024);
        }
        if (l3 != null && l3 > 0) {
            cpu.setL3Kb(l3 / 1024);
        }
        String hv = sysctl.get("kern.hv_support");
        if (hv != null) {
            cpu.setVirtualization("1".equals(hv.trim()));
        }
        List<String> sets = new ArrayList<>();
        for (String key : new String[]{"machdep.cpu.features", "machdep.cpu.leaf7_features"}) {
            String v = sysctl.get(key);
            if (v == null) {
                continue;
            }
            for (String f : v.trim().split("\\s+")) {
                String name = f.toLowerCase(Locale.ROOT).replace('.', '_');
                if (!name.isEmpty() && !sets.contains(name)) {
                    sets.add(name);
                }
            }
        }
        cpu.setInstructionSets(sets);

        // top：CPU usage（内核态占比）；ps：整机使用率（按逻辑核归一）
        for (String line : lines(sec, "TOP")) {
            Matcher m = CPU_USAGE.matcher(line);
            if (m.find()) {
                cpu.setKernelPercent(doubleOf(m.group(2)));
            }
        }
        for (String line : lines(sec, "PS")) {
            Double sum = doubleOf(line.trim());
            if (sum != null && sum > 0) {
                int n = logical == null || logical <= 0 ? 1 : logical.intValue();
                cpu.setKernelPercent(cpu.getKernelPercent());
                // 仅当 top 没给出时用 ps 总值兜底：perf 的 CPU 使用率由 coreUsage 表达，此处不重复塞
                if (cpu.getCoreUsage().isEmpty()) {
                    double pct = Math.min(100.0, sum / n);
                    cpu.setCoreUsage(new ArrayList<>(List.of(Math.round(pct * 10.0) / 10.0)));
                }
            }
        }
        // powermetrics（仅 root）
        for (String line : lines(sec, "POWER")) {
            String t = line.trim();
            if (t.startsWith("CPU die temperature:")) {
                Double v = doubleOf(t.substring("CPU die temperature:".length()).replace("C", ""));
                cpu.setTemperatureC(round1(v));
            } else if (t.startsWith("CPU Power:")) {
                Double mw = doubleOf(t.substring("CPU Power:".length()).replace("mW", ""));
                if (mw != null) {
                    cpu.setPowerW(round1(mw / 1000.0));
                }
            }
        }
        return cpu;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /* ==================== 内存 ==================== */

    private static PerfSnapshotVO.Memory parseMemory(Map<String, List<String>> sec, Map<String, String> sysctl) {
        PerfSnapshotVO.Memory mem = new PerfSnapshotVO.Memory();
        Long total = longOf(sysctl, "hw.memsize");
        Long pageSize = longOf(sysctl, "hw.pagesize");
        Map<String, Long> vm = new LinkedHashMap<>();
        long ps = pageSize == null ? 4096L : pageSize;
        for (String line : lines(sec, "VMSTAT")) {
            if (line.contains("page size of")) {
                Matcher m = PAGE_SIZE.matcher(line);
                if (m.find()) {
                    ps = Long.parseLong(m.group(1));
                }
                continue;
            }
            int idx = line.indexOf(':');
            if (idx <= 0) {
                continue;
            }
            String k = line.substring(0, idx).trim();
            String v = line.substring(idx + 1).trim();
            StringBuilder digits = new StringBuilder();
            for (int i = 0; i < v.length(); i++) {
                char c = v.charAt(i);
                if (c >= '0' && c <= '9') {
                    digits.append(c);
                } else if (digits.length() > 0) {
                    break;
                }
            }
            if (digits.length() > 0) {
                try {
                    vm.put(k, Long.parseLong(digits.toString()));
                } catch (NumberFormatException ignored) {
                    // 单行异常忽略
                }
            }
        }
        mem.setTotalBytes(total);
        mem.setVisibleBytes(total);
        mem.setHardwareReservedBytes(0L);
        if (!vm.isEmpty()) {
            long free = vm.getOrDefault("Pages free", 0L);
            long inactive = vm.getOrDefault("Pages inactive", 0L);
            long speculative = vm.getOrDefault("Pages speculative", 0L);
            long purgeable = vm.getOrDefault("Pages purgeable", 0L);
            long wired = vm.getOrDefault("Pages wired down", 0L);
            long compressor = vm.getOrDefault("Pages occupied by compressor", 0L);
            long fileBacked = vm.getOrDefault("File-backed pages", 0L);
            long anon = vm.getOrDefault("Anonymous pages", vm.getOrDefault("Pages anonymous", 0L));
            mem.setFreeBytes(free * ps);
            mem.setAvailableBytes((free + inactive + speculative + purgeable) * ps);
            mem.setStandbyBytes(inactive * ps);
            mem.setCacheBytes((fileBacked + purgeable) * ps);
            mem.setModifiedBytes(purgeable * ps);
            mem.setCompressedBytes(compressor * ps);
            mem.setCommittedBytes((anon + wired + compressor) * ps);
        }
        long swapTotal = 0L;
        String sw = sysctl.get("vm.swapusage");
        if (sw != null) {
            int p = sw.indexOf("total = ");
            if (p >= 0) {
                String tok = sw.substring(p + "total = ".length()).trim().split("\\s+")[0];
                swapTotal = sizeTextBytes(tok);
            }
        }
        if (total != null) {
            mem.setCommitLimitBytes(total + swapTotal);
        }
        return mem;
    }

    private static long sizeTextBytes(String s) {
        if (s == null || s.isBlank()) {
            return 0L;
        }
        String t = s.trim();
        double mult = 1.0;
        if (t.endsWith("G")) {
            mult = 1024.0 * 1024 * 1024;
            t = t.substring(0, t.length() - 1);
        } else if (t.endsWith("M")) {
            mult = 1024.0 * 1024;
            t = t.substring(0, t.length() - 1);
        } else if (t.endsWith("K")) {
            mult = 1024.0;
            t = t.substring(0, t.length() - 1);
        } else if (t.endsWith("B")) {
            t = t.substring(0, t.length() - 1);
        }
        Double v = doubleOf(t);
        return v == null ? 0L : (long) (v * mult);
    }

    /* ==================== 磁盘 ==================== */

    private static List<PerfSnapshotVO.Disk> parseDisks(Map<String, List<String>> sec) {
        // 1) diskutil info 分块：DI|<id> 后跟 raw 文本
        Map<String, Map<String, String>> infos = new LinkedHashMap<>();
        String curId = null;
        Map<String, String> curMap = null;
        for (String line : lines(sec, "DISKINFO")) {
            if (line.startsWith("DI|")) {
                curId = line.substring(3).trim();
                curMap = new LinkedHashMap<>();
                infos.put(curId, curMap);
                continue;
            }
            if (curMap == null) {
                continue;
            }
            int idx = line.indexOf(':');
            if (idx > 0) {
                String k = line.substring(0, idx).trim();
                String v = line.substring(idx + 1).trim();
                curMap.put(k, v);
            }
        }
        // 2) df 挂载点
        List<String[]> mounts = new ArrayList<>();
        for (String line : lines(sec, "DF")) {
            String[] f = line.trim().split("\\s+");
            if (f.length >= 6 && f[0].startsWith("/dev/")) {
                mounts.add(new String[]{f[0], f[5]});
            }
        }
        // 3) SMART（smartctl -j -a）
        Map<String, JsonNode> smart = new LinkedHashMap<>();
        for (String line : lines(sec, "SMART")) {
            if (!line.startsWith("SM|")) {
                continue;
            }
            int second = line.indexOf('|', 3);
            if (second > 0) {
                String dev = line.substring(3, second).trim();
                String json = line.substring(second + 1).trim();
                try {
                    smart.put(dev, MAPPER.readTree(json));
                } catch (Exception ignored) {
                    // 忽略单块盘损坏 JSON
                }
            }
        }
        // 4) IOReg 累计 IO 两次采样
        Map<String, double[]> ioA = parseIoreg(lines(sec, "IOREG_A"));
        Map<String, double[]> ioB = parseIoreg(lines(sec, "IOREG_B"));
        double dt = 0.5;
        Double ta = doubleOf(firstNonBlank(lines(sec, "TS_A")));
        Double tb = doubleOf(firstNonBlank(lines(sec, "TS_B")));
        if (ta != null && tb != null && tb > ta) {
            dt = tb - ta;
        }

        List<PerfSnapshotVO.Disk> disks = new ArrayList<>();
        int idx = 0;
        for (Map.Entry<String, Map<String, String>> e : infos.entrySet()) {
            String id = e.getKey();
            Map<String, String> m = e.getValue();
            String protocol = m.get("Protocol");
            String virtualFlag = m.getOrDefault("Virtual", "");
            boolean isVirtual = "Yes".equalsIgnoreCase(virtualFlag.trim())
                    || (protocol != null && (protocol.contains("Virtual") || protocol.contains("Disk Image")));
            // 合成 APFS 盘（Virtual: Yes / 无 Protocol）不作为独立物理盘
            if (isVirtual || protocol == null) {
                continue;
            }
            PerfSnapshotVO.Disk d = new PerfSnapshotVO.Disk();
            d.setIndex(idx++);
            d.setDevice(id);
            String media = m.get("Device / Media Name");
            if (media != null && !"Not applicable".equalsIgnoreCase(media.trim())) {
                d.setModel(media.trim());
            }
            String sizeText = m.get("Disk Size");
            if (sizeText != null) {
                Matcher bm = SMART_BYTES.matcher(sizeText);
                if (bm.find()) {
                    try {
                        d.setSizeBytes(Long.parseLong(bm.group(1).replace(",", "")));
                    } catch (NumberFormatException ignored) {
                        // 解析失败保持 null
                    }
                }
            }
            String proto = protocol.trim();
            d.setBusType(proto.contains("Apple Fabric") || proto.contains("PCI-Express") ? "NVMe" : proto);
            String solid = m.get("Solid State");
            if (solid != null) {
                if (solid.toLowerCase(Locale.ROOT).startsWith("yes")) {
                    d.setMediaType("SSD");
                } else if (solid.toLowerCase(Locale.ROOT).startsWith("no")) {
                    d.setMediaType("HDD");
                }
            }
            String smartStatus = m.get("SMART Status");
            if (smartStatus != null && !smartStatus.contains("Not Supported")) {
                d.setHealth(smartStatus.trim());
            }
            String partType = m.get("Partition Type");
            if (partType != null) {
                if (partType.contains("GUID_partition_scheme")) {
                    d.setPartitionStyle("GPT");
                } else if (partType.contains("FDisk_partition_scheme")) {
                    d.setPartitionStyle("MBR");
                } else if (partType.contains("Apple_partition_scheme")) {
                    d.setPartitionStyle("APM");
                }
            }
            // 卷：df 里设备名以 /dev/<id> 开头的挂载点（sN 分区）；其余 APFS 合成卷挂载点归到第一块盘
            List<String> vols = new ArrayList<>();
            for (String[] mt : mounts) {
                String dev = mt[0].substring("/dev/".length());
                if (dev.equals(id) || dev.startsWith(id + "s")) {
                    if (!mt[1].startsWith("/System/Volumes/") && !vols.contains(mt[1])) {
                        vols.add(mt[1]);
                    }
                }
            }
            d.setVolumes(vols);
            // IO：按节点名包含型号匹配，退化取第一项
            if (!ioB.isEmpty()) {
                String hit = null;
                for (String node : ioB.keySet()) {
                    if (media != null && !media.isBlank() && (node.contains(media.trim()) || media.contains(node))) {
                        hit = node;
                        break;
                    }
                }
                if (hit == null) {
                    hit = ioB.keySet().iterator().next();
                }
                double[] b = ioB.get(hit);
                d.setReadTotalBytes((long) b[0]);
                d.setWriteTotalBytes((long) b[1]);
                double[] a = ioA.get(hit);
                if (a != null && dt > 0.01) {
                    d.setReadKbps(round1(Math.max(0.0, b[0] - a[0]) / 1024.0 / dt));
                    d.setWriteKbps(round1(Math.max(0.0, b[1] - a[1]) / 1024.0 / dt));
                }
            }
            JsonNode sm = smart.get(id);
            if (sm != null) {
                applySmart(d, sm);
            }
            disks.add(d);
        }
        // 没有被任何盘认领的挂载点（APFS 合成卷）归到第一块物理盘
        if (!disks.isEmpty()) {
            List<String> firstVols = new ArrayList<>(disks.get(0).getVolumes());
            for (String[] mt : mounts) {
                String dev = mt[0].substring("/dev/".length());
                boolean owned = false;
                for (PerfSnapshotVO.Disk d : disks) {
                    if (dev.equals(d.getDevice()) || dev.startsWith(d.getDevice() + "s")) {
                        owned = true;
                        break;
                    }
                }
                if (!owned && !mt[1].startsWith("/System/Volumes/") && !firstVols.contains(mt[1])) {
                    firstVols.add(mt[1]);
                }
            }
            java.util.Collections.sort(firstVols);
            disks.get(0).setVolumes(firstVols);
        }
        return disks;
    }

    private static String firstNonBlank(List<String> lines) {
        for (String l : lines) {
            if (l != null && !l.isBlank()) {
                return l.trim();
            }
        }
        return null;
    }

    /**
     * 解析 ioreg IOBlockStorageDriver 文本：节点名 → [BytesRead, BytesWrite, OpsRead, OpsWrite]。
     */
    private static Map<String, double[]> parseIoreg(List<String> lines) {
        Map<String, double[]> out = new LinkedHashMap<>();
        String node = null;
        for (String line : lines) {
            String t = line.trim();
            Matcher nm = IOREG_NODE.matcher(t);
            if (nm.find()) {
                node = nm.group(1);
                continue;
            }
            if (node == null) {
                continue;
            }
            int eq = t.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = t.substring(0, eq).replace("\"", "").trim();
            String val = t.substring(eq + 1).replace(",", "").trim();
            double[] arr = out.computeIfAbsent(node, k -> new double[4]);
            Double v = doubleOf(val);
            if (v == null) {
                continue;
            }
            switch (key) {
                case "Bytes (Read)" -> arr[0] = v;
                case "Bytes (Write)" -> arr[1] = v;
                case "Operations (Read)" -> arr[2] = v;
                case "Operations (Write)" -> arr[3] = v;
                default -> {
                }
            }
        }
        return out;
    }

    private static void applySmart(PerfSnapshotVO.Disk d, JsonNode root) {
        String model = text(root, "model_name");
        if (d.getModel() == null && model != null) {
            d.setModel(model);
        }
        String serial = text(root, "serial_number");
        if (d.getSerial() == null && serial != null) {
            d.setSerial(serial);
        }
        String fw = text(root, "firmware_version");
        if (d.getFirmware() == null && fw != null) {
            d.setFirmware(fw);
        }
        JsonNode passed = root.path("smart_status").path("passed");
        if (passed.isBoolean()) {
            d.setHealth(passed.asBoolean() ? "Healthy" : "Unhealthy");
        }
        Double temp = number(root.path("temperature").path("current"));
        if (temp != null) {
            d.setTemperatureC(temp);
        }
        Long cycles = longVal(root.path("power_cycle_count"));
        if (cycles != null) {
            d.setPowerCycles(cycles);
        }
        Long hours = longVal(root.path("power_on_time").path("hours"));
        if (hours != null) {
            d.setPowerOnHours(hours);
        }
        JsonNode log = root.path("nvme_smart_health_information_log");
        if (log.isObject()) {
            Long spare = longVal(log.path("available_spare"));
            if (spare != null) {
                d.setSparePercent(spare.doubleValue());
            }
            Long spareTh = longVal(log.path("available_spare_threshold"));
            if (spareTh != null) {
                d.setSpareThresholdPercent(spareTh.doubleValue());
            }
            Long used = longVal(log.path("percentage_used"));
            if (used != null) {
                d.setWearPercent(used.doubleValue());
            }
            Long unsafe = longVal(log.path("unsafe_shutdowns"));
            if (unsafe != null) {
                d.setUnsafeShutdowns(unsafe);
            }
            Long mediaErr = longVal(log.path("media_errors"));
            if (mediaErr != null) {
                d.setMediaErrors(mediaErr);
            }
            Long errLog = longVal(log.path("num_err_log_entries"));
            if (errLog != null) {
                d.setErrorLogEntries(errLog);
            }
        }
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.get(field);
        return v == null || v.isNull() || v.asText().isBlank() ? null : v.asText().trim();
    }

    private static Double number(JsonNode n) {
        return n != null && n.isNumber() ? n.asDouble() : null;
    }

    private static Long longVal(JsonNode n) {
        return n != null && n.isNumber() ? n.asLong() : null;
    }

    /* ==================== GPU ==================== */

    private static List<PerfSnapshotVO.Gpu> parseGpus(List<String> lines) {
        List<PerfSnapshotVO.Gpu> out = new ArrayList<>();
        PerfSnapshotVO.Gpu cur = null;
        for (String raw : lines) {
            String t = raw.trim();
            int idx = t.indexOf(':');
            if (idx <= 0) {
                continue;
            }
            String k = t.substring(0, idx).trim();
            String v = t.substring(idx + 1).trim();
            if ("Chipset Model".equals(k)) {
                cur = new PerfSnapshotVO.Gpu();
                cur.setName(v);
                out.add(cur);
            } else if (cur == null) {
                continue;
            } else if ("Vendor".equals(k)) {
                String vendor = v;
                if (v.toLowerCase(Locale.ROOT).contains("apple")) {
                    vendor = "Apple";
                } else if (v.toLowerCase(Locale.ROOT).contains("amd") || v.toLowerCase(Locale.ROOT).contains("ati")) {
                    vendor = "AMD";
                } else if (v.toLowerCase(Locale.ROOT).contains("intel")) {
                    vendor = "Intel";
                }
                cur.setVendor(vendor);
            } else if (k.startsWith("VRAM") && cur.getMemoryTotal() == null) {
                String norm = v.replace("GB", "G").replace("MB", "M").replace(" ", "");
                long b = sizeTextBytes(norm);
                if (b > 0) {
                    cur.setMemoryTotal(b);
                }
            } else if ("Metal Support".equals(k)) {
                cur.setDirectXVersion(null);
            }
        }
        return out;
    }

    /* ==================== 电池 ==================== */

    private static List<PerfSnapshotVO.Battery> parseBatteries(Map<String, List<String>> sec) {
        List<PerfSnapshotVO.Battery> out = new ArrayList<>();
        // pmset -g batt：-InternalBattery-0 (id=...) 80%; discharging; 4:12 remaining present: true
        for (String line : lines(sec, "BATT")) {
            if (!line.contains("Battery") || line.trim().startsWith("Now drawing")) {
                continue;
            }
            PerfSnapshotVO.Battery b = new PerfSnapshotVO.Battery();
            b.setName("InternalBattery");
            String[] parts = line.split(";");
            String p0 = parts[0].trim();
            Matcher pm = BATTERY_PERCENTAGE.matcher(p0);
            if (pm.find()) {
                b.setPercentage(doubleOf(pm.group(1)));
            }
            if (parts.length > 1) {
                String st = parts[1].trim().toLowerCase(Locale.ROOT);
                if (st.contains("discharging")) {
                    b.setState("discharging");
                } else if (st.contains("charging")) {
                    b.setState("charging");
                } else if (st.contains("charged")) {
                    b.setState("full");
                } else {
                    b.setState("idle");
                }
            }
            if (parts.length > 2) {
                Matcher tm = BATTERY_REMAINING.matcher(parts[2]);
                if (tm.find()) {
                    long secs = Long.parseLong(tm.group(1)) * 3600 + Long.parseLong(tm.group(2)) * 60;
                    if ("discharging".equals(b.getState())) {
                        b.setTimeToEmptySec(secs);
                    } else if ("charging".equals(b.getState())) {
                        b.setTimeToFullSec(secs);
                    }
                }
            }
            out.add(b);
            break;
        }
        // ioreg AppleSmartBattery：更精确的容量/温度/循环次数
        Map<String, String> io = new LinkedHashMap<>();
        for (String line : lines(sec, "SMARTBATT")) {
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String k = line.substring(0, eq).replace("\"", "").trim();
            String v = line.substring(eq + 1).trim().replace("\"", "");
            io.putIfAbsent(k, v);
        }
        if (!io.isEmpty()) {
            PerfSnapshotVO.Battery b = out.isEmpty() ? null : out.get(0);
            if (b == null && (io.containsKey("CurrentCapacity") || io.containsKey("MaxCapacity"))) {
                b = new PerfSnapshotVO.Battery();
                b.setName(io.getOrDefault("DeviceName", "InternalBattery"));
                out.add(b);
            }
            if (b != null) {
                Double maxCap = doubleOf(io.get("MaxCapacity"));
                Double curCap = doubleOf(io.get("CurrentCapacity"));
                if (maxCap == null) {
                    maxCap = doubleOf(io.get("AppleRawMaxCapacity"));
                }
                if (curCap == null) {
                    curCap = doubleOf(io.get("AppleRawCurrentCapacity"));
                }
                if (maxCap != null && maxCap > 0) {
                    b.setFullChargeMah(maxCap);
                    if (curCap != null && b.getPercentage() == null) {
                        b.setPercentage(round1(curCap / maxCap * 100.0));
                    }
                }
                Double design = doubleOf(io.get("DesignCapacity"));
                if (design != null) {
                    b.setDesignMah(design);
                }
                Double cycles = doubleOf(io.get("CycleCount"));
                if (cycles != null) {
                    b.setCycleCount(cycles.intValue());
                }
                Double temp = doubleOf(io.get("Temperature"));
                if (temp != null) {
                    // 常见口径 0.01 °C（3030 → 30.3 °C），部分机型为 0.01 K；先按摄氏解释，超出合理区间再按开尔文换算
                    double centiC = temp / 100.0;
                    double c = (centiC >= 0 && centiC <= 100) ? centiC : (temp / 100.0 - 273.15);
                    if (c > -20 && c < 100) {
                        b.setTemperatureC(round1(c));
                    }
                }
                Double volt = doubleOf(io.get("Voltage"));
                if (volt != null && volt > 0) {
                    b.setVoltageV(Math.round(volt / 1000.0 * 1000.0) / 1000.0);
                }
                String charging = io.get("IsCharging");
                String external = io.get("ExternalConnected");
                if (out.indexOf(b) == 0) {
                    if ("Yes".equalsIgnoreCase(charging) || "true".equalsIgnoreCase(charging)) {
                        b.setState("charging");
                    } else if ("No".equalsIgnoreCase(external) || "false".equalsIgnoreCase(external)) {
                        if (b.getPercentage() == null || b.getPercentage() < 100.0) {
                            b.setState("discharging");
                        }
                    } else if (b.getPercentage() != null && b.getPercentage() >= 100.0) {
                        b.setState("full");
                    }
                    Double remain = doubleOf(io.get("TimeRemaining"));
                    if (remain != null && remain > 0 && remain < 65535) {
                        if ("discharging".equals(b.getState())) {
                            b.setTimeToEmptySec(remain.longValue() * 60);
                        } else if ("charging".equals(b.getState())) {
                            b.setTimeToFullSec(remain.longValue() * 60);
                        }
                    }
                }
                String serial = io.get("BatterySerialNumber");
                if (serial != null && b.getSerial() == null) {
                    b.setSerial(serial);
                }
                String maker = io.get("Manufacturer");
                if (maker != null && b.getManufacturer() == null) {
                    b.setManufacturer(maker);
                }
            }
        }
        return out;
    }

    /* ==================== 网卡 ==================== */

    private static Map<String, long[]> parseNetstat(List<String> lines) {
        Map<String, long[]> out = new LinkedHashMap<>();
        for (String line : lines) {
            String[] f = line.trim().split("\\s+");
            if (f.length < 10 || "Name".equalsIgnoreCase(f[0]) || f[0].startsWith("Proto")) {
                continue;
            }
            String name = f[0];
            String ib = f[f.length - 5].replace("-", "");
            String ob = f[f.length - 2].replace("-", "");
            try {
                long i = Long.parseLong(ib);
                long o = Long.parseLong(ob);
                long[] cur = out.get(name);
                if (cur == null) {
                    out.put(name, new long[]{i, o});
                } else {
                    cur[0] = Math.max(cur[0], i);
                    cur[1] = Math.max(cur[1], o);
                }
            } catch (NumberFormatException ignored) {
                // 非数据行忽略
            }
        }
        return out;
    }

    private static List<PerfSnapshotVO.Net> parseNets(Map<String, List<String>> sec) {
        Map<String, long[]> a = parseNetstat(lines(sec, "NET_A"));
        Map<String, long[]> b = parseNetstat(lines(sec, "NET_B"));
        Double ta = doubleOf(firstNonBlank(lines(sec, "TS_A")));
        Double tb = doubleOf(firstNonBlank(lines(sec, "TS_B")));
        double dt = (ta != null && tb != null && tb > ta) ? tb - ta : 0.5;
        List<PerfSnapshotVO.Net> out = new ArrayList<>();
        for (Map.Entry<String, long[]> e : b.entrySet()) {
            long[] pa = a.get(e.getKey());
            if (pa == null) {
                continue;
            }
            PerfSnapshotVO.Net n = new PerfSnapshotVO.Net();
            n.setName(e.getKey());
            n.setRxKbps(round2(Math.max(0L, e.getValue()[0] - pa[0]) * 8.0 / 1000.0 / dt));
            n.setTxKbps(round2(Math.max(0L, e.getValue()[1] - pa[1]) * 8.0 / 1000.0 / dt));
            out.add(n);
        }
        return out;
    }
}
