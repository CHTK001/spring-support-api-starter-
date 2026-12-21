param([int]$IntervalMs = 2000, [string]$OutFile = 'D:\monitor\perf\priv-snapshot.json')
# 特权性能采集器（SYSTEM 计划任务常驻，约 2 秒一轮）：
# 采集需要管理员权限的存储可靠性计数器（Get-StorageReliabilityCounter：温度 / 警告温度 / 寿命消耗 / 通电时间 /
# 不可纠正错误计数等），原子写入 $OutFile；win-perf-agent.ps1 读取该文件并合并进 perf 快照（文件超过 25 秒未更新视为不可用）。
# 部署（管理员）：把本脚本放到 D:\monitor\perf\win-perf-priv-agent.ps1，注册计划任务（SYSTEM / 开机启动）后立即运行：
#   schtasks /create /tn PerfPrivAgent194 /tr "cmd /c C:\Windows\System32\WindowsPowerShell\v1.0\powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File D:\monitor\perf\win-perf-priv-agent.ps1" /sc onstart /ru SYSTEM /rl HIGHEST /f
#   schtasks /run /tn PerfPrivAgent194
$ErrorActionPreference = 'SilentlyContinue'
$ProgressPreference = 'SilentlyContinue'

while ($true) {
  try {
    $disks = [ordered]@{}
    foreach ($pd in @(Get-PhysicalDisk)) {
      $idx = "$($pd.DeviceId)"
      $o = [ordered]@{
        temperatureC = $null; temperatureMaxC = $null; wearPercent = $null; powerOnHours = $null
        startStopCount = $null; readErrorsTotal = $null; readErrorsUncorrected = $null
        writeErrorsTotal = $null; writeErrorsUncorrected = $null
      }
      try {
        $r = $pd | Get-StorageReliabilityCounter -ErrorAction Stop
        if ($null -ne $r.Temperature -and "$($r.Temperature)" -ne '') { $o.temperatureC = [double]$r.Temperature }
        if ($null -ne $r.TemperatureMax -and "$($r.TemperatureMax)" -ne '') { $o.temperatureMaxC = [double]$r.TemperatureMax }
        if ($null -ne $r.Wear -and "$($r.Wear)" -ne '') { $o.wearPercent = [double]$r.Wear }
        if ($null -ne $r.PowerOnHours -and "$($r.PowerOnHours)" -ne '') { $o.powerOnHours = [int64]$r.PowerOnHours }
        if ($null -ne $r.StartStopCycleCount -and "$($r.StartStopCycleCount)" -ne '') { $o.startStopCount = [int64]$r.StartStopCycleCount }
        if ($null -ne $r.ReadErrorsTotal -and "$($r.ReadErrorsTotal)" -ne '') { $o.readErrorsTotal = [double]$r.ReadErrorsTotal }
        if ($null -ne $r.ReadErrorsUncorrected -and "$($r.ReadErrorsUncorrected)" -ne '') { $o.readErrorsUncorrected = [double]$r.ReadErrorsUncorrected }
        if ($null -ne $r.WriteErrorsTotal -and "$($r.WriteErrorsTotal)" -ne '') { $o.writeErrorsTotal = [double]$r.WriteErrorsTotal }
        if ($null -ne $r.WriteErrorsUncorrected -and "$($r.WriteErrorsUncorrected)" -ne '') { $o.writeErrorsUncorrected = [double]$r.WriteErrorsUncorrected }
      } catch { }
      $disks[$idx] = $o
    }
    $payload = [ordered]@{
      at = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
      who = "$([Security.Principal.WindowsIdentity]::GetCurrent().Name)"
      disks = $disks
    }
    $json = $payload | ConvertTo-Json -Depth 5 -Compress
    $tmp = "$OutFile.tmp"
    [System.IO.File]::WriteAllText($tmp, $json, (New-Object System.Text.UTF8Encoding($false)))
    Move-Item -LiteralPath $tmp -Destination $OutFile -Force
  } catch { }
  Start-Sleep -Milliseconds $IntervalMs
}
