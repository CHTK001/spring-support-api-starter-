package com.chua.starter.tenant.server.controller;
import com.chua.starter.common.support.annotations.SysLog;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.base.validator.group.AddGroup;
import com.chua.common.support.base.validator.group.UpdateGroup;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.tenant.entity.SysService;
import com.chua.starter.tenant.entity.SysTenant;
import com.chua.starter.tenant.entity.SysTenantStats;
import com.chua.starter.tenant.server.mapper.SysServiceMapper;
import com.chua.starter.tenant.server.mapper.SysTenantMapper;
import com.chua.starter.tenant.server.mapper.SysTenantServiceMapper;
import com.chua.starter.tenant.server.pojo.SysTenantBindServiceV1Request;
import com.chua.starter.tenant.server.service.SysTenantService;
import com.chua.starter.tenant.server.support.TenantDataSourceResolver;
import com.chua.starter.common.support.tenant.TenantDatasourceOption;
import com.chua.starter.tenant.server.support.TenantDatasourceView;
import com.chua.starter.tenant.server.support.TenantDedicatedAccountBackfill;
import com.chua.starter.tenant.server.support.TenantEndpoint;
import com.chua.starter.tenant.server.support.TenantEndpointResolver;
import com.chua.starter.tenant.server.support.TenantServiceExpiryJob;
import io.swagger.annotations.Api;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.chua.common.support.utils.CollectionUtils;

/**
 * 租户管理接口
 *
 * @since 2024/12/06
 * @author CH
 */
@RestController
@Slf4j
@Api(tags = "租户管理接口")
@Tag(name = "租户管理接口")
@RequestMapping("/v2/tenant")
@RequiredArgsConstructor
@SuppressWarnings("ALL")
public class SysTenantController {

    /**
     * systenant服务
    */
    private final SysTenantService sysTenantService;

    /**
     * 租户服务器地址解析器
     */
    private final TenantEndpointResolver tenantEndpointResolver;

    /**
     * 到期服务清理器
     */
    private final TenantServiceExpiryJob tenantServiceExpiryJob;

    /**
     * 租户库连接信息解析器（下拉项与只读回显）
     */
    private final TenantDataSourceResolver tenantDataSourceResolver;

    /**
     * 存量引用型租户的专用账号补齐任务
     */
    private final TenantDedicatedAccountBackfill tenantDedicatedAccountBackfill;

    /**
     * 订阅（租户 - 服务绑定）查询
     */
    private final SysTenantServiceMapper sysTenantServiceMapper;

    /**
     * 服务目录：订阅列表展示服务名
     */
    private final SysServiceMapper sysServiceMapper;

    /**
     * 租户：订阅列表展示租户名
     */
    private final SysTenantMapper sysTenantMapper;

    /**
     * 分页查询租户订阅。
     *
     * <p>订阅列表是「谁买了什么、买到什么时候、收了多少钱」的账本视图，
     * 因此按到期日升序（最快到期的排前面），并把服务名与租户名一次批量填好，
     * 避免前端逐行回查。</p>
     *
     * @param query  分页参数
     * @param filter 过滤条件：sysTenantId / sysServiceId
     * @return 订阅分页结果
     */
    @GetMapping("subscription/page")
    @Operation(summary = "分页查询租户订阅")
    public ReturnPageResult<com.chua.starter.tenant.entity.SysTenantService> pageForSubscription(
            @ParameterObject Query<com.chua.starter.tenant.entity.SysTenantService> query,
            @ParameterObject com.chua.starter.tenant.entity.SysTenantService filter) {
        LambdaQueryWrapper<com.chua.starter.tenant.entity.SysTenantService> wrapper = Wrappers.lambdaQuery();
        if (filter != null) {
            if (StringUtils.isNotBlank(filter.getSysTenantId())) {
                wrapper.eq(com.chua.starter.tenant.entity.SysTenantService::getSysTenantId, filter.getSysTenantId());
            }
            if (filter.getSysServiceId() != null) {
                wrapper.eq(com.chua.starter.tenant.entity.SysTenantService::getSysServiceId, filter.getSysServiceId());
            }
        }
        wrapper.orderByAsc(com.chua.starter.tenant.entity.SysTenantService::getSysTenantServiceValidTime)
                .orderByDesc(com.chua.starter.tenant.entity.SysTenantService::getSysTenantServiceId);
        Page<com.chua.starter.tenant.entity.SysTenantService> page =
                sysTenantServiceMapper.selectPage(query.createPage(), wrapper);
        List<com.chua.starter.tenant.entity.SysTenantService> records = page.getRecords();
        if (CollectionUtils.isNotEmpty(records)) {
            List<Integer> serviceIds = records.stream()
                    .map(com.chua.starter.tenant.entity.SysTenantService::getSysServiceId)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
            java.util.Map<Integer, String> serviceNames = serviceIds.isEmpty()
                    ? java.util.Map.of()
                    : sysServiceMapper.selectList(Wrappers.<SysService>lambdaQuery()
                            .select(SysService::getSysServiceId, SysService::getSysServiceName)
                            .in(SysService::getSysServiceId, serviceIds))
                    .stream()
                    .collect(java.util.stream.Collectors.toMap(
                            SysService::getSysServiceId, SysService::getSysServiceName, (a, b) -> a));
            List<String> tenantIds = records.stream()
                    .map(com.chua.starter.tenant.entity.SysTenantService::getSysTenantId)
                    .filter(StringUtils::isNotBlank)
                    .distinct()
                    .toList();
            java.util.Map<String, String> tenantNames = tenantIds.isEmpty()
                    ? java.util.Map.of()
                    : sysTenantMapper.selectList(Wrappers.<SysTenant>lambdaQuery()
                            .select(SysTenant::getSysTenantId, SysTenant::getSysTenantName)
                            .in(SysTenant::getSysTenantId, tenantIds))
                    .stream()
                    .collect(java.util.stream.Collectors.toMap(
                            SysTenant::getSysTenantId, SysTenant::getSysTenantName, (a, b) -> a));
            for (com.chua.starter.tenant.entity.SysTenantService record : records) {
                record.setSysServiceName(serviceNames.get(record.getSysServiceId()));
                record.setSysTenantName(tenantNames.get(record.getSysTenantId()));
            }
        }
        return PageResultUtils.ok(page);
    }

    /**
     * 查询租户列表
     *
     * @param sysTenant 租户查询条件
     * @return 租户列表
     */
    @GetMapping("list")
    @Operation(summary = "查询租户列表")
    public ReturnResult<List<SysTenant>> listForSysTenant(@ParameterObject SysTenant sysTenant) {
        return sysTenantService.listForSysTenant(sysTenant);
    }

    /**
     * 分页查询租户
     *
     * @param query     分页查询对象
     * @param sysTenant 租户查询条件
     * @return 分页结果
     */
    @GetMapping("page")
    @Operation(summary = "分页查询租户")
    @Permission("sys:tenant:page")
    public ReturnPageResult<SysTenant> pageForSysTenant(@ParameterObject Query<SysTenant> query,
                                                        @ParameterObject SysTenant sysTenant) {
        return PageResultUtils.ok(sysTenantService.pageForSysTenant(query, sysTenant));
    }

    /**
     * 获取租户详情
     *
     * @param sysTenantId 租户标识
     * @return 租户详情
     * @param "租户ID" "租户ID"
     */
    @GetMapping("get")
    @Operation(summary = "获取租户详情")
    @Permission("sys:tenant:get")
    public ReturnResult<SysTenant> getForSysTenant(@Parameter(description = "租户ID") String sysTenantId) {
        return sysTenantService.getForSysTenant(sysTenantId);
    }

    /**
     * 保存租户
     *
     * @param sysTenant     租户对象
     * @param bindingResult 校验结果
     * @return 保存结果
     */
    @PostMapping("save")
    @SysLog
    @Operation(summary = "保存租户")
    @Permission("sys:tenant:save")
    public ReturnResult<SysTenant> saveForSysTenant(@RequestBody @Validated(AddGroup.class) SysTenant sysTenant,
                                                    BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }
        return sysTenantService.saveForSysTenant(sysTenant);
    }

    /**
     * 更新租户
     *
     * @param sysTenant     租户对象
     * @param bindingResult 校验结果
     * @return 更新结果
     */
    @PutMapping("update")
    @SysLog
    @Operation(summary = "更新租户")
    @Permission("sys:tenant:update")
    public ReturnResult<Boolean> updateForSysTenant(@RequestBody @Validated(UpdateGroup.class) SysTenant sysTenant,
                                                    BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }
        return sysTenantService.updateForSysTenant(sysTenant);
    }

    /**
     * 删除租户
     *
     * @param sysTenantId 租户标识
     * @return 删除结果
     * @param "租户ID" "租户ID"
     */
    @DeleteMapping("delete")
    @SysLog
    @Operation(summary = "删除租户（逻辑删除，保留数据库）")
    @Permission("sys:tenant:delete")
    public ReturnResult<Boolean> deleteForSysTenant(@Parameter(description = "租户ID") String sysTenantId) {
        return sysTenantService.deleteForSysTenant(sysTenantId);
    }

    /**
     * 物理删除租户独立数据库。
     *
     * <p>与「删除租户」分开：删除租户只做逻辑删除，库与账号保留；本接口是唯一会执行
     * {@code DROP DATABASE} 的入口，必须同时给出租户编码作为二次确认（前端另有三次弹窗）。</p>
     *
     * @param sysTenantId 租户标识
     * @param confirmCode 租户编码，必须与记录一致
     * @return 删除结果
     */
    @PutMapping("drop-database")
    @SysLog
    @Operation(summary = "物理删除租户独立数据库（不可逆，需租户编码确认）")
    @Permission("sys:tenant:delete")
    public ReturnResult<Boolean> dropDatabaseForSysTenant(
            @Parameter(description = "租户ID") String sysTenantId,
            @Parameter(description = "租户编码，用于二次确认") String confirmCode) {
        return sysTenantService.dropTenantDatabase(sysTenantId, confirmCode);
    }

    /**
     * 绑定租户服务
     *
     * @param request 绑定请求
     * @return 绑定结果
     */
    @PutMapping("bind/service")
    @SysLog(module = "绑定")
    @Operation(summary = "绑定租户服务")
    @Permission("sys:tenant:bind")
    public ReturnResult<Boolean> bindServiceForSysTenant(@RequestBody SysTenantBindServiceV1Request request) {
        return sysTenantService.bindServiceForSysTenant(request);
    }

    /**
     * 更新租户状态
     *
     * @param sysTenantId 租户标识
     * @param status      状态值 (0-启用, 1-禁用)
     * @return 更新结果
     */
    @PutMapping("status")
    @SysLog(module = "状态")
    @Operation(summary = "更新租户状态")
    @Permission("sys:tenant:status")
    public ReturnResult<Boolean> updateStatusForSysTenant(
            @Parameter(description = "租户ID") String sysTenantId,
            @Parameter(description = "状态值: 0-启用, 1-禁用") Integer status) {
        return sysTenantService.updateStatusForSysTenant(sysTenantId, status);
    }

    /**
     * 获取租户统计数据
     *
     * @return 统计数据
     */
    @GetMapping("stats")
    @Operation(summary = "获取租户统计数据")
    public ReturnResult<SysTenantStats> statsForSysTenant() {
        return sysTenantService.statsForSysTenant();
    }

    /**
     * 查询租户服务器地址。
     *
     * <p>回答「这个租户的请求该打到哪台服务器」。优先返回租户端当前在线实例自报的地址，
     * 没有在线实例时退回 {@code sys_tenant_home_url}。两者都没有则返回 {@code null}。</p>
     *
     * @param sysTenantId 租户标识
     * @return 地址信息；解析不到时为 {@code null}
     */
    @GetMapping("endpoint")
    @Operation(summary = "查询租户服务器地址")
    @Permission("sys:tenant:get")
    public ReturnResult<TenantEndpoint> endpointForSysTenant(
            @Parameter(description = "租户ID") String sysTenantId) {
        return ReturnResult.ok(tenantEndpointResolver.resolve(sysTenantId));
    }

    /**
     * 数据库来源下拉项。
     *
     * <p>租户表单要选「用哪个实例」，但租户管理员角色通常没有数据源中心的权限。
     * 这里代理一层：只返回实例级信息（名称/地址/端口），<b>不含口令</b>，
     * 依赖 {@code sys:tenant:get} 而不是数据源中心的权限点。</p>
     *
     * @return 可选项：「自填」+「平台自身实例」+ 数据源中心里可用的 jdbc 数据源
     */
    @GetMapping("datasource/options")
    @Operation(summary = "租户库来源下拉项")
    @Permission({"sys:tenant:get", "sys:tenant:page", "sys:tenant:save", "sys:tenant:update"})
    public ReturnResult<List<TenantDatasourceOption>> datasourceOptionsForSysTenant() {
        return ReturnResult.ok(tenantDataSourceResolver.options());
    }

    /**
     * 租户库连接信息只读回显。
     *
     * @param sysTenantId 租户标识
     * @return 摘要；租户未登记独立库时为 {@code null}
     */
    @GetMapping("datasource/current")
    @Operation(summary = "租户库连接信息回显")
    @Permission({"sys:tenant:get", "sys:tenant:page", "sys:tenant:save", "sys:tenant:update"})
    public ReturnResult<TenantDatasourceView> datasourceCurrentForSysTenant(
            @Parameter(description = "租户ID") String sysTenantId) {
        if (sysTenantId == null || sysTenantId.isBlank()) {
            return ReturnResult.illegal("租户ID不能为空");
        }
        return ReturnResult.ok(tenantDataSourceResolver.describe(sysTenantService.getById(sysTenantId)));
    }

    /**
     * 为存量引用型租户补专用数据库账号。
     *
     * <p>默认只演练（{@code dryRun=true}）：返回每个租户将执行的账号名与跳过原因，
     * 不改库也不改记录。确认后带 {@code dryRun=false} 再调一次才真正建账号并落库。</p>
     *
     * @param dryRun 是否只演练
     * @param limit  本次最多处理多少个
     * @return 逐租户结果与剩余数量
     */
    @PutMapping("datasource/backfill-accounts")
    @SysLog
    @Operation(summary = "为存量引用型租户补专用库账号（幂等，默认仅演练）")
    @Permission("sys:tenant:update")
    public ReturnResult<TenantDedicatedAccountBackfill.Result> backfillDedicatedAccounts(
            @Parameter(description = "只演练不落库，默认 true") @RequestParam(defaultValue = "true") boolean dryRun,
            @Parameter(description = "本次最多处理多少个，1-200") @RequestParam(defaultValue = "20") int limit) {
        return ReturnResult.ok(tenantDedicatedAccountBackfill.run(dryRun, limit));
    }

    /**
     * 重置租户密码（推送给租户端）
     *
     * @param sysTenantId       租户标识
     * @param sysTenantPassword 新密码
     * @return 重置结果
     */
    @PutMapping("reset-password")
    @SysLog
    @Operation(summary = "重置租户密码")
    @Permission("sys:tenant:update")
    public ReturnResult<Boolean> resetPasswordForSysTenant(
            @Parameter(description = "租户ID") String sysTenantId,
            @Parameter(description = "新密码") String sysTenantPassword) {
        return sysTenantService.resetPasswordForSysTenant(sysTenantId, sysTenantPassword);
    }

    /**
     * 重置租户菜单（按订阅重新计算并推送给租户端）
     *
     * @param sysTenantId 租户标识
     * @return 重置结果
     */
    @PutMapping("reset-menu")
    @SysLog
    @Operation(summary = "重置租户菜单")
    @Permission("sys:tenant:bind")
    public ReturnResult<Boolean> resetMenuForSysTenant(
            @Parameter(description = "租户ID") String sysTenantId) {
        if (sysTenantId == null || sysTenantId.isBlank()) {
            return ReturnResult.illegal("租户ID不能为空");
        }
        sysTenantService.resetMenuForSysTenant(sysTenantId);
        return ReturnResult.ok(true);
    }

    /**
     * 初始化（或补齐）租户独立库的业务表。
     *
     * <p>与平台主库执行同一批 {@code db/init} 迁移脚本，版本记录写在租户库自己的
     * {@code sys_database_version} 里，因此可以重复调用：只跑没执行过的脚本。
     * 用于建租户时脚本失败的补做，以及存量租户库升级后补跑新增迁移。</p>
     *
     * @param sysTenantId 租户标识
     * @return 执行摘要
     */
    @PutMapping("init-database")
    @SysLog
    @Operation(summary = "初始化租户库业务表（幂等，可重复执行）")
    @Permission("sys:tenant:update")
    public ReturnResult<String> initDatabaseForSysTenant(
            @Parameter(description = "租户ID") String sysTenantId) {
        return sysTenantService.initTenantDatabase(sysTenantId);
    }

    /**
     * 把平台租户账号同步成租户库管理员。
     *
     * <p>建租户时已自动执行；这里给三类场景补做：历史租户（建的时候还没有这一步）、
     * 建库/建表当时失败、以及人工在租户库里改坏了管理员账号。重复调用安全（有则覆盖口令，无则新建）。</p>
     *
     * @param sysTenantId 租户标识
     * @return 同步结果说明
     */
    @PutMapping("sync-admin")
    @SysLog
    @Operation(summary = "同步租户库管理员（幂等，可重复执行）")
    @Permission("sys:tenant:update")
    public ReturnResult<String> syncAdminForSysTenant(
            @Parameter(description = "租户ID") String sysTenantId) {
        return sysTenantService.syncTenantDatabaseAdmin(sysTenantId);
    }

    /**
     * 清理已到期的租户服务订阅。
     *
     * <p>定时任务每 10 分钟跑一次；本接口用于立刻执行（验收、排障），
     * 语义与定时任务完全一致：删绑定 → 重写租户库服务目录 → 重推菜单。</p>
     *
     * @return 本次删除的绑定条数
     */
    @PutMapping("services/expire")
    @SysLog
    @Operation(summary = "清理已到期的租户服务（幂等）")
    @Permission("sys:tenant:update")
    public ReturnResult<Integer> expireServicesForSysTenant() {
        return ReturnResult.ok(tenantServiceExpiryJob.purgeExpired());
    }
}
