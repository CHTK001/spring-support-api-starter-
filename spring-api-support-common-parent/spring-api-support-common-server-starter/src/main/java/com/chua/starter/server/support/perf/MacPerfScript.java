package com.chua.starter.server.support.perf;

/**
 * macOS 性能探针脚本（POSIX sh，三平台生成文本一致，便于本机回落与远程共用）。
 *
 * <p>只调用 macOS 自带命令（{@code sysctl} / {@code top} / {@code vm_stat} / {@code netstat} /
 * {@code ioreg} / {@code df} / {@code diskutil} / {@code system_profiler} / {@code pmset}），
 * 可选工具 {@code smartctl} / {@code powermetrics}（仅 root）存在时才调用。原始文本交给
 * {@link MacPerfParser} 解析；脚本无副作用、可重复执行。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public final class MacPerfScript {

    /**
     * 探针脚本正文。
     */
    public static final String SCRIPT = """
            export LC_ALL=C
            ts(){ date +%s 2>/dev/null || echo 0; }
            echo "@@SYSCTL"
            for k in hw.model hw.memsize hw.pagesize hw.logicalcpu hw.physicalcpu hw.packages hw.cpufrequency hw.cpufrequency_max hw.l1icachesize hw.l1dcachesize hw.l2cachesize hw.l3cachesize machdep.cpu.brand_string machdep.cpu.vendor machdep.cpu.family machdep.cpu.model machdep.cpu.stepping machdep.cpu.features machdep.cpu.leaf7_features kern.hv_support vm.swapusage; do
              v=$(sysctl -n "$k" 2>/dev/null | tr '\\n' ' ')
              echo "K|$k|$v"
            done
            echo "@@TOP"
            top -l 2 -n 0 -s 1 2>/dev/null | grep -E 'CPU usage|PhysMem|Load Avg'
            echo "@@PS"
            ps -A -o %cpu= 2>/dev/null | awk '{s+=$1} END {printf "%.1f\\n", s+0}'
            echo "@@VMSTAT"
            vm_stat 2>/dev/null
            echo "@@TS_A"; ts
            echo "@@NET_A"
            netstat -ibn 2>/dev/null
            echo "@@IOREG_A"
            ioreg -r -c IOBlockStorageDriver -k Statistics -w 0 2>/dev/null | grep -E '^\\+-o |"Bytes \\(Read\\)"|"Bytes \\(Write\\)"|"Operations \\(Read\\)"|"Operations \\(Write\\)"'
            echo "@@TS_B"; ts
            sleep 0.5
            echo "@@TS_C"; ts
            echo "@@NET_B"
            netstat -ibn 2>/dev/null
            echo "@@IOREG_B"
            ioreg -r -c IOBlockStorageDriver -k Statistics -w 0 2>/dev/null | grep -E '^\\+-o |"Bytes \\(Read\\)"|"Bytes \\(Write\\)"|"Operations \\(Read\\)"|"Operations \\(Write\\)"'
            echo "@@TS_D"; ts
            echo "@@DF"
            df -kP 2>/dev/null
            echo "@@DISKINFO"
            for d in $(diskutil list 2>/dev/null | awk '/^\\/dev\\/disk[0-9]+ /{print $1}' | sed 's#^/dev/##'); do
              echo "DI|$d"
              diskutil info "$d" 2>/dev/null
            done
            echo "@@GPU"
            system_profiler SPDisplaysDataType 2>/dev/null
            echo "@@BATT"
            pmset -g batt 2>/dev/null
            echo "@@SMARTBATT"
            ioreg -r -c AppleSmartBattery -w 0 2>/dev/null | grep -E '"(CurrentCapacity|MaxCapacity|AppleRawMaxCapacity|DesignCapacity|CycleCount|Temperature|Voltage|IsCharging|ExternalConnected|TimeRemaining|DeviceName|BatterySerialNumber|Manufacturer)" ='
            echo "@@SMART"
            if command -v smartctl >/dev/null 2>&1; then
              for b in /dev/disk[0-9] /dev/disk[0-9][0-9]; do
                [ -b "$b" ] || continue
                o=$(smartctl -j -a "$b" 2>/dev/null | tr -d '\\r\\n' | tr '|' ' ')
                [ -n "$o" ] && echo "SM|$(basename "$b")|$o"
              done
            fi
            echo "@@POWER"
            if [ "$(id -u)" = "0" ] && command -v powermetrics >/dev/null 2>&1; then
              powermetrics -n 1 -i 200 --samplers smc,cpu_power 2>/dev/null | grep -E 'CPU die temperature|CPU Power'
            fi
            echo "@@END"
            """;

    private MacPerfScript() {
    }
}
