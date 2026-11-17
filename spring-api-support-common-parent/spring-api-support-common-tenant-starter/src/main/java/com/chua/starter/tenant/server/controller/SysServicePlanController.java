package com.chua.starter.tenant.server.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.base.validator.group.AddGroup;
import com.chua.common.support.base.validator.group.UpdateGroup;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.annotations.SysLog;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.tenant.entity.SysService;
import com.chua.starter.tenant.entity.SysServicePlan;
import com.chua.starter.tenant.entity.SysTenantService;
import com.chua.starter.tenant.server.mapper.SysServiceMapper;
import com.chua.starter.tenant.server.mapper.SysServicePlanMapper;
import com.chua.starter.tenant.server.mapper.SysTenantServiceMapper;
import io.swagger.annotations.Api;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 服务价格规格接口。
 *
 * <p>一个服务可以有多个规格（月付/季付/年付），每个规格各自定价。
 * 规格是「卖什么、卖多久、卖多少钱」的唯一来源；服务自身的名称/编码只描述能力。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@RestController
@Slf4j
@Api(tags = "服务价格规格接口")
@Tag(name = "服务价格规格接口")
@RequestMapping("/v2/service/plan")
@RequiredArgsConstructor
public class SysServicePlanController {

    /**
     * 规格映射器
     */
    private final SysServicePlanMapper sysServicePlanMapper;

    /**
     * 服务映射器：保存前校验服务存在
     */
    private final SysServiceMapper sysServiceMapper;

    /**
     * 租户订阅映射器：删除规格前检查是否已被订阅引用
     */
    private final SysTenantServiceMapper sysTenantServiceMapper;

    /**
     * 分页查询规格
     *
     * @param query 分页参数
     * @param plan  查询条件
     * @return 分页结果
     */
    @GetMapping("page")
    @Operation(summary = "分页查询规格")
    public ReturnPageResult<SysServicePlan> pageForSysServicePlan(@ParameterObject Query<SysServicePlan> query,
                                                                  @ParameterObject SysServicePlan plan) {
        Page<SysServicePlan> page = sysServicePlanMapper.selectPage(query.createPage(), createWrapper(plan));
        return PageResultUtils.ok(page);
    }

    /**
     * 查询规格列表
     *
     * @param plan 查询条件；带 {@code sysServiceId} 时只返回该服务的规格
     * @return 规格列表
     */
    @GetMapping("list")
    @Operation(summary = "查询规格列表")
    public ReturnResult<List<SysServicePlan>> listForSysServicePlan(@ParameterObject SysServicePlan plan) {
        return ReturnResult.ok(sysServicePlanMapper.selectList(createWrapper(plan)));
    }

    /**
     * 获取规格详情
     *
     * @param sysServicePlanId 规格标识
     * @return 规格详情
     */
    @GetMapping("get")
    @Operation(summary = "获取规格详情")
    public ReturnResult<SysServicePlan> getForSysServicePlan(
            @Parameter(description = "规格ID") Integer sysServicePlanId) {
        if (sysServicePlanId == null) {
            return ReturnResult.error("规格ID不能为空");
        }
        return ReturnResult.ok(sysServicePlanMapper.selectById(sysServicePlanId));
    }

    /**
     * 新增规格
     *
     * @param plan          规格对象
     * @param bindingResult 校验结果
     * @return 保存后的规格
     */
    @PostMapping("save")
    @Permission("sys:tenant:bind")
    @SysLog(module = "新增服务规格")
    @Operation(summary = "新增规格")
    @Transactional(rollbackFor = Exception.class)
    public ReturnResult<SysServicePlan> saveForSysServicePlan(
            @RequestBody @Validated(AddGroup.class) SysServicePlan plan, BindingResult bindingResult) {
        String invalid = validate(plan, bindingResult);
        if (invalid != null) {
            return ReturnResult.error(invalid);
        }
        normalize(plan);
        sysServicePlanMapper.insert(plan);
        return ReturnResult.ok(plan);
    }

    /**
     * 更新规格
     *
     * @param plan          规格对象
     * @param bindingResult 校验结果
     * @return 更新结果
     */
    @PutMapping("update")
    @Permission("sys:tenant:bind")
    @SysLog(module = "更新服务规格")
    @Operation(summary = "更新规格")
    @Transactional(rollbackFor = Exception.class)
    public ReturnResult<Boolean> updateForSysServicePlan(
            @RequestBody @Validated(UpdateGroup.class) SysServicePlan plan, BindingResult bindingResult) {
        String invalid = validate(plan, bindingResult);
        if (invalid != null) {
            return ReturnResult.error(invalid);
        }
        normalize(plan);
        sysServicePlanMapper.updateById(plan);
        return ReturnResult.ok(true);
    }

    /**
     * 删除规格
     *
     * @param sysServicePlanId 规格标识
     * @return 删除结果
     */
    @DeleteMapping("delete")
    @Permission("sys:tenant:bind")
    @SysLog(module = "删除服务规格")
    @Operation(summary = "删除规格")
    @Transactional(rollbackFor = Exception.class)
    public ReturnResult<Boolean> deleteForSysServicePlan(
            @Parameter(description = "规格ID") Integer sysServicePlanId) {
        if (sysServicePlanId == null) {
            return ReturnResult.error("规格ID不能为空");
        }
        Long bound = sysTenantServiceMapper.selectCount(Wrappers.<SysTenantService>lambdaQuery()
                .eq(SysTenantService::getSysTenantServicePlanId, sysServicePlanId));
        if (bound != null && bound > 0) {
            // 已售订阅有价格快照，停售即可；直接删会让续费页面丢掉可选档位
            return ReturnResult.error("该规格已有 " + bound + " 个租户订阅，请改为停售");
        }
        sysServicePlanMapper.deleteById(sysServicePlanId);
        return ReturnResult.ok(true);
    }

    /**
     * 更新规格状态
     *
     * @param sysServicePlanId 规格标识
     * @param status           状态：0 启用、1 停售
     * @return 更新结果
     */
    @PutMapping("status")
    @Permission("sys:tenant:bind")
    @SysLog(module = "服务规格状态")
    @Operation(summary = "更新规格状态")
    public ReturnResult<Boolean> updateStatusForSysServicePlan(
            @Parameter(description = "规格ID") Integer sysServicePlanId,
            @Parameter(description = "状态: 0-启用, 1-停售") Integer status) {
        if (sysServicePlanId == null) {
            return ReturnResult.error("规格ID不能为空");
        }
        SysServicePlan plan = new SysServicePlan();
        plan.setSysServicePlanId(sysServicePlanId);
        plan.setSysServicePlanStatus(status);
        sysServicePlanMapper.updateById(plan);
        return ReturnResult.ok(true);
    }

    /**
     * 构造查询条件
     *
     * @param plan 查询条件
     * @return 查询包装器
     */
    private LambdaQueryWrapper<SysServicePlan> createWrapper(SysServicePlan plan) {
        LambdaQueryWrapper<SysServicePlan> wrapper = Wrappers.lambdaQuery();
        if (plan != null) {
            if (plan.getSysServiceId() != null) {
                wrapper.eq(SysServicePlan::getSysServiceId, plan.getSysServiceId());
            }
            if (StringUtils.isNotBlank(plan.getSysServicePlanName())) {
                wrapper.like(SysServicePlan::getSysServicePlanName, plan.getSysServicePlanName());
            }
            if (plan.getSysServicePlanStatus() != null) {
                wrapper.eq(SysServicePlan::getSysServicePlanStatus, plan.getSysServicePlanStatus());
            }
        }
        wrapper.orderByAsc(SysServicePlan::getSysServicePlanSort)
                .orderByAsc(SysServicePlan::getSysServicePlanId);
        return wrapper;
    }

    /**
     * 校验规格的服务存在性与价格合法性
     *
     * @param plan          规格对象
     * @param bindingResult 校验结果
     * @return 错误提示；通过返回 {@code null}
     */
    private String validate(SysServicePlan plan, BindingResult bindingResult) {
        if (bindingResult != null && bindingResult.hasErrors()) {
            return bindingResult.getAllErrors().getFirst().getDefaultMessage();
        }
        if (plan.getSysServiceId() == null) {
            return "服务ID不能为空";
        }
        SysService service = sysServiceMapper.selectById(plan.getSysServiceId());
        if (service == null) {
            return "服务不存在或已删除";
        }
        if (plan.getSysServicePlanPrice() != null && plan.getSysServicePlanPrice().compareTo(BigDecimal.ZERO) < 0) {
            return "售价不能为负数";
        }
        return null;
    }

    /**
     * 补齐默认值，避免落库出现 null 状态/排序
     *
     * @param plan 规格对象
     */
    private void normalize(SysServicePlan plan) {
        if (plan.getSysServicePlanQuantity() == null || plan.getSysServicePlanQuantity() <= 0) {
            plan.setSysServicePlanQuantity(1);
        }
        if (StringUtils.isBlank(plan.getSysServicePlanUnit())) {
            plan.setSysServicePlanUnit("MONTH");
        }
        plan.setSysServicePlanUnit(plan.getSysServicePlanUnit().trim().toUpperCase());
        if (plan.getSysServicePlanStatus() == null) {
            plan.setSysServicePlanStatus(0);
        }
        if (plan.getSysServicePlanSort() == null) {
            plan.setSysServicePlanSort(0);
        }
        if (plan.getSysServicePlanPrice() == null) {
            plan.setSysServicePlanPrice(BigDecimal.ZERO);
        }
    }
}
