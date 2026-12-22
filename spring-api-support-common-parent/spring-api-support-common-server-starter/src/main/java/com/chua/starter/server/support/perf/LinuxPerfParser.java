package com.chua.starter.server.support.perf;

import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Linux 性能探针输出解析器。
 *
 * <p>输入是 {@link LinuxPerfScript} 产出的分区文本（{@code @@SECTION} 标记 + 原始行），
 * 输出 {@link PerfSnapshotVO}。纯函数、无 IO，便于用样例文本做单测；本机 Linux 与远程
 * SSH / Agent Linux 共用同一份解析逻辑。</p>
 *
 * <p>口径：所有取不到的字段保持 {@code null}，绝不填 0 冒充；速率类指标全部由前后两次采样求增量。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public final class LinuxPerfParser {

    /**
     * JSON 解析器（解析 smartctl -j 输出）
     */
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 内存值单位（KB → 字节）
     */
    private static final long KB = 1024L;

    /**
     * MiB → 字节
     */
    private static final long MIB = 1024L * 1024L;

    /**
     * lspci 行尾的 [vendor:device] 标识
     */
    private static final Pattern PCI_ID = Pattern.compile("\\[([0-9a-fA-F]{4}):([0-9a-fA-F]{4})\\]\\s*(\\(rev[^)]*\\))?\\s*$");

    /**
     * 取数字的正则（用于解析 ATA SMART raw.string）
     */
    private static final Pattern FIRST_INT = Pattern.compile("\\d+");
    private static final Pattern SIZE_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*([KMG]?)B?");

    private LinuxPerfParser() {
    }

    /**
     * 解析一份探针输出。
     *
     * @param dump   探针 stdout 文本
     * @param source 数据来源标识（local-linux / remote-linux）
     * @return 性能快照；输入为空时返回只带来源与时间的空快照
     */
    public static PerfSnapshotVO parse(String dump, String source) {
        PerfSnapshotVO snap = new PerfSnapshotVO();
        snap.setSource(source);
        snap.setCollectedAt(LocalDateTime.now().withNano(0).toString());
        if (dump == null || dump.isBlank()) {
            return snap;
        }
        Map<String, List<String>> sections = splitSections(dump);
        double dt = deltaSeconds(sections);

        PerfSnapshotVO.Cpu cpu = parseCpu(sections, dt);
        if (cpu != null) {
            snap.setCpu(cpu);
        }
        PerfSnapshotVO.Memory memory = parseMemory(sections);
        if (memory != null) {
            snap.setMemory(memory);
        }
        snap.setDisks(parseDisks(sections, dt));
        snap.setGpus(parseGpus(sections));
        snap.setBatteries(parseBatteries(sections));
        snap.setNets(parseNets(sections, dt));
        return snap;
    }

    /* ==================== 分区切分与基础解析 ==================== */

    /**
     * 按 {@code @@SECTION} 行切分为有序分区表。
     *
     * @param dump 探针输出
     * @return 分区名 → 行列表
     */
    static Map<String, List<String>> splitSections(String dump) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        List<String> current = null;
        for (String raw : dump.split("\r?\n", -1)) {
            String line = raw.replace("\uFEFF", "");
            String trimmed = line.trim();
            if (trimmed.startsWith("@@")) {
                String name = trimmed.substring(2).trim();
                current = new ArrayList<>();
                map.put(name, current);
            } else if (current != null) {
                current.add(line);
            }
        }
        return map;
    }

    /**
     * 两次采样的时间间隔（秒）：优先取 TS_A/TS_B 纳秒时间戳，否则按脚本的 sleep 时长兜底。
     *
     * @param sections 分区
     * @return 间隔秒数（> 0）
     */
    private static double deltaSeconds(Map<String, List<String>> sections) {
        try {
            Long a = lng(firstLine(sections, "TS_A"));
            Long b = lng(firstLine(sections, "TS_B"));
            if (a != null && b != null && b > a) {
                double sec = (b - a) / 1_000_000_000D;
                if (sec > 0.05 && sec < 30) {
                    return sec;
                }
            }
        } catch (Exception ignored) {
            // 时间戳不可用时走兜底
        }
        return LinuxPerfScript.SAMPLE_SECONDS;
    }

    private static String firstLine(Map<String, List<String>> sections, String name) {
        List<String> lines = sections.get(name);
        if (lines == null || lines.isEmpty()) {
            return null;
        }
        for (String l : lines) {
            if (l != null && !l.isBlank()) {
                return l.trim();
            }
        }
        return null;
    }

    private static List<String> lines(Map<String, List<String>> sections, String name) {
        List<String> list = sections.get(name);
        return list == null ? Collections.emptyList() : list;
    }

    private static Double num(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim();
        if (t.isEmpty() || "N/A".equalsIgnoreCase(t) || "[N/A]".equalsIgnoreCase(t) || "-".equals(t)) {
            return null;
        }
        try {
            double v = Double.parseDouble(t);
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long lng(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim();
        if (t.isEmpty() || "N/A".equalsIgnoreCase(t) || "[N/A]".equalsIgnoreCase(t)) {
            return null;
        }
        try {
            return (long) Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /**
     * 拆 "a|b|c" 并保留空字段。
     *
     * @param line  原始行
     * @param parts 期望字段数
     * @return 字段数组；不足时补空串
     */
    private static String[] pipe(String line, int parts) {
        String[] arr = line.split("\\|", -1);
        if (arr.length >= parts) {
            return arr;
        }
        String[] out = new String[parts];
        System.arraycopy(arr, 0, out, 0, arr.length);
        for (int i = arr.length; i < parts; i++) {
            out[i] = "";
        }
        return out;
    }

    /**
     * 把 "16K" / "1024K" / "4M" 换算为 KB。
     *
     * @param text 文本
     * @return KB；无法解析返回 null
     */
    static Long sizeKb(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim().toUpperCase(Locale.ROOT);
        if (t.isEmpty()) {
            return null;
        }
        Matcher m = SIZE_PATTERN.matcher(t);
        if (!m.find()) {
            return null;
        }
        double v = Double.parseDouble(m.group(1));
        String unit = m.group(2);
        if ("M".equals(unit)) {
            v *= 1024;
        } else if ("G".equals(unit)) {
            v *= 1024 * 1024;
        }
        return Math.round(v);
    }

    /* ==================== CPU ==================== */

    /**
     * 解析 /proc/stat 的 cpu 行：核名 → 前 8 个累计 tick（user nice system idle iowait irq softirq steal）。
     *
     * @param lines 分区行
     * @return 核名 → ticks
     */
    static Map<String, long[]> parseStat(List<String> lines) {
        Map<String, long[]> out = new LinkedHashMap<>();
        if (lines == null) {
            return out;
        }
        for (String line : lines) {
            if (line == null || !line.startsWith("cpu")) {
                continue;
            }
            String[] f = line.trim().split("\\s+");
            if (f.length < 5) {
                continue;
            }
            long[] ticks = new long[8];
            for (int i = 0; i < 8; i++) {
                int idx = i + 1;
                if (idx < f.length) {
                    try {
                        ticks[i] = Long.parseLong(f[idx]);
                    } catch (NumberFormatException ignored) {
                        ticks[i] = 0L;
                    }
                }
            }
            out.put(f[0], ticks);
        }
        return out;
    }

    /**
     * 计算一次 CPU 区间的 [占用率, 内核时间占比]。
     *
     * @param a 前一次 ticks
     * @param b 后一次 ticks
     * @return [usagePercent, kernelPercent]；无有效增量返回 null
     */
    private static double[] cpuDelta(long[] a, long[] b) {
        if (a == null || b == null) {
            return null;
        }
        long total = 0;
        long idle = 0;
        long kernel = 0;
        for (int i = 0; i < 8; i++) {
            long d = Math.max(0L, b[i] - a[i]);
            total += d;
            if (i == 3 || i == 4) {
                idle += d; // idle + iowait
            }
            if (i == 2 || i == 5 || i == 6) {
                kernel += d; // system + irq + softirq
            }
        }
        if (total <= 0) {
            return null;
        }
        double usage = Math.max(0, Math.min(100, (total - idle) * 100.0 / total));
        double kern = Math.max(0, Math.min(100, kernel * 100.0 / total));
        return new double[]{round1(usage), round1(kern)};
    }

    private static PerfSnapshotVO.Cpu parseCpu(Map<String, List<String>> sections, double dt) {
        List<String> cpuinfo = lines(sections, "CPUINFO");
        Map<String, String> info = parseCpuInfo(cpuinfo);
        Map<String, long[]> statA = parseStat(lines(sections, "A_STAT"));
        Map<String, long[]> statB = parseStat(lines(sections, "B_STAT"));
        boolean hasCpuInfo = !info.isEmpty();
        boolean hasStat = !statA.isEmpty() || !statB.isEmpty();
        if (!hasCpuInfo && !hasStat) {
            return null;
        }
        PerfSnapshotVO.Cpu cpu = new PerfSnapshotVO.Cpu();
        // ---- 静态规格 ----
        if (!info.isEmpty()) {
            cpu.setVendor(info.get("vendor_id"));
            cpu.setFamily(hexOf(info.get("cpu family")));
            cpu.setModel(hexOf(info.get("model")));
            cpu.setStepping(trimToNull(info.get("stepping")));
            cpu.setMicrocode(hexOf(info.get("microcode")));
            cpu.setVirtualization(hasFlag(info.get("flags"), "vmx") || hasFlag(info.get("flags"), "svm"));
            String flags = info.get("flags");
            if (flags != null && !flags.isBlank()) {
                List<String> set = new ArrayList<>();
                for (String f : flags.trim().split("\\s+")) {
                    if (!f.isEmpty() && !set.contains(f)) {
                        set.add(f);
                    }
                }
                cpu.setInstructionSets(set);
            }
            Long cacheKb = sizeKb(info.get("cache size"));
            if (cacheKb != null && cacheKb > 0) {
                cpu.setL3Kb(cacheKb);
            }
        }
        // 逻辑核数量：cpuinfo 的 processor 行数或 stat 的 cpuN 行数
        int logicalFromInfo = (int) cpuinfo.stream().filter(l -> l.startsWith("processor")).count();
        int logicalFromStat = (int) statB.keySet().stream().filter(k -> k.matches("cpu\\d+")).count();
        int logicalFromA = (int) statA.keySet().stream().filter(k -> k.matches("cpu\\d+")).count();
        int logical = logicalFromInfo > 0 ? logicalFromInfo : (logicalFromStat > 0 ? logicalFromStat : logicalFromA);
        if (logical > 0) {
            cpu.setLogicalCores(logical);
        }
        Integer sockets = distinctCount(cpuinfo, "physical id");
        if (sockets != null) {
            cpu.setSockets(sockets);
        }
        Integer physCores = physicalCoreCount(cpuinfo);
        if (physCores != null) {
            cpu.setPhysicalCores(physCores);
        } else if (!info.isEmpty() && info.get("cpu cores") != null) {
            Long perSocket = lng(info.get("cpu cores"));
            if (perSocket != null && perSocket > 0) {
                cpu.setPhysicalCores((int) (perSocket * (sockets == null ? 1 : sockets)));
            }
        }
        // ---- 缓存（sysfs 更准）----
        Map<Integer, Long> cacheSum = new LinkedHashMap<>();
        for (String line : lines(sections, "CACHE")) {
            String[] p = pipe(line, 5);
            if (!"C".equals(p[0])) {
                continue;
            }
            Long level = lng(p[2]);
            Long kb = sizeKb(p[4]);
            if (level != null && kb != null && kb > 0) {
                cacheSum.merge(level.intValue(), kb, Long::sum);
            }
        }
        if (cacheSum.containsKey(1)) {
            cpu.setL1Kb(cacheSum.get(1));
        }
        if (cacheSum.containsKey(2)) {
            cpu.setL2Kb(cacheSum.get(2));
        }
        if (cacheSum.containsKey(3)) {
            cpu.setL3Kb(cacheSum.get(3));
        }
        // ---- 频率 ----
        Double baseMhz = null;
        Double maxMhz = null;
        List<Double> curKhz = new ArrayList<>();
        for (String line : lines(sections, "CPUFREQ_STATIC")) {
            String[] p = pipe(line, 5);
            if (!"S".equals(p[0])) {
                continue;
            }
            Double base = num(p[2]);
            Double max = num(p[3]);
            if (base != null && base > 0 && baseMhz == null) {
                baseMhz = base / 1000.0;
            }
            if (max != null && max > 0 && (maxMhz == null || max > maxMhz * 1000)) {
                maxMhz = max / 1000.0;
            }
        }
        for (String line : lines(sections, "B_CPUFREQ")) {
            String[] p = pipe(line, 3);
            if (!"F".equals(p[0])) {
                continue;
            }
            Double khz = num(p[2]);
            if (khz != null && khz > 0) {
                curKhz.add(khz);
            }
        }
        if (curKhz.isEmpty()) {
            for (String line : lines(sections, "A_CPUFREQ")) {
                String[] p = pipe(line, 3);
                if ("F".equals(p[0])) {
                    Double khz = num(p[2]);
                    if (khz != null && khz > 0) {
                        curKhz.add(khz);
                    }
                }
            }
        }
        if (!curKhz.isEmpty()) {
            double avg = curKhz.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            if (avg > 0) {
                cpu.setCurrentMhz(round1(avg / 1000.0));
                cpu.setAvgFreqMhz(round1(avg / 1000.0));
            }
        }
        Double mhzAvg = averageCpuMhz(cpuinfo);
        if (cpu.getCurrentMhz() == null && mhzAvg != null) {
            cpu.setCurrentMhz(round1(mhzAvg));
        }
        if (baseMhz == null) {
            baseMhz = maxMhz != null ? maxMhz : mhzAvg;
        }
        if (baseMhz != null && baseMhz > 0) {
            cpu.setBaseMhz(round1(baseMhz));
        }
        if (maxMhz != null && maxMhz > 0) {
            cpu.setMaxFreqMhz(round1(maxMhz));
        }
        // ---- 使用率 / 内核时间 ----
        double[] total = cpuDelta(statA.get("cpu"), statB.get("cpu"));
        if (total != null) {
            cpu.setKernelPercent(total[1]);
        }
        List<Double> coreUsage = new ArrayList<>();
        List<Double> coreKernel = new ArrayList<>();
        int coreCount = Math.max(logicalFromStat, 0);
        for (int i = 0; i < coreCount; i++) {
            String key = "cpu" + i;
            double[] d = cpuDelta(statA.get(key), statB.get(key));
            if (d == null) {
                d = cpuDelta(new long[8], statB.get(key));
            }
            if (d != null) {
                coreUsage.add(d[0]);
                coreKernel.add(d[1]);
            }
        }
        if (!coreUsage.isEmpty()) {
            cpu.setCoreUsage(coreUsage);
            cpu.setCoreKernel(coreKernel);
        }
        // ---- 温度 / 电压 / 功耗（hwmon / thermal / RAPL）----
        applyCpuSensors(sections, cpu);
        applyCpuPower(sections, cpu, dt);
        return cpu;
    }

    private static Map<String, String> parseCpuInfo(List<String> lines) {
        Map<String, String> map = new LinkedHashMap<>();
        if (lines == null) {
            return map;
        }
        boolean seenCpu = false;
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty()) {
                if (seenCpu) {
                    break; // 只看第一颗处理器的块（型号/步进公共信息即可）
                }
                continue;
            }
            int colon = t.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = t.substring(0, colon).trim();
            String val = t.substring(colon + 1).trim();
            if ("processor".equals(key)) {
                if (map.containsKey("processor")) {
                    break;
                }
                seenCpu = true;
            }
            map.putIfAbsent(key, val);
        }
        return map;
    }

    private static boolean hasFlag(String flags, String flag) {
        if (flags == null) {
            return false;
        }
        for (String f : flags.trim().split("\\s+")) {
            if (flag.equalsIgnoreCase(f)) {
                return true;
            }
        }
        return false;
    }

    private static String hexOf(String raw) {
        String t = trimToNull(raw);
        if (t == null) {
            return null;
        }
        if (t.startsWith("0x") || t.startsWith("0X")) {
            try {
                return String.format("0x%X", Long.parseLong(t.substring(2), 16));
            } catch (NumberFormatException e) {
                return t;
            }
        }
        try {
            return String.format("0x%X", (long) Double.parseDouble(t));
        } catch (NumberFormatException e) {
            return t;
        }
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static Integer distinctCount(List<String> lines, String key) {
        Set<String> set = new LinkedHashSet<>();
        String prefix = key + "\t";
        String prefix2 = key + " ";
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith(prefix) || line.startsWith(prefix2)) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    String v = line.substring(colon + 1).trim();
                    if (!v.isEmpty()) {
                        set.add(v);
                    }
                }
            }
        }
        return set.isEmpty() ? null : set.size();
    }

    private static Integer physicalCoreCount(List<String> lines) {
        Set<String> set = new LinkedHashSet<>();
        int maxCore = -1;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith("core id")) {
                int colon = line.indexOf(':');
                Long id = colon > 0 ? lng(line.substring(colon + 1)) : null;
                if (id != null) {
                    maxCore = Math.max(maxCore, id.intValue());
                    set.add(String.valueOf(id));
                }
            }
        }
        if (set.isEmpty()) {
            return null;
        }
        // core id 在每个物理封装内从 0 递增：总核数 = (最大 core id + 1) × 封装数
        Integer sockets = distinctCount(lines, "physical id");
        if (sockets != null && sockets > 1) {
            return (maxCore + 1) * sockets;
        }
        return set.size();
    }

    private static Double averageCpuMhz(List<String> lines) {
        double sum = 0;
        int n = 0;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith("cpu MHz")) {
                int colon = line.indexOf(':');
                Double v = colon > 0 ? num(line.substring(colon + 1)) : null;
                if (v != null && v > 0) {
                    sum += v;
                    n++;
                }
            }
        }
        return n > 0 ? sum / n : null;
    }

    /**
     * hwmon 条目（仅保留解析所需字段）。
     */
    private record HwTemp(String hwmon, String name, String label, Double inputC, Double maxC, Double critC) {
    }

    private record HwIn(String hwmon, String name, String label, Double millivolt) {
    }

    private record HwPower(String hwmon, String name, double microwatt) {
    }

    private static Map<String, String> hwmonNames(Map<String, List<String>> sections) {
        Map<String, String> names = new LinkedHashMap<>();
        for (String line : lines(sections, "HWMON")) {
            String[] p = pipe(line, 3);
            if ("H".equals(p[0])) {
                names.put(p[1], p[2]);
            }
        }
        return names;
    }

    private static List<HwTemp> hwTemps(Map<String, List<String>> sections, Map<String, String> names) {
        List<HwTemp> out = new ArrayList<>();
        for (String line : lines(sections, "HWMON")) {
            String[] p = pipe(line, 7);
            if (!"HT".equals(p[0])) {
                continue;
            }
            Double input = num(p[3]);
            Double c = input != null ? input / 1000.0 : null;
            Double max = num(p[5]);
            Double crit = num(p[6]);
            out.add(new HwTemp(p[1], names.getOrDefault(p[1], ""), p[4],
                    c, max != null ? max / 1000.0 : null, crit != null ? crit / 1000.0 : null));
        }
        return out;
    }

    private static void applyCpuSensors(Map<String, List<String>> sections, PerfSnapshotVO.Cpu cpu) {
        Map<String, String> names = hwmonNames(sections);
        List<HwTemp> temps = hwTemps(sections, names);
        // 1) coretemp（Intel）
        String cpuHw = null;
        for (Map.Entry<String, String> e : names.entrySet()) {
            String n = e.getValue().toLowerCase(Locale.ROOT);
            if (n.equals("coretemp") || n.equals("k10temp") || n.equals("zenpower") || n.equals("cpu_thermal")
                    || n.equals("cpu-thermal") || n.equals("soc_thermal") || n.equals("soc-thermal")) {
                cpuHw = e.getKey();
                break;
            }
        }
        if (cpuHw != null) {
            Double packageTemp = null;
            Double tctl = null;
            Double tdie = null;
            List<Double> cores = new ArrayList<>();
            Double limit = null;
            for (HwTemp t : temps) {
                if (!cpuHw.equals(t.hwmon())) {
                    continue;
                }
                String label = t.label() == null ? "" : t.label();
                String low = label.toLowerCase(Locale.ROOT);
                String hwName = t.name().toLowerCase(Locale.ROOT);
                if (hwName.equals("k10temp") || hwName.equals("zenpower")) {
                    if (low.startsWith("tctl")) {
                        tctl = t.inputC();
                    } else if (low.startsWith("tdie")) {
                        tdie = t.inputC();
                    } else if (low.startsWith("tccd")) {
                        if (t.inputC() != null) {
                            cores.add(round1(t.inputC()));
                        }
                    }
                } else if (low.startsWith("package") || low.startsWith("physical id")) {
                    if (t.inputC() != null) {
                        packageTemp = t.inputC();
                    }
                } else if (low.startsWith("core")) {
                    if (t.inputC() != null) {
                        cores.add(round1(t.inputC()));
                    }
                } else if (packageTemp == null && t.inputC() != null && label.isEmpty()) {
                    packageTemp = t.inputC();
                }
                if (t.critC() != null && t.critC() > 0 && (limit == null || t.critC() < limit)) {
                    limit = t.critC();
                }
            }
            Double main = packageTemp != null ? packageTemp : (tctl != null ? tctl : tdie);
            if (main != null) {
                cpu.setTemperatureC(round1(main));
            }
            if (!cores.isEmpty()) {
                cpu.setCoreTempsC(cores);
            }
            if (limit != null) {
                cpu.setTemperatureLimitC(round1(limit));
            }
            // 核心电压：coretemp 的 in0_input（mV）
            for (String line : lines(sections, "HWMON")) {
                String[] p = pipe(line, 5);
                if ("HI".equals(p[0]) && cpuHw.equals(p[1])) {
                    Double mv = num(p[3]);
                    if (mv != null && mv > 100) {
                        cpu.setCoreVoltageV(round2(mv / 1000.0));
                        break;
                    }
                }
            }
        }
        // 2) thermal_zone 兜底
        if (cpu.getTemperatureC() == null) {
            Double best = null;
            int bestRank = 99;
            for (String line : lines(sections, "THERMAL")) {
                String[] p = pipe(line, 4);
                if (!"Z".equals(p[0])) {
                    continue;
                }
                String type = p[2].toLowerCase(Locale.ROOT);
                Double raw = num(p[3]);
                if (raw == null) {
                    continue;
                }
                int rank = 99;
                if (type.contains("x86_pkg_temp") || type.contains("pkg_temp") || type.contains("package")) {
                    rank = 1;
                } else if (type.contains("cpu") || type.contains("soc")) {
                    rank = 2;
                } else if (type.contains("acpitz")) {
                    rank = 3;
                } else if (type.contains("coretemp") || type.contains("k10temp")) {
                    rank = 1;
                }
                if (rank < bestRank) {
                    bestRank = rank;
                    best = raw / 1000.0;
                }
            }
            if (best != null && bestRank < 99) {
                cpu.setTemperatureC(round1(best));
            }
        }
        // 3) 功耗兜底：CPU hwmon 的 power*_input / power*_average（µW）
        if (cpu.getPowerW() == null && cpuHw != null) {
            for (String line : lines(sections, "HWMON")) {
                String[] p = pipe(line, 4);
                if ("HP".equals(p[0]) && cpuHw.equals(p[1])) {
                    Double uw = num(p[3]);
                    if (uw != null && uw > 0) {
                        cpu.setPowerW(round1(uw / 1_000_000.0));
                        break;
                    }
                }
            }
        }
    }

    private static void applyCpuPower(Map<String, List<String>> sections, PerfSnapshotVO.Cpu cpu, double dt) {
        // RAPL 能耗差 → 封装功耗
        Map<String, Double> a = new LinkedHashMap<>();
        Map<String, Double> b = new LinkedHashMap<>();
        for (String line : lines(sections, "A_RAPL")) {
            String[] p = pipe(line, 3);
            if ("E".equals(p[0])) {
                Double v = num(p[2]);
                if (v != null) {
                    a.put(p[1], v);
                }
            }
        }
        for (String line : lines(sections, "B_RAPL")) {
            String[] p = pipe(line, 3);
            if ("E".equals(p[0])) {
                Double v = num(p[2]);
                if (v != null) {
                    b.put(p[1], v);
                }
            }
        }
        for (Map.Entry<String, Double> e : b.entrySet()) {
            Double prev = a.get(e.getKey());
            if (prev == null) {
                continue;
            }
            double delta = e.getValue() - prev;
            if (delta < 0) {
                continue; // 计数器回绕 / 重置
            }
            String key = e.getKey().toLowerCase(Locale.ROOT);
            if (key.contains("package") || key.contains("psys")) {
                if (cpu.getPowerW() == null) {
                    cpu.setPowerW(round1(delta / 1_000_000.0 / dt));
                }
                break;
            }
        }
        // powercap 约束（PL1 / PL2 与时间窗口）
        for (String line : lines(sections, "POWERCAP")) {
            String[] p = pipe(line, 6);
            if (!"PC".equals(p[0])) {
                continue;
            }
            Long idx = lng(p[2]);
            Double uw = num(p[4]);
            Long windowUs = lng(p[5]);
            if (uw != null && uw > 0) {
                double w = round1(uw / 1_000_000.0);
                if (idx != null && idx == 0 && cpu.getPl1W() == null) {
                    cpu.setPl1W(w);
                    if (windowUs != null && windowUs > 0) {
                        cpu.setPl1TimeWindowMs(windowUs / 1000);
                    }
                } else if (idx != null && idx == 1 && cpu.getPl2W() == null) {
                    cpu.setPl2W(w);
                    if (windowUs != null && windowUs > 0) {
                        cpu.setPl2TimeWindowMs(windowUs / 1000);
                    }
                }
            }
        }
    }

    /* ==================== 内存 ==================== */

    private static Map<String, Long> parseMeminfo(List<String> lines) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (String line : lines) {
            if (line == null) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = line.substring(0, colon).trim();
            String rest = line.substring(colon + 1).trim();
            String[] parts = rest.split("\\s+");
            if (parts.length == 0) {
                continue;
            }
            try {
                long v = Long.parseLong(parts[0]);
                // /proc/meminfo 除 HugePages 等少数项外单位都是 kB，这里只取 kB 项
                map.put(key, v);
            } catch (NumberFormatException ignored) {
                // 非数值项跳过
            }
        }
        return map;
    }

    private static Long kb(Long rawKb) {
        return rawKb == null ? null : rawKb * KB;
    }

    private static PerfSnapshotVO.Memory parseMemory(Map<String, List<String>> sections) {
        Map<String, Long> m = parseMeminfo(lines(sections, "MEMINFO"));
        if (m.isEmpty()) {
            return null;
        }
        PerfSnapshotVO.Memory mem = new PerfSnapshotVO.Memory();
        Long total = m.get("MemTotal");
        Long free = m.get("MemFree");
        Long buffers = m.getOrDefault("Buffers", 0L);
        Long cached = m.getOrDefault("Cached", 0L);
        Long sReclaim = m.getOrDefault("SReclaimable", 0L);
        Long slab = m.get("Slab");
        Long avail = m.get("MemAvailable");
        if (avail == null && total != null && free != null) {
            avail = free + buffers + cached + sReclaim;
        }
        mem.setTotalBytes(kb(total));
        mem.setVisibleBytes(kb(total));
        mem.setFreeBytes(kb(free));
        mem.setAvailableBytes(kb(avail));
        if (cached != null) {
            mem.setCacheBytes(kb(cached + sReclaim));
        }
        if (avail != null && free != null) {
            mem.setStandbyBytes(kb(Math.max(0L, avail - free)));
        }
        Long dirty = m.get("Dirty");
        Long writeback = m.get("Writeback");
        if (dirty != null || writeback != null) {
            mem.setModifiedBytes(kb((dirty == null ? 0L : dirty) + (writeback == null ? 0L : writeback)));
        }
        mem.setCommittedBytes(kb(m.get("Committed_AS")));
        mem.setCommitLimitBytes(kb(m.get("CommitLimit")));
        mem.setPoolPagedBytes(kb(slab));
        mem.setPoolNonpagedBytes(kb(m.get("SUnreclaim")));
        mem.setCompressedBytes(kb(m.get("Zswap")));
        return mem;
    }

    /* ==================== 磁盘 ==================== */

    /**
     * 解析 /proc/diskstats：设备名 → 累计计数数组。
     *
     * <p>数组下标对应 /proc/diskstats 第 4 列起：0 reads_completed、1 reads_merged、2 sectors_read、
     * 3 time_reading_ms、4 writes_completed、5 writes_merged、6 sectors_written、7 time_writing_ms、
     * 8 in_flight、9 time_io_ms、10 weighted_time_io_ms。</p>
     *
     * @param lines 分区行
     * @return 设备名 → 计数
     */
    static Map<String, long[]> parseDiskstats(List<String> lines) {
        Map<String, long[]> out = new LinkedHashMap<>();
        if (lines == null) {
            return out;
        }
        for (String line : lines) {
            if (line == null || line.isBlank()) {
                continue;
            }
            String[] f = line.trim().split("\\s+");
            if (f.length < 14) {
                continue;
            }
            long[] arr = new long[11];
            try {
                for (int i = 0; i < 11; i++) {
                    arr[i] = Long.parseLong(f[i + 3]);
                }
            } catch (NumberFormatException ignored) {
                continue;
            }
            out.put(f[2], arr);
        }
        return out;
    }

    private static List<PerfSnapshotVO.Disk> parseDisks(Map<String, List<String>> sections, double dt) {
        Map<String, long[]> dsA = parseDiskstats(lines(sections, "A_DISKSTATS"));
        Map<String, long[]> dsB = parseDiskstats(lines(sections, "B_DISKSTATS"));
        Map<String, String> partParent = new LinkedHashMap<>();
        for (String line : lines(sections, "PARTS")) {
            String[] p = pipe(line, 4);
            if ("P".equals(p[0])) {
                partParent.put(p[1], p[2]);
            }
        }
        // 挂载点：源设备 → 挂载点列表
        Map<String, List<String>> mountsByDev = new LinkedHashMap<>();
        for (String line : lines(sections, "MOUNTS")) {
            String[] f = line.trim().split("\\s+");
            if (f.length < 2 || !f[0].startsWith("/dev/")) {
                continue;
            }
            String dev = f[0].substring("/dev/".length());
            String mp = f[1];
            mountsByDev.computeIfAbsent(dev, k -> new ArrayList<>()).add(mp);
        }
        // lsblk 兜底（BLOCK 段的 L| 行，紧跟对应 B| 行）：设备名 → [L, 名称, SERIAL, MODEL, REV, PTTYPE]
        Map<String, String[]> lsInfo = new LinkedHashMap<>();
        for (String line : lines(sections, "BLOCK")) {
            if (line.startsWith("L|")) {
                String[] q = pipe(line, 6);
                lsInfo.put(q[1], q);
            }
        }
        // lsblk 设备树（NAME PKNAME MOUNTPOINT）：整盘 → 分区 → LVM / dm / md 后代的挂载点
        Map<String, String> treeParent = new LinkedHashMap<>();
        Map<String, String> treeMount = new LinkedHashMap<>();
        for (String line : lines(sections, "LSBLK")) {
            String t = line.trim();
            if (t.isEmpty()) {
                continue;
            }
            String[] f = t.split("\\s+", 3);
            String name = f[0];
            String parent = f.length > 1 ? f[1] : "";
            String mp = f.length > 2 ? f[2] : "";
            if (!parent.isEmpty()) {
                treeParent.put(name, parent);
            }
            if (mp.startsWith("/")) {
                treeMount.put(name, mp);
            }
        }
        // SMART 输出：设备名 → JSON
        Map<String, JsonNode> smart = new LinkedHashMap<>();
        for (String line : lines(sections, "SMART")) {
            if (!line.startsWith("SM|")) {
                continue;
            }
            int second = line.indexOf('|', 3);
            if (second < 0) {
                continue;
            }
            String dev = line.substring(3, second).trim();
            String json = line.substring(second + 1).trim();
            if (json.isEmpty()) {
                continue;
            }
            try {
                smart.put(dev, MAPPER.readTree(json));
            } catch (Exception ignored) {
                // 单块盘的 smartctl 输出损坏不影响其它盘
            }
        }
        List<PerfSnapshotVO.Disk> disks = new ArrayList<>();
        int idx = 0;
        for (String line : lines(sections, "BLOCK")) {
            String[] p = pipe(line, 11);
            if (!"B".equals(p[0])) {
                continue;
            }
            PerfSnapshotVO.Disk d = new PerfSnapshotVO.Disk();
            d.setIndex(idx++);
            String bn = p[1];
            d.setDevice(bn);
            Long size = lng(p[2]);
            if (size != null && size > 0) {
                d.setSizeBytes(size);
            }
            Long rot = lng(p[3]);
            String real = p[10] == null ? "" : p[10].toLowerCase(Locale.ROOT);
            String bus = inferBus(bn, real);
            // 虚拟盘（virtio / vd*）的 rotational 标志不可靠，只在能确认 SSD 时给出介质类型
            if (rot != null && (rot == 0 || !"Virtual".equals(bus))) {
                d.setMediaType(rot == 0 ? "SSD" : "HDD");
            }
            Long logical = lng(p[4]);
            Long physical = lng(p[5]);
            if (logical != null && logical > 0) {
                d.setLogicalSectorBytes(logical);
            }
            if (physical != null && physical > 0) {
                d.setPhysicalSectorBytes(physical);
            }
            d.setModel(trimToNull(p[6]));
            d.setSerial(trimToNull(p[7]));
            d.setFirmware(trimToNull(p[8]));
            d.setBusType(bus);
            // sysfs 缺设备标识（如 virtio-blk / 部分 NVMe）时用 lsblk 兜底；分区表类型只有 lsblk 能给出
            String[] li = lsInfo.get(bn);
            if (li != null) {
                if (d.getModel() == null) {
                    d.setModel(trimToNull(li[3]));
                }
                if (d.getSerial() == null) {
                    d.setSerial(trimToNull(li[2]));
                }
                if (d.getFirmware() == null) {
                    d.setFirmware(trimToNull(li[4]));
                }
                String pt = trimToNull(li[5]);
                if (pt != null) {
                    d.setPartitionStyle(pt.toUpperCase(Locale.ROOT));
                }
            }
            // 卷 / 挂载点
            List<String> volumes = new ArrayList<>();
            for (Map.Entry<String, String> e : partParent.entrySet()) {
                if (e.getValue().equals(bn)) {
                    List<String> mps = mountsByDev.get(e.getKey());
                    if (mps != null) {
                        for (String mp : mps) {
                            if (!volumes.contains(mp)) {
                                volumes.add(mp);
                            }
                        }
                    }
                }
            }
            List<String> wholeMounts = mountsByDev.get(bn);
            if (wholeMounts != null) {
                for (String mp : wholeMounts) {
                    if (!volumes.contains(mp)) {
                        volumes.add(mp);
                    }
                }
            }
            // lsblk 设备树补齐 LVM / dm / md 等间接映射的挂载点（如 /dev/mapper/ubuntu--vg-ubuntu--lv → vda3 → vda）
            for (Map.Entry<String, String> e : treeMount.entrySet()) {
                if (descendsFrom(e.getKey(), bn, treeParent) && !volumes.contains(e.getValue())) {
                    volumes.add(e.getValue());
                }
            }
            Collections.sort(volumes);
            d.setVolumes(volumes);
            // 计数器增量
            long[] a = dsA.get(bn);
            long[] b = dsB.get(bn);
            if (b != null) {
                long readSectors = Math.max(0L, b[2]);
                long writeSectors = Math.max(0L, b[6]);
                d.setReadTotalBytes(readSectors * 512L);
                d.setWriteTotalBytes(writeSectors * 512L);
                if (a != null) {
                    long dsRead = Math.max(0L, b[2] - a[2]);
                    long dsWrite = Math.max(0L, b[6] - a[6]);
                    d.setReadKbps(round2(dsRead * 512.0 / KB / dt));
                    d.setWriteKbps(round2(dsWrite * 512.0 / KB / dt));
                    long ioMs = Math.max(0L, b[9] - a[9]);
                    d.setActivePercent(round1(Math.min(100.0, ioMs / (dt * 1000.0) * 100.0)));
                    long ioCount = Math.max(0L, (b[0] - a[0]) + (b[4] - a[4]));
                    if (ioCount > 0) {
                        d.setAvgResponseMs(round2((double) ioMs / ioCount));
                    }
                }
            }
            // SMART 合并
            JsonNode sm = findSmart(smart, bn);
            if (sm != null) {
                applySmart(d, sm);
            }
            disks.add(d);
        }
        return disks;
    }

    /**
     * 判断 lsblk 设备树中的节点是否属于指定整盘（自身或沿 PKNAME 向上回溯命中）。
     *
     * @param dev    节点名
     * @param disk   整盘设备名
     * @param parent 节点 → 父节点（PKNAME）
     * @return 属于该整盘返回 true
     */
    private static boolean descendsFrom(String dev, String disk, Map<String, String> parent) {
        String cur = dev;
        for (int depth = 0; depth < 8 && cur != null && !cur.isEmpty(); depth++) {
            if (cur.equals(disk)) {
                return true;
            }
            cur = parent.get(cur);
        }
        return false;
    }

    private static String inferBus(String bn, String realpath) {
        String name = bn == null ? "" : bn.toLowerCase(Locale.ROOT);
        if (name.startsWith("nvme")) {
            return "NVMe";
        }
        if (name.startsWith("mmcblk")) {
            return "MMC";
        }
        if (realpath.contains("/usb")) {
            return "USB";
        }
        if (realpath.contains("virtio")) {
            return "Virtual";
        }
        if (name.startsWith("vd")) {
            return "Virtual";
        }
        if (realpath.contains("/ata") || realpath.contains("ahci") || realpath.contains("/sata")) {
            return "SATA";
        }
        return null;
    }

    private static JsonNode findSmart(Map<String, JsonNode> smart, String blockName) {
        JsonNode direct = smart.get(blockName);
        if (direct != null) {
            return direct;
        }
        // nvme0n1 对应控制器 nvme0
        for (Map.Entry<String, JsonNode> e : smart.entrySet()) {
            String dev = e.getKey();
            if (blockName.startsWith(dev) || dev.startsWith(blockName)) {
                return e.getValue();
            }
        }
        return null;
    }

    /**
     * 把 smartctl -j 输出合并进磁盘读数（仅填有值的字段）。
     *
     * @param d  磁盘
     * @param n  smartctl JSON 根
     */
    static void applySmart(PerfSnapshotVO.Disk d, JsonNode n) {
        if (n == null) {
            return;
        }
        text(n, "model_name").ifPresent(v -> { if (d.getModel() == null) { d.setModel(v); } });
        text(n, "serial_number").ifPresent(v -> { if (d.getSerial() == null) { d.setSerial(v); } });
        text(n, "firmware_version").ifPresent(v -> { if (d.getFirmware() == null) { d.setFirmware(v); } });
        Long cap = longAt(n, "user_capacity", "bytes");
        if (cap != null && cap > 0 && d.getSizeBytes() == null) {
            d.setSizeBytes(cap);
        }
        Long lbs = longAt(n, "logical_block_size");
        if (lbs != null && lbs > 0) {
            d.setLogicalSectorBytes(lbs);
        }
        Long pbs = longAt(n, "physical_block_size");
        if (pbs != null && pbs > 0) {
            d.setPhysicalSectorBytes(pbs);
        }
        Long rot = longAt(n, "rotation_rate");
        if (rot != null && d.getMediaType() == null) {
            d.setMediaType(rot == 0 ? "SSD" : "HDD");
        }
        JsonNode status = n.path("smart_status");
        if (status.has("passed")) {
            boolean ok = status.path("passed").asBoolean(true);
            if (!ok) {
                d.setHealth("Unhealthy");
            } else if (d.getHealth() == null) {
                d.setHealth("Healthy");
            }
        }
        Double temp = doubleAt(n, "temperature", "current");
        if (temp != null) {
            d.setTemperatureC(round1(temp));
        }
        Long pcycles = longAt(n, "power_cycle_count");
        if (pcycles != null) {
            d.setPowerCycles(pcycles);
        }
        Long poh = longAt(n, "power_on_time", "hours");
        if (poh != null) {
            d.setPowerOnHours(poh);
        }
        // ---- NVMe 健康日志 ----
        JsonNode log = n.path("nvme_smart_health_information_log");
        if (log != null && log.isObject()) {
            if (d.getTemperatureC() == null) {
                Double k = doubleAt(log, "temperature");
                if (k != null) {
                    d.setTemperatureC(kelvinToC(k));
                }
            }
            Double spare = doubleAt(log, "available_spare");
            if (spare != null) {
                d.setSparePercent(round1(spare));
            }
            Double spareTh = doubleAt(log, "available_spare_threshold");
            if (spareTh != null) {
                d.setSpareThresholdPercent(round1(spareTh));
            }
            Double used = doubleAt(log, "percentage_used");
            if (used != null) {
                d.setWearPercent(round1(used));
            }
            setLong(d::setDataUnitsRead, log, "data_units_read");
            setLong(d::setDataUnitsWritten, log, "data_units_written");
            setLong(d::setHostReadCommands, log, "host_read_commands");
            setLong(d::setHostWriteCommands, log, "host_write_commands");
            setLong(d::setControllerBusyMinutes, log, "controller_busy_time");
            Long pc = longAt(log, "power_cycles");
            if (pc != null) {
                d.setPowerCycles(pc);
            }
            Long ph = longAt(log, "power_on_hours");
            if (ph != null) {
                d.setPowerOnHours(ph);
            }
            setLong(d::setUnsafeShutdowns, log, "unsafe_shutdowns");
            Long me = longAt(log, "media_errors");
            if (me != null) {
                d.setMediaErrors(me);
            }
            setLong(d::setErrorLogEntries, log, "num_err_log_entries");
            setLong(d::setWarningTempTimeMin, log, "warning_temp_time");
            setLong(d::setCriticalTempTimeMin, log, "critical_comp_time");
            Double s1 = doubleAt(log, "temp_sensor_1");
            if (s1 != null && s1 > 0) {
                d.setSensor1C(kelvinToC(s1));
            }
            Double s2 = doubleAt(log, "temp_sensor_2");
            if (s2 != null && s2 > 0) {
                d.setSensor2C(kelvinToC(s2));
            }
            setLong(d::setThermalMgmtT1Transitions, log, "thermal_mgmt_t1_transitions",
                    "thermal_mgmt_temp1_trans_count", "thermal_mgmt_t1_trans_count");
            setLong(d::setThermalMgmtT2Transitions, log, "thermal_mgmt_t2_transitions",
                    "thermal_mgmt_temp2_trans_count", "thermal_mgmt_t2_trans_count");
            setLong(d::setThermalMgmtT1TimeMin, log, "thermal_mgmt_t1_total_time",
                    "thermal_mgmt_temp1_total_time", "thermal_mgmt_t1_time");
            setLong(d::setThermalMgmtT2TimeMin, log, "thermal_mgmt_t2_total_time",
                    "thermal_mgmt_temp2_total_time", "thermal_mgmt_t2_time");
            Long cw = longAt(log, "critical_warning");
            if (cw != null && cw > 0 && !"Unhealthy".equals(d.getHealth())) {
                d.setHealth("Warning");
            }
        }
        // ---- ATA SMART 属性表 ----
        JsonNode table = n.path("ata_smart_attributes").path("table");
        if (table != null && table.isArray()) {
            long mediaErrors = 0;
            boolean hasMedia = false;
            for (JsonNode attr : table) {
                long id = attr.path("id").asLong(-1);
                Long rawVal = ataRawValue(attr);
                if (rawVal == null) {
                    continue;
                }
                switch ((int) id) {
                    case 9 -> {
                        if (d.getPowerOnHours() == null) {
                            d.setPowerOnHours(rawVal);
                        }
                    }
                    case 12 -> {
                        if (d.getPowerCycles() == null) {
                            d.setPowerCycles(rawVal);
                        }
                    }
                    case 194, 190 -> {
                        if (d.getTemperatureC() == null && rawVal >= -40 && rawVal <= 150) {
                            d.setTemperatureC(round1(rawVal.doubleValue()));
                        }
                    }
                    case 5, 187, 197, 198 -> {
                        mediaErrors += rawVal;
                        hasMedia = true;
                    }
                    default -> {
                        // 其它属性当前前端不展示
                    }
                }
            }
            if (hasMedia && d.getMediaErrors() == null) {
                d.setMediaErrors(mediaErrors);
            }
        }
        if (d.getMediaErrors() == null && (d.getReadErrorsUncorrected() != null || d.getWriteErrorsUncorrected() != null)) {
            d.setMediaErrors((long) ((d.getReadErrorsUncorrected() == null ? 0 : d.getReadErrorsUncorrected())
                    + (d.getWriteErrorsUncorrected() == null ? 0 : d.getWriteErrorsUncorrected())));
        }
    }

    /**
     * ATA SMART 属性的原始整数值：优先 raw.string 中的第一个整数，缺失回落 raw.value。
     *
     * @param attr 属性节点
     * @return 原始值；无法解析返回 null
     */
    private static Long ataRawValue(JsonNode attr) {
        if (attr == null) {
            return null;
        }
        JsonNode raw = attr.path("raw");
        String s = raw.path("string").asText("");
        if (!s.isBlank()) {
            Matcher m = FIRST_INT.matcher(s);
            if (m.find()) {
                try {
                    return Long.parseLong(m.group());
                } catch (NumberFormatException ignored) {
                    // 回落 raw.value
                }
            }
        }
        if (raw.has("value")) {
            return raw.path("value").asLong();
        }
        return null;
    }

    private static Double kelvinToC(double v) {
        if (v > 200) {
            return round1(v - 273.15);
        }
        return round1(v);
    }

    private static void setLong(java.util.function.Consumer<Long> setter, JsonNode node, String... names) {
        for (String name : names) {
            if (node.has(name) && !node.path(name).isNull()) {
                setter.accept(node.path(name).asLong());
                return;
            }
        }
    }

    private static java.util.Optional<String> text(JsonNode n, String field) {
        if (n == null || !n.hasNonNull(field)) {
            return java.util.Optional.empty();
        }
        String t = n.path(field).asText("").trim();
        return t.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(t);
    }

    private static Long longAt(JsonNode n, String... path) {
        JsonNode cur = n;
        for (String p : path) {
            if (cur == null) {
                return null;
            }
            cur = cur.path(p);
        }
        if (cur == null || cur.isMissingNode() || cur.isNull()) {
            return null;
        }
        if (cur.isNumber()) {
            return cur.asLong();
        }
        return lng(cur.asText(null));
    }

    private static Double doubleAt(JsonNode n, String... path) {
        JsonNode cur = n;
        for (String p : path) {
            if (cur == null) {
                return null;
            }
            cur = cur.path(p);
        }
        if (cur == null || cur.isMissingNode() || cur.isNull()) {
            return null;
        }
        if (cur.isNumber()) {
            return cur.asDouble();
        }
        return num(cur.asText(null));
    }

    /* ==================== 网络吞吐 ==================== */

    private static Map<String, long[]> parseNetdev(List<String> lines) {
        Map<String, long[]> out = new LinkedHashMap<>();
        if (lines == null) {
            return out;
        }
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String iface = line.substring(0, colon).trim();
            String[] f = line.substring(colon + 1).trim().split("\\s+");
            if (f.length < 10 || iface.isEmpty()) {
                continue;
            }
            try {
                long rx = Long.parseLong(f[0]);
                long tx = Long.parseLong(f[8]);
                out.put(iface, new long[]{rx, tx});
            } catch (NumberFormatException ignored) {
                // 跳过表头 / 异常行
            }
        }
        return out;
    }

    private static List<PerfSnapshotVO.Net> parseNets(Map<String, List<String>> sections, double dt) {
        Map<String, long[]> a = parseNetdev(lines(sections, "A_NETDEV"));
        Map<String, long[]> b = parseNetdev(lines(sections, "B_NETDEV"));
        List<PerfSnapshotVO.Net> nets = new ArrayList<>();
        for (Map.Entry<String, long[]> e : b.entrySet()) {
            String name = e.getKey();
            if ("lo".equals(name)) {
                continue;
            }
            long[] prev = a.get(name);
            long rx = prev == null ? 0 : Math.max(0L, e.getValue()[0] - prev[0]);
            long tx = prev == null ? 0 : Math.max(0L, e.getValue()[1] - prev[1]);
            PerfSnapshotVO.Net net = new PerfSnapshotVO.Net();
            net.setName(name);
            net.setRxKbps(round2(rx / KB / dt));
            net.setTxKbps(round2(tx / KB / dt));
            nets.add(net);
        }
        return nets;
    }

    /* ==================== GPU ==================== */

    private record NvGpu(String name, String pci, String driver, Double memTotalMb, Double memUsedMb, Double util,
                         Double tempC, Double fanPct, Double powerW, Double powerLimitW, Double clkMhz,
                         Double clkMaxMhz, Double memClkMhz, Double memClkMaxMhz) {
    }

    private static List<PerfSnapshotVO.Gpu> parseGpus(Map<String, List<String>> sections) {
        Map<String, String> pciNames = parseLspci(lines(sections, "LSPCI"));
        List<NvGpu> nv = parseNvidia(lines(sections, "NVIDIA"));
        Map<String, String> hwNames = hwmonNames(sections);
        List<HwTemp> temps = hwTemps(sections, hwNames);
        List<HwPower> powers = new ArrayList<>();
        for (String line : lines(sections, "HWMON")) {
            String[] p = pipe(line, 4);
            if ("HP".equals(p[0])) {
                Double uw = num(p[3]);
                if (uw != null && uw > 0) {
                    powers.add(new HwPower(p[1], hwNames.getOrDefault(p[1], ""), uw));
                }
            }
        }
        List<PerfSnapshotVO.Gpu> gpus = new ArrayList<>();
        Set<String> usedNv = new LinkedHashSet<>();
        for (String line : lines(sections, "DRM")) {
            String[] p = pipe(line, 18);
            if (!"D".equals(p[0])) {
                continue;
            }
            String vendorHex = p[2].toLowerCase(Locale.ROOT);
            String deviceHex = p[3].toLowerCase(Locale.ROOT);
            String driver = p[4];
            String pci = p[17].toLowerCase(Locale.ROOT);
            String card = p[1];
            NvGpu match = null;
            if (vendorHex.equals("0x10de")) {
                for (int i = 0; i < nv.size(); i++) {
                    if (samePci(pci, nv.get(i).pci())) {
                        match = nv.get(i);
                        usedNv.add(String.valueOf(i));
                        break;
                    }
                }
            }
            PerfSnapshotVO.Gpu g = new PerfSnapshotVO.Gpu();
            if (match != null) {
                applyNvidia(g, match);
                g.setVendor("NVIDIA");
            } else {
                g.setVendor(vendorName(vendorHex));
                String key = vendorHex.replace("0x", "") + ":" + deviceHex.replace("0x", "");
                g.setName(pciNames.get(key));
                // 通用 sysfs 读数（amdgpu / i915 / 无 nvidia-smi 的 NVIDIA）
                Double busy = num(p[8]);
                if (busy != null) {
                    g.setUsagePercent(round1(busy));
                }
                Double vramTotal = num(p[9]);
                if (vramTotal != null && vramTotal > 0) {
                    g.setMemoryTotal(vramTotal.longValue());
                }
                Double vramUsed = num(p[10]);
                if (vramUsed != null && vramUsed >= 0) {
                    g.setMemoryUsed(vramUsed.longValue());
                }
                Double temp = num(p[11]);
                if (temp != null && temp > 0) {
                    g.setTemperatureC(round1(temp / 1000.0));
                }
                Double freq1 = num(p[12]);
                if (freq1 != null && freq1 > 0) {
                    g.setCoreFreqMhz(round1(freq1 / 1_000_000.0));
                }
                Double freq2 = num(p[13]);
                if (freq2 != null && freq2 > 0) {
                    g.setMemFreqMhz(round1(freq2 / 1_000_000.0));
                }
                Double pw = num(p[14]);
                if (pw != null && pw > 0) {
                    g.setPowerW(round1(pw / 1_000_000.0));
                }
                Double fanRpm = num(p[15]);
                Double pwm = num(p[16]);
                if (pwm != null && pwm >= 0 && pwm <= 255) {
                    g.setFanPercent(round1(pwm / 255.0 * 100.0));
                } else if (fanRpm != null && fanRpm > 0 && vendorHex.equals("0x10de")) {
                    // RPM 不是百分比，不冒充
                    g.setFanPercent(null);
                }
                Double gtCur = num(p[5]);
                Double gtAct = num(p[7]);
                Double gtMax = num(p[6]);
                if (g.getCoreFreqMhz() == null) {
                    Double cur = gtAct != null && gtAct > 0 ? gtAct : gtCur;
                    if (cur != null && cur > 0) {
                        g.setCoreFreqMhz(round1(cur));
                    }
                }
                if (gtMax != null && gtMax > 0) {
                    g.setMaxCoreFreqMhz(round1(gtMax));
                }
                // hwmon 兜底（驱动未在 device/hwmon 暴露时的额外温度 / 功耗）
                if (g.getTemperatureC() == null) {
                    applyGpuHwmon(g, driver, temps, powers);
                }
            }
            if (g.getUsagePercent() != null && g.getEngines().isEmpty()) {
                PerfSnapshotVO.Engine e = new PerfSnapshotVO.Engine();
                e.setType("GPU");
                e.setUtilization(g.getUsagePercent());
                g.getEngines().add(e);
            }
            if (g.getName() != null && !g.getName().isBlank()) {
                gpus.add(g);
            } else if (g.getUsagePercent() != null || g.getMemoryTotal() != null) {
                g.setName("GPU");
                gpus.add(g);
            }
        }
        // nvidia-smi 有、但 /sys/class/drm 没枚举出的 NVIDIA（容器 / 驱动差异）
        for (int i = 0; i < nv.size(); i++) {
            if (usedNv.contains(String.valueOf(i))) {
                continue;
            }
            PerfSnapshotVO.Gpu g = new PerfSnapshotVO.Gpu();
            g.setVendor("NVIDIA");
            applyNvidia(g, nv.get(i));
            if (g.getUsagePercent() != null) {
                PerfSnapshotVO.Engine e = new PerfSnapshotVO.Engine();
                e.setType("GPU");
                e.setUtilization(g.getUsagePercent());
                g.getEngines().add(e);
            }
            gpus.add(g);
        }
        return gpus;
    }

    private static void applyNvidia(PerfSnapshotVO.Gpu g, NvGpu nv) {
        g.setName(nv.name());
        g.setDriverVersion(trimToNull(nv.driver()));
        if (nv.memTotalMb() != null && nv.memTotalMb() > 0) {
            g.setMemoryTotal((long) (nv.memTotalMb() * MIB));
        }
        if (nv.memUsedMb() != null && nv.memUsedMb() >= 0) {
            g.setMemoryUsed((long) (nv.memUsedMb() * MIB));
        }
        if (nv.util() != null) {
            g.setUsagePercent(Math.round(Math.max(0, Math.min(100, nv.util())) * 10.0) / 10.0);
        }
        if (nv.tempC() != null) {
            g.setTemperatureC(round1(nv.tempC()));
        }
        if (nv.fanPct() != null) {
            g.setFanPercent(round1(nv.fanPct()));
        }
        if (nv.powerW() != null && nv.powerW() >= 0) {
            g.setPowerW(round1(nv.powerW()));
        }
        if (nv.powerLimitW() != null && nv.powerLimitW() > 0) {
            g.setPowerLimitW(round1(nv.powerLimitW()));
        }
        if (nv.clkMhz() != null && nv.clkMhz() > 0) {
            g.setCoreFreqMhz(round1(nv.clkMhz()));
        }
        if (nv.clkMaxMhz() != null && nv.clkMaxMhz() > 0) {
            g.setMaxCoreFreqMhz(round1(nv.clkMaxMhz()));
        }
        if (nv.memClkMhz() != null && nv.memClkMhz() > 0) {
            g.setMemFreqMhz(round1(nv.memClkMhz()));
        }
        if (nv.memClkMaxMhz() != null && nv.memClkMaxMhz() > 0) {
            g.setMaxMemFreqMhz(round1(nv.memClkMaxMhz()));
        }
    }

    private static void applyGpuHwmon(PerfSnapshotVO.Gpu g, String driver, List<HwTemp> temps, List<HwPower> powers) {
        String drv = driver == null ? "" : driver.toLowerCase(Locale.ROOT);
        boolean gpuHw = drv.equals("amdgpu") || drv.equals("radeon") || drv.equals("i915") || drv.equals("xe")
                || drv.equals("nouveau") || drv.equals("nvidia");
        if (!gpuHw) {
            return;
        }
        Map<String, String> hwToName = new LinkedHashMap<>();
        // 这里只按 hwmon 名称匹配（amdgpu / nouveau / i915 等）
        for (HwTemp t : temps) {
            String hn = t.name() == null ? "" : t.name().toLowerCase(Locale.ROOT);
            boolean match = (drv.equals("amdgpu") && hn.equals("amdgpu"))
                    || (drv.equals("nouveau") && hn.equals("nouveau"))
                    || ((drv.equals("i915") || drv.equals("xe")) && (hn.equals("i915") || hn.equals("xe")));
            if (match && g.getTemperatureC() == null && t.inputC() != null && t.inputC() > 0) {
                g.setTemperatureC(round1(t.inputC()));
            }
        }
        for (HwPower p : powers) {
            String hn = p.name() == null ? "" : p.name().toLowerCase(Locale.ROOT);
            boolean match = (drv.equals("amdgpu") && hn.equals("amdgpu"))
                    || (drv.equals("nouveau") && hn.equals("nouveau"));
            if (match && g.getPowerW() == null) {
                g.setPowerW(round1(p.microwatt() / 1_000_000.0));
            }
        }
    }

    private static String vendorName(String vendorHex) {
        return switch (vendorHex) {
            case "0x10de" -> "NVIDIA";
            case "0x1002" -> "AMD";
            case "0x8086" -> "Intel";
            default -> null;
        };
    }

    private static boolean samePci(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        String x = a.trim().toLowerCase(Locale.ROOT);
        String y = b.trim().toLowerCase(Locale.ROOT);
        if (x.equals(y)) {
            return true;
        }
        // 00000000:01:00.0 vs 0000:01:00.0：取最后两段（bus:dev.fn）
        int ix = x.indexOf(':');
        int iy = y.indexOf(':');
        String tailX = ix >= 0 ? x.substring(ix + 1) : x;
        String tailY = iy >= 0 ? y.substring(iy + 1) : y;
        while (tailX.length() > 0 && tailX.charAt(0) == '0' && tailX.length() > 7) {
            tailX = tailX.substring(1);
        }
        while (tailY.length() > 0 && tailY.charAt(0) == '0' && tailY.length() > 7) {
            tailY = tailY.substring(1);
        }
        return tailX.equals(tailY) && !tailX.isEmpty();
    }

    private static Map<String, String> parseLspci(List<String> lines) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : lines) {
            if (line == null || line.isBlank()) {
                continue;
            }
            Matcher m = PCI_ID.matcher(line);
            if (!m.find()) {
                continue;
            }
            String key = (m.group(1) + ":" + m.group(2)).toLowerCase(Locale.ROOT);
            int sep = line.indexOf(": ");
            if (sep < 0) {
                continue;
            }
            String name = line.substring(sep + 2, m.start()).trim();
            if (!name.isEmpty()) {
                map.putIfAbsent(key, name);
            }
        }
        return map;
    }

    private static List<NvGpu> parseNvidia(List<String> lines) {
        List<NvGpu> out = new ArrayList<>();
        for (String line : lines) {
            if (line == null || line.isBlank()) {
                continue;
            }
            String[] f = line.split(",", -1);
            if (f.length < 14) {
                continue;
            }
            for (int i = 0; i < f.length; i++) {
                f[i] = f[i].trim();
            }
            out.add(new NvGpu(f[0], f[1], f[2], num(f[3]), num(f[4]), num(f[5]), num(f[6]), num(f[7]),
                    num(f[8]), num(f[9]), num(f[10]), num(f[11]), num(f[12]), num(f[13])));
        }
        return out;
    }

    /* ==================== 电池 ==================== */

    private static List<PerfSnapshotVO.Battery> parseBatteries(Map<String, List<String>> sections) {
        Map<String, Map<String, String>> bats = new LinkedHashMap<>();
        for (String line : lines(sections, "POWER_SUPPLY")) {
            String[] p = pipe(line, 4);
            if (!"PS".equals(p[0])) {
                continue;
            }
            bats.computeIfAbsent(p[1], k -> new LinkedHashMap<>()).put(p[2], p[3]);
        }
        List<PerfSnapshotVO.Battery> out = new ArrayList<>();
        for (Map.Entry<String, Map<String, String>> e : bats.entrySet()) {
            Map<String, String> f = e.getValue();
            String type = f.getOrDefault("type", "");
            if (!type.isEmpty() && !"Battery".equalsIgnoreCase(type)) {
                continue;
            }
            if (f.containsKey("type") && !"Battery".equalsIgnoreCase(type)) {
                continue;
            }
            PerfSnapshotVO.Battery b = new PerfSnapshotVO.Battery();
            String model = trimToNull(f.get("model_name"));
            b.setModel(model);
            b.setName(model != null ? model : e.getKey());
            b.setManufacturer(trimToNull(f.get("manufacturer")));
            b.setSerial(trimToNull(f.get("serial_number")));
            b.setChemistry(trimToNull(f.get("technology")));
            Double cap = num(f.get("capacity"));
            Double energyFull = num(f.get("energy_full"));
            Double energyNow = num(f.get("energy_now"));
            Double chargeFull = num(f.get("charge_full"));
            Double chargeNow = num(f.get("charge_now"));
            if (cap != null) {
                b.setPercentage(round1(Math.max(0, Math.min(100, cap))));
            } else if (energyFull != null && energyFull > 0 && energyNow != null) {
                b.setPercentage(round1(Math.max(0, Math.min(100, energyNow / energyFull * 100))));
            } else if (chargeFull != null && chargeFull > 0 && chargeNow != null) {
                b.setPercentage(round1(Math.max(0, Math.min(100, chargeNow / chargeFull * 100))));
            }
            b.setState(batteryState(f.get("status")));
            Double v = num(f.get("voltage_now"));
            if (v != null && v > 0) {
                b.setVoltageV(round3(v / 1_000_000.0));
            }
            Double ef = energyFull;
            if (ef == null && chargeFull != null) {
                ef = chargeFull;
            }
            if (ef != null && ef > 0) {
                b.setFullChargeMah(round1(ef / 1000.0));
            }
            Double ed = num(f.get("energy_full_design"));
            if (ed == null) {
                ed = num(f.get("charge_full_design"));
            }
            if (ed != null && ed > 0) {
                b.setDesignMah(round1(ed / 1000.0));
            }
            Long cycles = lng(f.get("cycle_count"));
            if (cycles != null && cycles >= 0) {
                b.setCycleCount(cycles.intValue());
            }
            Double temp = num(f.get("temp"));
            if (temp != null && temp != 0) {
                b.setTemperatureC(round1(temp / 10.0)); // power_supply temp 单位为 0.1℃
            }
            // 剩余时间：优先驱动直出的 time_to_*_now，其次按功率/电流估算
            Long tte = lng(f.get("time_to_empty_now"));
            Long ttf = lng(f.get("time_to_full_now"));
            Double powerNow = num(f.get("power_now"));
            Double currentNow = num(f.get("current_now"));
            Double energyFull2 = ef;
            if ("discharging".equals(b.getState())) {
                if (tte != null && tte > 0) {
                    b.setTimeToEmptySec(tte);
                } else if (energyNow != null && energyNow > 0 && powerNow != null && powerNow > 0) {
                    b.setTimeToEmptySec(Math.round(energyNow / powerNow * 3600.0));
                } else if (chargeNow != null && chargeNow > 0 && currentNow != null && currentNow > 0) {
                    b.setTimeToEmptySec(Math.round(chargeNow / currentNow * 3600.0));
                }
            } else if ("charging".equals(b.getState())) {
                if (ttf != null && ttf > 0) {
                    b.setTimeToFullSec(ttf);
                } else if (energyNow != null && energyFull2 != null && energyFull2 > energyNow && powerNow != null && powerNow > 0) {
                    b.setTimeToFullSec(Math.round((energyFull2 - energyNow) / powerNow * 3600.0));
                } else if (chargeNow != null && chargeFull != null && chargeFull > chargeNow && currentNow != null && currentNow > 0) {
                    b.setTimeToFullSec(Math.round((chargeFull - chargeNow) / currentNow * 3600.0));
                }
            }
            out.add(b);
        }
        return out;
    }

    private static String batteryState(String raw) {
        if (raw == null) {
            return "idle";
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("charging")) {
            return "charging";
        }
        if (s.startsWith("discharging")) {
            return "discharging";
        }
        if (s.startsWith("full")) {
            return "full";
        }
        return "idle";
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
