package com.chua.starter.server.support.spi;

import com.chua.starter.server.support.util.HostPlatforms;
import com.chua.starter.server.support.enums.ProcessAction;
import com.chua.starter.server.support.enums.ServiceAction;
import com.chua.starter.server.support.enums.ShellDialect;
import com.chua.starter.server.support.model.DeletedFilesVO;
import com.chua.starter.server.support.model.DeviceRowVO;
import com.chua.starter.server.support.model.ScheduledTaskRowVO;
import com.chua.starter.server.support.model.SystemEventRowVO;
import com.chua.starter.server.support.model.DiskPartitionRowVO;
import com.chua.starter.server.support.model.DriverRowVO;
import com.chua.starter.server.support.model.EnvVarVO;
import com.chua.starter.server.support.model.FirewallRuleInputVO;
import com.chua.starter.server.support.model.FirewallRuleRowVO;
import com.chua.starter.server.support.model.FirewallRuleUpdateVO;
import com.chua.starter.server.support.model.HostActionVO;
import com.chua.starter.server.support.model.InodeUsageVO;
import com.chua.starter.server.support.model.MountRowVO;
import com.chua.starter.server.support.model.NetworkConfigVO;
import com.chua.starter.server.support.model.ProcessThreadRowVO;
import com.chua.starter.server.support.model.StartupItemVO;
import com.chua.starter.server.support.model.SystemConfigItemVO;
import com.chua.starter.server.support.support.ShellSupport;
import com.chua.starter.server.support.entity.MsServerHost;

import java.util.List;

/**
 * 主机平台能力集：命令文本的唯一存放地。
 *
 * <p>控制层与 {@link SystemInfoProvider} 各通道实现都不拼命令：动作（杀进程、重启进程、服务启停、
 * 网络配置）与平台专属采集（防火墙、驱动、线程、分区）按目标主机真实平台解析到本类的子类，
 * 由子类给出命令文本、回查确认与输出解析。新增平台只加一个子类，通道实现与调用方均不动。</p>
 *
 * <p>命令一律经 {@link ShellSupport} 植入退出码探针，因此「目标机报了错」不会被当成执行成功；
 * 动作是否生效还要回查（进程是否消失、服务状态是否翻转），不能凭命令有回显推断。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
public abstract class HostOperations {

    private static final java.util.regex.Pattern FIRST_INTEGER_PATTERN = java.util.regex.Pattern.compile("-?\\d+");

    /**
     * 命令默认预算（秒）
     */
    protected static final long DEFAULT_TIMEOUT_SECONDS = 25L;

    /**
     * 目标主机所在通道
     */
    protected final SystemInfoProvider channel;

    /**
     * 目标主机
     */
    protected final MsServerHost host;

    /**
     * @param channel 目标主机所在通道
     * @param host    目标主机
     */
    protected HostOperations(SystemInfoProvider channel, MsServerHost host) {
        this.channel = channel;
        this.host = host;
    }

    /**
     * 按目标主机真实平台解析能力集。
     *
     * @param channel 目标主机所在通道
     * @param host    目标主机
     * @return 平台能力集，永不为 null
     */
    public static HostOperations of(SystemInfoProvider channel, MsServerHost host) {
        // 平台 → 实现的映射全部交给 SPI（HostOperationsProvider 扩展点）：
        // 这里曾经是 `Windows ? WindowsHostOperations : PosixHostOperations` 的三元判断，
        // 新增平台就得改这个方法；现在新增平台只加一个实现类并登记扩展点即可。
        return HostOperationsRegistry.resolve(channel, host);
    }

    /**
     * 关闭进程：下发杀进程命令后回查进程是否真的消失。
     *
     * @param pid  进程 ID
     * @param port 端口，仅用于回显，可为空
     * @return 动作结果
     */
    public final HostActionVO killProcess(int pid, Integer port) {
        if (!processAlive(pid)) {
            return HostActionVO.fail("进程 " + pid + " 不存在");
        }
        ShellSupport.ProbeResult result = run(killCommand(pid));
        String suffix = port == null ? "" : " (端口 " + port + ")";
        for (int i = 0; i < 3; i++) {
            if (!processAlive(pid)) {
                return HostActionVO.ok("进程 " + pid + suffix + " 已关闭" + detail(result));
            }
            sleepQuietly(800L);
        }
        String detail = detail(result);
        return HostActionVO.fail("进程 " + pid + suffix + " 未能关闭"
                + (detail.isEmpty() ? "（进程可能不存在或权限不足）" : detail));
    }

    /**
     * 服务启停：下发动作命令后复查真实状态，避免把「指令已下发」当成成功。
     *
     * @param name   服务名
     * @param action 动作
     * @return 动作结果
     */
    public final HostActionVO controlService(String name, ServiceAction action) {
        String safe = safeName(name);
        ShellSupport.ProbeResult result = run(serviceCommand(safe, action));
        String expect = action.expectState();
        String last = "";
        for (int i = 0; i < 4; i++) {
            last = serviceState(safe);
            if (expect.equals(last)) {
                return HostActionVO.ok("服务 " + name + " 已" + action.getDesc() + "（当前 " + last + "）" + detail(result));
            }
            if ("MISSING".equals(last) || "UNKNOWN".equals(last)) {
                break;
            }
            sleepQuietly(1000L);
        }
        return HostActionVO.fail("服务 " + name + " " + action.getDesc() + "未生效，当前状态 " + last + detail(result));
    }

    /**
     * 按原命令行重启进程。
     *
     * @param pid 进程 ID
     * @return 动作结果，Windows 成功时带新进程号
     */
    public abstract HostActionVO restartProcess(int pid);

    /**
     * 挂起 / 恢复进程（改运行态，不终止进程）。
     *
     * <p>成功与否由「线程挂起状态」回查判定，不能凭命令返回码推断：
     * 权限不足时下发动作可能返回 0 但什么也没做。实现见各平台子类的
     * {@link #suspendCommand(int)} / {@link #resumeCommand(int)} 与
     * {@link #suspendedThreadCount(int)}。</p>
     *
     * @param pid    进程 ID
     * @param action 挂起或恢复
     * @return 动作结果
     */
    public final HostActionVO controlProcess(int pid, ProcessAction action) {
        if (pid <= 0) {
            return HostActionVO.fail("非法进程号: " + pid);
        }
        if (!processAlive(pid)) {
            return HostActionVO.fail("进程 " + pid + " 不存在");
        }
        boolean expectSuspended = action == ProcessAction.SUSPEND;
        ShellSupport.ProbeResult result = run(expectSuspended ? suspendCommand(pid) : resumeCommand(pid));
        long last = -1L;
        for (int i = 0; i < 4; i++) {
            last = suspendedThreadCount(pid);
            if (last >= 0 && (last > 0) == expectSuspended) {
                return HostActionVO.ok("进程 " + pid + " 已" + action.getDesc()
                        + "（挂起线程数 " + last + "）" + detail(result));
            }
            sleepQuietly(400L);
        }
        return HostActionVO.fail("进程 " + pid + " " + action.getDesc() + "未生效（挂起线程数 "
                + (last < 0 ? "无法判定" : String.valueOf(last)) + "）" + detail(result));
    }

    /**
     * 设置进程优先级类。
     *
     * @param pid     进程 ID
     * @param priority 优先级类（idle / below_normal / normal / above_normal / high / realtime）
     * @return 动作结果
     */
    public HostActionVO setProcessPriority(int pid, String priority) {
        return HostActionVO.fail("当前平台不支持在系统内调整进程优先级");
    }

    /**
     * 设置进程 CPU 亲和（可用处理器集合）。
     *
     * @param pid    进程 ID
     * @param cpus   处理器序号，如 {@code 0,1,2}
     * @return 动作结果
     */
    public HostActionVO setProcessAffinity(int pid, String cpus) {
        return HostActionVO.fail("当前平台不支持在系统内调整进程 CPU 亲和");
    }

    /**
     * 挂起命令。
     *
     * @param pid 进程 ID
     * @return 命令行
     */
    protected String suspendCommand(int pid) {
        return "";
    }

    /**
     * 恢复命令。
     *
     * @param pid 进程 ID
     * @return 命令行
     */
    protected String resumeCommand(int pid) {
        return "";
    }

    /**
     * 回查进程当前处于挂起态的线程数。
     *
     * @param pid 进程 ID
     * @return 挂起线程数；无法判定返回 -1
     */
    protected long suspendedThreadCount(int pid) {
        return -1L;
    }


    /**
     * 设置系统级（持久化）环境变量，下发后回读值确认。
     *
     * @param rawName 变量名
     * @param value   变量值，null 按空串处理
     * @return 动作结果
     */
    public final HostActionVO setEnvVar(String rawName, String value) {
        String name = envName(rawName);
        if (name == null) {
            return HostActionVO.fail("非法环境变量名: " + rawName);
        }
        String v = value == null ? "" : value;
        ShellSupport.ProbeResult result = run(envSetCommand(name, v));
        if (result.failed()) {
            return HostActionVO.fail("环境变量 " + name + " 设置失败" + detail(result));
        }
        String got = readEnvValue(name);
        if (v.equals(got)) {
            return HostActionVO.ok("环境变量 " + name + " 已设置" + detail(result));
        }
        return HostActionVO.fail("环境变量 " + name + " 设置后回读不一致（期望 " + v + "，实际 " + got + "）"
                + detail(result));
    }

    /**
     * 删除系统级环境变量，下发后回读确认已不存在。
     *
     * @param rawName 变量名
     * @return 动作结果
     */
    public final HostActionVO deleteEnvVar(String rawName) {
        String name = envName(rawName);
        if (name == null) {
            return HostActionVO.fail("非法环境变量名: " + rawName);
        }
        ShellSupport.ProbeResult result = run(envDeleteCommand(name));
        if (result.failed()) {
            return HostActionVO.fail("环境变量 " + name + " 删除失败" + detail(result));
        }
        String got = readEnvValue(name);
        if (got == null) {
            return HostActionVO.ok("环境变量 " + name + " 已删除" + detail(result));
        }
        return HostActionVO.fail("环境变量 " + name + " 仍存在" + detail(result));
    }

    /**
     * 新增防火墙规则。
     *
     * @param rule 规则入参
     * @return 动作结果
     */
    public abstract HostActionVO addFirewallRule(FirewallRuleInputVO rule);

    /**
     * 修改防火墙规则（改）。
     *
     * <p>与新增 / 删除同属 SPI 平台能力集：定位字段与可改字段见 {@link FirewallRuleUpdateVO}。
     * Windows 走 {@code netsh advfirewall firewall set rule ... new ...}；Linux iptables 按
     * {@code chain + num} 用 {@code iptables -R} 原地替换（跨链时先插后删、删失败回滚）；
     * macOS pf 按锚点内序号重写锚点规则行并重载。</p>
     *
     * @param rule 修改入参
     * @return 动作结果
     */
    public abstract HostActionVO updateFirewallRule(FirewallRuleUpdateVO rule);

    /**
     * 删除防火墙规则。
     *
     * @param name  规则显示名（Windows）
     * @param chain 链名（Linux iptables）
     * @param num   规则序号（Linux iptables）
     * @return 动作结果
     */
    public abstract HostActionVO deleteFirewallRule(String name, String chain, Integer num);

    /**
     * 设置持久环境变量的命令。
     *
     * @param name  已校验的变量名
     * @param value 变量值
     * @return 命令行
     */
    protected abstract String envSetCommand(String name, String value);

    /**
     * 删除持久环境变量的命令。
     *
     * @param name 已校验的变量名
     * @return 命令行
     */
    protected abstract String envDeleteCommand(String name);

    /**
     * 读取持久化的变量值。
     *
     * @param name 已校验的变量名
     * @return 变量值，不存在返回 null
     */
    protected abstract String readEnvValue(String name);

    /**
     * 校验环境变量名，合法返回原名，否则 null。
     *
     * @param name 原始名称
     * @return 变量名，非法返回 null
     */
    protected static String envName(String name) {
        if (name == null) {
            return null;
        }
        String n = name.trim();
        return n.matches("^[A-Za-z_][A-Za-z0-9_]*$") ? n : null;
    }

    /**
     * 应用网络配置。
     *
     * @param config 配置项
     * @return 动作结果；平台不支持该能力时返回失败并说明原因
     */
    public abstract HostActionVO applyNetworkConfig(NetworkConfigVO config);

    /**
     * 防火墙规则。
     *
     * @return 规则列表，采集失败时抛出带目标机原因的异常
     */
    public abstract List<FirewallRuleRowVO> firewallRules();

    /**
     * 驱动列表。
     *
     * @return 驱动列表，采集失败时抛出带目标机原因的异常
     */
    public abstract List<DriverRowVO> drivers();

    /**
     * 设备清单（PNP 设备：名称 / 厂商 / 服务 / 类 / 枚举器 / 安装时间）。
     *
     * @return 设备列表
     */
    public abstract List<DeviceRowVO> devices();

    /**
     * 主机计划任务清单（Windows 任务计划程序 / Linux systemd timers + cron / macOS launchd）。
     *
     * @return 计划任务列表
     */
    public abstract List<ScheduledTaskRowVO> scheduledTasks();

    /**
     * 主机系统事件 / 日志（只读）：Windows 事件通道 / Linux journald（回退 syslog、dmesg）/ macOS 统一日志。
     *
     * @return 事件行列表（近期条目）
     */
    public abstract List<SystemEventRowVO> systemEvents();

    /**
     * 进程的线程列表。
     *
     * @param pid 进程 ID
     * @return 线程列表
     */
    public abstract List<ProcessThreadRowVO> processThreads(int pid);

    /**
     * 进程的环境变量。
     *
     * <p>POSIX 读 {@code /proc/<pid>/environ}（同用户或 root 才有权限）；Windows 读取其他
     * 进程的 PEV 需要调试权限，默认实现如实返回空表，由页面说明「该平台取不到」，
     * 而不是伪造一份当前进程的变量糊弄过去。</p>
     *
     * @param pid 进程 ID
     * @return 变量列表，永不为 null
     */
    public List<EnvVarVO> processEnv(int pid) {
        return List.of();
    }

    /**
     * 进程的工作目录。
     *
     * <p>POSIX 读 {@code /proc/<pid>/cwd}（macOS 退化为 {@code lsof -d cwd}）；
     * 取不到时返回空串，不做「猜一个」的回退。</p>
     *
     * @param pid 进程 ID
     * @return 绝对路径，取不到返回空串
     */
    public String processCwd(int pid) {
        return "";
    }

    /**
     * 主机句柄数：Windows 为系统句柄总数（各进程 HandleCount 汇总），
     * POSIX 为已分配的打开文件句柄数。
     *
     * <p>命令文本按平台差异放在本层：Windows 走 PowerShell，POSIX 读 {@code /proc/sys/fs/file-nr}
     * （macOS 回退 {@code sysctl kern.num_files}）。取不到时返回 -1，不抛异常——
     * 句柄数只是画像的一项指标，拿不到不应让整页采集失败。</p>
     *
     * @return 句柄数，取不到返回 -1
     */
    public abstract long handleCount();

    /**
     * 根文件系统的 inode 使用情况。
     *
     * <p>inode 用尽时即使磁盘还有空间也写不进去，是 Linux 上「磁盘没满但写失败」的常见原因，
     * 所以底部状态条要单独看一个使用率。Windows 没有 inode 概念，默认返回
     * {@link InodeUsageVO#unknown()}（各字段 -1，前端显示「—」）。</p>
     *
     * @return inode 使用情况，取不到时为 unknown
     */
    public InodeUsageVO inodeUsage() {
        return InodeUsageVO.unknown();
    }

    /**
     * 挂载盘列表（设备 / 挂载点 / 文件系统 / 容量）。
     *
     * <p>与 {@link #diskPartitions()} 的分工：分区看的是「一块盘多大、用了多少」，
     * 挂载看的是「什么设备挂在哪个目录」，两者在 Linux 上并非一一对应（一个设备可以挂多处）。
     * 平台不支持时返回空列表，不抛异常。</p>
     *
     * @return 挂载行列表，永不为 null
     */
    public List<MountRowVO> mounts() {
        return List.of();
    }

    /**
     * 挂载一个设备 / 卷。
     *
     * @param source 设备（Linux /dev/sdb1、UUID=...）或卷标识
     * @param target 挂载点（Linux 目录、Windows 盘符）
     * @param fsType 文件系统类型，空串表示由目标机自动识别
     * @return 动作结果；平台不支持时返回失败并说明原因
     */
    public HostActionVO mount(String source, String target, String fsType) {
        return HostActionVO.fail("当前平台不支持在系统内执行挂载");
    }

    /**
     * 卸载一个挂载点 / 盘符。
     *
     * @param target 挂载点（Linux 目录、Windows 盘符）
     * @return 动作结果；平台不支持时返回失败并说明原因
     */
    public HostActionVO unmount(String target) {
        return HostActionVO.fail("当前平台不支持在系统内执行卸载");
    }

    /**
     * 已删除但仍被进程占用的文件（deleted-but-open）。
     *
     * <p>默认返回「平台不支持」而不是空列表：空列表会被读成「这台机器没有这种文件」，
     * 而实际往往是当前通道拿不到句柄信息。</p>
     *
     * @return 采集结果，永不为 null
     */
    public DeletedFilesVO deletedFiles() {
        return DeletedFilesVO.unsupported("当前平台 / 采集通道不支持枚举已删除但仍被占用的文件");
    }

    /**
     * 把已删除文件的描述符截断为 0，释放其占用的磁盘块（不杀进程）。
     *
     * @param pid 持有进程 ID
     * @param fd  文件描述符编号
     * @return 动作结果；平台不支持时返回失败并说明原因
     */
    public HostActionVO releaseDeletedFile(long pid, int fd) {
        return HostActionVO.fail("当前平台不支持释放已删除文件");
    }

    /**
     * 可热更新的主机系统配置项（句柄上限 / inotify 上限 / 端口队列等）。
     *
     * <p>只返回目标机真实存在、且本系统能读写的项：读不到的不编造，
     * 不支持的不出现在列表里。默认返回空列表。</p>
     *
     * @return 配置项列表，永不为 null
     */
    public List<SystemConfigItemVO> systemConfigs() {
        return List.of();
    }

    /**
     * 修改一项系统配置（写后回读确认）。
     *
     * @param key   配置键（实现侧按白名单校验）
     * @param value 新值
     * @return 动作结果；不支持或校验失败时返回失败并说明原因
     */
    public HostActionVO applySystemConfig(String key, String value) {
        return HostActionVO.fail("当前平台不支持在系统内修改该配置");
    }

    /**
     * 从命令输出里取第一个整数。
     *
     * @param text 命令输出
     * @return 首个整数，取不到返回 -1
     */
    protected static long firstInt(String text) {
        if (text == null) {
            return -1L;
        }
        java.util.regex.Matcher matcher = FIRST_INTEGER_PATTERN.matcher(text);
        if (!matcher.find()) {
            return -1L;
        }
        try {
            return Long.parseLong(matcher.group());
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /**
     * 磁盘分区列表。
     *
     * @return 分区列表
     */
    public abstract List<DiskPartitionRowVO> diskPartitions();

    /**
     * 物理内存条（SMBIOS）。
     *
     * @return 插槽列表；平台不支持返回 null
     */
    public List<com.chua.starter.server.support.model.MemoryModuleRowVO> memoryModules() {
        return null;
    }

    /**
     * 磁盘 IO 累计计数。
     *
     * @return 设备列表；平台不支持返回 null
     */
    public List<com.chua.starter.server.support.model.DiskIoRowVO> diskIo() {
        return null;
    }

    /**
     * 电池列表。
     *
     * @return 电池列表；平台不支持返回 null
     */
    public List<com.chua.starter.server.support.model.BatteryRowVO> batteries() {
        return null;
    }

    /* ---------- 进程深度内省（平台原生命令，通道无关） ---------- */

    /**
     * 进程已加载模块。
     *
     * <p>返回 {@code null} 表示该平台方法集没有实现这项能力，调用方据此回答「通道不支持」；
     * 空列表是<b>查到了但没有模块</b>（内核线程等），两者不能混为一谈。</p>
     *
     * @param pid 进程 ID
     * @return 模块列表；平台不支持返回 null
     */
    public List<com.chua.starter.server.support.model.ModuleRowVO> processModules(int pid) {
        return null;
    }

    /**
     * 进程持有的句柄 / 文件描述符。
     *
     * @param pid 进程 ID
     * @return 句柄列表；平台不支持返回 null
     */
    public List<com.chua.starter.server.support.model.HandleRowVO> processHandles(int pid) {
        return null;
    }

    /**
     * 进程的虚拟内存映射。
     *
     * @param pid 进程 ID
     * @return 映射列表；平台不支持返回 null
     */
    public List<com.chua.starter.server.support.model.MappingRowVO> processMappings(int pid) {
        return null;
    }

    /**
     * 进程调用栈。
     *
     * <p>返回 {@code null} 表示该平台没有实现这项能力；有实现但取不到时返回带
     * {@code error} 的对象，让前端能显示真实原因（权限不足、内核态不支持、只支持本进程等）。</p>
     *
     * @param pid    进程 ID
     * @param tid    线程 ID，可空
     * @param kernel 是否要内核态栈
     * @return 调用栈；平台不支持返回 null
     */
    public com.chua.starter.server.support.model.ProcessStackVO processStack(int pid, Long tid, boolean kernel) {
        return null;
    }

    /**
     * 进程的令牌 / 凭据上下文。
     *
     * @param pid 进程 ID
     * @return 凭据；平台不支持返回 null
     */
    public com.chua.starter.server.support.model.CredentialVO processCredential(int pid) {
        return null;
    }


    /* ---------- 启动项（登录 / 开机自动运行的程序） ---------- */

    /**
     * 启动项列表。
     *
     * <p>返回 {@code null} 表示该平台方法集没有实现这项能力（调用方据此回答「通道不支持」）；
     * 空列表是<b>查到了但确实没有启动项</b>。两者不能混为一谈，所以默认值不是 {@code List.of()}。</p>
     *
     * @return 启动项列表；平台不支持返回 null
     */
    public List<StartupItemVO> startupItems() {
        return null;
    }

    /**
     * 启用 / 禁用一项启动项（写后回读确认）。
     *
     * <p>返回 {@code null} 表示该平台方法集没有实现这项能力。动作是否生效由实现侧回查目标机
     * 真实状态判定，不能凭命令退出码推断：注册表写的是 {@code StartupApproved} 的启用位，
     * 计划任务走 {@code Enable/Disable-ScheduledTask}，systemd 走 {@code systemctl enable/disable}。</p>
     *
     * @param item    启动项（实现侧按 {@code source} 选择落点，按 {@code location} + {@code name} 定位）
     * @param enabled true 启用、false 禁用
     * @return 动作结果；平台不支持返回 null
     */
    public HostActionVO setStartupEnabled(StartupItemVO item, boolean enabled) {
        return null;
    }

    /**
     * 进程是否存在。
     *
     * <p>用一条存在性探测命令而不是拉全量进程表：动作前后要多次回查，全表在 Agent 通道上一次就要几秒。</p>
     *
     * @param pid 进程 ID
     * @return 存在返回 true
     */
    protected abstract boolean processAlive(int pid);

    /**
     * 杀进程命令。
     *
     * @param pid 进程 ID
     * @return 命令行
     */
    protected abstract String killCommand(int pid);

    /**
     * 服务动作命令。
     *
     * @param name   已净化的服务名
     * @param action 动作
     * @return 命令行
     */
    protected abstract String serviceCommand(String name, ServiceAction action);

    /**
     * 查询单个服务的当前状态。
     *
     * @param name 已净化的服务名
     * @return {@code RUNNING} / {@code STOPPED} / {@code MISSING} / {@code UNKNOWN}
     */
    protected abstract String serviceState(String name);

    /**
     * 以目标通道的真实方言下发命令并还原探针结果。
     *
     * @param cmd 目标方言原生命令
     * @return 探针还原结果，永不为 null
     */
    protected ShellSupport.ProbeResult run(String cmd) {
        return run(cmd, DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * 以指定预算下发命令。
     *
     * <p>不同采集的耗时差两个量级：读 {@code /proc} 是毫秒级，而首次 WMI 查询（{@code Win32_PerfRawData}、
     * {@code Win32_PhysicalMemory}）要起 WMI 服务并预热，实测可达 25 秒以上——沿用统一预算会
     * 让「第一次点磁盘 IO」必定失败，第二次又正常，看起来像随机故障。</p>
     *
     * <p>预算由平台子类按命令声明（{@link #commandTimeoutSeconds(String)}），
     * 通道只负责在超时内把命令送进目标机。</p>
     *
     * @param cmd      目标方言原生命令
     * @param seconds  期望的等待预算（秒），会被平台子类按命令再上调
     * @return 探针还原结果，永不为 null
     */
    protected ShellSupport.ProbeResult run(String cmd, long seconds) {
        ShellDialect dialect = channel.shellDialect(host);
        ShellSupport.Probe probe = ShellSupport.compose(null, cmd, dialect);
        long budget = Math.max(seconds, commandTimeoutSeconds(cmd));
        return ShellSupport.interpret(channel.exec(host, probe.line(), budget), probe);
    }

    /**
     * 命令预算：默认沿用通道默认值，平台子类可对慢命令上调。
     *
     * @param cmd 目标方言原生命令
     * @return 期望等待秒数
     */
    protected long commandTimeoutSeconds(String cmd) {
        return DEFAULT_TIMEOUT_SECONDS;
    }

    /**
     * 下发只读采集命令，失败时抛出带目标机原因的错误。
     *
     * @param cmd 目标方言原生命令
     * @return 命令输出
     */
    protected String output(String cmd) {
        ShellSupport.ProbeResult result = run(cmd);
        if (result.failed()) {
            throw new IllegalStateException(reason(result));
        }
        return result.output();
    }

    /**
     * 取失败原因文本。
     *
     * @param result 探针还原结果
     * @return 原因文本，可为空串
     */
    protected static String reason(ShellSupport.ProbeResult result) {
        String output = result.output() == null ? "" : result.output();
        return result.reason() == null ? output : (output.isEmpty() ? result.reason() : result.reason() + " | " + output);
    }

    /**
     * 结果说明后缀。
     *
     * @param result 探针还原结果
     * @return 形如 {@code : 原因}，无内容时返回空串
     */
    protected static String detail(ShellSupport.ProbeResult result) {
        String text = result.failed() ? reason(result) : result.output();
        return text == null || text.isBlank() ? "" : ": " + text.trim();
    }

    /**
     * 剔除名称里的 shell 元字符，防止拼接命令时被注入。
     *
     * @param name 原始名称
     * @return 可安全拼进命令的名称
     */
    protected static String safeName(String name) {
        return name == null ? "" : name.replaceAll("[\";&|`$\\\\]", "");
    }

    /**
     * 归一字符串，null 转空串并去首尾空白。
     *
     * @param value 原始值
     * @return 字符串
     */
    protected static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * 睡眠指定毫秒，被打断时恢复中断标记。
     *
     * @param millis 毫秒
     */
    protected static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
