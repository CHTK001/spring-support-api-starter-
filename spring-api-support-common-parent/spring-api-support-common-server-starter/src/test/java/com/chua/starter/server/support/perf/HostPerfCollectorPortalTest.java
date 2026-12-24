package com.chua.starter.server.support.perf;

import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.perf.spi.HostPerfCollector;
import com.chua.starter.server.support.perf.spi.HostPerfContext;
import com.chua.starter.server.support.spi.SystemInfoProvider;
import com.chua.starter.server.support.util.HostPlatforms;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link HostPerfCollector} 门户测试：经 SPI 取 {@code linux-shell} / {@code macos-shell}
 * 采集器，外部不可控的远端 shell 通道用只返回样例输出的 {@link SystemInfoProvider} 替身，
 * 采集器内部完成探针命令拼装与解析并产出 {@link PerfSnapshotVO}。
 *
 * <p>覆盖 CPU / 内存 / 磁盘（含 NVMe SMART、lsblk 回退）/ GPU（nvidia-smi）/ 电池 / 网卡吞吐，
 * 以及不完整探针输出被采集器显式拒绝的降级语义，确保「有值给真值、取不到留 null」。</p>
 */
class HostPerfCollectorPortalTest {

    private static final String LINUX_DUMP = """
            @@TS_A
            1000000000
            @@A_STAT
            cpu  1000 0 300 5000 100 20 10 0 0 0
            cpu0 500 0 150 2500 50 10 5 0 0 0
            cpu1 500 0 150 2500 50 10 5 0 0 0
            @@A_DISKSTATS
            259 0 nvme0n1 100 0 2000 100 50 0 1000 50 0 150 200
            @@A_NETDEV
            Inter-|   Receive                                                |  Transmit
             face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
              eth0: 100000 100 0 0 0 0 0 0 50000 50 0 0 0 0 0 0
                lo: 999 1 0 0 0 0 0 0 999 1 0 0 0 0 0 0
            @@A_RAPL
            E|package-0|1000000
            @@A_CPUFREQ
            F|cpu0|2000000
            F|cpu1|2400000
            @@TS_B
            1500000000
            @@B_STAT
            cpu  1200 0 400 5900 120 30 15 0 0 0
            cpu0 600 0 200 2950 60 15 8 0 0 0
            cpu1 600 0 200 2950 60 15 7 0 0 0
            @@B_DISKSTATS
            259 0 nvme0n1 140 0 3000 160 90 0 2000 90 0 650 700
            @@B_NETDEV
            Inter-|   Receive                                                |  Transmit
             face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
              eth0: 202400 200 0 0 0 0 0 0 101200 100 0 0 0 0 0 0
                lo: 1999 2 0 0 0 0 0 0 1999 2 0 0 0 0 0 0
            @@B_RAPL
            E|package-0|11500000
            @@B_CPUFREQ
            F|cpu0|3000000
            F|cpu1|3200000
            @@CPUINFO
            processor	: 0
            vendor_id	: GenuineIntel
            cpu family	: 6
            model		: 158
            model name	: Intel(R) Core(TM) i7-9700K CPU @ 3.60GHz
            stepping	: 13
            microcode	: 0xde
            cpu MHz		: 3600.000
            cache size	: 12288 KB
            physical id	: 0
            core id		: 0
            cpu cores	: 2
            flags		: fpu vme sse sse2 sse4_2 avx avx2 vmx

            processor	: 1
            vendor_id	: GenuineIntel
            cpu family	: 6
            model		: 158
            stepping	: 13
            physical id	: 0
            core id		: 1
            @@MEMINFO
            MemTotal:       16384000 kB
            MemFree:         2048000 kB
            MemAvailable:    8192000 kB
            Buffers:          512000 kB
            Cached:          4096000 kB
            SReclaimable:     512000 kB
            SUnreclaim:       256000 kB
            Slab:             768000 kB
            Dirty:              1000 kB
            Writeback:            0 kB
            Committed_AS:    6000000 kB
            CommitLimit:     8000000 kB
            Zswap:             128000 kB
            @@UPTIME
            12345.67 98765.43
            @@CACHE
            C|index0|1|Data|32K
            C|index1|1|Instruction|32K
            C|index2|2|Unified|256K
            C|index3|3|Unified|12288K
            @@CPUFREQ_STATIC
            S|cpu0|3600000|4500000|800000
            S|cpu1|3600000|4500000|800000
            @@THERMAL
            Z|thermal_zone0|acpitz|27800
            Z|thermal_zone1|x86_pkg_temp|41000
            @@HWMON
            H|hwmon0|coretemp
            HT|hwmon0|temp1|41000|Package id 0|85000|100000
            HT|hwmon0|temp2|39000|Core 0|85000|100000
            HT|hwmon0|temp3|40000|Core 1|85000|100000
            HI|hwmon0|in0|1250|VID
            H|hwmon1|nvme
            HT|hwmon1|temp1|38000|Composite|81850|None
            @@POWERCAP
            PC|package-0|0|long_term|65000000|28000000
            PC|package-0|1|short_term|120000000|2800000
            @@DRM
            D|card0|0x10de|0x1f91|nvidia||||15|4294967296|1000000000|27000|450000000|405000000|0|45|0|0000:01:00.0
            @@BLOCK
            B|nvme0n1|500107862016|0|512|4096|Samsung SSD 980 500GB|S12345|2B4QFXO7|Samsung|/sys/devices/pci0000:00/0000:00:1d.0/nvme/nvme0/nvme0n1
            @@PARTS
            P|nvme0n1p1|nvme0n1|1
            P|nvme0n1p2|nvme0n1|2
            @@MOUNTS
            /dev/nvme0n1p2 / ext4 rw,relatime 0 0
            /dev/nvme0n1p1 /boot/efi vfat rw 0 0
            tmpfs /run tmpfs rw 0 0
            @@SYSFS_NET
            N|eth0|aa:bb:cc:dd:ee:ff|1000|1500|up
            @@POWER_SUPPLY
            PS|BAT0|type|Battery
            PS|BAT0|status|Discharging
            PS|BAT0|capacity|80
            PS|BAT0|voltage_now|12000000
            PS|BAT0|energy_full|45000000
            PS|BAT0|energy_full_design|50000000
            PS|BAT0|cycle_count|42
            PS|BAT0|technology|Li-poly
            PS|BAT0|manufacturer|LGC
            PS|BAT0|model_name|5B10W138
            PS|BAT0|serial_number|4844
            PS|BAT0|temp|295
            PS|BAT0|power_now|9000000
            PS|BAT0|energy_now|36000000
            @@LSPCI
            01:00.0 VGA compatible controller [0300]: NVIDIA Corporation TU117M [GeForce GTX 1650] [10de:1f91] (rev a1)
            @@NVIDIA
            NVIDIA GeForce GTX 1650, 00000000:01:00.0, 560.94, 4096, 1793, 12, 27, 45, 30.5, 75.00, 300, 2130, 405, 6001
            @@SMART
            SM|nvme0n1|{"model_name":"Samsung SSD 980 500GB","serial_number":"S12345","firmware_version":"2B4QFXO7","smart_status":{"passed":true},"temperature":{"current":38},"power_cycle_count":77,"power_on_time":{"hours":1234},"logical_block_size":512,"physical_block_size":4096,"nvme_smart_health_information_log":{"critical_warning":0,"temperature":311,"available_spare":100,"available_spare_threshold":10,"percentage_used":3,"data_units_read":12345,"data_units_written":6789,"host_read_commands":100,"host_write_commands":200,"controller_busy_time":300,"power_cycles":77,"power_on_hours":1234,"unsafe_shutdowns":5,"media_errors":1,"num_err_log_entries":2,"warning_temp_time":3,"critical_comp_time":0,"temp_sensor_1":311,"temp_sensor_2":312,"thermal_mgmt_t1_transitions":4,"thermal_mgmt_t2_transitions":5,"thermal_mgmt_t1_total_time":6,"thermal_mgmt_t2_total_time":7}}
            @@END
            """;

    private static final String LINUX_LSBLK_DUMP = """
            @@TS_A
            1000000000
            @@A_STAT
            cpu  100 0 100 800 0 0 0 0 0 0
            @@A_DISKSTATS
             253       0 vda 100 0 2000 50 50 0 1000 30 0 100 120 0 0 0 0 0 0
            @@A_NETDEV
            @@A_RAPL
            @@A_CPUFREQ
            @@TS_B
            1500000000
            @@B_STAT
            cpu  150 0 150 850 0 0 0 0 0 0
            @@B_DISKSTATS
             253       0 vda 110 0 2200 60 55 0 1100 35 0 110 130 0 0 0 0 0 0
            @@B_NETDEV
            @@B_RAPL
            @@B_CPUFREQ
            @@BLOCK
            B|vda|85899345920|1|512|512||||0x1af4|/sys/devices/pci0000:00/0000:00:0a.0/virtio3/block/vda
            L|vda|1a57798688631c9fb20d|||gpt
            @@PARTS
            P|vda1|vda|1
            P|vda2|vda|2
            P|vda3|vda|3
            @@MOUNTS
            /dev/vda2 /boot ext4 rw 0 0
            /dev/mapper/ubuntu--vg-ubuntu--lv / ext4 rw 0 0
            @@LSBLK
            vda
            vda1 vda
            vda2 vda /boot
            vda3 vda
            ubuntu--vg-ubuntu--lv vda3 /
            @@END
            """;

    private static final String MAC_DUMP = """
            @@SYSCTL
            K|hw.memsize|17179869184
            K|hw.pagesize|16384
            K|hw.logicalcpu|8
            K|hw.physicalcpu|8
            K|hw.packages|1
            K|hw.l1icachesize|131072
            K|hw.l1dcachesize|65536
            K|hw.l2cachesize|4194304
            K|machdep.cpu.brand_string|Apple M2
            K|machdep.cpu.vendor|
            K|machdep.cpu.features|FPU VME DE PSE TSC SSE4.1
            K|machdep.cpu.leaf7_features|AVX2 BMI1
            K|kern.hv_support|1
            K|vm.swapusage|total = 2048.00M  used = 512.00M  free = 1536.00M  (encrypted)
            @@TOP
            CPU usage: 12.50% user, 6.25% sys, 81.25% idle
            PhysMem: 8000M used (2000M wired), 1000M unused.
            @@PS
            123.4
            @@VMSTAT
            Mach Virtual Memory Statistics: (page size of 16384 bytes)
            Pages free:                               100000.
            Pages active:                             300000.
            Pages inactive:                           200000.
            Pages speculative:                         10000.
            Pages wired down:                          80000.
            Pages purgeable:                            5000.
            Pages occupied by compressor:              40000.
            File-backed pages:                        180000.
            Anonymous pages:                          120000.
            @@TS_A
            1700000000
            @@NET_A
            Name  Mtu   Network       Address            Ipkts Ierrs    Ibytes    Opkts Oerrs     Obytes  Coll
            en0   1500  <Link#4>    aa:bb:cc:dd:ee:ff  1000     0    100000     2000     0     200000     0
            en0   1500  fe80::1%lo0 fe80:1::1          1000     0    100000     2000     0     200000     0
            lo0   16384 <Link#1>                         100     0      5000      100     0       5000     0
            @@IOREG_A
            +-o APPLE SSD AP0512Q  <class IOBlockStorageDriver, registered, matched, active, busy 0 (10 ms), retain 8>
                {
                  "Statistics" = 12345
                    {
                      "Bytes (Read)" = 1000000
                      "Bytes (Write)" = 2000000
                      "Operations (Read)" = 100
                      "Operations (Write)" = 200
                    }
                }
            @@TS_B
            1700000001
            @@NET_B
            Name  Mtu   Network       Address            Ipkts Ierrs    Ibytes    Opkts Oerrs     Obytes  Coll
            en0   1500  <Link#4>    aa:bb:cc:dd:ee:ff  2000     0    200000     3000     0     400000     0
            lo0   16384 <Link#1>                         100     0      5000      100     0       5000     0
            @@IOREG_B
            +-o APPLE SSD AP0512Q  <class IOBlockStorageDriver, registered, matched, active, busy 0 (10 ms), retain 8>
                {
                  "Statistics" = 12345
                    {
                      "Bytes (Read)" = 1500000
                      "Bytes (Write)" = 2600000
                      "Operations (Read)" = 150
                      "Operations (Write)" = 260
                    }
                }
            @@DF
            Filesystem     1024-blocks      Used Available Capacity  Mounted on
            /dev/disk3s1s1   482797652  10233412 387110264     3%    /
            devfs                 200       200         0   100%    /dev
            /dev/disk3s5   482797652 300000000 100000000    75%    /System/Volumes/Data
            map auto_home           0         0         0   100%    /System/Volumes/Data/home
            @@DISKINFO
            DI|disk0
               Device Identifier:        disk0
               Device / Media Name:      APPLE SSD AP0512Q
               Protocol:                 Apple Fabric
               SMART Status:             Verified
               Disk Size:                500.3 GB (500,277,792,768 bytes)
               Solid State:              Yes
               Partition Type:           GUID_partition_scheme
            DI|disk3
               Device Identifier:        disk3
               Virtual:                  Yes
            @@GPU
            Graphics/Displays:

                Apple M2:

                  Chipset Model: Apple M2
                  Type: GPU
                  Bus: Built-In
                  Vendor: Apple (0x106b)
                  Metal Support: Metal 3
                  VRAM (Total): 8 GB
            @@BATT
            Now drawing from 'Battery Power'
             -InternalBattery-0 (id=1234567)\t80%; discharging; 4:12 remaining present: true
            @@SMARTBATT
                  "CurrentCapacity" = 80
                  "MaxCapacity" = 100
                  "DesignCapacity" = 120
                  "CycleCount" = 321
                  "Temperature" = 3030
                  "Voltage" = 12000
                  "IsCharging" = No
                  "ExternalConnected" = No
                  "TimeRemaining" = 240
                  "DeviceName" = "bq20z451"
                  "BatterySerialNumber" = "C0123456789"
            @@SMART
            @@POWER
            CPU die temperature: 45.20 C
            CPU Power: 12300 mW
            @@END
            """;

    private static HostPerfCollector collector(String alias) {
        HostPerfCollector collector = ServiceProvider.of(HostPerfCollector.class).getExtension(alias);
        assertNotNull(collector, alias + " 采集器必须已注册");
        return collector;
    }

    private static HostPerfContext context(String platform, String dump) {
        SystemInfoProvider provider = (SystemInfoProvider) Proxy.newProxyInstance(
                HostPerfCollectorPortalTest.class.getClassLoader(),
                new Class<?>[]{SystemInfoProvider.class}, (proxy, method, args) -> {
                    if ("exec".equals(method.getName())) {
                        return dump;
                    }
                    if ("platform".equals(method.getName())) {
                        return platform;
                    }
                    Class<?> rt = method.getReturnType();
                    if (rt == boolean.class) {
                        return false;
                    }
                    if (rt == int.class) {
                        return 0;
                    }
                    if (rt == long.class) {
                        return 0L;
                    }
                    if (List.class.isAssignableFrom(rt)) {
                        return List.of();
                    }
                    if (rt == String.class) {
                        return "";
                    }
                    return null;
                });
        return HostPerfContext.remote(new MsServerHost(), provider, platform);
    }

    private static PerfSnapshotVO collectLinux(String dump) {
        HostPerfCollector collector = collector("linux-shell");
        HostPerfContext ctx = context(HostPlatforms.LINUX, dump);
        assertTrue(collector.supports(ctx), "linux-shell 应支持远程 Linux 上下文");
        try {
            return collector.collect(ctx);
        } catch (Exception e) {
            throw new AssertionError("linux-shell 采集失败: " + e.getMessage(), e);
        }
    }

    private static PerfSnapshotVO collectMac(String dump) {
        HostPerfCollector collector = collector("macos-shell");
        HostPerfContext ctx = context(HostPlatforms.MACOS, dump);
        assertTrue(collector.supports(ctx), "macos-shell 应支持远程 macOS 上下文");
        try {
            return collector.collect(ctx);
        } catch (Exception e) {
            throw new AssertionError("macos-shell 采集失败: " + e.getMessage(), e);
        }
    }

    @Test
    void linuxCollectorParsesCpuSpecsCountersAndPower() {
        PerfSnapshotVO snap = collectLinux(LINUX_DUMP);
        assertEquals("remote-linux", snap.getSource());
        PerfSnapshotVO.Cpu cpu = snap.getCpu();
        assertNotNull(cpu);
        assertEquals("GenuineIntel", cpu.getVendor());
        assertEquals("0x6", cpu.getFamily());
        assertEquals("0x9E", cpu.getModel());
        assertEquals("13", cpu.getStepping());
        assertEquals("0xDE", cpu.getMicrocode());
        assertEquals(1, cpu.getSockets());
        assertEquals(2, cpu.getPhysicalCores());
        assertEquals(2, cpu.getLogicalCores());
        assertEquals(Boolean.TRUE, cpu.getVirtualization());
        assertEquals(64L, cpu.getL1Kb());
        assertEquals(256L, cpu.getL2Kb());
        assertEquals(12288L, cpu.getL3Kb());
        assertTrue(cpu.getInstructionSets().contains("avx2"));
        assertEquals(3600.0, cpu.getBaseMhz(), 0.01);
        assertEquals(4500.0, cpu.getMaxFreqMhz(), 0.01);
        assertEquals(3100.0, cpu.getCurrentMhz(), 0.01);
        assertEquals(3100.0, cpu.getAvgFreqMhz(), 0.01);
        assertEquals(9.3, cpu.getKernelPercent(), 0.05);
        assertEquals(2, cpu.getCoreUsage().size());
        assertEquals(25.6, cpu.getCoreUsage().get(0), 0.05);
        assertEquals(25.4, cpu.getCoreUsage().get(1), 0.05);
        assertEquals(9.4, cpu.getCoreKernel().get(0), 0.05);
        assertEquals(41.0, cpu.getTemperatureC(), 0.01);
        assertEquals(2, cpu.getCoreTempsC().size());
        assertEquals(39.0, cpu.getCoreTempsC().get(0), 0.01);
        assertEquals(100.0, cpu.getTemperatureLimitC(), 0.01);
        assertEquals(1.25, cpu.getCoreVoltageV(), 0.001);
        assertEquals(21.0, cpu.getPowerW(), 0.05);
        assertEquals(65.0, cpu.getPl1W(), 0.01);
        assertEquals(28000L, cpu.getPl1TimeWindowMs());
        assertEquals(120.0, cpu.getPl2W(), 0.01);
        assertEquals(2800L, cpu.getPl2TimeWindowMs());
    }

    @Test
    void linuxCollectorParsesMemoryBreakdown() {
        PerfSnapshotVO.Memory mem = collectLinux(LINUX_DUMP).getMemory();
        assertNotNull(mem);
        assertEquals(16384000L * 1024, mem.getTotalBytes());
        assertEquals(8192000L * 1024, mem.getAvailableBytes());
        assertEquals(2048000L * 1024, mem.getFreeBytes());
        assertEquals((4096000L + 512000L) * 1024, mem.getCacheBytes());
        assertEquals((8192000L - 2048000L) * 1024, mem.getStandbyBytes());
        assertEquals(1000L * 1024, mem.getModifiedBytes());
        assertEquals(6000000L * 1024, mem.getCommittedBytes());
        assertEquals(8000000L * 1024, mem.getCommitLimitBytes());
        assertEquals(768000L * 1024, mem.getPoolPagedBytes());
        assertEquals(256000L * 1024, mem.getPoolNonpagedBytes());
        assertEquals(128000L * 1024, mem.getCompressedBytes());
        assertNull(mem.getHardwareReservedBytes());
    }

    @Test
    void linuxCollectorParsesDiskCountersAndNvmeSmart() {
        PerfSnapshotVO snap = collectLinux(LINUX_DUMP);
        assertEquals(1, snap.getDisks().size());
        PerfSnapshotVO.Disk d = snap.getDisks().get(0);
        assertEquals(0, d.getIndex());
        assertEquals("nvme0n1", d.getDevice());
        assertEquals("Samsung SSD 980 500GB", d.getModel());
        assertEquals("S12345", d.getSerial());
        assertEquals("2B4QFXO7", d.getFirmware());
        assertEquals("NVMe", d.getBusType());
        assertEquals("SSD", d.getMediaType());
        assertEquals(500107862016L, d.getSizeBytes());
        assertEquals(512L, d.getLogicalSectorBytes());
        assertEquals(4096L, d.getPhysicalSectorBytes());
        assertEquals(2, d.getVolumes().size());
        assertTrue(d.getVolumes().contains("/"));
        assertTrue(d.getVolumes().contains("/boot/efi"));
        assertEquals(1000.0, d.getReadKbps(), 0.5);
        assertEquals(1000.0, d.getWriteKbps(), 0.5);
        assertEquals(100.0, d.getActivePercent(), 0.1);
        assertEquals(6.25, d.getAvgResponseMs(), 0.01);
        assertEquals(3000L * 512, d.getReadTotalBytes());
        assertEquals(2000L * 512, d.getWriteTotalBytes());
        assertEquals("Healthy", d.getHealth());
        assertEquals(38.0, d.getTemperatureC(), 0.01);
        assertEquals(3.0, d.getWearPercent(), 0.01);
        assertEquals(1234L, d.getPowerOnHours());
        assertEquals(77L, d.getPowerCycles());
        assertEquals(5L, d.getUnsafeShutdowns());
        assertEquals(100.0, d.getSparePercent(), 0.01);
        assertEquals(10.0, d.getSpareThresholdPercent(), 0.01);
        assertEquals(1L, d.getMediaErrors());
        assertEquals(2L, d.getErrorLogEntries());
        assertEquals(300L, d.getControllerBusyMinutes());
        assertEquals(100L, d.getHostReadCommands());
        assertEquals(200L, d.getHostWriteCommands());
        assertEquals(12345L, d.getDataUnitsRead());
        assertEquals(6789L, d.getDataUnitsWritten());
        assertEquals(37.9, d.getSensor1C(), 0.05);
        assertEquals(38.9, d.getSensor2C(), 0.05);
        assertEquals(3L, d.getWarningTempTimeMin());
        assertEquals(0L, d.getCriticalTempTimeMin());
        assertEquals(4L, d.getThermalMgmtT1Transitions());
        assertEquals(5L, d.getThermalMgmtT2Transitions());
        assertEquals(6L, d.getThermalMgmtT1TimeMin());
        assertEquals(7L, d.getThermalMgmtT2TimeMin());
    }

    @Test
    void linuxCollectorParsesNvidiaGpuTelemetry() {
        PerfSnapshotVO snap = collectLinux(LINUX_DUMP);
        assertEquals(1, snap.getGpus().size());
        PerfSnapshotVO.Gpu g = snap.getGpus().get(0);
        assertEquals("NVIDIA GeForce GTX 1650", g.getName());
        assertEquals("NVIDIA", g.getVendor());
        assertEquals("560.94", g.getDriverVersion());
        assertEquals(4096L * 1048576, g.getMemoryTotal());
        assertEquals(1793L * 1048576, g.getMemoryUsed());
        assertEquals(12.0, g.getUsagePercent(), 0.01);
        assertEquals(27.0, g.getTemperatureC(), 0.01);
        assertEquals(45.0, g.getFanPercent(), 0.01);
        assertEquals(30.5, g.getPowerW(), 0.01);
        assertEquals(75.0, g.getPowerLimitW(), 0.01);
        assertEquals(300.0, g.getCoreFreqMhz(), 0.01);
        assertEquals(2130.0, g.getMaxCoreFreqMhz(), 0.01);
        assertEquals(405.0, g.getMemFreqMhz(), 0.01);
        assertEquals(6001.0, g.getMaxMemFreqMhz(), 0.01);
        assertEquals(1, g.getEngines().size());
        assertEquals("GPU", g.getEngines().get(0).getType());
        assertEquals(12.0, g.getEngines().get(0).getUtilization(), 0.01);
    }

    @Test
    void linuxCollectorParsesBatteryAndNetwork() {
        PerfSnapshotVO snap = collectLinux(LINUX_DUMP);
        assertEquals(1, snap.getBatteries().size());
        PerfSnapshotVO.Battery b = snap.getBatteries().get(0);
        assertEquals("5B10W138", b.getName());
        assertEquals(80.0, b.getPercentage(), 0.01);
        assertEquals("discharging", b.getState());
        assertEquals(12.0, b.getVoltageV(), 0.001);
        assertEquals(45000.0, b.getFullChargeMah(), 0.1);
        assertEquals(50000.0, b.getDesignMah(), 0.1);
        assertEquals(42, b.getCycleCount());
        assertEquals(29.5, b.getTemperatureC(), 0.01);
        assertEquals("Li-poly", b.getChemistry());
        assertEquals("LGC", b.getManufacturer());
        assertEquals("4844", b.getSerial());
        assertEquals(14400L, b.getTimeToEmptySec());
        assertNull(b.getTimeToFullSec());
        assertEquals(1, snap.getNets().size());
        PerfSnapshotVO.Net net = snap.getNets().get(0);
        assertEquals("eth0", net.getName());
        assertEquals(200.0, net.getRxKbps(), 0.01);
        assertEquals(100.0, net.getTxKbps(), 0.01);
    }

    @Test
    void linuxCollectorParsesLsblkFallbackForVirtioDiskAndLvmVolumes() {
        PerfSnapshotVO snap = collectLinux(LINUX_LSBLK_DUMP);
        assertEquals(1, snap.getDisks().size());
        PerfSnapshotVO.Disk d = snap.getDisks().get(0);
        assertEquals("vda", d.getDevice());
        assertEquals("1a57798688631c9fb20d", d.getSerial());
        assertNull(d.getModel());
        assertNull(d.getFirmware());
        assertEquals("GPT", d.getPartitionStyle());
        assertEquals("Virtual", d.getBusType());
        assertNull(d.getMediaType());
        assertEquals(List.of("/", "/boot"), d.getVolumes());
        // 两次采样 io_ms 100 → 110，间隔 0.5s：活跃时间占比 10ms / 500ms = 2.0%
        assertEquals(2.0, d.getActivePercent(), 0.1);
    }

    @Test
    void incompleteProbeOutputIsRejectedByCollectors() {
        HostPerfCollector linux = collector("linux-shell");
        IllegalStateException linuxError = assertThrows(IllegalStateException.class,
                () -> linux.collect(context(HostPlatforms.LINUX, "")),
                "Linux 探针输出缺少 @@END 必须显式失败，不得伪造空快照");
        assertTrue(linuxError.getMessage().contains("未返回完整分区"), linuxError.getMessage());

        HostPerfCollector mac = collector("macos-shell");
        IllegalStateException macError = assertThrows(IllegalStateException.class,
                () -> mac.collect(context(HostPlatforms.MACOS, "partial")),
                "macOS 探针输出缺少 @@END 必须显式失败，不得伪造空快照");
        assertTrue(macError.getMessage().contains("未返回完整分区"), macError.getMessage());
    }

    @Test
    void shellArgumentQuotingEscapesSingleQuotes() {
        assertEquals("'abc'", HostPerfService.shQuote("abc"));
        assertEquals("'a'\\''b'", HostPerfService.shQuote("a'b"));
    }

    @Test
    void macCollectorParsesCpuAndMemory() {
        PerfSnapshotVO snap = collectMac(MAC_DUMP);
        assertEquals("remote-macos", snap.getSource());
        PerfSnapshotVO.Cpu cpu = snap.getCpu();
        assertNotNull(cpu);
        assertEquals("Apple", cpu.getVendor());
        assertEquals(Integer.valueOf(8), cpu.getLogicalCores());
        assertEquals(Integer.valueOf(8), cpu.getPhysicalCores());
        assertEquals(Integer.valueOf(1), cpu.getSockets());
        assertEquals(Long.valueOf(192), cpu.getL1Kb());
        assertEquals(Long.valueOf(4096), cpu.getL2Kb());
        assertNull(cpu.getL3Kb());
        assertEquals(Boolean.TRUE, cpu.getVirtualization());
        assertTrue(cpu.getInstructionSets().contains("fpu"));
        assertTrue(cpu.getInstructionSets().contains("sse4_1"));
        assertTrue(cpu.getInstructionSets().contains("avx2"));
        assertEquals(6.25, cpu.getKernelPercent(), 0.01);
        assertEquals(15.4, cpu.getCoreUsage().get(0), 0.05);
        assertEquals(45.2, cpu.getTemperatureC(), 0.01);
        assertEquals(12.3, cpu.getPowerW(), 0.01);

        PerfSnapshotVO.Memory mem = snap.getMemory();
        assertNotNull(mem);
        assertEquals(17179869184L, mem.getTotalBytes());
        assertEquals(100000L * 16384, mem.getFreeBytes());
        assertEquals(315000L * 16384, mem.getAvailableBytes());
        assertEquals(40000L * 16384, mem.getCompressedBytes());
        assertEquals(240000L * 16384, mem.getCommittedBytes());
        assertEquals(17179869184L + 2048L * 1024 * 1024, mem.getCommitLimitBytes());
    }

    @Test
    void macCollectorParsesDisksGpusBatteriesAndNets() {
        PerfSnapshotVO snap = collectMac(MAC_DUMP);
        assertEquals(1, snap.getDisks().size());
        PerfSnapshotVO.Disk d = snap.getDisks().get(0);
        assertEquals("disk0", d.getDevice());
        assertEquals("APPLE SSD AP0512Q", d.getModel());
        assertEquals("NVMe", d.getBusType());
        assertEquals("SSD", d.getMediaType());
        assertEquals("Verified", d.getHealth());
        assertEquals("GPT", d.getPartitionStyle());
        assertEquals(500277792768L, d.getSizeBytes());
        assertTrue(d.getVolumes().contains("/"));
        assertEquals(1500000L, d.getReadTotalBytes());
        assertEquals(2600000L, d.getWriteTotalBytes());
        assertEquals(500000.0 / 1024.0, d.getReadKbps(), 0.2);
        assertEquals(600000.0 / 1024.0, d.getWriteKbps(), 0.2);

        assertEquals(1, snap.getGpus().size());
        PerfSnapshotVO.Gpu g = snap.getGpus().get(0);
        assertEquals("Apple M2", g.getName());
        assertEquals("Apple", g.getVendor());
        assertEquals(8L * 1024 * 1024 * 1024, g.getMemoryTotal());

        assertEquals(1, snap.getBatteries().size());
        PerfSnapshotVO.Battery b = snap.getBatteries().get(0);
        assertEquals(80.0, b.getPercentage(), 0.01);
        assertEquals("discharging", b.getState());
        assertEquals(100.0, b.getFullChargeMah(), 0.01);
        assertEquals(120.0, b.getDesignMah(), 0.01);
        assertEquals(Integer.valueOf(321), b.getCycleCount());
        assertEquals(30.3, b.getTemperatureC(), 0.05);
        assertEquals(12.0, b.getVoltageV(), 0.001);
        assertEquals(14400L, b.getTimeToEmptySec());

        assertEquals(2, snap.getNets().size());
        PerfSnapshotVO.Net en0 = snap.getNets().stream().filter(n -> "en0".equals(n.getName())).findFirst().orElseThrow();
        assertEquals(800.0, en0.getRxKbps(), 0.5);
        assertEquals(1600.0, en0.getTxKbps(), 0.5);
    }
}
