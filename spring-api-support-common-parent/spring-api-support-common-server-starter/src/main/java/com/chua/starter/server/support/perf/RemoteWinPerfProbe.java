package com.chua.starter.server.support.perf;

/**
 * 远程 Windows 性能探针脚本（单次执行 PowerShell，输出一行 JSON）。
 *
 * <p>结构与本机常驻脚本 {@code win-perf-agent.ps1} 的 {@code PerfSnapshotVO} 对齐：
 * 处理器规格与计数器、内存计数器、物理磁盘计数器与介质信息、GPU 引擎利用率与厂商工具读数
 * （nvidia-smi）、电池、每个网络接口吞吐。所有段落各自 {@code try/catch}，取不到保持 {@code null}；
 * 输出以 {@code ConvertTo-Json -Depth 6 -Compress} 单行打印，Java 侧按首个 '{' 截取后反序列化。</p>
 *
 * <p>磁盘元数据走 {@code root/Microsoft/Windows/Storage} 命名空间的 CIM 类
 * （{@code MSFT_PhysicalDisk} / {@code MSFT_Disk} / {@code MSFT_Partition} /
 * {@code MSFT_StorageReliabilityCounter}），不加载 Storage 模块的 cmdlet——
 * {@code Get-PhysicalDisk} / {@code Get-Disk} 在新进程里首次调用各要 7~8 秒，会让一次远程探针超过 20 秒。
 * 无管理员权限时存储可靠性计数器为空，属正常权限降级。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public final class RemoteWinPerfProbe {

    /**
     * 单次采集脚本正文
     */
    public static final String SCRIPT;

    static {
        SCRIPT = """
                $ErrorActionPreference='SilentlyContinue'; $ProgressPreference='SilentlyContinue'
                [Console]::OutputEncoding=[System.Text.Encoding]::UTF8
                function Num($v){ if($null -eq $v){ return $null }; $s="$v".Trim(); if($s -eq '' -or $s -eq 'N/A' -or $s -eq '[N/A]'){ return $null }; try { return [double]$s } catch { return $null } }
                $out=[ordered]@{ source='remote-windows'; collectedAt=(Get-Date).ToString('yyyy-MM-ddTHH:mm:ss') }

                # ---- CPU ----
                $cpu=[ordered]@{ vendor=$null; family=$null; model=$null; stepping=$null; microcode=$null; sockets=$null; physicalCores=$null; logicalCores=$null; baseMhz=$null; virtualization=$null; l1Kb=$null; l2Kb=$null; l3Kb=$null; kernelPercent=$null; coreUsage=@(); coreKernel=@(); temperatureLimitC=$null; currentMhz=$null; avgFreqMhz=$null; maxFreqMhz=$null; powerW=$null; pl1W=$null; pl2W=$null; pl1TimeWindowMs=$null; pl2TimeWindowMs=$null; tdpW=$null; coreVoltageV=$null; ringFreqMhz=$null; ringMaxFreqMhz=$null; ringMinFreqMhz=$null; ringRatio=$null; avgEffectiveFreqMhz=$null; temperatureC=$null; coreTempsC=@(); instructionSets=@() }
                try {
                  $lim=$null
                  foreach($z in @(Get-CimInstance -Namespace root/wmi -ClassName MSAcpi_ThermalZoneTemperature -ErrorAction SilentlyContinue)){
                    $ct=0; if($null -ne $z.CriticalTripPoint){ $ct=[double]$z.CriticalTripPoint }
                    if($ct -gt 2731){ $c=[math]::Round($ct/10.0-273.15,1); if($c -ge 40 -and $c -le 130 -and ($null -eq $lim -or $c -lt $lim)){ $lim=$c } }
                    if($cpu.temperatureC -eq $null -and $null -ne $z.CurrentTemperature -and [double]$z.CurrentTemperature -gt 2731){ $cpu.temperatureC=[math]::Round([double]$z.CurrentTemperature/10.0-273.15,1) }
                  }
                  $cpu.temperatureLimitC=$lim
                  $cs=@(Get-CimInstance Win32_Processor -ErrorAction SilentlyContinue)
                  if($cs.Count -gt 0){
                    $c0=$cs[0]
                    if($c0.Manufacturer){ $cpu.vendor="$($c0.Manufacturer)" }
                    if("$($c0.Description)" -match 'Family (\\d+) Model (\\d+) Stepping (\\d+)'){ $cpu.family=('0x{0:X}' -f [int]$matches[1]); $cpu.model=('0x{0:X}' -f [int]$matches[2]); $cpu.stepping="$($matches[3])" }
                    $cpu.sockets=$cs.Count
                    $ph=0; $lg=0; $vt=$false; $cur=0; $mn=0
                    foreach($c in $cs){
                      if($c.NumberOfCores){ $ph+=[int]$c.NumberOfCores }
                      if($c.NumberOfLogicalProcessors){ $lg+=[int]$c.NumberOfLogicalProcessors }
                      if($c.VirtualizationFirmwareEnabled -eq $true -or $c.VMMonitorModeExtensions -eq $true){ $vt=$true }
                      if($c.CurrentClockSpeed){ $cur+=[double]$c.CurrentClockSpeed; $mn++ }
                    }
                    if($ph -gt 0){ $cpu.physicalCores=$ph }
                    if($lg -gt 0){ $cpu.logicalCores=$lg }
                    if($c0.MaxClockSpeed){ $cpu.baseMhz=[double]$c0.MaxClockSpeed; $cpu.maxFreqMhz=[double]$c0.MaxClockSpeed }
                    if($mn -gt 0){ $cpu.currentMhz=[math]::Round($cur/$mn,1); $cpu.avgFreqMhz=$cpu.currentMhz }
                    $cpu.virtualization=$vt
                    $l1=0; $l2=0; $l3=0
                    foreach($cm in @(Get-CimInstance Win32_CacheMemory -ErrorAction SilentlyContinue)){
                      $sz=0; if($cm.InstalledSize){ $sz=[int64]$cm.InstalledSize } elseif($cm.MaxCacheSize){ $sz=[int64]$cm.MaxCacheSize }
                      switch([int]$cm.Level){ 3 { $l1+=$sz } 4 { $l2+=$sz } 5 { $l3+=$sz } }
                    }
                    if($l1 -gt 0){ $cpu.l1Kb=$l1 }
                    if($l2 -gt 0){ $cpu.l2Kb=$l2 } elseif($c0.L2CacheSize){ $cpu.l2Kb=[int64]$c0.L2CacheSize }
                    if($l3 -gt 0){ $cpu.l3Kb=$l3 } elseif($c0.L3CacheSize){ $cpu.l3Kb=[int64]$c0.L3CacheSize }
                    try { $reg=Get-ItemProperty 'HKLM:\\HARDWARE\\DESCRIPTION\\System\\CentralProcessor\\0' -ErrorAction Stop; $rev=$reg.'Update Revision'; if($rev -is [byte[]] -and $rev.Length -ge 8 -and [BitConverter]::ToUInt32($rev,0) -eq 0){ $cpu.microcode=('0x{0:X}' -f [BitConverter]::ToUInt32($rev,4)) } elseif($rev -is [byte[]] -and $rev.Length -ge 4){ $cpu.microcode=('0x{0:X}' -f [BitConverter]::ToUInt32($rev,0)) } } catch { }
                  }
                  $pp=@(Get-CimInstance Win32_PerfFormattedData_PerfOS_Processor -ErrorAction SilentlyContinue)
                  if($pp.Count -gt 0){
                    foreach($p in $pp){ if("$($p.Name)" -eq '_Total' -and $null -ne $p.PercentPrivilegedTime){ $cpu.kernelPercent=[double]$p.PercentPrivilegedTime } }
                    $cu=@(); $ck=@()
                    foreach($c in @($pp | Where-Object { "$($_.Name)" -match '^\\d+$' } | Sort-Object { [int]"$($_.Name)" })){
                      if($null -ne $c.PercentProcessorTime){ $cu+=[double]$c.PercentProcessorTime }
                      if($null -ne $c.PercentPrivilegedTime){ $ck+=[double]$c.PercentPrivilegedTime }
                    }
                    $cpu.coreUsage=$cu; $cpu.coreKernel=$ck
                  }
                } catch { }
                $out.cpu=$cpu

                # ---- 内存 ----
                $mem=[ordered]@{ totalBytes=$null; visibleBytes=$null; hardwareReservedBytes=$null; availableBytes=$null; cacheBytes=$null; committedBytes=$null; commitLimitBytes=$null; poolPagedBytes=$null; poolNonpagedBytes=$null; modifiedBytes=$null; standbyBytes=$null; freeBytes=$null; compressedBytes=$null }
                try {
                  $os=Get-CimInstance Win32_OperatingSystem -ErrorAction SilentlyContinue
                  $cs=Get-CimInstance Win32_ComputerSystem -ErrorAction SilentlyContinue
                  if($os -and $os.TotalVisibleMemorySize){ $mem.visibleBytes=[int64]$os.TotalVisibleMemorySize*1024 }
                  if($cs -and $cs.TotalPhysicalMemory){ $mem.totalBytes=[int64]$cs.TotalPhysicalMemory }
                  if($mem.totalBytes -and $mem.visibleBytes){ $r=$mem.totalBytes-$mem.visibleBytes; if($r -lt 0){ $r=0 }; $mem.hardwareReservedBytes=$r }
                  $mp=Get-CimInstance Win32_PerfFormattedData_PerfOS_Memory -ErrorAction SilentlyContinue
                  if($mp){
                    if($null -ne $mp.AvailableBytes){ $mem.availableBytes=[int64]$mp.AvailableBytes }
                    if($null -ne $mp.CacheBytes){ $mem.cacheBytes=[int64]$mp.CacheBytes }
                    if($null -ne $mp.CommittedBytes){ $mem.committedBytes=[int64]$mp.CommittedBytes }
                    if($null -ne $mp.CommitLimit){ $mem.commitLimitBytes=[int64]$mp.CommitLimit }
                    if($null -ne $mp.PoolPagedBytes){ $mem.poolPagedBytes=[int64]$mp.PoolPagedBytes }
                    if($null -ne $mp.PoolNonpagedBytes){ $mem.poolNonpagedBytes=[int64]$mp.PoolNonpagedBytes }
                    if($null -ne $mp.ModifiedPageListBytes){ $mem.modifiedBytes=[int64]$mp.ModifiedPageListBytes }
                    if($null -ne $mp.FreeAndZeroPageListBytes){ $mem.freeBytes=[int64]$mp.FreeAndZeroPageListBytes }
                    $sb=0; $hs=$false
                    foreach($n in 'StandbyCacheCoreBytes','StandbyCacheNormalPriorityBytes','StandbyCacheReserveBytes'){ $v=$mp.$n; if($null -ne $v){ $sb+=[int64]$v; $hs=$true } }
                    if($hs){ $mem.standbyBytes=$sb }
                  }
                } catch { }
                $out.memory=$mem

                # ---- 物理磁盘（CIM 存储命名空间，避免加载 Storage 模块）----
                $disks=@()
                try {
                  $meta=@{}; $pds=@()
                  try { $pds=@(Get-CimInstance -Namespace root/Microsoft/Windows/Storage -ClassName MSFT_PhysicalDisk -ErrorAction SilentlyContinue) } catch { $pds=@() }
                  $rcMap=@{}
                  try { foreach($rc in @(Get-CimInstance -Namespace root/Microsoft/Windows/Storage -ClassName MSFT_StorageReliabilityCounter -ErrorAction SilentlyContinue)){ if($rc.DeviceId){ $rcMap["$($rc.DeviceId)"]=$rc } } } catch { }
                  foreach($x in $pds){
                    $idx=[int]"$($x.DeviceId)"
                    $mt="$($x.MediaType)"; if($mt -eq '3'){ $mt='HDD' } elseif($mt -eq '4'){ $mt='SSD' } else { $mt=$null }
                    $btnMap=@{ 17='NVMe'; 11='SATA'; 7='USB'; 10='SAS'; 8='RAID'; 14='Virtual' }; $btn=$btnMap[[int]$x.BusType]
                    $hs=$null; $hv=[int]$x.HealthStatus; if($hv -eq 0){ $hs='Healthy' } elseif($hv -eq 1){ $hs='Warning' } elseif($hv -eq 2){ $hs='Unhealthy' }
                    $sz=$null; if($x.Size){ $sz=[int64]$x.Size }
                    $lg=$null; if($x.LogicalSectorSize){ $lg=[int64]$x.LogicalSectorSize }
                    $ph=$null; if($x.PhysicalSectorSize){ $ph=[int64]$x.PhysicalSectorSize }
                    $meta[$idx]=@{ device="PhysicalDrive$idx"; model=$null; firmware=$null; serial=$null; busType=$btn; mediaType=$mt; sizeBytes=$sz; health=$hs; partitionStyle=$null; volumes=@(); logical=$lg; physical=$ph; rc=$rcMap["$($x.DeviceId)"] }
                    if($x.FriendlyName){ $meta[$idx].model="$($x.FriendlyName)" }
                    if($x.FirmwareVersion){ $meta[$idx].firmware="$($x.FirmwareVersion)" }
                    if($x.SerialNumber -and "$($x.SerialNumber)".Trim()){ $meta[$idx].serial=("$($x.SerialNumber)").Trim() }
                  }
                  try {
                    foreach($g in @(Get-CimInstance -Namespace root/Microsoft/Windows/Storage -ClassName MSFT_Disk -ErrorAction SilentlyContinue)){
                      $num=[int]$g.Number
                      if(-not $meta.ContainsKey($num)){ $meta[$num]=@{ device="PhysicalDrive$num"; model=$null; firmware=$null; serial=$null; busType=$null; mediaType=$null; sizeBytes=$null; health=$null; partitionStyle=$null; volumes=@(); logical=$null; physical=$null; rc=$null } }
                      $e=$meta[$num]
                      if(-not $e.model -and $g.FriendlyName){ $e.model="$($g.FriendlyName)" }
                      if(-not $e.serial -and $g.SerialNumber -and "$($g.SerialNumber)".Trim()){ $e.serial=("$($g.SerialNumber)").Trim() }
                      if(-not $e.sizeBytes -and $g.Size){ $e.sizeBytes=[int64]$g.Size }
                      if($g.PartitionStyle -eq 2){ $e.partitionStyle='GPT' } elseif($g.PartitionStyle -eq 1){ $e.partitionStyle='MBR' }
                      if(-not $e.logical -and $g.LogicalSectorSize){ $e.logical=[int64]$g.LogicalSectorSize }
                      if(-not $e.physical -and $g.PhysicalSectorSize){ $e.physical=[int64]$g.PhysicalSectorSize }
                    }
                  } catch { }
                  try {
                    foreach($pt in @(Get-CimInstance -Namespace root/Microsoft/Windows/Storage -ClassName MSFT_Partition -ErrorAction SilentlyContinue)){
                      $num=[int]$pt.DiskNumber; if($meta.ContainsKey($num) -and $pt.DriveLetter){ $dl="$($pt.DriveLetter):"; if($meta[$num].volumes -notcontains $dl){ $meta[$num].volumes += $dl } }
                    }
                  } catch { }
                  $perf=@(Get-CimInstance Win32_PerfFormattedData_PerfDisk_PhysicalDisk -ErrorAction SilentlyContinue)
                  $raw=@(Get-CimInstance Win32_PerfRawData_PerfDisk_PhysicalDisk -ErrorAction SilentlyContinue)
                  foreach($pd in $perf){
                    $pn="$($pd.Name)"; if($pn -eq '_Total'){ continue }; if($pn -notmatch '^(\\d+)\\s*(.*)$'){ continue }
                    $idx=[int]$matches[1]
                    $vols=@(); if($matches[2]){ $vols=@($matches[2].Trim() -split '\\s+' | Where-Object { $_ }) }
                    $d=[ordered]@{ index=$idx; device="PhysicalDrive$idx"; model=$null; firmware=$null; serial=$null; busType=$null; mediaType=$null; sizeBytes=$null; health=$null; partitionStyle=$null; volumes=@(); activePercent=$null; avgResponseMs=$null; readKbps=$null; writeKbps=$null; readTotalBytes=$null; writeTotalBytes=$null; temperatureC=$null; temperatureMaxC=$null; criticalTemperatureC=$null; wearPercent=$null; powerOnHours=$null; powerCycles=$null; unsafeShutdowns=$null; sparePercent=$null; spareThresholdPercent=$null; readErrorsUncorrected=$null; writeErrorsUncorrected=$null; mediaErrors=$null; errorLogEntries=$null; controllerBusyMinutes=$null; hostReadCommands=$null; hostWriteCommands=$null; dataUnitsRead=$null; dataUnitsWritten=$null; sensor1C=$null; sensor2C=$null; warningTempTimeMin=$null; criticalTempTimeMin=$null; thermalMgmtT1Transitions=$null; thermalMgmtT2Transitions=$null; thermalMgmtT1TimeMin=$null; thermalMgmtT2TimeMin=$null; logicalSectorBytes=$null; physicalSectorBytes=$null }
                    if($meta.ContainsKey($idx)){
                      $m=$meta[$idx]; $d.model=$m.model; $d.firmware=$m.firmware; $d.serial=$m.serial; $d.busType=$m.busType; $d.mediaType=$m.mediaType; $d.sizeBytes=$m.sizeBytes; $d.health=$m.health; $d.partitionStyle=$m.partitionStyle
                      if($null -ne $m.logical){ $d.logicalSectorBytes=[int64]$m.logical }; if($null -ne $m.physical){ $d.physicalSectorBytes=[int64]$m.physical }
                      if($m.volumes.Count -gt 0){ $d.volumes=@($m.volumes) } elseif($vols.Count -gt 0){ $d.volumes=@($vols) }
                      $rr=$m.rc
                      if($rr){
                        if($null -ne $rr.Temperature -and [double]$rr.Temperature -gt 0){ $d.temperatureC=[double]$rr.Temperature }
                        if($null -ne $rr.TemperatureMax -and [double]$rr.TemperatureMax -gt 0){ $d.temperatureMaxC=[double]$rr.TemperatureMax }
                        if($null -ne $rr.Wear){ $d.wearPercent=[double]$rr.Wear }
                        if($null -ne $rr.PowerOnHours){ $d.powerOnHours=[int64]$rr.PowerOnHours }
                        if($null -ne $rr.StartStopCycleCount){ $d.powerCycles=[int64]$rr.StartStopCycleCount }
                        if($null -ne $rr.ReadErrorsUncorrected){ $d.readErrorsUncorrected=[double]$rr.ReadErrorsUncorrected }
                        if($null -ne $rr.WriteErrorsUncorrected){ $d.writeErrorsUncorrected=[double]$rr.WriteErrorsUncorrected }
                        if($null -ne $d.readErrorsUncorrected -or $null -ne $d.writeErrorsUncorrected){ $d.mediaErrors=[int64](([double]$d.readErrorsUncorrected) + ([double]$d.writeErrorsUncorrected)) }
                      }
                    } elseif($vols.Count -gt 0){ $d.volumes=@($vols) }
                    if($null -ne $pd.PercentDiskTime){ $d.activePercent=[math]::Min(100.0,[double]$pd.PercentDiskTime) }
                    if($null -ne $pd.AvgDisksecPerTransfer){ $d.avgResponseMs=[math]::Round([double]$pd.AvgDisksecPerTransfer*1000,3) }
                    if($null -ne $pd.DiskReadBytesPersec){ $d.readKbps=[math]::Round([double]$pd.DiskReadBytesPersec/1024,1) }
                    if($null -ne $pd.DiskWriteBytesPersec){ $d.writeKbps=[math]::Round([double]$pd.DiskWriteBytesPersec/1024,1) }
                    foreach($r in $raw){ if("$($r.Name)" -eq $pn){ if($null -ne $r.DiskReadBytesPersec){ $d.readTotalBytes=[int64]$r.DiskReadBytesPersec }; if($null -ne $r.DiskWriteBytesPersec){ $d.writeTotalBytes=[int64]$r.DiskWriteBytesPersec }; break } }
                    $disks += $d
                  }
                } catch { }
                $out.disks=$disks

                # ---- GPU ----
                $gpus=@()
                try {
                  $vcs=@(Get-CimInstance Win32_VideoController -ErrorAction SilentlyContinue)
                  $real=@($vcs | Where-Object { $_.Name -and ("$($_.Name)" -notmatch 'Oray|GameViewer|Virtual|Parsec|Remote|Basic Display|IddDriver|Mirror|Citrix|VMware|Hyper-V') })
                  if($real.Count -eq 0){ $real=@($vcs | Where-Object { $_.Name }) }
                  $ns=@()
                  try { $ns=@(& nvidia-smi --query-gpu=name,memory.total,memory.used,utilization.gpu,temperature.gpu,fan.speed,power.draw,power.limit,clocks.current.graphics,clocks.max.graphics,clocks.current.memory,clocks.max.memory --format=csv,noheader,nounits 2>$null) } catch { $ns=@() }
                  $ge=@(Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUEngine -ErrorAction SilentlyContinue)
                  $gm=@(Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUAdapterMemory -ErrorAction SilentlyContinue)
                  $agg=@{}; $mb=@{}
                  foreach($e in $ge){ $en="$($e.Name)"; $ix=$en.IndexOf('_engtype_'); if($ix -gt 0 -and $en.StartsWith('pid_')){ $ps=$en.Substring(0,$ix).Split('_'); if($ps.Length -ge 6){ $lu=$ps[3]+'_'+$ps[4]; $t=$en.Substring($ix+8); if(-not $t){ $t='Other' }; if(-not $agg.ContainsKey($lu)){ $agg[$lu]=@{ count=0; eng=@{} } }; $agg[$lu].count=[int]$agg[$lu].count+1; $u=0.0; if($null -ne $e.UtilizationPercentage){ $u=[double]$e.UtilizationPercentage }; if(-not $agg[$lu].eng.ContainsKey($t)){ $agg[$lu].eng[$t]=0.0 }; $agg[$lu].eng[$t]=[double]$agg[$lu].eng[$t]+$u } } }
                  foreach($m in $gm){ $mn="$($m.Name)"; if($mn.StartsWith('luid_')){ $ps=$mn.Split('_'); if($ps.Length -ge 4){ $lu=$ps[1]+'_'+$ps[2]; $dd=0; $ss=0; if($null -ne $m.DedicatedUsage){ $dd=[int64]$m.DedicatedUsage }; if($null -ne $m.SharedUsage){ $ss=[int64]$m.SharedUsage }; $mb[$lu]=@{ d=$dd; s=$ss } } } }
                  $pl=$null; $bs=-1; foreach($k in @($mb.Keys)){ $sc=[int64]$mb[$k].d+[int64]$mb[$k].s; if($sc -gt $bs){ $bs=$sc; $pl=$k } }
                  $engOut=@(); $gUse=$null; $ded=$null; $shr=$null
                  if($pl -and $agg.ContainsKey($pl)){ $em=$agg[$pl].eng; $sum=0.0; foreach($t in @($em.Keys | Sort-Object { [double]$em[$_] } -Descending)){ $val=[math]::Round([double]$em[$t],1); $engOut+=[ordered]@{ type=$t; utilization=$val }; $sum+=$val }; $gUse=[math]::Min(100.0,[math]::Round($sum,1)); if($mb.ContainsKey($pl)){ $ded=[int64]$mb[$pl].d; $shr=[int64]$mb[$pl].s } }
                  $ni=0
                  foreach($vc in $real){
                    $n="$($vc.Name)"; $vendor=$null
                    if($n -match 'NVIDIA|GeForce|Quadro|Tesla'){ $vendor='NVIDIA' } elseif($n -match 'AMD|Radeon'){ $vendor='AMD' } elseif($n -match 'Intel'){ $vendor='Intel' }
                    $dt=$null; if($vc.DriverDate){ try { $dt=([datetime]$vc.DriverDate).ToString('yyyy-MM-dd') } catch { } }
                    $g=[ordered]@{ name=$n; vendor=$vendor; driverVersion=$null; driverDate=$dt; usagePercent=$null; memoryTotal=$null; memoryUsed=$null; sharedUsed=$null; temperatureC=$null; maxTemperatureC=$null; fanPercent=$null; powerW=$null; powerLimitW=$null; coreFreqMhz=$null; maxCoreFreqMhz=$null; memFreqMhz=$null; maxMemFreqMhz=$null; directXVersion=$null; engines=@() }
                    if($vc.DriverVersion){ $g.driverVersion="$($vc.DriverVersion)" }
                    if($ni -eq 0){ $g.usagePercent=$gUse; $g.memoryUsed=$ded; $g.sharedUsed=$shr; $g.engines=$engOut }
                    if($vendor -eq 'NVIDIA' -and $ni -lt $ns.Count){
                      $f="$($ns[$ni])" -split ','
                      if($f.Count -ge 12){
                        $v=Num $f[1]; if($null -ne $v){ $g.memoryTotal=[int64]($v*1048576) }
                        $v=Num $f[2]; if($null -ne $v){ $g.memoryUsed=[int64]($v*1048576) }
                        $v=Num $f[3]; if($null -ne $v -and $null -eq $g.usagePercent){ $g.usagePercent=$v }
                        $g.temperatureC=Num $f[4]; $g.fanPercent=Num $f[5]; $g.powerW=Num $f[6]; $g.powerLimitW=Num $f[7]
                        $g.coreFreqMhz=Num $f[8]; $g.maxCoreFreqMhz=Num $f[9]; $g.memFreqMhz=Num $f[10]; $g.maxMemFreqMhz=Num $f[11]
                      }
                    }
                    $gpus += $g; $ni++
                  }
                } catch { }
                $out.gpus=$gpus

                # ---- 电池 ----
                $bats=@()
                try {
                  $wb=@(Get-CimInstance Win32_Battery -ErrorAction SilentlyContinue)
                  $bf=@(); try { $bf=@(Get-CimInstance -Namespace root/wmi -ClassName BatteryFullChargedCapacity -ErrorAction SilentlyContinue) } catch { $bf=@() }
                  $bc=@(); try { $bc=@(Get-CimInstance -Namespace root/wmi -ClassName BatteryCycleCount -ErrorAction SilentlyContinue) } catch { $bc=@() }
                  $bd=@(); try { $bd=@(Get-CimInstance -Namespace root/wmi -ClassName BatteryStaticData -ErrorAction SilentlyContinue) } catch { $bd=@() }
                  $bs=@(); try { $bs=@(Get-CimInstance -Namespace root/wmi -ClassName BatteryStatus -ErrorAction SilentlyContinue) } catch { $bs=@() }
                  $bt=@(); try { $bt=@(Get-CimInstance -Namespace root/wmi -ClassName BatteryTemperature -ErrorAction SilentlyContinue) } catch { $bt=@() }
                  for($i=0;$i -lt $wb.Count;$i++){
                    $b=$wb[$i]; $pct=$null; if($null -ne $b.EstimatedChargeRemaining){ $pct=[double]$b.EstimatedChargeRemaining }
                    $st='idle'; $vol=$null; $rcap=$null; $rate=$null
                    if($i -lt $bs.Count){ $x=$bs[$i]; if($x.Charging -eq $true){ $st='charging' } elseif($x.Discharging -eq $true){ $st='discharging' } elseif($pct -ne $null -and $pct -ge 99 -and $x.PowerOnline -eq $true){ $st='full' }; if($x.Voltage){ $vol=[math]::Round([double]$x.Voltage/1000.0,3) }; if($null -ne $x.RemainingCapacity){ $rcap=[double]$x.RemainingCapacity }; if($null -ne $x.Rate){ $rate=[double]$x.Rate } }
                    if($null -eq $vol -and $b.DesignVoltage){ $vol=[math]::Round([double]$b.DesignVoltage/1000.0,3) }
                    $g=[ordered]@{ name="$($b.Name)"; percentage=$pct; state=$st; voltageV=$vol; fullChargeMah=$null; designMah=$null; cycleCount=$null; temperatureC=$null; manufactureDate=$null; timeToEmptySec=$null; timeToFullSec=$null; chemistry=$null; manufacturer=$null; model="$($b.Name)"; serial=$null }
                    if($i -lt $bf.Count -and $null -ne $bf[$i].FullChargedCapacity){ $g.fullChargeMah=[double]$bf[$i].FullChargedCapacity }
                    if($i -lt $bc.Count -and $null -ne $bc[$i].CycleCount){ $g.cycleCount=[int]$bc[$i].CycleCount }
                    if($i -lt $bd.Count){ if($null -ne $bd[$i].DesignedCapacity){ $g.designMah=[double]$bd[$i].DesignedCapacity }; if($bd[$i].ManufactureName){ $g.manufacturer="$($bd[$i].ManufactureName)".Trim() }; if($bd[$i].SerialNumber){ $g.serial="$($bd[$i].SerialNumber)".Trim() } }
                    if($i -lt $bt.Count -and $null -ne $bt[$i].Temperature -and [double]$bt[$i].Temperature -gt 2731){ $g.temperatureC=[math]::Round([double]$bt[$i].Temperature/10.0-273.15,1) }
                    if($rate -gt 0){ if($st -eq 'discharging' -and $rcap -gt 0){ $g.timeToEmptySec=[int64][math]::Round($rcap/$rate*3600.0) } elseif($st -eq 'charging' -and $null -ne $rcap -and $null -ne $g.fullChargeMah -and $g.fullChargeMah -gt $rcap){ $g.timeToFullSec=[int64][math]::Round(([double]$g.fullChargeMah-$rcap)/$rate*3600.0) } }
                    $bats += $g
                  }
                } catch { }
                $out.batteries=$bats

                # ---- 每网卡吞吐 ----
                $nets=@()
                try { foreach($ni in @(Get-CimInstance Win32_PerfFormattedData_Tcpip_NetworkInterface -ErrorAction SilentlyContinue)){ $rx=$null; $tx=$null; if($null -ne $ni.BytesReceivedPersec){ $rx=[math]::Round([double]$ni.BytesReceivedPersec/1024.0,2) }; if($null -ne $ni.BytesSentPersec){ $tx=[math]::Round([double]$ni.BytesSentPersec/1024.0,2) }; $nets+=[ordered]@{ name="$($ni.Name)"; rxKbps=$rx; txKbps=$tx } } } catch { }
                $out.nets=$nets

                Write-Output ($out | ConvertTo-Json -Depth 6 -Compress)
                """;
    }

    private RemoteWinPerfProbe() {
    }
}
