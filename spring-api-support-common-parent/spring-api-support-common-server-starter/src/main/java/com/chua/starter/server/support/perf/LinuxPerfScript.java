package com.chua.starter.server.support.perf;

/**
 * Linux 性能探针脚本（POSIX sh）。
 *
 * <p>脚本只负责把 {@code /proc}、{@code /sys} 与可选工具（{@code lspci}、{@code nvidia-smi}、
 * {@code smartctl}）的原始输出按分区标记转储到标准输出，所有计算与解析都在
 * {@link LinuxPerfParser} 里完成（可单测、跨通道复用）。同一份脚本既用于本机 Linux
 * （{@code sh -c}），也用于 SSH / Agent 远程 Linux 目标。</p>
 *
 * <p>采样节奏：先做一次 A 采样，{@code sleep 0.5} 后再做 B 采样（CPU / 磁盘 / 网卡 / RAPL 能耗
 * 都要两次读数求增量）；时间戳用 {@code date +%s%N}（拿不到时解析器按 0.5 秒兜底）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public final class LinuxPerfScript {

    /**
     * 采样时间间隔（秒）
     */
    static final double SAMPLE_SECONDS = 0.5D;

    /**
     * 分区输出脚本正文
     */
    public static final String SCRIPT;

    static {
        SCRIPT = """
                export LC_ALL=C
                ts(){ date +%s%N 2>/dev/null || echo 0; }
                trim(){ tr -d '\\r\\n|'; }
                g(){ cat "$1" 2>/dev/null | trim; }
                dump(){
                  p="$1"
                  echo "@@${p}STAT"; cat /proc/stat 2>/dev/null
                  echo "@@${p}DISKSTATS"; cat /proc/diskstats 2>/dev/null
                  echo "@@${p}NETDEV"; cat /proc/net/dev 2>/dev/null
                  echo "@@${p}RAPL"
                  for d in /sys/class/powercap/intel-rapl:* /sys/class/powercap/intel-rapl:*:*; do
                    [ -d "$d" ] || continue
                    e=$(g "$d/energy_uj")
                    [ -n "$e" ] && echo "E|$(g "$d/name")|$e"
                  done
                  echo "@@${p}CPUFREQ"
                  for c in /sys/devices/system/cpu/cpu[0-9]*; do
                    [ -r "$c/cpufreq/scaling_cur_freq" ] || continue
                    echo "F|$(basename "$c")|$(g "$c/cpufreq/scaling_cur_freq")"
                  done
                }
                echo "@@TS_A"; ts
                dump A_
                sleep 0.5
                echo "@@TS_B"; ts
                dump B_
                echo "@@CPUINFO"; cat /proc/cpuinfo 2>/dev/null
                echo "@@MEMINFO"; cat /proc/meminfo 2>/dev/null
                echo "@@UPTIME"; cat /proc/uptime 2>/dev/null
                echo "@@CACHE"
                for c in /sys/devices/system/cpu/cpu0/cache/index*; do
                  [ -d "$c" ] || continue
                  echo "C|$(basename "$c")|$(g "$c/level")|$(g "$c/type")|$(g "$c/size")"
                done
                echo "@@CPUFREQ_STATIC"
                for c in /sys/devices/system/cpu/cpu[0-9]*; do
                  [ -d "$c/cpufreq" ] || continue
                  echo "S|$(basename "$c")|$(g "$c/cpufreq/base_frequency")|$(g "$c/cpufreq/cpuinfo_max_freq")|$(g "$c/cpufreq/cpuinfo_min_freq")"
                done
                echo "@@THERMAL"
                for z in /sys/class/thermal/thermal_zone*; do
                  [ -d "$z" ] || continue
                  echo "Z|$(basename "$z")|$(g "$z/type")|$(g "$z/temp")"
                done
                echo "@@HWMON"
                for h in /sys/class/hwmon/hwmon*; do
                  [ -d "$h" ] || continue
                  hn=$(basename "$h")
                  echo "H|$hn|$(g "$h/name")"
                  for f in "$h"/temp*_input; do
                    [ -r "$f" ] || continue
                    b=$(basename "$f" _input)
                    echo "HT|$hn|$b|$(g "$f")|$(g "$h/${b}_label")|$(g "$h/${b}_max")|$(g "$h/${b}_crit")"
                  done
                  for f in "$h"/in*_input; do
                    [ -r "$f" ] || continue
                    b=$(basename "$f" _input)
                    echo "HI|$hn|$b|$(g "$f")|$(g "$h/${b}_label")"
                  done
                  for f in "$h"/power*_input "$h"/power*_average; do
                    [ -r "$f" ] || continue
                    echo "HP|$hn|$(basename "$f")|$(g "$f")"
                  done
                  for f in "$h"/fan*_input; do
                    [ -r "$f" ] || continue
                    echo "HF|$hn|$(basename "$f")|$(g "$f")"
                  done
                  for f in "$h"/freq*_input; do
                    [ -r "$f" ] || continue
                    echo "HQ|$hn|$(basename "$f")|$(g "$f")"
                  done
                done
                echo "@@POWERCAP"
                for d in /sys/class/powercap/intel-rapl:0; do
                  [ -d "$d" ] || continue
                  zn=$(g "$d/name")
                  for i in 0 1 2; do
                    [ -r "$d/constraint_${i}_power_limit_uw" ] || continue
                    echo "PC|$zn|$i|$(g "$d/constraint_${i}_name")|$(g "$d/constraint_${i}_power_limit_uw")|$(g "$d/constraint_${i}_time_window_us")"
                  done
                done
                echo "@@DRM"
                for c in /sys/class/drm/card[0-9]*; do
                  [ -d "$c/device" ] || continue
                  d="$c/device"
                  hn=""
                  for h in "$d"/hwmon/hwmon*; do [ -d "$h" ] && { hn="$h"; break; }; done
                  pci=$(basename "$(readlink -f "$d" 2>/dev/null)")
                  echo "D|$(basename "$c")|$(g "$d/vendor")|$(g "$d/device")|$(readlink "$d/driver" 2>/dev/null | sed 's#.*/##')|$(g "$c/gt_cur_freq_mhz")|$(g "$c/gt_max_freq_mhz")|$(g "$c/gt_act_freq_mhz")|$(g "$d/gpu_busy_percent")|$(g "$d/mem_info_vram_total")|$(g "$d/mem_info_vram_used")|$(g "$hn/temp1_input")|$(g "$hn/freq1_input")|$(g "$hn/freq2_input")|$(g "$hn/power1_average")|$(g "$hn/fan1_input")|$(g "$hn/pwm1")|$pci"
                done
                echo "@@BLOCK"
                for b in /sys/block/*; do
                  [ -d "$b" ] || continue
                  bn=$(basename "$b")
                  [ -r "$b/partition" ] && continue
                  case "$bn" in loop*|ram*|zram*|sr*|fd*|dm-*) continue;; esac
                  sz=$(g "$b/size")
                  echo "B|$bn|$(( ${sz:-0} * 512 ))|$(g "$b/queue/rotational")|$(g "$b/queue/logical_block_size")|$(g "$b/queue/physical_block_size")|$(g "$b/device/model")|$(g "$b/device/serial")|$(g "$b/device/firmware_rev")$(g "$b/device/rev")|$(g "$b/device/vendor")|$(readlink -f "$b" 2>/dev/null)"
                  if command -v lsblk >/dev/null 2>&1; then
                    echo "L|$bn|$(lsblk -dn -o SERIAL "/dev/$bn" 2>/dev/null | trim)|$(lsblk -dn -o MODEL "/dev/$bn" 2>/dev/null | trim)|$(lsblk -dn -o REV "/dev/$bn" 2>/dev/null | trim)|$(lsblk -dn -o PTTYPE "/dev/$bn" 2>/dev/null | trim)"
                  fi
                done
                echo "@@PARTS"
                for p in /sys/block/*/*/partition; do
                  [ -r "$p" ] || continue
                  pd=$(dirname "$p")
                  echo "P|$(basename "$pd")|$(basename "$(dirname "$pd")")|$(cat "$p" 2>/dev/null)"
                done
                echo "@@MOUNTS"; cat /proc/mounts 2>/dev/null
                echo "@@LSBLK"
                command -v lsblk >/dev/null 2>&1 && lsblk -nr -o NAME,PKNAME,MOUNTPOINT 2>/dev/null || true
                echo "@@SYSFS_NET"
                for n in /sys/class/net/*; do
                  [ -d "$n" ] || continue
                  echo "N|$(basename "$n")|$(g "$n/address")|$(g "$n/speed")|$(g "$n/mtu")|$(g "$n/operstate")"
                done
                echo "@@POWER_SUPPLY"
                for b in /sys/class/power_supply/BAT* /sys/class/power_supply/battery; do
                  [ -d "$b" ] || continue
                  bn=$(basename "$b")
                  for f in type status capacity voltage_now energy_full energy_full_design charge_full charge_full_design cycle_count technology manufacturer model_name serial_number temp power_now energy_now current_now time_to_empty_now time_to_full_now; do
                    [ -r "$b/$f" ] || continue
                    echo "PS|$bn|$f|$(g "$b/$f")"
                  done
                done
                echo "@@LSPCI"
                command -v lspci >/dev/null 2>&1 && lspci -mmnn 2>/dev/null | grep -Ei 'VGA|3D|Display' || true
                echo "@@NVIDIA"
                if command -v nvidia-smi >/dev/null 2>&1; then
                  nvidia-smi --query-gpu=name,pci.bus_id,driver_version,memory.total,memory.used,utilization.gpu,temperature.gpu,fan.speed,power.draw,power.limit,clocks.current.graphics,clocks.max.graphics,clocks.current.memory,clocks.max.memory --format=csv,noheader,nounits 2>/dev/null
                fi
                echo "@@SMART"
                if command -v smartctl >/dev/null 2>&1; then
                  for b in /dev/nvme[0-9]n[0-9] /dev/sd[a-z] /dev/vd[a-z] /dev/xvd[a-z] /dev/hd[a-z]; do
                    [ -b "$b" ] || continue
                    o=$(smartctl -j -a "$b" 2>/dev/null | tr -d '\\r\\n' | tr '|' ' ')
                    [ -n "$o" ] && echo "SM|$(basename "$b")|$o"
                  done
                fi
                echo "@@END"
                """;
    }

    private LinuxPerfScript() {
    }
}
