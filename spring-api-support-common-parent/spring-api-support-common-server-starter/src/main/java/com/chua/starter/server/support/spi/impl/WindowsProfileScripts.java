package com.chua.starter.server.support.spi.impl;

/**
   * Windows 采集与动作通道共用的 PowerShell 脚本。
   *
   * <p>OpenSSH 与 WinRM 两条通道下发的是同一台 Windows 主机的同一份画像，脚本必须一字不差地一致，
   * 否则同一分区在两个通道上会给出不同字段。这里只放文本，不放解析逻辑。</p>
   *
   * <p>{@code static final} 字段必须在静态代码块里赋值：字面量拼接出来的字符串是编译期常量，
   * 取值会被固化进每个引用方 class，改这里的文本而引用方没重编，线上跑的还是旧脚本。</p>
   *
   * @author CH
   * @since 4.0.0.42
   */
final class WindowsProfileScripts {

      /**
       * 网卡清单：按 MAC 关联 {@code Win32_NetworkAdapter} 补链路速率与启用状态，MTU 取自 {@code Get-NetIPInterface}。
       *
       * <p>{@code IPAddress} 是字符串数组，直接 {@code ConvertTo-Csv} 只会写出
       * {@code System.String[]}，所以 IPv4/IPv6 必须在 PowerShell 侧拆好。</p>
       *
       * <p>MTU 的取值顺序是实测出来的：192.168.200.18（WS2012R2 + VirtIO）上
       * {@code Win32_NetworkAdapterConfiguration.MTU} 与 {@code Win32_NetworkAdapter.MaxMtu} 均为空，
       * 只有 {@code Get-NetIPInterface.NlMtu} 给出真实值（以太网 1500）；该 cmdlet 在更早的系统上不存在，
       * 故异常吞掉后回落到原来的两个来源。</p>
       */
    static final String NETWORK;

      /**
       * 进程属主：一条 {@code Get-Process -IncludeUserName} 建 pid 到「域\账号」的映射。
       *
       * <p>逐进程调 {@code Win32_Process.GetOwner} 实测 121 个进程要 6.7 秒，本写法实测 110 毫秒；
       * 低版本 PowerShell 不认该参数时输出为空，属主列留空。</p>
       */
    static final String PROCESS_OWNERS;

      /**
       * 进程清单：CPU 时间片用于折算占用率，线程数/可执行路径/创建时间补齐契约字段。
       *
       * <p>累计磁盘读/写字节直接取 {@code Win32_Process} 的 {@code ReadTransferCount} /
       * {@code WriteTransferCount}（底层即 {@code GetProcessIoCounters}，与同一个 CIM 查询一次拿全，
       * 无额外往返）。<b>不要改用 {@code Get-Process} 的 {@code ReadTransferCount}</b>：Windows PowerShell 5.1
       * 下该属性在 {@code System.Diagnostics.Process} 上不可见（{@code Get-Member} 查不到、取值恒为空），
       * 实测只有 Win32_Process 这条路有真值。</p>
       */
    static final String PROCESSES;

      /**
       * 连接与监听清单：一次给出 TCP/UDP、v4/v6 与占用进程号。
       *
       * <p>不用 {@code Get-NetTCPConnection}：192.168.200.18（WS2012R2，管理员会话）实测 207 条连接的
       * {@code OwningProcess} 全为空，进程归属整列拿不到；且该 cmdlet 只有 TCP，UDP 端点会整块缺席。</p>
       */
    static final String NETSTAT;

      /**
       * 防火墙规则。
       *
       * <p>PowerShell 5.1 会把 CIM 枚举序列化成底层数字，故在脚本内投影为名字，
       * 避免页面出现 Direction=1、Action=2 这类无法解读的值。</p>
       */
    static final String FIREWALL;

      /**
       * 驱动清单。
       *
       * <p>属性名必须是 {@code Get-WindowsDriver} 真实输出的字段：Select-Object 取不存在的属性
       * 不会报错，只会静默少一列，页面表现为整列为空。</p>
       */
    static final String DRIVER;

    /**
     * 设备清单（PNP 设备：Win32_PnPEntity）。
     */
    static final String DEVICE;

      /**
       * 卷清单（磁盘分区）。
       */
    static final String VOLUMES;

      /**
       * 逻辑盘清单（挂载点）。
       *
       * <p>不用 {@code Get-Volume}：它依赖 Storage 模块，在受限会话 / 精简系统上可能直接
       * 返回空集（本机实测 {@code (Get-Volume).Count = 0}），挂载页就会假报「没有任何挂载」。
       * {@code Win32_LogicalDisk} 走 CIM，不受模块加载影响，同时带盘类型与卷标。</p>
       */
    static final String LOGICAL_DISKS;

      /**
       * 硬件指标的公共片段：每核占用、当前主频、温度、GPU 占用、句柄总数、系统缓存、页面文件。
       *
       * <p>只服务于概览/画像刷新，不挂到进程、服务这类列表接口上：本机实测
       * {@code Win32_PerfFormattedData_PerfOS_Processor} 首次 1.7 秒、{@code Win32_Processor} 1.1 秒，
       * 每行取一次会把列表拖垮。</p>
       *
       * <p>GPU 占用<b>不用</b> {@code Get-Counter '\GPU Engine(*)\Utilization Percentage'}：该计数器在
       * 本机有 626 个实例，实测 <b>18~27 秒</b>（等价 WMI 类同一份数据只要 1.5~3 秒），
       * 直接超掉概览预算。故优先查 {@code Win32_PerfFormattedData_GPUPerformanceCounters_GPUEngine}，
       * 只有该类不存在时才回落到 Get-Counter。</p>
       *
       * <p>每一段单独 {@code try/catch}：WMI 类与性能计数器是否存在因机型而异，
       * 「没有温度传感器」只应让这一个字段为 null，不能让整份画像失败。</p>
       *
       * <p>变量名统一带 {@code hw} 前缀，避免与概览脚本里的 {@code $allp} / {@code $os} 撞名；
       * 句柄总数与主频优先复用已查好的 {@code $allp} / {@code $procs}，只有单独执行时才自己再查。</p>
       */
    static final String HARDWARE_VARS;

      /**
       * 独立硬件指标脚本（WinRM 等不共用整份概览脚本的通道用）：一次执行回传一个 JSON 对象。
       *
       * <p>字段与 {@link #HOST_OVERVIEW} 的新增字段同名，解析器同一份。</p>
       */
    static final String HARDWARE;

      /**
       * Windows 概览合并脚本：一次执行回传全部基础信息、汇总指标与硬件指标（JSON）。
       *
       * <p>OpenSSH 与 WinRM 必须使用同一份文本，否则同一台主机在两个通道上会给出不同字段；
       * 故脚本本体从 {@link WindowsSshDelegate} 搬到这里，由两条通道共用。</p>
       */
    static final String HOST_OVERVIEW;

      /**
       * 指定进程的线程清单。
       *
       * <p>CPU 占用必须两次采样相减：{@code ProcessThread} 只给累计 CPU 时间，单次取值拿不到百分比。</p>
       *
       * <p>枚举必须在脚本内投影为名字：{@code ConvertTo-Json} 把 {@code ThreadState}、
       * {@code WaitReason} 序列化成底层数字、{@code TotalProcessorTime} 序列化成 TimeSpan 对象，
       * 直接取用页面就出现状态 "5"、等待原因 "6"、CPU 时间是一段 JSON。</p>
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本
       */
    static String threads(int pid) {
        return "$ProgressPreference='SilentlyContinue'; $p=Get-Process -Id " + pid + " -ErrorAction SilentlyContinue; "
                  + "if($p){ $a=@{}; $w0=[int64]([DateTime]::Now.Ticks); "
                  + "foreach($t in $p.Threads){ $a[[string][int64]$t.Id]=[int64]$t.TotalProcessorTime.Ticks }; "
                  + "Start-Sleep -Milliseconds 500; $p2=Get-Process -Id " + pid + " -ErrorAction SilentlyContinue; "
                  + "if($p2){ $w=([int64]([DateTime]::Now.Ticks)-$w0)/1e7; $p2.Threads | ForEach-Object { $t=$_; $prev=0; "
                  + "$k=[string][int64]$t.Id; if($a.ContainsKey($k)){ $prev=$a[$k] }; $c=0; "
                  + "if($w -gt 0){ $c=[math]::Round((([int64]$t.TotalProcessorTime.Ticks-$prev)/1e7)/$w*100,2) }; "
                  + "[pscustomobject]@{ Id=[int64]$t.Id; ThreadState=[string]$t.ThreadState; WaitReason=[string]$t.WaitReason; "
                  + "Priority=[string]$t.PriorityLevel; Cpu=$c; "
                  + "CpuMs=[int64]([math]::Round($t.TotalProcessorTime.TotalMilliseconds)) } "
                  + "} | ConvertTo-Json -Depth 3 } }";
    }

      /**
       * 进程已加载模块（DLL）。
       *
       * <p>与线程清单同理：{@code ProcessModule} 的 {@code FileVersionInfo} 是嵌套对象，
       * 必须在脚本里投影成文本，否则前端拿到一坨对象。</p>
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本
       */
    static String modules(int pid) {
        return "$ProgressPreference='SilentlyContinue'; $p=Get-Process -Id " + pid + " -ErrorAction SilentlyContinue; "
                  + "if(-not $p){ Write-Output '[]'; return }; "
                  + "try { $p.Modules | ForEach-Object { $m=$_; $v=''; $c=''; "
                  + "try { $fi=$m.FileVersionInfo; if($fi){ $v=[string]$fi.FileVersion; $c=[string]$fi.CompanyName } } catch { }; "
                  + "[pscustomobject]@{ Name=[string]$m.ModuleName; Path=[string]$m.FileName; "
                  + "BaseAddress=('0x{0:X}' -f $m.BaseAddress.ToInt64()); Size=[int64]$m.ModuleMemorySize; "
                  + "Version=$v; Company=$c } } | ConvertTo-Json -Depth 3 "
                  + "} catch { Write-Output '[]' }";
    }

      /**
       * 进程持有的句柄。
       *
       * <p>句柄明细需要 {@code NtQuerySystemInformation(SystemExtendedHandleInformation)}，
       * PowerShell 内置 cmdlet 给不出来：这里返回能拿到的部分（句柄总数 + 模块映射占用的句柄），
       * 并在第一条里写明明细缺失的真实原因，避免页面把它当成「只有 1 个句柄」。</p>
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本
       */
    static String handles(int pid) {
        return "$ProgressPreference='SilentlyContinue'; $p=Get-Process -Id " + pid + " -ErrorAction SilentlyContinue; "
                  + "if(-not $p){ Write-Output '[]'; return }; "
                  + "$out=@(); $mods=0; try { $mods=($p.Modules | Measure-Object).Count } catch { }; "
                  + "$out += [pscustomobject]@{ Id='total'; Kind='句柄总数'; "
                  + "Name=('进程持有 ' + [int64]$p.HandleCount + ' 个句柄，其中 ' + $mods + ' 个是模块映射；"
                  + "其余明细需 NtQuerySystemInformation，当前通道未提供'); Access='' }; "
                  + "try { $p.Modules | ForEach-Object { $out += [pscustomobject]@{ Id=('module:' + $_.ModuleName); "
                  + "Kind='模块映射'; Name=[string]$_.FileName; Access='map' } } } catch { }; "
                  + "$out | ConvertTo-Json -Depth 3";
    }

      /**
       * 进程的虚拟内存映射。
       *
       * <p>同句柄：逐段映射需要 {@code VirtualQueryEx}，模块内只在已加载模块级别可见，
       * 因此按模块给出基址 / 大小 / 类型，不编造权限位。</p>
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本
       */
    static String mappings(int pid) {
        return "$ProgressPreference='SilentlyContinue'; $p=Get-Process -Id " + pid + " -ErrorAction SilentlyContinue; "
                  + "if(-not $p){ Write-Output '[]'; return }; "
                  + "try { $p.Modules | ForEach-Object { $m=$_; "
                  + "[pscustomobject]@{ BaseAddress=('0x{0:X}' -f $m.BaseAddress.ToInt64()); "
                  + "Size=[int64]$m.ModuleMemorySize; Protection=''; Kind='image'; Path=[string]$m.FileName } } "
                  + "| ConvertTo-Json -Depth 3 } catch { Write-Output '[]' }";
    }

      /**
       * 进程令牌 / 凭据。
       *
       * <p>完整性级别与特权清单需要 {@code OpenProcessToken} P/Invoke；命令层能拿到属主与是否提升。
       * 取不到的字段写进 {@code security_label} 的原因文本，而不是留空让页面误以为「没有特权」。</p>
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本
       */
    static String credential(int pid) {
        return "$ProgressPreference='SilentlyContinue'; $p=Get-Process -Id " + pid + " -ErrorAction SilentlyContinue; "
                  + "if(-not $p){ Write-Output '{}'; return }; "
                  + "$owner=''; $ownerErr=''; "
                  + "try { $o=Get-CimInstance Win32_Process -Filter ('ProcessId=" + pid + "') "
                  + "| Invoke-CimMethod -MethodName GetOwner -ErrorAction Stop; "
                  + "if($o -and $o.User){ $owner=([string]$o.Domain + '\\' + [string]$o.User) } "
                  + "else { $ownerErr='属主需管理员权限（GetOwner 返回空）' } } "
                  + "catch { $ownerErr='属主读取失败：' + $_.Exception.Message }; "
                  + "[pscustomobject]@{ Owner=$owner; TokenType=''; ImpersonationLevel=''; IntegrityLevel=''; "
                  + "Elevated=$null; Groups=@(); Privileges=@(); Capabilities=@(); Seccomp=$null; "
                  + "NoNewPrivs=$null; "
                  + "SecurityLabel=($ownerErr + '；完整性级别与特权需 OpenProcessToken，命令层未提供'); "
                  + "Entitlements=@() } | ConvertTo-Json -Depth 3";
    }

      /**
       * 物理内存条（SMBIOS）。
       *
       * @return PowerShell 脚本
       */
    static String memoryModules() {
        return "$ProgressPreference='SilentlyContinue'; "
                  + "Get-CimInstance Win32_PhysicalMemory | ForEach-Object { "
                  + "[pscustomobject]@{ Slot=[string]$_.DeviceLocator; Capacity=[int64]$_.Capacity; "
                  + "MemoryType=[string]$_.SMBIOSMemoryType; Speed=[int]$_.Speed; "
                  + "Manufacturer=[string]$_.Manufacturer; Serial=[string]$_.SerialNumber } } "
                  + "| ConvertTo-Json -Depth 3";
    }

      /**
       * 磁盘 IO 累计计数。
       *
       * <p>用 {@code Get-Counter} 读 LogicalDisk 的累计计数：Win32_PerfRawData 的字段名随系统版本漂移，
       * 计数器路径更稳定。取不到时返回空集。</p>
       *
       * @return PowerShell 脚本
       */
    static String diskIo() {
        return "$ProgressPreference='SilentlyContinue'; "
                  + "try { Get-CimInstance Win32_PerfRawData_PerfDisk_LogicalDisk -ErrorAction Stop "
                  + "| Where-Object { $_.Name -match '^[A-Za-z]:$' } | ForEach-Object { "
                  + "[pscustomobject]@{ Name=[string]$_.Name; ReadBytes=[int64]$_.DiskReadBytesPersec; "
                  + "WrittenBytes=[int64]$_.DiskWriteBytesPersec; ReadCount=[int64]$_.DiskReadsPersec; "
                  + "WriteCount=[int64]$_.DiskWritesPersec; QueueDepth=$null } } | ConvertTo-Json -Depth 3 "
                  + "} catch { Write-Output '[]' }";
    }

      /**
       * 电池。
       *
       * @return PowerShell 脚本
       */
    static String batteries() {
        return "$ProgressPreference='SilentlyContinue'; "
                  + "Get-CimInstance Win32_Battery -ErrorAction SilentlyContinue | ForEach-Object { "
                  + "[pscustomobject]@{ Name=[string]$_.Name; Percentage=[double]$_.EstimatedChargeRemaining; "
                  + "State=$(switch([int]$_.BatteryStatus){ 1{'discharging'} 2{'charging'} 3{'full'} default{'unknown'} }); "
                  + "TimeToEmpty=$null; TimeToFull=$null } } | ConvertTo-Json -Depth 3";
    }

      /**
       * 启动项（登录 / 开机自动运行的程序）。
       *
       * <p>三处来源一次拿全：注册表 {@code Run} 键（用户 / 系统 / 32 位视图）、启动文件夹（用户 / 公共）、
       * 计划任务里带登录或开机触发器（{@code MSFT_TaskLogonTrigger} / {@code MSFT_TaskBootTrigger}）的项。</p>
       *
       * <p>启用状态只取<b>目标机真实记录的位</b>：{@code ...\Explorer\StartupApproved\Run|Run32|StartupFolder}
       * 的值是 12 字节二进制，第 1 字节最低位为 1 表示被停用。注册表 / 启动文件夹项没有该记录时
       * {@code enabled} 给 {@code null} 而不是猜 true——猜测会让页面把「没记录」显示成「已启用」。
       * 计划任务直接取 {@code State}：{@code Disabled} 为停用，其余为在用。</p>
       *
       * <p>脚本内不得出现双引号：本机 / Agent 通道会把它塞进 {@code powershell -Command "..."}。</p>
       *
       * @return PowerShell 脚本，输出 JSON 数组
       */
    static String startupItems() {
        return "$ProgressPreference='SilentlyContinue';"
                  + "$out=New-Object System.Collections.ArrayList;"
                  // 取命令首个可执行文件的发布者（VersionInfo.CompanyName）与「文件是否存在」：
                  // 带引号的直接取引号内；不带引号且路径含空格（C:\Program Files\...）时从右往左
                  // 找最长的存在前缀当路径。只对绝对路径判定，相对命令（如 rundll32.exe）无法定位就不下结论。
                  + "function __si($cmd){$q=[char]34;$sp=[char]32;$s=[string]$cmd;$p='';"
                  + "if($s -match ('^\\s*'+$q+'([^'+$q+']+)'+$q)){$p=$Matches[1]}"
                  + "else{$t=$s.Trim();"
                  + "if(Test-Path -LiteralPath $t -PathType Leaf -ErrorAction SilentlyContinue){$p=$t}"
                  + "else{$i=$t.LastIndexOf($sp);"
                  + "while($i -gt 0){$c=$t.Substring(0,$i);"
                  + "if(Test-Path -LiteralPath $c -PathType Leaf -ErrorAction SilentlyContinue){$p=$c.Trim();break};"
                  + "$i=$t.LastIndexOf($sp,$i-1)};"
                  + "if(-not $p){if($t -match '^(.+?)\\s+[-/]'){$p=$Matches[1]}else{$p=$t}}}};"
                  // 启动文件夹里是 .lnk：解析快捷方式目标，按目标程序取发布者 / 判断目标是否还在
                  + "if($p -and $p -match '\\.lnk$'){try{$tp=(New-Object -ComObject WScript.Shell).CreateShortcut($p).TargetPath;if($tp){$p=$tp}}catch{}};"
                  + "$miss=$false;$pub='';"
                  + "if($p -and ($p -match '^[A-Za-z]:\\\\' -or $p.StartsWith('\\\\'))){"
                  + "if(Test-Path -LiteralPath $p -PathType Leaf -ErrorAction SilentlyContinue){"
                  + "try{$pub=[string](Get-Item -LiteralPath $p -ErrorAction Stop).VersionInfo.CompanyName}catch{}}"
                  + "else{$miss=$true}};"
                  + "return @{publisher=$pub;missing=$miss}};"
                  // 用户 / 系统 / 32 位视图的启用位审批表
                  + "$au=@{};try{$k=Get-Item -LiteralPath 'HKCU:\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\StartupApproved\\Run' -ErrorAction Stop;"
                  + "foreach($n in $k.GetValueNames()){$v=$k.GetValue($n);if($v -is [byte[]] -and $v.Length -gt 0){$au[$n]=((($v[0] -band 1) -eq 0))}}}catch{};"
                  + "$am=@{};try{$k=Get-Item -LiteralPath 'HKLM:\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\StartupApproved\\Run' -ErrorAction Stop;"
                  + "foreach($n in $k.GetValueNames()){$v=$k.GetValue($n);if($v -is [byte[]] -and $v.Length -gt 0){$am[$n]=((($v[0] -band 1) -eq 0))}}}catch{};"
                  + "$am32=@{};try{$k=Get-Item -LiteralPath 'HKLM:\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\StartupApproved\\Run32' -ErrorAction Stop;"
                  + "foreach($n in $k.GetValueNames()){$v=$k.GetValue($n);if($v -is [byte[]] -and $v.Length -gt 0){$am32[$n]=((($v[0] -band 1) -eq 0))}}}catch{};"
                  + "$afu=@{};try{$k=Get-Item -LiteralPath 'HKCU:\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\StartupApproved\\StartupFolder' -ErrorAction Stop;"
                  + "foreach($n in $k.GetValueNames()){$v=$k.GetValue($n);if($v -is [byte[]] -and $v.Length -gt 0){$afu[$n]=((($v[0] -band 1) -eq 0))}}}catch{};"
                  + "$afm=@{};try{$k=Get-Item -LiteralPath 'HKLM:\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\StartupApproved\\StartupFolder' -ErrorAction Stop;"
                  + "foreach($n in $k.GetValueNames()){$v=$k.GetValue($n);if($v -is [byte[]] -and $v.Length -gt 0){$afm[$n]=((($v[0] -band 1) -eq 0))}}}catch{};"
                  // 注册表 Run 键
                  + "$defs=@("
                  + "@{p='HKCU:\\Software\\Microsoft\\Windows\\CurrentVersion\\Run';s='注册表用户';c='user';a=$au},"
                  + "@{p='HKLM:\\Software\\Microsoft\\Windows\\CurrentVersion\\Run';s='注册表系统';c='system';a=$am},"
                  + "@{p='HKLM:\\Software\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Run';s='注册表系统（32 位视图）';c='system';a=$am32});"
                  + "foreach($d in $defs){try{$k=Get-Item -LiteralPath $d.p -ErrorAction Stop;"
                  + "foreach($n in $k.GetValueNames()){$en=$null;if($d.a.ContainsKey($n)){$en=$d.a[$n]};"
                  + "$cm=[string]$k.GetValue($n);$si=__si $cm;"
                  + "[void]$out.Add([pscustomobject]@{name=$n;command=$cm;source=$d.s;enabled=$en;scope=$d.c;location=$d.p;publisher=$si.publisher;fileMissing=$si.missing})}}catch{}};"
                  // 启动文件夹
                  + "$folders=@("
                  + "@{p=($env:APPDATA+'\\Microsoft\\Windows\\Start Menu\\Programs\\Startup');c='user';a=$afu},"
                  + "@{p=($env:ProgramData+'\\Microsoft\\Windows\\Start Menu\\Programs\\Startup');c='system';a=$afm});"
                  + "foreach($f in $folders){try{if(Test-Path -LiteralPath $f.p){"
                  + "Get-ChildItem -LiteralPath $f.p -File -ErrorAction SilentlyContinue|Where-Object{$_.Name -ne 'desktop.ini'}|ForEach-Object{"
                  + "$en=$null;if($f.a.ContainsKey($_.FullName)){$en=$f.a[$_.FullName]};$si=__si $_.FullName;"
                  + "[void]$out.Add([pscustomobject]@{name=$_.Name;command=$_.FullName;source='启动文件夹';enabled=$en;scope=$f.c;location=$f.p;publisher=$si.publisher;fileMissing=$si.missing})}}}catch{}};"
                  // 计划任务：只看带登录 / 开机触发器的项
                  + "try{Get-ScheduledTask -ErrorAction Stop|ForEach-Object{$t=$_;$hit=$false;"
                  + "foreach($tr in $t.Triggers){$cn=[string]$tr.CimClass.CimClassName;if($cn -match 'Logon|Boot'){$hit=$true}};"
                  + "if($hit){$exe=@();foreach($ac in $t.Actions){if($ac.Execute){$exe+=([string]$ac.Execute+' '+[string]$ac.Arguments)}};"
                  + "$cmd=($exe -join ' ; ');$si=__si $cmd;"
                  + "$st=[string]$t.State;$en=$null;if($st){$en=($st -ne 'Disabled')};"
                  + "$uid=[string]$t.Principal.UserId;$sc='user';"
                  + "if($uid -match 'SYSTEM|S-1-5-18|LocalService|S-1-5-19|NetworkService|S-1-5-20'){$sc='system'};"
                  + "[void]$out.Add([pscustomobject]@{name=[string]$t.TaskName;command=$cmd;source='计划任务';enabled=$en;scope=$sc;location=[string]$t.TaskPath;publisher=$si.publisher;fileMissing=$si.missing})}}}catch{};"
                  + "ConvertTo-Json -InputObject @($out) -Depth 4";
    }

      /**
       * 挂起 / 恢复进程所需的 P/Invoke 声明。
       *
       * <p>Windows PowerShell 5.1 没有 {@code Suspend-Process}（那是 PowerShell 7 的 cmdlet），
       * 只能调 {@code ntdll!NtSuspendProcess}。{@code Add-Type} 在同一会话里重复定义同名类型会报错，
       * 因此先 {@code -as [type]} 探测再定义。</p>
       *
       * <p>DllImport 的文件名必须带双引号：这里用 {@code [char]34} 在 PowerShell 里拼出来，
       * 避免 Java 字符串转义与外壳引号处理之间的来回损耗（实测直接写转义引号会被吞掉）。</p>
       */
    private static final String SUSPEND_HELPER = "$q=[char]34; "
              + "$sig=('using System;using System.Runtime.InteropServices;public static class ChuaNtProc{' "
              + "+ '[DllImport(' + $q + 'ntdll.dll' + $q + ')] public static extern int NtSuspendProcess(IntPtr h);' "
              + "+ '[DllImport(' + $q + 'ntdll.dll' + $q + ')] public static extern int NtResumeProcess(IntPtr h);}'); "
              + "if(-not ('ChuaNtProc' -as [type])){ Add-Type -TypeDefinition $sig -ErrorAction Stop }; ";

      /**
       * 挂起进程：NtSuspendProcess 挂起全部线程。
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本
       */
    static String suspend(int pid) {
        return "$ProgressPreference='SilentlyContinue'; " + SUSPEND_HELPER
                  + "$p=Get-Process -Id " + pid + " -ErrorAction Stop; "
                  + "$rc=[ChuaNtProc]::NtSuspendProcess($p.Handle); "
                  + "if($rc -ne 0){ throw ('NtSuspendProcess 失败，NTSTATUS=0x{0:X8}' -f $rc) }; "
                  + "'suspended'";
    }

      /**
       * 恢复进程：NtResumeProcess 恢复全部线程。
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本
       */
    static String resume(int pid) {
        return "$ProgressPreference='SilentlyContinue'; " + SUSPEND_HELPER
                  + "$p=Get-Process -Id " + pid + " -ErrorAction Stop; "
                  + "$rc=[ChuaNtProc]::NtResumeProcess($p.Handle); "
                  + "if($rc -ne 0){ throw ('NtResumeProcess 失败，NTSTATUS=0x{0:X8}' -f $rc) }; "
                  + "'resumed'";
    }

      /**
       * 读进程处于挂起态的线程数：挂起态在 .NET 里表现为 {@code WaitReason=Suspended}。
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本，输出一个整数
       */
    static String suspendedThreads(int pid) {
        return "$ProgressPreference='SilentlyContinue'; "
                  + "$p=Get-Process -Id " + pid + " -ErrorAction SilentlyContinue; "
                  + "if(-not $p){ Write-Output -1 } else { "
                  + "@($p.Threads | Where-Object { $_.WaitReason -eq 'Suspended' }).Count }";
    }

      /**
       * 设置进程优先级类。
       *
       * @param pid      进程 ID
       * @param priority 优先级类名
       * @return PowerShell 脚本
       */
    static String setPriority(int pid, String priority) {
        return "$ProgressPreference='SilentlyContinue'; "
                  + "$p=Get-Process -Id " + pid + " -ErrorAction Stop; "
                  + "$p.PriorityClass='" + priority + "'; "
                  + "'priority=' + [string]$p.PriorityClass";
    }

      /**
       * 设置进程 CPU 亲和。
       *
       * <p>Windows 的 {@code ProcessorAffinity} 是单个 {@code IntPtr} 位掩码，最多表达 64 个处理器；
       * 超过 64 核需要处理器组 API，本方法不覆盖，由上层限制。</p>
       *
       * @param pid  进程 ID
       * @param mask 处理器亲和掩码（十进制）
       * @return PowerShell 脚本
       */
    static String setAffinity(int pid, long mask) {
        return "$ProgressPreference='SilentlyContinue'; "
                  + "$p=Get-Process -Id " + pid + " -ErrorAction Stop; "
                  + "$p.ProcessorAffinity=[IntPtr]([int64]" + mask + "); "
                  + "'affinity=' + [string]$p.ProcessorAffinity";
    }

      /**
       * 读进程当前 CPU 亲和掩码。
       *
       * @param pid 进程 ID
       * @return PowerShell 脚本
       */
    static String affinity(int pid) {
        return "$ProgressPreference='SilentlyContinue'; "
                  + "$p=Get-Process -Id " + pid + " -ErrorAction SilentlyContinue; "
                  + "if($p){ [int64]$p.ProcessorAffinity } else { -1 }";
    }

    static {
        HARDWARE_VARS = """
                $hwCoreUse=@();
                try { if(-not $cpuInstances){ $cpuInstances=@(Get-CimInstance Win32_PerfFormattedData_PerfOS_Processor -ErrorAction Stop) };
                    $hwCoreUse=@($cpuInstances |
                    Where-Object { $_.Name -match '^\\d+$' -and $_.PercentProcessorTime -ne $null } |
                    Sort-Object { [int]$_.Name } |
                    ForEach-Object { [double]$_.PercentProcessorTime }) } catch { $hwCoreUse=@() };
                $hwFreq=$null;
                try { if(-not $procs){ $procs=Get-CimInstance Win32_Processor -ErrorAction Stop };
                    $hwProc=$procs | Select-Object -First 1;
                    if($hwProc -and $hwProc.CurrentClockSpeed -gt 0){ $hwFreq=[double]$hwProc.CurrentClockSpeed } } catch { $hwFreq=$null };
                $hwTemp=$null;
                try { $hwTz=Get-CimInstance Win32_PerfFormattedData_Counters_ThermalZoneInformation -ErrorAction Stop | Select-Object -First 1;
                    if($hwTz -and $hwTz.HighPrecisionTemperature -ne $null){
                        $hwC=([double]$hwTz.HighPrecisionTemperature-2731.5)/10.0;
                        if($hwC -gt -40 -and $hwC -lt 150){ $hwTemp=[math]::Round($hwC,1) } } } catch { $hwTemp=$null };
                $hwGpu=$null;
                try { $hwEngines=@(Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUEngine -ErrorAction Stop);
                    $hwSum=0.0; $hwAny=$false;
                    foreach($hwEngine in $hwEngines){ if($hwEngine -and $hwEngine.UtilizationPercentage -ne $null){ $hwSum+=[double]$hwEngine.UtilizationPercentage; $hwAny=$true } };
                    if($hwAny -and $hwSum -ge 0){ $hwGpu=[math]::Round([math]::Min(100.0,$hwSum),1) } } catch { $hwGpu=$null };
                if($hwGpu -eq $null){ try { $hwCtr=Get-Counter '\\GPU Engine(*)\\Utilization Percentage' -ErrorAction Stop;
                    $hwSum=0.0; $hwAny=$false;
                    foreach($hwSample in $hwCtr.CounterSamples){ if($hwSample){ $hwSum+=[double]$hwSample.CookedValue; $hwAny=$true } };
                    if($hwAny -and $hwSum -ge 0){ $hwGpu=[math]::Round([math]::Min(100.0,$hwSum),1) } } catch { $hwGpu=$null } };
                $hwHandles=$null;
                try { if(-not $allp){ $allp=Get-CimInstance Win32_Process -ErrorAction Stop };
                    $hwHandleSum=($allp | Measure-Object -Property HandleCount -Sum).Sum;
                    if($hwHandleSum -ne $null -and $hwHandleSum -ge 0){ $hwHandles=[int64]$hwHandleSum } } catch { $hwHandles=$null };
                $hwCache=$null;
                try { $hwMem=Get-CimInstance Win32_PerfFormattedData_PerfOS_Memory -ErrorAction Stop | Select-Object -First 1;
                    if($hwMem -and $hwMem.CacheBytes -ne $null){ $hwCache=[int64]$hwMem.CacheBytes } } catch { $hwCache=$null };
                $hwPfUsed=$null; $hwPfTotal=$null;
                try { $hwPfSeen=$false; $hwPfU=0; $hwPfT=0;
                    foreach($hwPf in (Get-CimInstance Win32_PageFileUsage -ErrorAction Stop)){
                        $hwPfU+=[int64]$hwPf.CurrentUsage; $hwPfT+=[int64]$hwPf.AllocatedBaseSize; $hwPfSeen=$true };
                    if($hwPfSeen){ $hwPfUsed=$hwPfU; $hwPfTotal=$hwPfT } } catch { $hwPfUsed=$null; $hwPfTotal=$null };
                """;

        HARDWARE = "$ProgressPreference='SilentlyContinue'; " + HARDWARE_VARS
                  + "$hwOut=[ordered]@{ cpuCoreUsage=$(if($hwCoreUse.Count -gt 0){ $hwCoreUse } else { $null }); "
                  + "cpuFreqMhz=$hwFreq; cpuTempC=$hwTemp; cpuPowerW=$null; "
                  + "gpuPercent=$hwGpu; gpuTempC=$null; gpuPowerW=$null; "
                  + "handleCount=$hwHandles; cachedBytes=$hwCache; "
                  + "pagefileUsedMb=$hwPfUsed; pagefileTotalMb=$hwPfTotal }; "
                  + "ConvertTo-Json -InputObject $hwOut -Compress";

        HOST_OVERVIEW = """
                $ProgressPreference='SilentlyContinue'
                $os=Get-CimInstance Win32_OperatingSystem
                $cs=Get-CimInstance Win32_ComputerSystem
                $procs=Get-CimInstance Win32_Processor -Property Name,NumberOfLogicalProcessors,CurrentClockSpeed
                $nac=Get-CimInstance Win32_NetworkAdapterConfiguration | Where-Object {$_.IPEnabled}
                $ldisks=Get-CimInstance Win32_LogicalDisk | Where-Object {$_.DriveType -eq 3}
                $allp=Get-CimInstance Win32_Process
                $vc=Get-CimInstance Win32_VideoController
                $cpuInstances=@(); try { $cpuInstances=@(Get-CimInstance Win32_PerfFormattedData_PerfOS_Processor -ErrorAction Stop) } catch { $cpuInstances=@() }
                """ + HARDWARE_VARS + """
                $cpuP=0; try{ $cpuTotal=$cpuInstances | Where-Object { $_.Name -eq '_Total' } | Select-Object -First 1;
                    if($cpuTotal -and $cpuTotal.PercentProcessorTime -ne $null){ $cpuP=[math]::Round([double]$cpuTotal.PercentProcessorTime,1) } }catch{ $cpuP=0 }
                $totalMemKb=[long]$os.TotalVisibleMemorySize
                $freeMemKbRaw=[long]$os.FreePhysicalMemory
                $diskTotal=0.0; $diskUsed=0.0
                foreach($d in $ldisks){ $sz=[double]$d.Size; $fr=[double]$d.FreeSpace; $diskTotal+=$sz; $diskUsed+=($sz-$fr) }
                $threadCount=[int](($allp | Measure-Object -Property ThreadCount -Sum).Sum)
                $pkg=''; if(Test-Path 'C:\\ProgramData\\chocolatey\\bin\\choco.exe'){$pkg='choco'} elseif(Get-Command winget -ErrorAction SilentlyContinue){$pkg='winget'}
                $ip=$null; $mac=$null
                if($nac){ $first=$nac | Select-Object -First 1; if($first.IPAddress){ $ip=$first.IPAddress | Where-Object {$_ -match '^\\d+\\.\\d+\\.\\d+\\.\\d+$'} | Select-Object -First 1 }; $mac=$first.MACAddress }
                $uptime=[int]((Get-Date)-$os.LastBootUpTime).TotalSeconds
                $netAdapters=@(Get-CimInstance Win32_PerfFormattedData_Tcpip_NetworkInterface)
                $netRx=0.0; $netTx=0.0; $netBw=0.0
                foreach($ni in $netAdapters){ if($ni.Name -match 'isatap|loopback|teredo|6to4'){continue}; $netRx+=[double]$ni.BytesReceivedPersec; $netTx+=[double]$ni.BytesSentPersec; if([double]$ni.CurrentBandwidth -gt $netBw){$netBw=[double]$ni.CurrentBandwidth} }
                $netRxKb=[math]::Round($netRx/1KB,1)
                $netTxKb=[math]::Round($netTx/1KB,1)
                $netPct=0; if($netBw -gt 0){ $netPct=[math]::Min(100,[math]::Round((($netRx+$netTx)*8)/$netBw*100,1)) }
                $pub=''; try { $pub=[string](Invoke-RestMethod -Uri 'https://ifconfig.me/ip' -TimeoutSec 4 -ErrorAction Stop) } catch { $pub='' }
                $code=[string](Get-ItemProperty -LiteralPath 'HKLM:\\SOFTWARE\\Microsoft\\Cryptography' -ErrorAction SilentlyContinue).MachineGuid
                $o=[ordered]@{
                  hostname=$env:COMPUTERNAME
                  osVersion=$os.Caption
                  arch=$env:PROCESSOR_ARCHITECTURE
                  cpuCores=($procs | Measure-Object -Property NumberOfLogicalProcessors -Sum).Sum
                  cpuName=($procs | Select-Object -First 1).Name
                  memoryMb=[math]::Round($totalMemKb/1024)
                  totalMemKb=$totalMemKb
                  freeMemKb=$freeMemKbRaw
                  cpuPercent=$cpuP
                  cpuCoreUsage=$(if($hwCoreUse.Count -gt 0){ $hwCoreUse } else { $null })
                  cpuFreqMhz=$hwFreq
                  cpuTempC=$hwTemp
                  cpuPowerW=$null
                  gpuPercent=$hwGpu
                  gpuTempC=$null
                  gpuPowerW=$null
                  handleCount=$hwHandles
                  cachedBytes=$hwCache
                  pagefileUsedMb=$hwPfUsed
                  pagefileTotalMb=$hwPfTotal
                  privateIp=$ip
                  mac=$mac
                  gpu=($vc.Name -join ', ')
                  packageManager=$pkg
                  uptimeSec=$uptime
                  diskTotalGb=[math]::Round($diskTotal/1GB,2)
                  diskUsedGb=[math]::Round($diskUsed/1GB,2)
                  processCount=@($allp).Count
                  threadCount=$threadCount
                  netRxKb=$netRxKb
                  netTxKb=$netTxKb
                  netPercent=$netPct
                  publicIp=$pub
                  hostCode=$code
                }
                ConvertTo-Json -InputObject $o -Compress
                """;

        NETWORK = "$ProgressPreference='SilentlyContinue'; $n=@{}; "
                  + "try { foreach($i in (Get-NetIPInterface -AddressFamily IPv4 -ErrorAction Stop)){ $n[[string]$i.InterfaceAlias]=[int]$i"
                  + ".NlMtu } } catch { }; "
                  + "$m=@{}; foreach($a in (Get-CimInstance Win32_NetworkAdapter | Where-Object {$_.MACAddress})){ $m[$a.MACAddress]=$a }; "
                  + "Get-CimInstance Win32_NetworkAdapterConfiguration | Where-Object {$_.IPEnabled} | ForEach-Object { "
                  + "$c=$_; $v4=@(); $v6=@(); foreach($i in $c.IPAddress){ if($i -match '^\\d+\\.\\d+\\.\\d+\\.\\d+$'){ $v4+=($i) } else { $v6+=($i) } }; "
                  + "$mtu=$c.MTU; $speed=0; $up=$true; $a=$m[$c.MACAddress]; "
                  + "if($a){ if($a.MaxMtu){ $mtu=$a.MaxMtu }; $cn=[string]$a.NetConnectionID; "
                  + "if($n.ContainsKey($cn)){ $mtu=$n[$cn] }; $speed=$a.Speed; $up=$a.NetEnabled }; "
                  + "[pscustomobject]@{ Description=$c.Description; MACAddress=$c.MACAddress; "
                  + "IPv4=($v4 -join ';'); IPv6=($v6 -join ';'); MTU=$mtu; Speed=$speed; Up=[bool]$up } "
                  + "} | ConvertTo-Csv -NoTypeInformation";
        PROCESS_OWNERS = "$ErrorActionPreference='SilentlyContinue'; "
                  + "Get-Process -IncludeUserName | Select-Object Id,UserName | ConvertTo-Csv -NoTypeInformation";
        PROCESSES = "Get-CimInstance Win32_Process | Select ProcessId,ParentProcessId,"
                  + "WorkingSetSize,KernelModeTime,UserModeTime,Name,CommandLine,ThreadCount,ExecutablePath,"
                  + "@{N='Created';E={if($_.CreationDate){$_.CreationDate.ToString('yyyy-MM-dd HH:mm:ss')}else{''}}},"
                  + "ReadTransferCount,WriteTransferCount "
                  + "| ConvertTo-Csv -NoTypeInformation";
        NETSTAT = "netstat -ano";
        // 规则与端口筛选器（MSFT_NetFirewallPortFilter）共用 InstanceID：先按 InstanceID 建哈希表再逐条关联，
        // 一次性取回协议 / 本地端口 / 远端端口（逐条管道 Get-NetFirewallPortFilter 会慢一个量级）；Any 由行解析归一为空串。
        // NETWORK SERVICE 账号下 Get-NetFirewallPortFilter 会「拒绝访问」：必须 $ErrorActionPreference 静默 +
        // try/catch 包住（否则错误文本混进标准输出把 JSON 顶掉，整批规则被解析成空列表）；失败时协议/端口留空，
        // Get-NetFirewallRule（该账号可读）照常返回规则。
        FIREWALL = "$ProgressPreference='SilentlyContinue'; $ErrorActionPreference='SilentlyContinue'; $ports=@{}; "
                  + "try { Get-NetFirewallPortFilter -ErrorAction Stop | ForEach-Object { $ports[$_.InstanceID]=$_ } } catch {}; "
                  + "Get-NetFirewallRule -ErrorAction SilentlyContinue | ForEach-Object { $p=$ports[$_.InstanceID]; [pscustomobject]@{ "
                  + "DisplayName=$_.DisplayName; Direction=[string]$_.Direction; Action=[string]$_.Action; "
                  + "Enabled=[string]$_.Enabled; Profile=[string]$_.Profile; "
                  + "Protocol=if($p){[string]$p.Protocol}else{''}; "
                  + "LocalPort=if($p){@($p.LocalPort) -join ','}else{''}; "
                  + "RemotePort=if($p){@($p.RemotePort) -join ','}else{''} } } | ConvertTo-Json -Depth 3";
        DRIVER = "Get-WindowsDriver -Online | Select-Object Driver, "
                  + "OriginalFileName, ProviderName, Version, ClassName, BootCritical, "
                  + "@{n='Date';e={[string]$_.Date}} | ConvertTo-Json -Depth 3";
        // 设备树：Win32_PnPEntity 给出名称/厂商/服务/类/状态，父设备取 DEVPKEY_Device_Parent。
        // 逐台 Get-PnpDeviceProperty 要 0.6s/台（160 台 50s+），改为把全部实例标识一次传给 -InstanceId 批量取（约 2s）
        DEVICE = "$ProgressPreference='SilentlyContinue'; "
                  + "$d=@(Get-CimInstance Win32_PnPEntity | Where-Object { $_.PNPDeviceID }); "
                  + "$ids=[string[]]@($d | ForEach-Object { [string]$_.PNPDeviceID }); "
                  + "$pm=@{}; if($ids.Count -gt 0){ foreach($x in @(Get-PnpDeviceProperty -InstanceId $ids -KeyName 'DEVPKEY_Device_Parent' -ErrorAction SilentlyContinue)){ if($x -and $x.Data){ $pm[[string]$x.InstanceId]=[string]$x.Data } } }; "
                  + "$im=@{}; if($ids.Count -gt 0){ foreach($x in @(Get-PnpDeviceProperty -InstanceId $ids -KeyName 'DEVPKEY_Device_InstallDate' -ErrorAction SilentlyContinue)){ if($x -and $x.Data){ try { $im[[string]$x.InstanceId]=([datetime]$x.Data).ToString('yyyy-MM-dd HH:mm') } catch { $im[[string]$x.InstanceId]=[string]$x.Data } } } }; "
                  + "$d | Select-Object Name, Manufacturer, Service, PNPClass, PNPDeviceID, Status, "
                  + "@{n='Parent';e={ $v=''; if($pm.ContainsKey([string]$_.PNPDeviceID)){ $v=[string]$pm[[string]$_.PNPDeviceID] }; $v }}, "
                  + "@{n='Installed';e={ $v=''; if($im.ContainsKey([string]$_.PNPDeviceID)){ $v=[string]$im[[string]$_.PNPDeviceID] }; if (-not $v -and $_.InstallDate) { try { "
                  + "$v=[Management.ManagementDateTimeConverter]::ToDateTime($_.InstallDate).ToString('yyyy-MM-dd HH:mm') "
                  + "} catch { $v=[string]$_.InstallDate } }; $v }} | ConvertTo-Json -Depth 3";
        VOLUMES = "Get-Volume | Select-Object DriveLetter, FileSystemLabel, FileSystem, Size, SizeRemaining "
                  + "| ConvertTo-Json -Depth 3";
        LOGICAL_DISKS = "Get-CimInstance Win32_LogicalDisk | Where-Object { $_.DriveType -eq 2 -or $_.DriveType -eq 3 "
                  + "-or $_.DriveType -eq 4 } | Select-Object DeviceID, VolumeName, FileSystem, Size, FreeSpace, DriveType "
                  + "| ConvertTo-Json -Depth 3";
    }

    /**
     * 系统事件（事件查看器通道 System / Application / Security 各取最近 80 条）：{@code Get-WinEvent}。
     *
     * <p>消息里的控制字符必须洗掉：PowerShell 5.1 的 {@code ConvertTo-Json} 会把部分控制字符原样写进字符串，
     * 严格 JSON 解析直接失败（实测 System 第 30 条左右 Message 处报 unexpected character）；
     * 同时截断到 1000 字符控制体积。Security 通道普通用户无权读取时静默跳过该通道（无系统事件）。
     * 本机实测三通道合计 240 条约 18s（Security 单通道 13s+）。脚本内不得出现双引号。</p>
     *
     * @return PowerShell 脚本，输出 JSON 数组
     */
    static String systemEvents() {
        return "$ProgressPreference='SilentlyContinue'; $out=New-Object System.Collections.ArrayList; "
                  + "foreach($log in @('System','Application','Security')){ "
                  + "try{ foreach($e in @(Get-WinEvent -LogName $log -MaxEvents 80 -ErrorAction Stop)){ "
                  + "$msg=[string]$e.Message; if($msg.Length -gt 1000){ $msg=$msg.Substring(0,1000) }; "
                  + "$msg=$msg -replace '[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]', ' '; "
                  + "[void]$out.Add([pscustomobject]@{ Time=([datetime]$e.TimeCreated).ToString('yyyy-MM-dd HH:mm:ss'); "
                  + "Level=[string]$e.LevelDisplayName; LevelNum=[int]$e.Level; Source=[string]$e.ProviderName; "
                  + "Channel=[string]$e.LogName; Id=[string]$e.Id; Message=$msg }) } }catch{} }; "
                  + "ConvertTo-Json -InputObject @($out) -Depth 3";
    }

    /**
     * 计划任务（任务计划程序全部任务）：{@code Get-ScheduledTask} 一次取回，触发器与动作压成可读文本。
     *
     * <p>不逐台调 {@code Get-ScheduledTaskInfo}：258 个任务要多花 ~20s，且个别任务会让它的管道输出把
     * JSON 流冲坏（实测第 45 条 Description 处解析失败）；下次 / 上次运行时间留空由界面显示「—」。
     * 本机实测全量 258 条约 11s。脚本内不得出现双引号（会被塞进 {@code powershell -Command "..."}）。</p>
     *
     * @return PowerShell 脚本，输出 JSON 数组
     */
    static String scheduledTasks() {
        return "$ProgressPreference='SilentlyContinue'; $out=New-Object System.Collections.ArrayList; "
                  + "foreach($t in @(Get-ScheduledTask -ErrorAction SilentlyContinue)){ "
                  + "$tr=@(); foreach($x in @($t.Triggers)){ if($x){ $c=[string]$x.CimClass.CimClassName; $c=$c -replace '^MSFT_Task',''; $c=$c -replace 'Trigger$',''; "
                  + "if($x.StartBoundary){$c=$c+'@'+[string]$x.StartBoundary}; if($x.DaysInterval){$c=$c+'/'+[string]$x.DaysInterval+'d'}; "
                  + "if($x.Repetition -and $x.Repetition.Interval){$c=$c+'/'+[string]$x.Repetition.Interval}; $tr+=$c } }; "
                  + "$ac=@(); foreach($a in @($t.Actions)){ if($a){ $ex=[string]$a.Execute; $ar=[string]$a.Arguments; if($ex){ if($ar){ $ac+=($ex+' '+$ar) } else { $ac+=$ex } } } }; "
                  + "$inf=$null; try { $inf=$t | Get-ScheduledTaskInfo -ErrorAction Stop } catch {}; "
                  + "$nr=''; $lr=''; if($inf){ if($inf.NextRunTime){ $nr=([datetime]$inf.NextRunTime).ToString('yyyy-MM-dd HH:mm') }; if($inf.LastRunTime -and ([datetime]$inf.LastRunTime).Year -gt 2000){ $lr=([datetime]$inf.LastRunTime).ToString('yyyy-MM-dd HH:mm') } }; "
                  + "[void]$out.Add([pscustomobject]@{ Name=[string]$t.TaskName; Path=[string]$t.TaskPath; State=[string]$t.State; Author=[string]$t.Author; "
                  + "Description=[string]$t.Description; UserId=[string]$t.Principal.UserId; Trigger=($tr -join ', '); Action=($ac -join ' ; '); NextRun=$nr; LastRun=$lr }) }; "
                  + "ConvertTo-Json -InputObject @($out) -Depth 3";
    }

      /**
       * 工具类，禁止实例化。
       */
    private WindowsProfileScripts() {
    }
}
