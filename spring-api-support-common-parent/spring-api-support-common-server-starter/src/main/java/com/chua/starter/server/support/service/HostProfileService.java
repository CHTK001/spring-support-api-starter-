package com.chua.starter.server.support.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.server.support.model.DeletedFilesVO;
import com.chua.starter.server.support.model.DiskRowVO;
import com.chua.starter.server.support.model.EnvVarVO;
import com.chua.starter.server.support.model.FirewallRuleRowVO;
import com.chua.starter.server.support.model.HostActionVO;
import com.chua.starter.server.support.model.HostProfileVO;
import com.chua.starter.server.support.model.HostResourceSummaryVO;
import com.chua.starter.server.support.model.MountRowVO;
import com.chua.starter.server.support.model.NetProcessRowVO;
import com.chua.starter.server.support.model.NetworkInterfaceRowVO;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.model.ProcessRowVO;
import com.chua.starter.server.support.model.SectionPage;
import com.chua.starter.server.support.model.ServiceRowVO;
import com.chua.starter.server.support.model.StartupItemVO;
import com.chua.starter.server.support.model.SystemConfigItemVO;

import java.util.List;

/**
 * 主机画像服务。
 *
 * <p>画像页的每一项数据都经 {@code SystemInfoProvider} 通道取得（Agent / SSH / WinRM / 本机 OSHI），
 * 概览与实时指标在拉取成功后回写主机台账，这样通道掉线时页面仍能显示最后一次已知状态，
 * 而不是整页空白。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
public interface HostProfileService {

    /**
     * 画像分区：监听端口
     */
    String SECTION_PORTS = "ports";

    /**
     * 画像分区：进程
     */
    String SECTION_PROCESSES = "processes";

    /**
     * 画像分区：服务
     */
    String SECTION_SERVICES = "services";

    /**
     * 画像分区：磁盘
     */
    String SECTION_DISKS = "disks";

    /**
     * 画像分区：网卡
     */
    String SECTION_NETWORK = "network";

    /**
     * 画像分区：环境变量
     */
    String SECTION_ENV = "env";

    /**
     * 画像分区：防火墙
     */
    String SECTION_FIREWALL = "firewall";

    /**
     * 画像分区：挂载盘
     */
    String SECTION_MOUNTS = "mounts";

    /**
     * 画像分区：系统配置（可热更新的内核参数）
     */
    String SECTION_SYSTEM_CONFIGS = "system-configs";

    /**
     * 画像分区：已删除但仍被占用的文件
     */
    String SECTION_DELETED_FILES = "deleted-files";

    /**
     * 画像分区：启动项（登录 / 开机自动运行的程序）
     */
    String SECTION_STARTUP = "startup";

    /**
     * 画像分区：性能扩展快照（CPU 规格 / 内存构成 / 物理磁盘 / GPU 引擎 / 电池详情）
     */
    String SECTION_PERF = "perf";

    /**
     * 拉取概览 + 实时指标并回写主机台账。
     *
     * @param hostId  主机标识
     * @param persist 是否回写台账（false 时只做只读探测）
     * @return 概览视图，含 info / metrics / host
     */
    ReturnResult<HostProfileVO> refresh(Long hostId, boolean persist);

    /**
     * 只读台账快照：不触发任何通道采集，直接由 {@code ms_server_host} 表中已持久化的概要 / 指标
     * 组装画像视图。进入画像页默认走这里；实时采集只由用户手动点「刷新主机」触发。
     *
     * @param hostId 主机标识
     * @return 表中保存的画像视图（从未采集过的字段为空）
     */
    ReturnResult<HostProfileVO> snapshot(Long hostId);

    /**
     * 本机性能扩展快照（性能页专用）：CPU 规格与内核时间、内存构成、物理磁盘计数器与介质信息、
     * GPU 引擎利用率与显存、电池电压 / 满充容量 / 循环次数。
     *
     * <p>仅本机 Windows 通道（{@code LOCAL}）提供；其它通道返回失败并说明原因，
     * 前端遇到失败保持「—」而不伪造。</p>
     *
     * @param hostId 主机标识
     * @return 性能扩展快照；通道不支持或采集代理未就绪时失败
     */
    ReturnResult<PerfSnapshotVO> perf(Long hostId);

    /**
     * 底部状态条的资源摘要：句柄 / inode 使用率。
     *
     * <p>与画像页的分区接口不同，这里只取两个轻量指标，供状态条每 30 秒推送一次；
     * 不组装整页画像，也不回写台账。</p>
     *
     * @param hostId 主机标识
     * @return 资源摘要（取不到的值为 -1）
     */
    ReturnResult<HostResourceSummaryVO> summary(Long hostId);

    /**
     * 监听端口分区（后端分页，返回真实条数）。
     *
     * @param hostId  主机标识
     * @param page    页码，可为 null
     * @param size    每页条数，可为 null
     * @param keyword 关键字，匹配端口/地址/状态/进程名，可为 null
     * @return 当前页端口占用行，含 total / truncated 标记
     */
    ReturnResult<SectionPage<NetProcessRowVO>> ports(Long hostId, Integer page, Integer size, String keyword);

    /**
     * 防火墙分区（后端分页，返回真实条数）。
     *
     * @param hostId  主机标识
     * @param page    页码，可为 null
     * @param size    每页条数，可为 null
     * @param keyword 关键字，匹配规则名/链/动作/协议/端口，可为 null
     * @return 当前页防火墙规则行，含 total / truncated 标记
     */
    ReturnResult<SectionPage<FirewallRuleRowVO>> firewall(Long hostId, Integer page, Integer size, String keyword);

    /**
     * 进程分区（后端分页，返回真实条数）。
     *
     * @param hostId  主机标识
     * @param page    页码，可为 null
     * @param size    每页条数，可为 null
     * @param keyword 关键字，匹配 PID/进程名/用户/命令行，可为 null
     * @return 进程视图列表，含 total / truncated 标记
     */
    ReturnResult<SectionPage<ProcessRowVO>> processes(Long hostId, Integer page, Integer size, String keyword);

    /**
     * 服务分区（后端分页，返回真实条数）。
     *
     * @param hostId  主机标识
     * @param page    页码，可为 null
     * @param size    每页条数，可为 null
     * @param keyword 关键字，匹配服务名/显示名/状态/启动类型，可为 null
     * @return 服务视图列表，含 total / truncated 标记
     */
    ReturnResult<SectionPage<ServiceRowVO>> services(Long hostId, Integer page, Integer size, String keyword);

    /**
     * 磁盘分区。
     *
     * @param hostId 主机标识
     * @return 磁盘视图
     */
    ReturnResult<List<DiskRowVO>> disks(Long hostId);

    /**
     * 网卡分区。
     *
     * @param hostId 主机标识
     * @return 网卡视图
     */
    ReturnResult<List<NetworkInterfaceRowVO>> network(Long hostId);

    /**
     * 环境变量分区。
     *
     * @param hostId 主机标识
     * @return 环境变量视图
     */
    ReturnResult<List<EnvVarVO>> env(Long hostId);

    /**
     * 挂载盘分区：当前挂载点与容量。
     *
     * @param hostId 主机标识
     * @return 挂载行列表
     */
    ReturnResult<List<MountRowVO>> mounts(Long hostId);

    /**
     * 挂载一个设备 / 卷。
     *
     * @param hostId  主机标识
     * @param source  设备或卷标识
     * @param target  挂载点 / 盘符
     * @param fsType  文件系统类型，可为空
     * @return 成功时为面向操作者的说明，失败时为原因
     */
    ReturnResult<String> mount(Long hostId, String source, String target, String fsType);

    /**
     * 卸载一个挂载点 / 盘符。
     *
     * @param hostId 主机标识
     * @param target 挂载点 / 盘符
     * @return 成功时为面向操作者的说明，失败时为原因
     */
    ReturnResult<String> unmount(Long hostId, String target);

    /**
     * 系统配置分区：可热更新的内核参数。
     *
     * @param hostId 主机标识
     * @return 配置项列表
     */
    ReturnResult<List<SystemConfigItemVO>> systemConfigs(Long hostId);

    /**
     * 修改一项系统配置（写后回读确认）。
     *
     * @param hostId 主机标识
     * @param key    配置键
     * @param value  新值
     * @return 成功时为面向操作者的说明，失败时为原因
     */
    ReturnResult<String> applySystemConfig(Long hostId, String key, String value);

    /**
     * 已删除但仍被进程占用的文件。
     *
     * @param hostId 主机标识
     * @return 采集结果（含平台是否支持）
     */
    ReturnResult<DeletedFilesVO> deletedFiles(Long hostId);

    /**
     * 启动项分区：登录 / 开机自动运行的程序。
     *
     * <p>Windows 合并注册表 Run 键、启动文件夹与带登录 / 开机触发器的计划任务；
     * POSIX 取已启用的 systemd 服务与 {@code /etc/init.d} 脚本。通道没有该能力时返回失败，
     * 不返回空列表冒充「没有启动项」。</p>
     *
     * @param hostId 主机标识
     * @return 启动项列表
     */
    ReturnResult<List<StartupItemVO>> startupItems(Long hostId);

    /**
     * 释放已删除文件占用的空间（截断描述符，不杀进程）。
     *
     * @param hostId 主机标识
     * @param pid    持有进程 ID
     * @param fd     文件描述符编号
     * @return 成功时为面向操作者的说明，失败时为原因
     */
    ReturnResult<String> releaseDeletedFile(Long hostId, long pid, int fd);
    /**
     * System Informer 扩展查询（进程详情 / 模块 / 句柄 / GPU / 传感器）。
     *
     * @param hostId 主机标识
     * @param op     op 名（process.detail / process.modules / process.handles / gpu.list / sensor.list）
     * @param pid    进程 id，op 需要时传
     * @return 统一响应 JSON 文本；通道不支持时返回 null
     */
    ReturnResult<String> sysInformerQuery(Long hostId, String op, Integer pid);
    ReturnResult<com.chua.starter.server.support.model.HostActionVO> releaseMemory(Long hostId, Integer pid);

    ReturnResult<com.chua.starter.server.support.model.ProcessDetailVO> processDetail(Long hostId, int pid);

    ReturnResult<List<com.chua.starter.server.support.model.ModuleRowVO>> processModules(Long hostId, int pid);

    ReturnResult<List<com.chua.starter.server.support.model.HandleRowVO>> processHandles(Long hostId, int pid);

    ReturnResult<List<com.chua.starter.server.support.model.GpuRowVO>> gpus(Long hostId);

    ReturnResult<List<com.chua.starter.server.support.model.SensorRowVO>> sensors(Long hostId);
    ReturnResult<List<com.chua.starter.server.support.model.MappingRowVO>> processMappings(Long hostId, int pid);

    ReturnResult<com.chua.starter.server.support.model.CredentialVO> processCredential(Long hostId, int pid);

    /**
     * 物理内存条列表（SMBIOS）。
     *
     * @param hostId 主机标识
     * @return 插槽列表；通道不支持时返回失败并说明原因
     */
    ReturnResult<List<com.chua.starter.server.support.model.MemoryModuleRowVO>> memoryModules(Long hostId);

    /**
     * 磁盘 IO 累计计数。
     *
     * @param hostId 主机标识
     * @return 设备列表；通道不支持时返回失败并说明原因
     */
    ReturnResult<List<com.chua.starter.server.support.model.DiskIoRowVO>> diskIo(Long hostId);

    /**
     * 电池列表。
     *
     * @param hostId 主机标识
     * @return 电池列表；通道不支持时返回失败并说明原因
     */
    ReturnResult<List<com.chua.starter.server.support.model.BatteryRowVO>> batteries(Long hostId);

    /**
     * 进程调用栈。
     *
     * @param hostId 主机标识
     * @param pid    进程 ID
     * @param tid    线程 ID，可空
     * @param kernel 是否要内核态栈
     * @return 调用栈；平台不支持时返回失败并说明原因
     */
    ReturnResult<com.chua.starter.server.support.model.ProcessStackVO> processStack(
            Long hostId, int pid, Long tid, boolean kernel);

    /**
     * 查找句柄 / 模块（Find Handles or DLLs）。
     *
     * @param hostId 主机标识
     * @param query  查询条件（关键字 / 类别 / 条数上限）
     * @return 命中行；通道不支持时返回失败并说明原因，不返回空表冒充「没有结果」
     */
    ReturnResult<List<com.chua.starter.server.support.model.FindRowVO>> findHandlesOrModules(
            Long hostId, com.chua.starter.server.support.model.FindQuery query);
}
