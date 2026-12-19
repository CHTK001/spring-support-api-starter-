package com.chua.starter.server.support.controller;

import java.util.List;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.model.DeletedFileReleaseVO;
import com.chua.starter.server.support.model.HostActionVO;
import com.chua.starter.server.support.model.HostProfileVO;
import com.chua.starter.server.support.model.HostResourceSummaryVO;
import com.chua.starter.server.support.model.MountRequestVO;
import com.chua.starter.server.support.model.StartupItemVO;
import com.chua.starter.server.support.model.SystemConfigApplyVO;
import com.chua.starter.server.support.service.HostProfileService;
import com.chua.starter.server.support.service.HostSummarySseService;
import com.chua.starter.server.support.service.NativeCapabilityService;
import com.chua.starter.server.support.service.ServerHostService;
import com.chua.starter.server.support.spi.SystemInfoProvider;
import com.chua.starter.server.support.spi.SystemInfoProviderRouter;
import com.chua.starter.server.support.constants.ServerConstants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

/**
 * 主机画像控制器
 * <p>
 * 画像页所有远端数据一律经采集通道（Agent / SSH / WinRM / 本机 OSHI）获取：概览与实时指标在
 * 成功后回写主机台账，通道不可达时把原因显式返回并记入 ms_server_host 的失败列，不返回空壳数据。
 * </p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Tag(name = "主机画像", description = "基于采集通道的主机画像数据")
@RestController
@RequiredArgsConstructor
@RequestMapping(ServerConstants.API_PREFIX + "/host/profile")
public class HostProfileController {

    /**
     * 画像服务
    */
    private final HostProfileService profileService;

    /**
     * 本机原生能力探测（System Informer 是否可用）
     */
    private final NativeCapabilityService nativeCapabilityService;

    /**
     * 本机原生采集能力（System Informer 可用性）。
     *
     * <p>主机资产页与 Find handles/DLLs 的入口门禁据此判断：拿不到原生库就明确回答
     * 「不支持」并给出原因，而不是让用户点进去看到空列表。</p>
     *
     * @return 能力快照
     */
    @Operation(summary = "本机原生采集能力", description = "System Informer 原生库是否可用、平台与快照字节数")
    @Permission("admin")
    @GetMapping("/native-capability")
    public ReturnResult<NativeCapabilityService.SysInformerCapability> nativeCapability() {
        return ReturnResult.ok(nativeCapabilityService.sysInformer());
    }

    /**
     * 资源摘要推送服务（状态条的句柄 / inode 走 SSE，不再由页面轮询）
     */
    private final HostSummarySseService summarySseService;

    /**
     * 采集通道路由器：启动项读写经目标机平台能力集，与画像其它分区同源
     */
    private final SystemInfoProviderRouter providerRouter;

    /**
     * 主机台账服务（按主机标识取目标主机）
     */
    private final ServerHostService serverHostService;

    /**
     * 底部状态条资源摘要（一次性拉取）。
     *
     * @param hostId 主机标识
     * @return 句柄数与根分区 inode 使用率
     */
    @Operation(summary = "主机资源摘要", description = "句柄数与根分区 inode 使用率，供状态条一次性拉取")
    @GetMapping("/{hostId}/summary")
    public ReturnResult<HostResourceSummaryVO> summary(@PathVariable Long hostId) {
        return profileService.summary(hostId);
    }

    /**
     * 订阅资源摘要推送：订阅后立即推一次，之后每 30 秒推一次（经主机资产 SSE 下发）。
     *
     * @param hostId   主机标识
     * @param clientId 前端 SSE 连接标识
     * @return 是否订阅成功
     */
    @Operation(summary = "订阅主机资源摘要", description = "经主机资产 SSE 的 host-summary 事件定向推送")
    @PostMapping("/{hostId}/summary/subscribe")
    public ReturnResult<Void> subscribeSummary(@PathVariable Long hostId, @RequestParam String clientId) {
        summarySseService.subscribe(clientId, hostId);
        return ReturnResult.ok();
    }

    /**
     * 取消资源摘要订阅。
     *
     * @param clientId 前端 SSE 连接标识
     * @return 是否取消成功
     */
    @Operation(summary = "取消主机资源摘要订阅", description = "切换主机或离开页面时调用")
    @DeleteMapping("/summary/subscribe")
    public ReturnResult<Void> unsubscribeSummary(@RequestParam String clientId) {
        summarySseService.unsubscribe(clientId);
        return ReturnResult.ok();
    }

    /**
     * 概览 + 实时指标。
     *
     * @param hostId  主机标识
     * @param live    是否实时采集：默认 false，只读台账快照（进入画像不触发采集）；true 时经通道实时拉取
     * @param persist 实时采集时是否回写主机台账，默认 true（仅 live=true 生效）
     * @return 画像数据
     */
    @Operation(summary = "主机画像概览", description = "默认只读台账快照；live=true 实时采集基础信息与指标并回写台账")
    @GetMapping("/{hostId}")
    public ReturnResult<HostProfileVO> overview(@PathVariable Long hostId,
                                                @RequestParam(defaultValue = "false") boolean live,
                                                @RequestParam(defaultValue = "true") boolean persist) {
        return live ? profileService.refresh(hostId, persist) : profileService.snapshot(hostId);
    }

    /**
     * 画像列表分区。
     *
     * @param hostId  主机标识
     * @param section 分区：ports/processes/services/disks/network/env/firewall/mounts/system-configs/deleted-files
     * @param page    页码（仅进程/服务/端口/防火墙生效）
     * @param size    每页条数（仅进程/服务/端口/防火墙生效）
     * @param keyword 关键字（仅进程/服务/端口/防火墙生效，跨页命中）
     * @return 分区数据
     */
    @Operation(summary = "主机画像分区",
            description = "监听端口/进程/服务/磁盘/网卡/环境变量/防火墙/挂载盘/系统配置/已删除文件/perf 性能扩展快照，"
                    + "进程与服务支持关键字检索")
    @GetMapping("/{hostId}/{section}")
    public ReturnResult<?> section(@PathVariable("hostId") Long hostId,
                                   @PathVariable("section") String section,
                                   @RequestParam(value = "page", required = false) Integer page,
                                   @RequestParam(value = "size", required = false) Integer size,
                                   @RequestParam(value = "keyword", required = false) String keyword) {
        String name = section == null ? "" : section.trim().toLowerCase(Locale.ROOT);
        return switch (name) {
            case HostProfileService.SECTION_PORTS -> profileService.ports(hostId, page, size, keyword);
            case HostProfileService.SECTION_PROCESSES -> profileService.processes(hostId, page, size, keyword);
            case HostProfileService.SECTION_SERVICES -> profileService.services(hostId, page, size, keyword);
            case HostProfileService.SECTION_DISKS -> profileService.disks(hostId);
            case HostProfileService.SECTION_NETWORK -> profileService.network(hostId);
            case HostProfileService.SECTION_ENV -> profileService.env(hostId);
            case HostProfileService.SECTION_FIREWALL -> profileService.firewall(hostId, page, size, keyword);
            case HostProfileService.SECTION_MOUNTS -> profileService.mounts(hostId);
            case HostProfileService.SECTION_SYSTEM_CONFIGS -> profileService.systemConfigs(hostId);
            case HostProfileService.SECTION_DELETED_FILES -> profileService.deletedFiles(hostId);
            case HostProfileService.SECTION_STARTUP -> profileService.startupItems(hostId);
            case HostProfileService.SECTION_PERF -> profileService.perf(hostId);
            default -> ReturnResult.error("不支持的画像分区: " + section);
        };
    }

    /**
     * 修改一项系统配置（写后回读确认）。
     *
     * @param hostId  主机标识
     * @param request 配置键与值
     * @return 成功时为结果说明
     */
    @Operation(summary = "修改主机系统配置", description = "按白名单校验后下发 sysctl 并持久化，写后回读确认")
    @PostMapping("/{hostId}/system-configs")
    public ReturnResult<String> applySystemConfig(@PathVariable("hostId") Long hostId,
                                                  @RequestBody SystemConfigApplyVO request) {
        if (request == null) {
            return ReturnResult.error("请求不能为空");
        }
        return profileService.applySystemConfig(hostId, request.key(), request.value());
    }

    /**
     * 挂载一个设备 / 卷。
     *
     * @param hostId  主机标识
     * @param request 设备 / 挂载点 / 文件系统类型
     * @return 成功时为结果说明
     */
    @Operation(summary = "挂载设备", description = "Linux 走 mount、Windows 走盘符；下发后由通道确认")
    @PostMapping("/{hostId}/mounts/mount")
    public ReturnResult<String> mount(@PathVariable("hostId") Long hostId,
                                      @RequestBody MountRequestVO request) {
        if (request == null) {
            return ReturnResult.error("请求不能为空");
        }
        return profileService.mount(hostId, request.source(), request.target(), request.fsType());
    }

    /**
     * 卸载一个挂载点 / 盘符。
     *
     * @param hostId  主机标识
     * @param request 挂载点
     * @return 成功时为结果说明
     */
    @Operation(summary = "卸载挂载点", description = "Linux 走 umount、Windows 走盘符；下发后由通道确认")
    @PostMapping("/{hostId}/mounts/unmount")
    public ReturnResult<String> unmount(@PathVariable("hostId") Long hostId,
                                        @RequestBody MountRequestVO request) {
        if (request == null) {
            return ReturnResult.error("请求不能为空");
        }
        return profileService.unmount(hostId, request.target());
    }

    /**
     * 释放已删除文件占用的空间（截断描述符，不杀进程）。
     *
     * @param hostId  主机标识
     * @param request 进程号与描述符
     * @return 成功时为结果说明
     */
    @Operation(summary = "释放已删除文件", description = "把进程仍持有的已删除文件描述符截断为 0，不杀进程")
    @PostMapping("/{hostId}/deleted-files/release")
    public ReturnResult<String> releaseDeletedFile(@PathVariable("hostId") Long hostId,
                                                   @RequestBody DeletedFileReleaseVO request) {
        if (request == null) {
            return ReturnResult.error("请求不能为空");
        }
        return profileService.releaseDeletedFile(hostId, request.pid(), request.fd());
    }

    /**
     * 启动项列表（登录 / 开机自动运行的程序）。
     *
     * <p>读接口与画像其它分区同口径，不加 {@code @Permission}：能看画像即可看启动项。</p>
     *
     * @param hostId 主机标识
     * @return 启动项列表；通道不支持该能力时返回失败并说明原因
     */
    @Operation(summary = "启动项列表",
            description = "Windows 合并注册表 Run 键、启动文件夹与登录/开机触发的计划任务；"
                    + "Linux 取已启用的 systemd 服务与 /etc/init.d 脚本")
    @GetMapping("/{hostId}/startup-items")
    public ReturnResult<List<StartupItemVO>> startupItems(@PathVariable("hostId") Long hostId) {
        MsServerHost host = serverHostService.findById(hostId);
        if (host == null) {
            return ReturnResult.error("主机不存在: " + hostId);
        }
        SystemInfoProvider provider;
        try {
            provider = providerRouter.route(host);
        } catch (Exception e) {
            return ReturnResult.error("通道不可达: " + brief(e));
        }
        List<StartupItemVO> rows;
        try {
            rows = provider.startupItems(host);
        } catch (Exception e) {
            return ReturnResult.error("启动项采集失败: " + brief(e));
        }
        if (rows == null) {
            return ReturnResult.error("启动项需要目标主机具备命令执行能力（本机 / SSH / WinRM / 监控客户端），"
                    + "且该平台方法集已实现；当前通道（" + provider.getClass().getSimpleName() + "）未提供该能力");
        }
        return ReturnResult.ok(rows);
    }

    /**
     * 启用 / 禁用一项启动项。
     *
     * <p>写接口按本文件其它管理动作的口径加 {@code @Permission("admin")}：它会改动目标机的
     * 开机自启状态，属系统级变更。动作是否生效由通道回查目标机真实状态判定。</p>
     *
     * @param hostId  主机标识
     * @param name    启动项名称（路径变量，形如任务名 / 注册表值名 / 文件名）
     * @param request 定位启动项所需字段与目标状态
     * @return 成功时为面向操作者的说明，失败时为原因
     */
    @Operation(summary = "启用 / 禁用启动项",
            description = "注册表与启动文件夹项改写 StartupApproved 启用位，计划任务走 Enable/Disable-ScheduledTask，"
                    + "systemd 服务走 systemctl enable/disable；写后回读确认")
    @Permission("admin")
    @PostMapping("/{hostId}/startup-items/{name}/enabled")
    public ReturnResult<HostActionVO> setStartupEnabled(@PathVariable("hostId") Long hostId,
                                                       @PathVariable("name") String name,
                                                       @RequestBody StartupItemVO request) {
        if (request == null) {
            return ReturnResult.error("请求不能为空");
        }
        if (request.enabled() == null) {
            return ReturnResult.error("缺少目标状态 enabled（true 启用 / false 禁用）");
        }
        MsServerHost host = serverHostService.findById(hostId);
        if (host == null) {
            return ReturnResult.error("主机不存在: " + hostId);
        }
        SystemInfoProvider provider;
        try {
            provider = providerRouter.route(host);
        } catch (Exception e) {
            return ReturnResult.error("通道不可达: " + brief(e));
        }
        // 名称以路径变量为准：请求体里的同名值可能被前端省略或篡改
        StartupItemVO item = new StartupItemVO(name, request.command(), request.source(),
                request.enabled(), request.scope(), request.location(),
                request.publisher(), request.fileMissing());
        HostActionVO result;
        try {
            result = provider.setStartupEnabled(host, item, request.enabled());
        } catch (Exception e) {
            return ReturnResult.error("启动项操作失败: " + brief(e));
        }
        if (result == null) {
            return ReturnResult.error("当前平台 / 采集通道不支持在系统内启用或禁用启动项；目标机状态未改变");
        }
        return result.success() ? ReturnResult.ok(result) : ReturnResult.error(result.message());
    }

    /**
     * 取异常的简短原因（不带整段堆栈）。
     *
     * @param e 异常
     * @return 原因文本
     */
    private static String brief(Exception e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return e.getClass().getSimpleName();
        }
        String text = message.trim();
        return text.length() > 300 ? text.substring(0, 300) + "…" : text;
    }

    /**
     * System Informer 扩展查询（进程详情 / 模块 / 句柄 / GPU / 传感器）。
     *
     * <p>只放行只读 op；动作类 op 不在此入口暴露。</p>
     *
     * @param hostId 主机标识
     * @param op     op 名
     * @param pid    进程 id，可为空
     * @return 统一响应 JSON
     */
    @Operation(summary = "System Informer 扩展查询",
            description = "process.detail / process.modules / process.handles / gpu.list / sensor.list")
    @GetMapping("/{hostId}/sysinformer/{op}")
    public ReturnResult<String> sysInformer(@PathVariable Long hostId,
                                            @PathVariable String op,
                                            @RequestParam(required = false) Integer pid) {
        if (!java.util.Set.of("process.detail", "process.modules", "process.handles",
                "gpu.list", "sensor.list").contains(op)) {
            throw new IllegalArgumentException("不支持的 op: " + op);
        }
        return profileService.sysInformerQuery(hostId, op, pid);
    }

    @Operation(summary = "进程详情（System Informer）")
    @GetMapping("/{hostId}/processes/{pid}/detail")
    public ReturnResult<com.chua.starter.server.support.model.ProcessDetailVO> processDetail(
            @PathVariable Long hostId, @PathVariable int pid) {
        return profileService.processDetail(hostId, pid);
    }

    @Operation(summary = "进程模块（System Informer）")
    @GetMapping("/{hostId}/processes/{pid}/modules")
    public ReturnResult<List<com.chua.starter.server.support.model.ModuleRowVO>> processModules(
            @PathVariable Long hostId, @PathVariable int pid) {
        return profileService.processModules(hostId, pid);
    }

    @Operation(summary = "进程句柄（System Informer）",
            description = "句柄列表；目标进程无权限时返回明确的权限原因，不返回空表")
    @GetMapping("/{hostId}/processes/{pid}/handles")
    public ReturnResult<List<com.chua.starter.server.support.model.HandleRowVO>> processHandles(
            @PathVariable Long hostId, @PathVariable int pid) {
        return profileService.processHandles(hostId, pid);
    }

    @Operation(summary = "GPU 列表（System Informer）")
    @GetMapping("/{hostId}/gpus")
    public ReturnResult<List<com.chua.starter.server.support.model.GpuRowVO>> gpus(@PathVariable Long hostId) {
        return profileService.gpus(hostId);
    }

    @Operation(summary = "传感器列表（System Informer）")
    @GetMapping("/{hostId}/sensors")
    public ReturnResult<List<com.chua.starter.server.support.model.SensorRowVO>> sensors(@PathVariable Long hostId) {
        return profileService.sensors(hostId);
    }

    @Operation(summary = "内存条列表（System Informer）",
            description = "SMBIOS 物理内存插槽：容量 / 类型 / 频率 / 厂商 / 序列号")
    @GetMapping("/{hostId}/memory-modules")
    public ReturnResult<List<com.chua.starter.server.support.model.MemoryModuleRowVO>> memoryModules(
            @PathVariable Long hostId) {
        return profileService.memoryModules(hostId);
    }

    @Operation(summary = "磁盘 IO 计数（System Informer）",
            description = "设备级累计读写字节与次数；速率需调用方按两次采样求差")
    @GetMapping("/{hostId}/disk-io")
    public ReturnResult<List<com.chua.starter.server.support.model.DiskIoRowVO>> diskIo(@PathVariable Long hostId) {
        return profileService.diskIo(hostId);
    }

    @Operation(summary = "电池列表（System Informer）",
            description = "笔记本 / UPS 才有；台式机与服务器返回空列表属正常结果")
    @GetMapping("/{hostId}/batteries")
    public ReturnResult<List<com.chua.starter.server.support.model.BatteryRowVO>> batteries(
            @PathVariable Long hostId) {
        return profileService.batteries(hostId);
    }

    @Operation(summary = "进程调用栈",
            description = "排查卡死 / 死锁：Linux 给内核态栈（需 root），Windows 原生库只支持本进程；取不到时返回真实原因")
    @GetMapping("/{hostId}/processes/{pid}/stack")
    public ReturnResult<com.chua.starter.server.support.model.ProcessStackVO> processStack(
            @PathVariable Long hostId,
            @PathVariable int pid,
            @RequestParam(required = false) Long tid,
            @RequestParam(required = false, defaultValue = "false") boolean kernel) {
        return profileService.processStack(hostId, pid, tid, kernel);
    }

    @Operation(summary = "进程内存映射（System Informer）")
    @GetMapping("/{hostId}/processes/{pid}/memory")
    public ReturnResult<List<com.chua.starter.server.support.model.MappingRowVO>> processMappings(
            @PathVariable Long hostId, @PathVariable int pid) {
        return profileService.processMappings(hostId, pid);
    }

    @Operation(summary = "进程令牌（System Informer）",
            description = "暴露目标进程的令牌 / 完整性级别 / 特权，属敏感上下文，仅管理员可读")
    @Permission("admin")
    @GetMapping("/{hostId}/processes/{pid}/token")
    public ReturnResult<com.chua.starter.server.support.model.CredentialVO> processCredential(
            @PathVariable Long hostId, @PathVariable int pid) {
        return profileService.processCredential(hostId, pid);
    }

    @Operation(summary = "查找句柄或 DLL",
            description = "全量聚合 process.handles 与 process.modules，按名称/路径过滤；可能暴露宿主进程的敏感句柄，仅管理员可读")
    @Permission("admin")
    @GetMapping("/{hostId}/find")
    public ReturnResult<List<com.chua.starter.server.support.model.FindRowVO>> find(
            @PathVariable Long hostId,
            @ModelAttribute com.chua.starter.server.support.model.FindQuery query) {
        return profileService.findHandlesOrModules(hostId, query);
    }

    @Operation(summary = "释放内存", description = "pid 为空或 0 时释放全系统工作集；否则释放指定进程工作集")
    @PostMapping("/{hostId}/release-memory")
    public ReturnResult<com.chua.starter.server.support.model.HostActionVO> releaseMemory(
            @PathVariable Long hostId, @RequestParam(required = false) Integer pid) {
        return profileService.releaseMemory(hostId, pid);
    }

}
