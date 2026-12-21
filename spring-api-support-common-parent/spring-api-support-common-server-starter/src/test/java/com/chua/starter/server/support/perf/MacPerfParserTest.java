package com.chua.starter.server.support.perf;

import com.chua.starter.server.support.model.PerfSnapshotVO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link MacPerfParser} 样例文本单测：覆盖 sysctl / top / ps / vm_stat / netstat / ioreg /
 * diskutil / system_profiler / pmset / AppleSmartBattery / powermetrics 的解析口径。
 */
class MacPerfParserTest {

    private static final String DUMP = """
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

    @Test
    void parsesCpuAndMemory() {
        PerfSnapshotVO snap = MacPerfParser.parse(DUMP, "remote-macos");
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
    void parsesDisksGpusBatteriesAndNets() {
        PerfSnapshotVO snap = MacPerfParser.parse(DUMP, "remote-macos");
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

    @Test
    void emptyDumpYieldsEmptySnapshotWithoutThrowing() {
        PerfSnapshotVO snap = MacPerfParser.parse("", "remote-macos");
        assertEquals("remote-macos", snap.getSource());
        assertNull(snap.getCpu());
        assertNull(snap.getMemory());
        assertTrue(snap.getDisks().isEmpty());
        assertTrue(snap.getGpus().isEmpty());
        assertTrue(snap.getBatteries().isEmpty());
    }
}
