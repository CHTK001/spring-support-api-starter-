package com.chua.starter.system.controller;
import com.chua.starter.common.support.annotations.SysLog;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.oauth.client.support.constants.AuthConstant;
import com.chua.starter.entity.system.SysIpBlackwhite;
import com.chua.starter.system.service.SysIpBlackwhiteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * IP 黑白名单管理接口。
 *
 * <p>只负责 IP 黑白名单管理，挂在访问策略前缀下（与账号名单 {@code /v2/policy/account-bw}
 * 对齐）；公共归属地查询由 {@code spring-support-ip-starter} 的 {@code /v2/ip/lookup} 提供。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Tag(name = "IP 黑白名单接口")
@RestController
@RequestMapping("/v2/policy/ip-bw")
@RequiredArgsConstructor
public class SysIpController {

    /**
     * IP黑白名单服务
    */
    private final SysIpBlackwhiteService sysIpBlackwhiteService;

    /**
     * IP黑白名单分页
     *
     * @param query  分页参数
     * @param entity 查询条件
     * @return 分页结果
     */
    @Operation(summary = "IP黑白名单分页")
    @GetMapping("/page")
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnPageResult<SysIpBlackwhite> page(@ParameterObject Query<SysIpBlackwhite> query,
                                                 @ParameterObject SysIpBlackwhite entity) {
        return PageResultUtils.ok(sysIpBlackwhiteService.page(query, entity));
    }

    /**
     * 新增IP黑白名单
     *
     * @param entity 实体
     * @return 新增结果
     */
    @Operation(summary = "新增IP黑白名单")
    @PostMapping("/save")
    @SysLog
    @Permission(value = "sys:ip:save", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<SysIpBlackwhite> save(@RequestBody SysIpBlackwhite entity) {
        return sysIpBlackwhiteService.saveIp(entity);
    }

    /**
     * 更新IP黑白名单
     *
     * @param entity 实体
     * @return 更新结果
     */
    @Operation(summary = "更新IP黑白名单")
    @PutMapping("/update")
    @SysLog
    @Permission(value = "sys:ip:update", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> update(@RequestBody SysIpBlackwhite entity) {
        return sysIpBlackwhiteService.updateIp(entity);
    }

    /**
     * 删除IP黑白名单
     *
     * @param sysIpId 主键
     * @return 删除结果
     */
    @Operation(summary = "删除IP黑白名单")
    @DeleteMapping("/delete")
    @SysLog
    @Permission(value = "sys:ip:delete", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> delete(Integer sysIpId) {
        if (null == sysIpId) {
            return ReturnResult.illegal("记录不存在");
        }
        return sysIpBlackwhiteService.deleteIp(sysIpId);
    }
}
