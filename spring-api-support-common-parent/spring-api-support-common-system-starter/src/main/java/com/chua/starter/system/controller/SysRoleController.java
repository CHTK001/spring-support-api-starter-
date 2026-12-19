package com.chua.starter.system.controller;
import com.chua.starter.common.support.annotations.SysLog;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.system.validator.group.AddGroup;
import com.chua.starter.system.validator.group.SelectGroup;
import com.chua.starter.system.validator.group.UpdateGroup;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.oauth.client.support.annotation.UserValue;
import com.chua.starter.oauth.client.support.constants.AuthConstant;
import com.chua.starter.system.constant.SystemConstant;
import com.chua.starter.entity.system.SysRole;
import com.chua.starter.system.pojo.role.RoleMenuUpdate;
import com.chua.starter.system.service.SysRoleService;
import com.chua.starter.system.support.stepup.RequireStepUp;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Set;

/**
 * 角色接口
 * @since 2024/8/7
 * @author CH
 */
@Tag(name = "角色接口")
@RestController
@RequestMapping("/v2/role")
@RequiredArgsConstructor
public class SysRoleController {

    /**
     * sysrole服务
    */
    private final SysRoleService sysRoleService;


    /**
     * 角色分页列表
     *
     * @param sysRole 条件
     * @return 角色分页列表
     * @param query 查询
     * @param true true
     * @param roles 方法入参 roles
     */
    @Operation(summary = "角色分页列表")
    @GetMapping("/page")
    public ReturnPageResult<SysRole> pageForRole(@ParameterObject Query<SysRole> query, @ParameterObject SysRole sysRole,
        @Parameter(hidden = true) @UserValue("roles") Set<String> roles) {
        return PageResultUtils.ok(sysRoleService.pageForRole(query, sysRole, roles));
    }
    /**
     * 角色列表
     * @return 角色列表
     */
    @Operation(summary = "角色列表")
    @GetMapping("list")
    @Cacheable(cacheManager = SystemConstant.CACHE_WITH_REDIS, cacheNames = SystemConstant.CACHE_WITH_REDIS,
        key = "'cache:role:' + T(com.chua.starter.syste" +
        "m.support.TenantCacheScope).scope()")
    public ReturnResult<List<SysRole>> list() {
        return ReturnResult.ok(sysRoleService.list(
                Wrappers.<SysRole>lambdaQuery().ne(SysRole::getSysRoleCode, AuthConstant.SUPER_ADMIN)
                .eq(SysRole::getSysRoleStatus, SystemConstant.ROLE_STATUS_ENABLED)
                .orderByAsc(SysRole::getSysRoleSort)
        ));
    }
    /**
     * 删除角色
     *
     * @return 更新角色
     * @param roleId 角色id
     */
    @Operation(summary = "删除角色")
    @RequireStepUp
    @DeleteMapping("/delete")
    @SysLog
    @CacheEvict(cacheManager = SystemConstant.CACHE_WITH_REDIS, cacheNames = SystemConstant.CACHE_WITH_REDIS,
        key = "'cache:role:' + T(com.chua.starter.syste" +
        "m.support.TenantCacheScope).scope()")
    @Transactional(rollbackFor = Exception.class)
    @Permission(value = "sys:role:delete", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> delete(Long roleId) {
        if (null == roleId) {
            return ReturnResult.illegal("角色信息不存在");
        }

        return sysRoleService.delete(roleId);
    }


    /**
     * 给角色添加菜单
     *
     * @param roles 当前用户角色集合
     * @param roleMenuUpdate 角色菜单更新参数
     * @param bindingResult 参数校验结果
     * @return 更新角色
     */
    @Operation(summary = "给角色添加菜单")
    @RequireStepUp
    @PutMapping("/update_menu")
    @SysLog
    @Permission(value = "sys:role:menu:update", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> updateMenu(
            @Parameter(hidden = true) @UserValue("roles") Set<String> roles,
            @Validated(UpdateGroup.class) @RequestBody RoleMenuUpdate roleMenuUpdate,
            BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }

        return sysRoleService.updateMenu(roles, roleMenuUpdate);
    }

    @Operation(summary = "获取角色菜单")
    @GetMapping("/get_menu")
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    /**
     * 获取Menu
     * @param roles 角色
     * @param roleMenuUpdate 角色menu更新
     * @param bindingResult binding结果
     * @return 角色已分配的菜单ID集合
     */
    public ReturnResult<Set<Integer>> getMenu(
            @Parameter(hidden = true) @UserValue("roles") Set<String> roles,
            @Validated(SelectGroup.class)  RoleMenuUpdate roleMenuUpdate,
            BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }

        return sysRoleService.getMenu(roleMenuUpdate);
    }
    /**
     * 更新角色
     *
     * @param roles 当前用户角色集合
     * @param sysRole 待更新的角色数据
     * @param bindingResult 参数校验结果
     * @return 更新角色
     */
    @Operation(summary = "更新角色")
    @PutMapping("/update")
    @SysLog
    @CacheEvict(cacheManager = SystemConstant.CACHE_WITH_REDIS, cacheNames = SystemConstant.CACHE_WITH_REDIS,
        key = "'cache:role:' + T(com.chua.starter.syste" +
        "m.support.TenantCacheScope).scope()")
    @Permission(value = "sys:role:update", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> update(
            @Parameter(hidden = true) @UserValue("roles") Set<String> roles,
            @Validated(UpdateGroup.class) @RequestBody SysRole sysRole,
            BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }

        return sysRoleService.updateRole(roles, sysRole);
    }

    /**
     * 更新角色数据权限（只写数据权限两列）
     * <p>数据权限属于角色配置项，管理员即可调整（系统内置角色同样适用），不需要超管。</p>
     *
     * @param sysRole 入参：sysRoleId / sysRoleDataScope / sysRoleDataScopeDeptIds
     * @return 更新结果
     */
    @Operation(summary = "更新角色数据权限")
    @RequireStepUp
    @PutMapping("/update_data_scope")
    @SysLog
    @CacheEvict(cacheManager = SystemConstant.CACHE_WITH_REDIS, cacheNames = SystemConstant.CACHE_WITH_REDIS,
        key = "'cache:role:' + T(com.chua.starter.syste" +
        "m.support.TenantCacheScope).scope()")
    @Permission(value = "sys:role:update", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> updateDataScope(@RequestBody SysRole sysRole) {
        return sysRoleService.updateDataScope(sysRole);
    }

    /**
     * 新增角色
     *
     * @return 新增角色
     * @param @Validated(AddGroup.class @Validated(AddGroup.class
     * @param sysRole 方法入参 sysRole
     * @param bindingResult binding结果，不允许为 null
     */
    @Operation(summary = "新增角色")
    @PostMapping("/save")
    @SysLog
    @CacheEvict(cacheManager = SystemConstant.CACHE_WITH_REDIS, cacheNames = SystemConstant.CACHE_WITH_REDIS,
        key = "'cache:role:' + T(com.chua.starter.syste" +
        "m.support.TenantCacheScope).scope()")
    @Permission(value = "sys:role:add", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<SysRole> save(@Validated(AddGroup.class) @RequestBody SysRole sysRole, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }

        return sysRoleService.saveRole(sysRole);
    }
}
