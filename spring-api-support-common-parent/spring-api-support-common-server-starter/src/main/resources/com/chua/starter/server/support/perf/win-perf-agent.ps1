param([int]$IntervalMs = 2500, [int]$MaxCycles = 0, [string]$PrivFile = 'D:\monitor\perf\priv-snapshot.json')
# 本机 Windows 性能扩展采集代理（常驻 PowerShell 进程，逐周期向 stdout 输出一行 JSON）。
# 由 WindowsPerfAgent 启动并读取；静态信息（CPU 规格 / 物理磁盘 / 显示适配器 / 电池静态）每 60 秒刷新一次，
# 计数器（处理器 / 内存 / 物理磁盘 / 网络接口 / GPU 引擎 / 电池状态）每周期刷新。
# 需要管理员权限的读数（存储可靠性计数器：磁盘温度 / 警告温度 / 寿命消耗 / 通电时间等）由 SYSTEM 计划任务
# 运行的 win-perf-priv-agent.ps1 写入 $PrivFile（约 2 秒一次）；本脚本只在该文件新鲜（< 25 秒）时合并，缺失保持 null。
$ErrorActionPreference = 'SilentlyContinue'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Get-CpuStatic {
  $cpu = [ordered]@{
    vendor = $null; family = $null; model = $null; stepping = $null; microcode = $null; sockets = $null;
    physicalCores = $null; logicalCores = $null; baseMhz = $null; virtualization = $null;
    l1Kb = $null; l2Kb = $null; l3Kb = $null; kernelPercent = $null; coreUsage = @(); coreKernel = @();
    temperatureLimitC = $null; currentMhz = $null; avgFreqMhz = $null; maxFreqMhz = $null;
    powerW = $null; pl1W = $null; pl2W = $null; pl1TimeWindowMs = $null; pl2TimeWindowMs = $null; tdpW = $null;
    coreVoltageV = $null; ringFreqMhz = $null; ringMaxFreqMhz = $null; ringMinFreqMhz = $null; ringRatio = $null;
    avgEffectiveFreqMhz = $null; temperatureC = $null; coreTempsC = @(); instructionSets = @()
  }
  # 温度上限：ACPI 热区 CriticalTripPoint（单位 0.1K）；多个热区取最小正值
  $limit = $null
  foreach ($z in @(Get-CimInstance -Namespace root/wmi -ClassName MSAcpi_ThermalZoneTemperature)) {
    $ct = 0
    if ($null -ne $z.CriticalTripPoint) { $ct = [double]$z.CriticalTripPoint }
    if ($ct -gt 2731) {
      $c = [math]::Round($ct / 10.0 - 273.15, 1)
      # 过滤占位热区（如虚拟机 ACPI\ThermalZone\TZ10_0 的 Critical=21 °C 明显不合理），只接受 40~130 °C 的物理上限
      if ($c -ge 40 -and $c -le 130 -and ($null -eq $limit -or $c -lt $limit)) { $limit = $c }
    }
  }
  $cpu.temperatureLimitC = $limit
  $cpus = @(Get-CimInstance Win32_Processor)
  if ($cpus.Count -eq 0) { return $cpu }
  $c0 = $cpus[0]
  if ($c0.Manufacturer) { $cpu.vendor = "$($c0.Manufacturer)" }
  $desc = "$($c0.Description)"
  if ($desc -match 'Family (\d+) Model (\d+) Stepping (\d+)') {
    $cpu.family = ('0x{0:X}' -f [int]$matches[1])
    $cpu.model = ('0x{0:X}' -f [int]$matches[2])
    $cpu.stepping = "$($matches[3])"
  }
  $cpu.sockets = $cpus.Count
  $phys = 0; $logical = 0; $virt = $false; $curSum = 0.0; $curN = 0
  foreach ($c in $cpus) {
    if ($c.NumberOfCores) { $phys += [int]$c.NumberOfCores }
    if ($c.NumberOfLogicalProcessors) { $logical += [int]$c.NumberOfLogicalProcessors }
    if ($c.VirtualizationFirmwareEnabled -eq $true -or $c.VMMonitorModeExtensions -eq $true) { $virt = $true }
    if ($c.CurrentClockSpeed) { $curSum += [double]$c.CurrentClockSpeed; $curN++ }
  }
  if ($phys -gt 0) { $cpu.physicalCores = $phys }
  if ($logical -gt 0) { $cpu.logicalCores = $logical }
  if ($c0.MaxClockSpeed) { $cpu.baseMhz = [double]$c0.MaxClockSpeed; $cpu.maxFreqMhz = [double]$c0.MaxClockSpeed }
  if ($curN -gt 0) { $cpu.currentMhz = [math]::Round($curSum / $curN, 1); $cpu.avgFreqMhz = $cpu.currentMhz }
  $cpu.virtualization = $virt
  $cm = @(Get-CimInstance Win32_CacheMemory)
  $l1 = 0; $l2 = 0; $l3 = 0
  foreach ($c in $cm) {
    $sz = 0
    if ($c.InstalledSize) { $sz = [int64]$c.InstalledSize } elseif ($c.MaxCacheSize) { $sz = [int64]$c.MaxCacheSize }
    switch ([int]$c.Level) {
      3 { $l1 += $sz }
      4 { $l2 += $sz }
      5 { $l3 += $sz }
    }
  }
  if ($l1 -gt 0) { $cpu.l1Kb = $l1 }
  if ($l2 -gt 0) { $cpu.l2Kb = $l2 } elseif ($c0.L2CacheSize) { $cpu.l2Kb = [int64]$c0.L2CacheSize }
  if ($l3 -gt 0) { $cpu.l3Kb = $l3 } elseif ($c0.L3CacheSize) { $cpu.l3Kb = [int64]$c0.L3CacheSize }
  $reg = Get-ItemProperty 'HKLM:\HARDWARE\DESCRIPTION\System\CentralProcessor\0'
  if ($reg) {
    $rev = $reg.'Update Revision'
    if ($rev -is [byte[]] -and $rev.Length -ge 4) { $cpu.microcode = ('0x{0:X}' -f [BitConverter]::ToUInt32($rev, 0)) }
  }
  return $cpu
}

function Get-MemoryStatic {
  $m = [ordered]@{ totalBytes = $null; visibleBytes = $null; hardwareReservedBytes = $null }
  $os = Get-CimInstance Win32_OperatingSystem
  $cs = Get-CimInstance Win32_ComputerSystem
  if ($os -and $os.TotalVisibleMemorySize) { $m.visibleBytes = [int64]$os.TotalVisibleMemorySize * 1024 }
  if ($cs -and $cs.TotalPhysicalMemory) { $m.totalBytes = [int64]$cs.TotalPhysicalMemory }
  if ($m.totalBytes -and $m.visibleBytes) {
    $r = $m.totalBytes - $m.visibleBytes
    if ($r -lt 0) { $r = 0 }
    $m.hardwareReservedBytes = $r
  }
  return $m
}

function Get-DisksStatic {
  # 走 root/Microsoft/Windows/Storage 的 CIM 类，不加载 Storage 模块的 cmdlet：
  # Get-PhysicalDisk / Get-Disk 在新进程首次调用各要 7~8 秒，常驻代理冷启动会被拖到 20 秒以上
  $meta = @{}
  $physDisks = @()
  try { $physDisks = @(Get-CimInstance -Namespace root/Microsoft/Windows/Storage -ClassName MSFT_PhysicalDisk -ErrorAction Stop) } catch { $physDisks = @() }
  $gdisks = @()
  try { $gdisks = @(Get-CimInstance -Namespace root/Microsoft/Windows/Storage -ClassName MSFT_Disk -ErrorAction Stop) } catch { $gdisks = @() }
  foreach ($x in $physDisks) {
    $idx = [int]"$($x.DeviceId)"
    $mt = "$($x.MediaType)"
    if ($mt -eq '3') { $mt = 'HDD' } elseif ($mt -eq '4') { $mt = 'SSD' } else { $mt = $null }
    $btnMap = @{ 17 = 'NVMe'; 11 = 'SATA'; 7 = 'USB'; 10 = 'SAS'; 8 = 'RAID'; 14 = 'Virtual' }; $btn = $btnMap[[int]$x.BusType]
    $health = $null
    $hv = [int]$x.HealthStatus
    if ($hv -eq 0) { $health = 'Healthy' } elseif ($hv -eq 1) { $health = 'Warning' } elseif ($hv -eq 2) { $health = 'Unhealthy' }
    $meta[$idx] = [ordered]@{ device = "PhysicalDrive$idx"; model = $null; firmware = $null; serial = $null; busType = $btn; mediaType = $mt; sizeBytes = $null; health = $health; partitionStyle = $null; logicalSectorBytes = $null; physicalSectorBytes = $null }
    if ($x.FriendlyName) { $meta[$idx].model = "$($x.FriendlyName)" }
    if ($x.BusType -and -not $btn) { $meta[$idx].busType = "$($x.BusType)" }
    if ($x.Size) { $meta[$idx].sizeBytes = [int64]$x.Size }
    if ($x.FirmwareVersion) { $meta[$idx].firmware = "$($x.FirmwareVersion)" }
    if ($x.SerialNumber -and "$($x.SerialNumber)".Trim()) { $meta[$idx].serial = ("$($x.SerialNumber)").Trim() }
    if ($x.LogicalSectorSize) { $meta[$idx].logicalSectorBytes = [int64]$x.LogicalSectorSize }
    if ($x.PhysicalSectorSize) { $meta[$idx].physicalSectorBytes = [int64]$x.PhysicalSectorSize }
  }
  foreach ($g in $gdisks) {
    $idx = [int]$g.Number
    if (-not $meta.ContainsKey($idx)) {
      $meta[$idx] = [ordered]@{ device = "PhysicalDrive$idx"; model = $null; firmware = $null; serial = $null; busType = $null; mediaType = $null; sizeBytes = $null; health = $null; partitionStyle = $null; logicalSectorBytes = $null; physicalSectorBytes = $null }
    }
    $e = $meta[$idx]
    if (-not $e.model -and $g.FriendlyName) { $e.model = "$($g.FriendlyName)" }
    if (-not $e.firmware -and $g.FirmwareVersion) { $e.firmware = "$($g.FirmwareVersion)" }
    if (-not $e.serial -and $g.SerialNumber) { $e.serial = ("$($g.SerialNumber)").Trim() }
    if (-not $e.sizeBytes -and $g.Size) { $e.sizeBytes = [int64]$g.Size }
    if ($g.PartitionStyle -eq 2) { $e.partitionStyle = 'GPT' } elseif ($g.PartitionStyle -eq 1) { $e.partitionStyle = 'MBR' }
    if (-not $e.logicalSectorBytes -and $g.LogicalSectorSize) { $e.logicalSectorBytes = [int64]$g.LogicalSectorSize }
    if (-not $e.physicalSectorBytes -and $g.PhysicalSectorSize) { $e.physicalSectorBytes = [int64]$g.PhysicalSectorSize }
  }
  return $meta
}

function Get-VideoStatic {
  $list = @()
  $vcs = @(Get-CimInstance Win32_VideoController)
  $real = @($vcs | Where-Object { $_.Name -and ("$($_.Name)" -notmatch 'Oray|GameViewer|Virtual|Parsec|Remote|Basic Display|IddDriver|Mirror|Citrix|VMware|Hyper-V') })
  if ($real.Count -eq 0) { $real = @($vcs | Where-Object { $_.Name }) }
  foreach ($vc in $real) {
    $vendor = $null
    $n = "$($vc.Name)"
    if ($n -match 'NVIDIA|GeForce|Quadro|Tesla') { $vendor = 'NVIDIA' }
    elseif ($n -match 'AMD|Radeon') { $vendor = 'AMD' }
    elseif ($n -match 'Intel') { $vendor = 'Intel' }
    $date = $null
    if ($vc.DriverDate) { try { $date = ([datetime]$vc.DriverDate).ToString('yyyy-MM-dd') } catch { } }
    $dv = $null
    if ($vc.DriverVersion) { $dv = "$($vc.DriverVersion)" }
    $list += [ordered]@{ name = $n; vendor = $vendor; driverVersion = $dv; driverDate = $date }
  }
  return $list
}

function Convert-BatteryChemistry([object]$raw) {
  if ($null -eq $raw -or "$raw" -eq '') { return $null }
  try {
    $n = [int]$raw
    $bytes = [BitConverter]::GetBytes($n)
    $s = ''
    foreach ($b in $bytes) { if ($b -ge 32 -and $b -le 126) { $s += [char]$b } }
    $code = $s.ToUpper()
    switch ($code) {
      'LION' { return '锂离子 (Li-ion)' }
      'LIP' { return '锂聚合物 (Li-Po)' }
      'NIMH' { return '镍氢 (NiMH)' }
      'NICD' { return '镍镉 (NiCd)' }
      'PBAC' { return '铅酸 (Pb-Ac)' }
    }
    if ($code) { return $code }
    return $null
  } catch { return $null }
}

function Format-BatteryDate([object]$raw) {
  if ($null -eq $raw) { return $null }
  $s = "$raw".Trim()
  if ($s -match '^(19|20)\d{2}[-/]\d{1,2}([-/]\d{1,2})?$') {
    try { return ([datetime]$s).ToString('yyyy-MM-dd') } catch { return $s }
  }
  if ($s -match '^(19|20)\d{6}$') { return ($s.Substring(0, 4) + '-' + $s.Substring(4, 2) + '-' + $s.Substring(6, 2)) }
  return $null
}

function Get-BatteryStatic {
  $list = @()
  $wb = @(Get-CimInstance Win32_Battery)
  $bf = @()
  try { $bf = @(Get-CimInstance -Namespace root/wmi -ClassName BatteryFullChargedCapacity -ErrorAction Stop) } catch { $bf = @() }
  $bc = @()
  try { $bc = @(Get-CimInstance -Namespace root/wmi -ClassName BatteryCycleCount -ErrorAction Stop) } catch { $bc = @() }
  # BatteryStaticData：CIM 通道在本机报「常规故障」，改用 COM WMI（System.Management）读取
  # DesignedCapacity / 化学体系（4 字符 ASCII 打包整数）/ 厂商 / 序列号 / 出厂日期；两条通道都拿不到时保持 null
  $bi = @()
  try { $bi = @(Get-CimInstance -Namespace root/wmi -ClassName BatteryStaticData -ErrorAction Stop) } catch { $bi = @() }
  if ($bi.Count -eq 0) {
    try {
      $searcher = New-Object System.Management.ManagementObjectSearcher('root\wmi', 'SELECT DesignedCapacity, ManufactureName, SerialNumber, Chemistry, ManufactureDate FROM BatteryStaticData')
      $found = @()
      foreach ($o in $searcher.Get()) {
        $found += [pscustomobject]@{
          DesignedCapacity = $o['DesignedCapacity']
          ManufactureName = $o['ManufactureName']
          SerialNumber = $o['SerialNumber']
          Chemistry = $o['Chemistry']
          ManufactureDate = $o['ManufactureDate']
        }
      }
      $bi = $found
    } catch { $bi = @() }
  }
  for ($i = 0; $i -lt $wb.Count; $i++) {
    $full = $null
    if ($i -lt $bf.Count -and $null -ne $bf[$i].FullChargedCapacity) { $full = [double]$bf[$i].FullChargedCapacity }
    $cycles = $null
    if ($i -lt $bc.Count -and $null -ne $bc[$i].CycleCount) { $cycles = [int]$bc[$i].CycleCount }
    $design = $null; $maker = $null; $serial = $null; $chem = $null; $mdate = $null
    if ($i -lt $bi.Count) {
      if ($null -ne $bi[$i].DesignedCapacity) { $design = [double]$bi[$i].DesignedCapacity }
      if ($bi[$i].ManufactureName) { $maker = "$($bi[$i].ManufactureName)".Trim() }
      if ($bi[$i].SerialNumber) { $serial = "$($bi[$i].SerialNumber)".Trim() }
      $chem = Convert-BatteryChemistry $bi[$i].Chemistry
      $mdate = Format-BatteryDate $bi[$i].ManufactureDate
    }
    $list += [ordered]@{ name = "$($wb[$i].Name)"; fullChargeMah = $full; designMah = $design; cycleCount = $cycles; manufacturer = $maker; serial = $serial; chemistry = $chem; manufactureDate = $mdate }
  }
  return $list
}

$static = $null
$staticAt = [datetime]::MinValue
$cycle = 0
while ($true) {
  try {
    $now = Get-Date
    if ($null -eq $static -or ($now - $staticAt).TotalSeconds -ge 60) {
      $static = @{
        cpu = (Get-CpuStatic)
        memoryStatic = (Get-MemoryStatic)
        disks = (Get-DisksStatic)
        gpus = @(Get-VideoStatic)
        batteries = @(Get-BatteryStatic)
      }
      $staticAt = $now
    }

    # ---- 处理器计数器（内核时间 + 每核） ----
    $cpu = [ordered]@{}
    foreach ($k in $static.cpu.Keys) { $cpu[$k] = $static.cpu[$k] }
    $cpu.kernelPercent = $null; $cpu.coreUsage = @(); $cpu.coreKernel = @()
    $pp = @(Get-CimInstance Win32_PerfFormattedData_PerfOS_Processor)
    if ($pp.Count -gt 0) {
      $total = $null
      foreach ($p in $pp) { if ("$($p.Name)" -eq '_Total') { $total = $p } }
      if ($total -and $null -ne $total.PercentPrivilegedTime) { $cpu.kernelPercent = [double]$total.PercentPrivilegedTime }
      $cores = @($pp | Where-Object { "$($_.Name)" -match '^\d+$' } | Sort-Object { [int]"$($_.Name)" })
      $cu = @(); $ck = @()
      foreach ($c in $cores) {
        if ($null -ne $c.PercentProcessorTime) { $cu += [double]$c.PercentProcessorTime }
        if ($null -ne $c.PercentPrivilegedTime) { $ck += [double]$c.PercentPrivilegedTime }
      }
      $cpu.coreUsage = $cu
      $cpu.coreKernel = $ck
    }

    # ---- 内存计数器 ----
    $memory = [ordered]@{}
    foreach ($k in $static.memoryStatic.Keys) { $memory[$k] = $static.memoryStatic[$k] }
    $memory.availableBytes = $null; $memory.cacheBytes = $null; $memory.committedBytes = $null; $memory.commitLimitBytes = $null
    $memory.poolPagedBytes = $null; $memory.poolNonpagedBytes = $null; $memory.modifiedBytes = $null
    $memory.standbyBytes = $null; $memory.freeBytes = $null; $memory.compressedBytes = $null
    $mp = Get-CimInstance Win32_PerfFormattedData_PerfOS_Memory
    if ($mp) {
      if ($null -ne $mp.AvailableBytes) { $memory.availableBytes = [int64]$mp.AvailableBytes }
      if ($null -ne $mp.CacheBytes) { $memory.cacheBytes = [int64]$mp.CacheBytes }
      if ($null -ne $mp.CommittedBytes) { $memory.committedBytes = [int64]$mp.CommittedBytes }
      if ($null -ne $mp.CommitLimit) { $memory.commitLimitBytes = [int64]$mp.CommitLimit }
      if ($null -ne $mp.PoolPagedBytes) { $memory.poolPagedBytes = [int64]$mp.PoolPagedBytes }
      if ($null -ne $mp.PoolNonpagedBytes) { $memory.poolNonpagedBytes = [int64]$mp.PoolNonpagedBytes }
      if ($null -ne $mp.ModifiedPageListBytes) { $memory.modifiedBytes = [int64]$mp.ModifiedPageListBytes }
      if ($null -ne $mp.FreeAndZeroPageListBytes) { $memory.freeBytes = [int64]$mp.FreeAndZeroPageListBytes }
      $sb = 0; $hasSb = $false
      foreach ($n in 'StandbyCacheCoreBytes', 'StandbyCacheNormalPriorityBytes', 'StandbyCacheReserveBytes') {
        $v = $mp.$n
        if ($null -ne $v) { $sb += [int64]$v; $hasSb = $true }
      }
      if ($hasSb) { $memory.standbyBytes = $sb }
    }

    # ---- 特权采集器（SYSTEM）写入的补充读数：磁盘 SMART / 温度 / 寿命；文件过期视为不可用 ----
    $priv = $null
    try {
      if (Test-Path -LiteralPath $PrivFile) {
        $pf = Get-Item -LiteralPath $PrivFile -ErrorAction Stop
        if ($pf -and ((Get-Date) - $pf.LastWriteTime).TotalSeconds -lt 25) {
          $priv = (Get-Content -LiteralPath $PrivFile -Raw -Encoding UTF8) | ConvertFrom-Json
        }
      }
    } catch { $priv = $null }

    # ---- 物理磁盘计数器 + 静态元数据 ----
    $disks = @()
    $perfDisks = @(Get-CimInstance Win32_PerfFormattedData_PerfDisk_PhysicalDisk)
    $rawDisks = @(Get-CimInstance Win32_PerfRawData_PerfDisk_PhysicalDisk)
    foreach ($pd in $perfDisks) {
      $pname = "$($pd.Name)"
      if ($pname -eq '_Total') { continue }
      if ($pname -notmatch '^(\d+)\s*(.*)$') { continue }
      $idx = [int]$matches[1]
      $vols = @()
      if ($matches[2]) { $vols = @($matches[2].Trim() -split '\s+' | Where-Object { $_ }) }
      $d = [ordered]@{
        index = $idx; device = "PhysicalDrive$idx"; model = $null; firmware = $null; serial = $null; busType = $null; mediaType = $null;
        sizeBytes = $null; health = $null; partitionStyle = $null; volumes = $vols;
        activePercent = $null; avgResponseMs = $null; readKbps = $null; writeKbps = $null;
        readTotalBytes = $null; writeTotalBytes = $null; temperatureC = $null; temperatureMaxC = $null;
        criticalTemperatureC = $null; wearPercent = $null; powerOnHours = $null; powerCycles = $null;
        unsafeShutdowns = $null; sparePercent = $null; spareThresholdPercent = $null;
        readErrorsUncorrected = $null; writeErrorsUncorrected = $null; mediaErrors = $null; errorLogEntries = $null;
        controllerBusyMinutes = $null; hostReadCommands = $null; hostWriteCommands = $null;
        dataUnitsRead = $null; dataUnitsWritten = $null; sensor1C = $null; sensor2C = $null;
        warningTempTimeMin = $null; criticalTempTimeMin = $null; thermalMgmtT1Transitions = $null;
        thermalMgmtT2Transitions = $null; thermalMgmtT1TimeMin = $null; thermalMgmtT2TimeMin = $null;
        logicalSectorBytes = $null; physicalSectorBytes = $null
      }
      if ($static.disks.ContainsKey($idx)) {
        $meta = $static.disks[$idx]
        foreach ($k in $meta.Keys) { $d[$k] = $meta[$k] }
      }
      if ($priv -and $priv.disks) {
        $pv = $priv.disks."$idx"
        if ($pv) {
          if ($null -ne $pv.temperatureC -and "$($pv.temperatureC)" -ne '') { $d.temperatureC = [double]$pv.temperatureC }
          if ($null -ne $pv.temperatureMaxC -and "$($pv.temperatureMaxC)" -ne '') { $d.temperatureMaxC = [double]$pv.temperatureMaxC }
          if ($null -ne $pv.wearPercent -and "$($pv.wearPercent)" -ne '') { $d.wearPercent = [double]$pv.wearPercent }
          if ($null -ne $pv.powerOnHours -and "$($pv.powerOnHours)" -ne '') { $d.powerOnHours = [int64]$pv.powerOnHours }
          if ($null -ne $pv.startStopCount -and "$($pv.startStopCount)" -ne '') { $d.powerCycles = [int64]$pv.startStopCount }
          if ($null -ne $pv.readErrorsUncorrected -and "$($pv.readErrorsUncorrected)" -ne '') { $d.readErrorsUncorrected = [double]$pv.readErrorsUncorrected }
          if ($null -ne $pv.writeErrorsUncorrected -and "$($pv.writeErrorsUncorrected)" -ne '') { $d.writeErrorsUncorrected = [double]$pv.writeErrorsUncorrected }
          if ($null -ne $d.readErrorsUncorrected -or $null -ne $d.writeErrorsUncorrected) { $d.mediaErrors = [int64](([double]$d.readErrorsUncorrected) + ([double]$d.writeErrorsUncorrected)) }
        }
      }
      if ($d.volumes.Count -eq 0 -and $vols.Count -gt 0) { $d.volumes = $vols }
      $raw = $null
      foreach ($r in $rawDisks) { if ("$($r.Name)" -eq $pname) { $raw = $r; break } }
      if ($null -ne $pd.PercentDiskTime) { $d.activePercent = [math]::Min(100.0, [double]$pd.PercentDiskTime) }
      if ($null -ne $pd.AvgDisksecPerTransfer) { $d.avgResponseMs = [math]::Round([double]$pd.AvgDisksecPerTransfer * 1000, 3) }
      if ($null -ne $pd.DiskReadBytesPersec) { $d.readKbps = [math]::Round([double]$pd.DiskReadBytesPersec / 1024, 1) }
      if ($null -ne $pd.DiskWriteBytesPersec) { $d.writeKbps = [math]::Round([double]$pd.DiskWriteBytesPersec / 1024, 1) }
      if ($raw) {
        if ($null -ne $raw.DiskReadBytesPersec) { $d.readTotalBytes = [int64]$raw.DiskReadBytesPersec }
        if ($null -ne $raw.DiskWriteBytesPersec) { $d.writeTotalBytes = [int64]$raw.DiskWriteBytesPersec }
      }
      $disks += $d
    }

    # ---- GPU 引擎计数器 + 显存 ----
    $gpus = @()
    $ge = @(Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUEngine)
    $gm = @(Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUAdapterMemory)
    $luidAgg = @{}
    foreach ($e in $ge) {
      $en = "$($e.Name)"
      if ($en -match '^pid_\d+_luid_(0x[0-9A-Fa-f]+_0x[0-9A-Fa-f]+)_phys_\d+_eng_\d+_engtype_(.*)$') {
        $luid = $matches[1]
        $t = $matches[2]
        if (-not $t) { $t = 'Other' }
        if (-not $luidAgg.ContainsKey($luid)) { $luidAgg[$luid] = @{ count = 0; engines = @{} } }
        $agg = $luidAgg[$luid]
        $agg.count = [int]$agg.count + 1
        $u = 0.0
        if ($null -ne $e.UtilizationPercentage) { $u = [double]$e.UtilizationPercentage }
        if (-not $agg.engines.ContainsKey($t)) { $agg.engines[$t] = 0.0 }
        $agg.engines[$t] = [double]$agg.engines[$t] + $u
      }
    }
    $memByLuid = @{}
    foreach ($m in $gm) {
      $mn = "$($m.Name)"
      if ($mn -match '^luid_(0x[0-9A-Fa-f]+_0x[0-9A-Fa-f]+)_phys_\d+$') {
        $l = $matches[1]
        $ded = [int64]0; $shr = [int64]0
        if ($null -ne $m.DedicatedUsage) { $ded = [int64]$m.DedicatedUsage }
        if ($null -ne $m.SharedUsage) { $shr = [int64]$m.SharedUsage }
        $memByLuid[$l] = @{ ded = $ded; shr = $shr }
      }
    }
    $primaryLuid = $null; $bestScore = [int64]-1
    foreach ($k in @($memByLuid.Keys)) {
      $score = [int64]$memByLuid[$k].ded + [int64]$memByLuid[$k].shr
      if ($score -gt $bestScore) { $bestScore = $score; $primaryLuid = $k }
    }
    if (-not $primaryLuid -or $bestScore -le 0) {
      $bestCount = -1
      foreach ($k in @($luidAgg.Keys)) {
        if ([int]$luidAgg[$k].count -gt $bestCount) { $bestCount = [int]$luidAgg[$k].count; $primaryLuid = $k }
      }
    }
    $enginesOut = @(); $gpuUsage = $null; $dedUsed = $null; $shrUsed = $null
    if ($primaryLuid) {
      if ($luidAgg.ContainsKey($primaryLuid)) {
        $engMap = $luidAgg[$primaryLuid].engines
        $types = @($engMap.Keys | Sort-Object { [double]$engMap[$_] } -Descending)
        $sum = 0.0
        foreach ($t in $types) {
          $val = [math]::Round([double]$engMap[$t], 1)
          $enginesOut += [ordered]@{ type = $t; utilization = $val }
          $sum += $val
        }
        $gpuUsage = [math]::Min(100.0, [math]::Round($sum, 1))
      }
      if ($memByLuid.ContainsKey($primaryLuid)) {
        $dedUsed = [int64]$memByLuid[$primaryLuid].ded
        $shrUsed = [int64]$memByLuid[$primaryLuid].shr
      }
    }
    # nvidia-smi 厂商工具读数（温度 / 风扇 / 功耗 / 频率 / 显存总量）：未安装或非 NVIDIA 时为空
    $nvRows = @()
    try {
      $nvOut = @(& nvidia-smi --query-gpu=name,memory.total,memory.used,utilization.gpu,temperature.gpu,fan.speed,power.draw,power.limit,clocks.current.graphics,clocks.max.graphics,clocks.current.memory,clocks.max.memory --format=csv,noheader,nounits 2>$null)
      foreach ($ln in $nvOut) { if ("$ln".Trim()) { $nvRows += ,@("$ln" -split ',') } }
    } catch { $nvRows = @() }
    $nvIdx = 0
    $first = $true
    foreach ($vs in $static.gpus) {
      $g = [ordered]@{
        name = $vs.name; vendor = $vs.vendor; driverVersion = $vs.driverVersion; driverDate = $vs.driverDate;
        usagePercent = $null; memoryTotal = $null; memoryUsed = $null; sharedUsed = $null;
        temperatureC = $null; maxTemperatureC = $null; fanPercent = $null; powerW = $null; powerLimitW = $null;
        coreFreqMhz = $null; maxCoreFreqMhz = $null; memFreqMhz = $null; maxMemFreqMhz = $null;
        directXVersion = $null; engines = @()
      }
      if ($first) {
        $g.usagePercent = $gpuUsage
        $g.memoryUsed = $dedUsed
        $g.sharedUsed = $shrUsed
        $g.engines = $enginesOut
        $first = $false
      }
      if ("$($vs.vendor)" -eq 'NVIDIA' -and $nvIdx -lt $nvRows.Count) {
        $f = $nvRows[$nvIdx]
        if ($f.Count -ge 12) {
          $v = $f[1].Trim() -as [double]; if ($null -ne $v) { $g.memoryTotal = [int64]($v * 1048576) }
          $v = $f[2].Trim() -as [double]; if ($null -ne $v -and $null -eq $g.memoryUsed) { $g.memoryUsed = [int64]($v * 1048576) }
          $v = $f[3].Trim() -as [double]; if ($null -ne $v -and $null -eq $g.usagePercent) { $g.usagePercent = $v }
          $v = $f[4].Trim() -as [double]; if ($null -ne $v) { $g.temperatureC = $v }
          $v = $f[5].Trim() -as [double]; if ($null -ne $v) { $g.fanPercent = $v }
          $v = $f[6].Trim() -as [double]; if ($null -ne $v) { $g.powerW = $v }
          $v = $f[7].Trim() -as [double]; if ($null -ne $v) { $g.powerLimitW = $v }
          $v = $f[8].Trim() -as [double]; if ($null -ne $v) { $g.coreFreqMhz = $v }
          $v = $f[9].Trim() -as [double]; if ($null -ne $v) { $g.maxCoreFreqMhz = $v }
          $v = $f[10].Trim() -as [double]; if ($null -ne $v) { $g.memFreqMhz = $v }
          $v = $f[11].Trim() -as [double]; if ($null -ne $v) { $g.maxMemFreqMhz = $v }
        }
        $nvIdx++
      }
      $gpus += $g
    }

    # ---- 电池动态 ----
    $batteries = @()
    $wb = @(Get-CimInstance Win32_Battery)
    $bs = @()
    try { $bs = @(Get-CimInstance -Namespace root/wmi -ClassName BatteryStatus -ErrorAction Stop) } catch { $bs = @() }
    $bt = @()
    try { $bt = @(Get-CimInstance -Namespace root/wmi -ClassName BatteryTemperature -ErrorAction Stop) } catch { $bt = @() }
    for ($i = 0; $i -lt $wb.Count; $i++) {
      $b = $wb[$i]
      $st = $null
      if ($i -lt $bs.Count) { $st = $bs[$i] }
      $pct = $null
      if ($null -ne $b.EstimatedChargeRemaining) { $pct = [double]$b.EstimatedChargeRemaining }
      $state = 'idle'
      if ($st -and $st.Charging -eq $true) { $state = 'charging' }
      elseif ($st -and $st.Discharging -eq $true) { $state = 'discharging' }
      elseif ($pct -ne $null -and $pct -ge 99 -and (-not $st -or $st.PowerOnline -eq $true)) { $state = 'full' }
      $volt = $null
      if ($st -and $st.Voltage) { $volt = [math]::Round([double]$st.Voltage / 1000.0, 3) }
      elseif ($b.DesignVoltage) { $volt = [math]::Round([double]$b.DesignVoltage / 1000.0, 3) }
      $item = [ordered]@{
        name = "$($b.Name)"; percentage = $pct; state = $state; voltageV = $volt;
        fullChargeMah = $null; designMah = $null; cycleCount = $null; temperatureC = $null; manufactureDate = $null;
        timeToEmptySec = $null; timeToFullSec = $null; chemistry = $null; manufacturer = $null; model = "$($b.Name)"; serial = $null
      }
      if ($i -lt $static.batteries.Count) {
        $sb = $static.batteries[$i]
        $item.fullChargeMah = $sb.fullChargeMah
        $item.designMah = $sb.designMah
        $item.cycleCount = $sb.cycleCount
        $item.chemistry = $sb.chemistry
        $item.manufacturer = $sb.manufacturer
        $item.serial = $sb.serial
        $item.manufactureDate = $sb.manufactureDate
      }
      if ($i -lt $bt.Count -and $null -ne $bt[$i].Temperature -and [double]$bt[$i].Temperature -gt 2731) {
        $item.temperatureC = [math]::Round([double]$bt[$i].Temperature / 10.0 - 273.15, 1)
      }
      if ($st) {
        $remCap = $null; $rate = $null
        if ($null -ne $st.RemainingCapacity) { $remCap = [double]$st.RemainingCapacity }
        if ($null -ne $st.Rate) { $rate = [double]$st.Rate }
        if ($rate -gt 0) {
          if ($state -eq 'discharging' -and $remCap -ne $null -and $remCap -gt 0) { $item.timeToEmptySec = [int64][math]::Round($remCap / $rate * 3600.0) }
          elseif ($state -eq 'charging' -and $remCap -ne $null -and $null -ne $item.fullChargeMah -and $item.fullChargeMah -gt $remCap) {
            $item.timeToFullSec = [int64][math]::Round(($item.fullChargeMah - $remCap) / $rate * 3600.0)
          }
        }
      }
      $batteries += $item
    }

    # ---- 每个网络接口的实时吞吐（按接口名对齐 network 分区行） ----
    $nets = @()
    try {
      foreach ($ni in @(Get-CimInstance Win32_PerfFormattedData_Tcpip_NetworkInterface -ErrorAction Stop)) {
        $rx = $null; $tx = $null
        if ($null -ne $ni.BytesReceivedPersec) { $rx = [math]::Round([double]$ni.BytesReceivedPersec / 1024.0, 2) }
        if ($null -ne $ni.BytesSentPersec) { $tx = [math]::Round([double]$ni.BytesSentPersec / 1024.0, 2) }
        $nets += [ordered]@{ name = "$($ni.Name)"; rxKbps = $rx; txKbps = $tx }
      }
    } catch { $nets = @() }

    $out = [ordered]@{
      source = 'local-windows'
      collectedAt = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
      cpu = $cpu
      memory = $memory
      disks = $disks
      gpus = $gpus
      batteries = $batteries
      nets = $nets
    }
    Write-Output ($out | ConvertTo-Json -Depth 6 -Compress)
  } catch {
    $msg = ("$($_.Exception.Message)" -replace '"', "'")
    Write-Output ('{"error":"' + $msg + '"}')
  }
  $cycle++
  if ($MaxCycles -gt 0 -and $cycle -ge $MaxCycles) { break }
  Start-Sleep -Milliseconds $IntervalMs
}
