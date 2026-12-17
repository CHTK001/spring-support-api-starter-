package com.chua.starter.system.controller;

import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.system.validator.group.AddGroup;
import com.chua.starter.system.validator.group.UpdateGroup;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.annotations.SysLog;
import com.chua.starter.common.support.api.annotations.ApiPlatform;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.oauth.client.support.annotation.UserValue;
import com.chua.starter.entity.system.SysMenu;
import com.chua.starter.system.pojo.menu.SysMenuSettingVO;
import com.chua.starter.system.service.SysMenuService;
import com.chua.starter.system.support.stepup.RequireStepUp;
import com.chua.starter.system.support.MenuVisibilityEvaluator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Set;

import static com.chua.starter.oauth.client.support.constants.AuthConstant.ADMIN;
import static com.chua.starter.oauth.client.support.constants.AuthConstant.SUPER_ADMIN;

/**
 * 菜单接口
 *
 * @since 2024/8/7
 * @author CH
 */
@Tag(name = "菜单接口")
@RestController
@RequestMapping("/v2/menu")
@RequiredArgsConstructor
public class SysMenuController {

    /**
     * 菜单位置：标准（侧边栏）
     */
    private static final String POSITION_STANDARD = "standard";

    /**
     * 菜单位置：顶部（顶栏按钮，强制 remind=1）
     */
    private static final String POSITION_TOP = "top";

    /**
     * 菜单位置：底部（侧边栏底部入口，强制 remind=1）
     *
     * <p>与 top 同一机制：都靠 {@code sys_menu_remind=1} 脱离侧边栏菜单树
     * （前端 generateRoutes 的 visibleOnly 会把这类节点连同子树一起剪掉），
     * 只是由主题分别渲染到顶栏 / 侧边栏底部。</p>
     */
    private static final String POSITION_FOOTER = "footer";

    /**
     * sysmenu服务
    */
    private final SysMenuService sysMenuService;

    /**
     * 菜单动态显示条件求值器：试算端点与菜单树过滤共用同一套判定
     */
    private final MenuVisibilityEvaluator menuVisibilityEvaluator;
    /**
     * 菜单列表
     *
     * @param sysMenu 条件
     * @return 菜单分页列表
     * @param true true
     * @param roles 方法入参 roles
     */
    @Operation(summary = "菜单列表")
    @GetMapping("/all")
    public ReturnResult<List<SysMenu>> all(@ParameterObject SysMenu sysMenu, @Parameter(hidden = true) @UserValue("roles") Set<String> roles) {
        return sysMenuService.all(sysMenu, roles);
    }

    /**
     * 菜单列表
     *
     * @param sysMenu 条件
     * @return 菜单分页列表
     * @param true true
     * @param roles 方法入参 roles
     */
    @Operation(summary = "菜单列表")
    @GetMapping("/list")
    public ReturnResult<List<SysMenuSettingVO>> list(@ParameterObject SysMenu sysMenu,
        @Parameter(hidden = true) @UserValue("roles") Set<String> roles, @Parameter(hidden = true) @UserValue("username") String username) {
        return sysMenuService.listMenu(sysMenu, roles, username);
    }

    /**
     * 菜单分页列表
     *
     * @param sysMenu 条件
     * @return 菜单分页列表
     * @param query 查询
     * @param true true
     * @param roles 方法入参 roles
     */
    @Operation(summary = "菜单分页列表")
    @GetMapping("/page")
    public ReturnPageResult<SysMenu> pageForRole(@ParameterObject Query<SysMenu> query, @ParameterObject SysMenu sysMenu,
        @Parameter(hidden = true) @UserValue("roles") Set<String> roles) {
        return PageResultUtils.ok(sysMenuService.pageForMenu(query, sysMenu, roles));
    }

    /**
     * 删除菜单
     *
     * @return 更新菜单
     * @param sysMenuId sysMenuId
     */
    @Operation(summary = "删除菜单")
    @RequireStepUp
    @DeleteMapping("/delete")
    @SysLog
    @ApiPlatform("system")
    @Transactional(rollbackFor = Exception.class)
    @Permission(value = "sys:menu:delete", role = {SUPER_ADMIN, ADMIN})
    public ReturnResult<Boolean> delete(Long sysMenuId) {
        if (null == sysMenuId) {
            return ReturnResult.illegal("菜单信息不存在");
        }

        return sysMenuService.delete(sysMenuId);
    }


    /**
     * 更新菜单
     *
     * @param roles 当前用户角色集合
     * @param sysMenu 待更新的菜单数据
     * @param bindingResult 参数校验结果
     * @return 更新结果
     */
    @Operation(summary = "更新菜单")
    @PutMapping("/update")
    @SysLog
    @ApiPlatform("system")
    @Permission(value = "sys:menu:update", role = {SUPER_ADMIN, ADMIN})
    public ReturnResult<Boolean> update(
            @Parameter(hidden = true) @UserValue("roles") Set<String> roles,
            @Validated(UpdateGroup.class) @RequestBody SysMenu sysMenu,
            BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }
        normalizeMenuPosition(sysMenu);

        return sysMenuService.update(roles, sysMenu);
    }

    /**
     * 新增菜单
     *
     * @param roles 当前用户角色集合
     * @param sysMenu 待新增的菜单数据
     * @param bindingResult 参数校验结果
     * @return 新增菜单
     */
    @Operation(summary = "新增菜单")
    @PostMapping("/save")
    @SysLog
    @ApiPlatform("system")
    @Permission(value = "sys:menu:add", role = {SUPER_ADMIN, ADMIN})
    public ReturnResult<SysMenu> save(
            @Parameter(hidden = true) @UserValue("roles") Set<String> roles,
            @Validated(AddGroup.class) @RequestBody SysMenu sysMenu,
            BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }
        normalizeMenuPosition(sysMenu);

        return sysMenuService.save(sysMenu, roles);
    }

    /**
     * 归一化菜单位置：默认 standard；
     * top(顶部) / footer(侧边栏底部) 强制脱离菜单控制（remind=1 且不可修改）。
     *
     * <p>注意：这里是位置取值的<strong>唯一白名单</strong>。不在白名单里的值会被改写回
     * standard，所以新增位置（如本方法的 footer）必须同步加分支，否则前端传来也会被吞掉。</p>
     *
     * @param sysMenu 菜单
     */
    private void normalizeMenuPosition(SysMenu sysMenu) {
        if (null == sysMenu) {
            return;
        }
        String position = sysMenu.getSysMenuPosition();
        if (null == position || position.isBlank()) {
            sysMenu.setSysMenuPosition(POSITION_STANDARD);
            return;
        }
        String normalized = position.trim();
        if (POSITION_TOP.equalsIgnoreCase(normalized)) {
            sysMenu.setSysMenuPosition(POSITION_TOP);
            sysMenu.setSysMenuRemind(1);
            return;
        }
        if (POSITION_FOOTER.equalsIgnoreCase(normalized)) {
            sysMenu.setSysMenuPosition(POSITION_FOOTER);
            // 与 top 同理：脱离侧边栏菜单树，否则底部入口会在侧边栏里重复出现
            sysMenu.setSysMenuRemind(1);
            return;
        }
        sysMenu.setSysMenuPosition(POSITION_STANDARD);
    }

    /**
     * refresh缓存。
     *
     * @return Return结果 对象
     */
    @Operation(summary = "刷新菜单缓存")
    @DeleteMapping("/cache/refresh")
    @SysLog(module = "清缓存")
    @Permission(value = "sys:menu:edit", role = {SUPER_ADMIN, ADMIN})
    public ReturnResult<Boolean> refreshCache() {
        return sysMenuService.refreshCache();
    }

    /**
     * 批量保存按钮(权限)
     *
     * @param menus 按钮列表
     * @return 操作结果
     */
    @Operation(summary = "批量保存按钮")
    @PostMapping("/button/batch-save")
    @SysLog
    @Permission(value = "sys:menu:button:add", role = {SUPER_ADMIN, ADMIN})
    public ReturnResult<Boolean> batchSaveButtons(@RequestBody List<SysMenu> menus) {
        return sysMenuService.batchSaveButtons(menus);
    }

    /**
     * 批量删除按钮
     *
     * @param menuIds 按钮ID列表
     * @return 操作结果
     */
    @Operation(summary = "批量删除按钮")
    @DeleteMapping("/button/batch-delete")
    @SysLog
    @Permission(value = "sys:menu:button:delete", role = {SUPER_ADMIN, ADMIN})
    public ReturnResult<Boolean> batchDeleteButtons(@RequestBody List<Integer> menuIds) {
        return sysMenuService.batchDeleteButtons(menuIds);
    }

    /**
     * 菜单动态显示条件试算
     *
     * <p>管理员在菜单表单里配置 CLASS/SPEL/SWITCH/PROPERTY/ENDPOINT 条件后，
     * 无法预知当前环境是否满足。该端点用与菜单树过滤完全相同的
     * {@link MenuVisibilityEvaluator} 对给定条件做一次即时求值，
     * 返回当前环境下按此条件配置的菜单是否可见。</p>
     *
     * @param showType   条件类型（ALWAYS/CLASS/SPEL/SWITCH/PROPERTY/ENDPOINT）
     * @param showValue  条件值（类全名/SpEL/配置键/端点标识）
     * @param showSwitch 开关型条件的放行值（0 隐藏 / 1 放行）
     * @param showKey    开关型条件联动的功能键
     * @return 当前环境下该菜单是否可见
     */
    @Operation(summary = "菜单显示条件试算")
    @GetMapping("/evaluate")
    public ReturnResult<Boolean> evaluate(@RequestParam(value = "showType", required = false) String showType,
            @RequestParam(value = "showValue", required = false) String showValue,
            @RequestParam(value = "showSwitch", required = false) Integer showSwitch,
            @RequestParam(value = "showKey", required = false) String showKey) {
        SysMenu probe = new SysMenu();
        probe.setSysMenuShowType(showType);
        probe.setSysMenuShowValue(showValue);
        probe.setSysMenuShowSwitch(showSwitch);
        probe.setSysMenuShowKey(showKey);
        return ReturnResult.of(menuVisibilityEvaluator.visible(probe));
    }
}
