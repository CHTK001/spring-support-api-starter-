package com.chua.starter.meta2d.support.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.meta2d.support.datasource.Meta2dDatasourceException;
import com.chua.starter.meta2d.support.datasource.Meta2dRpcResult;
import com.chua.starter.meta2d.support.datasource.Meta2dTelemetryPoint;
import com.chua.starter.meta2d.support.entity.Meta2dBinding;
import com.chua.starter.meta2d.support.entity.Meta2dDatasource;
import com.chua.starter.meta2d.support.entity.Meta2dProject;
import com.chua.starter.meta2d.support.model.Meta2dProjectSaveRequest;
import com.chua.starter.meta2d.support.service.Meta2dDatasourceService;
import com.chua.starter.meta2d.support.service.Meta2dProjectService;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.mybatis.utils.PageResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Meta2D IoT 组态管理端点。
 *
 * <p>三组能力共用 {@code /v2/meta2d} 前缀（与平台其它业务模块的 {@code /v2/<domain>} 口径一致）：</p>
 * <ul>
 *   <li>{@code /projects/**} 画布工程：分页、详情、保存、发布、删除、图元绑定读写；</li>
 *   <li>{@code /datasources/**} 数据源台账：分页、启用清单、保存、删除、类型目录；</li>
 *   <li>{@code /datasources/{id}/telemetry} 与 {@code /datasources/{id}/rpc} 数据面取值与下发。</li>
 * </ul>
 *
 * <p>数据面失败（依赖未装配、凭据缺失、远端不可达）一律返回 {@code ReturnResult.error}
 * 的业务错误而不是 HTTP 500，页面据此显示失败态——「连不上」不能被显示成「没有数据」。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
@Tag(name = "Meta2D 组态", description = "IoT 组态画布工程、图元绑定与数据面")
@RestController
@RequestMapping("/v2/meta2d")
@RequiredArgsConstructor
public class Meta2dController {

    /** 画布工程业务 */
    private final Meta2dProjectService projectService;

    /** 数据源台账业务 */
    private final Meta2dDatasourceService datasourceService;

    /* ==================== 画布工程 ==================== */

    /**
     * 分页查询画布工程。
     *
     * @param page    分页参数
     * @param keyword 名称关键字
     * @param category 分类
     * @param status  状态
     * @return 分页结果
     */
    @Operation(summary = "分页查询画布工程")
    @GetMapping("/projects/page")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnPageResult<Meta2dProject> pageProjects(
            Query<Meta2dProject> page,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Integer status) {
        return PageResultUtils.ok(projectService.page(page.createPage(), keyword, category, status));
    }

    /**
     * 查询画布工程详情（含画布 JSON）。
     *
     * @param projectId 工程 ID
     * @return 工程
     */
    @Operation(summary = "查询画布工程详情")
    @GetMapping("/projects/{projectId}")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Meta2dProject> getProject(
            @Parameter(description = "工程 ID") @PathVariable String projectId) {
        Meta2dProject project = projectService.get(projectId);
        return project == null ? ReturnResult.illegal("工程不存在：" + projectId) : ReturnResult.ok(project);
    }

    /**
     * 保存画布工程（新建或更新）。
     *
     * @param request 保存请求
     * @return 保存后的工程
     */
    @Operation(summary = "保存画布工程")
    @PostMapping("/projects")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Meta2dProject> saveProject(@RequestBody Meta2dProjectSaveRequest request) {
        try {
            return ReturnResult.ok(projectService.save(request));
        } catch (IllegalArgumentException e) {
            return ReturnResult.illegal(e.getMessage());
        }
    }

    /**
     * 发布画布工程（复制当前画布为线上快照）。
     *
     * @param projectId 工程 ID
     * @return 发布后的工程
     */
    @Operation(summary = "发布画布工程")
    @PostMapping("/projects/{projectId}/publish")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Meta2dProject> publishProject(
            @Parameter(description = "工程 ID") @PathVariable String projectId) {
        try {
            return ReturnResult.ok(projectService.publish(projectId));
        } catch (IllegalArgumentException e) {
            return ReturnResult.illegal(e.getMessage());
        }
    }

    /**
     * 删除画布工程并级联清理绑定。
     *
     * @param projectId 工程 ID
     * @return 是否删除成功
     */
    @Operation(summary = "删除画布工程")
    @DeleteMapping("/projects/{projectId}")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Boolean> removeProject(
            @Parameter(description = "工程 ID") @PathVariable String projectId) {
        return ReturnResult.ok(projectService.remove(projectId));
    }

    /**
     * 查询工程的图元绑定。
     *
     * @param projectId 工程 ID
     * @return 绑定列表
     */
    @Operation(summary = "查询图元绑定")
    @GetMapping("/projects/{projectId}/bindings")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<Meta2dBinding>> listBindings(
            @Parameter(description = "工程 ID") @PathVariable String projectId) {
        return ReturnResult.ok(projectService.listBindings(projectId));
    }

    /**
     * 全量替换工程的图元绑定。
     *
     * @param projectId 工程 ID
     * @param bindings  新绑定列表
     * @return 写入条数
     */
    @Operation(summary = "保存图元绑定")
    @PutMapping("/projects/{projectId}/bindings")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Integer> replaceBindings(
            @Parameter(description = "工程 ID") @PathVariable String projectId,
            @RequestBody List<Meta2dBinding> bindings) {
        try {
            return ReturnResult.ok(projectService.replaceBindings(projectId, bindings));
        } catch (IllegalArgumentException e) {
            return ReturnResult.illegal(e.getMessage());
        }
    }

    /* ==================== 数据源台账 ==================== */

    /**
     * 分页查询数据源（令牌脱敏）。
     *
     * @param page    分页参数
     * @param keyword 名称关键字
     * @param type    类型
     * @return 分页结果
     */
    @Operation(summary = "分页查询数据源")
    @GetMapping("/datasources/page")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnPageResult<Meta2dDatasource> pageDatasources(
            Query<Meta2dDatasource> page,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type) {
        Page<Meta2dDatasource> result = datasourceService.page(page.createPage(), keyword, type);
        return PageResultUtils.ok(result);
    }

    /**
     * 查询全部启用数据源（画布选择下拉）。
     *
     * @return 数据源列表
     */
    @Operation(summary = "查询可用数据源")
    @GetMapping("/datasources/options")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<Meta2dDatasource>> datasourceOptions() {
        return ReturnResult.ok(datasourceService.listEnabled());
    }

    /**
     * 查询数据源类型目录。
     *
     * @return 类型名列表
     */
    @Operation(summary = "查询数据源类型目录")
    @GetMapping("/datasources/types")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<String>> datasourceTypes() {
        return ReturnResult.ok(datasourceService.types());
    }

    /**
     * 查询单个数据源（令牌脱敏）。
     *
     * @param datasourceId 数据源 ID
     * @return 数据源
     */
    @Operation(summary = "查询数据源详情")
    @GetMapping("/datasources/{datasourceId}")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Meta2dDatasource> getDatasource(
            @Parameter(description = "数据源 ID") @PathVariable String datasourceId) {
        Meta2dDatasource datasource = datasourceService.get(datasourceId);
        return datasource == null
                ? ReturnResult.illegal("数据源不存在：" + datasourceId)
                : ReturnResult.ok(datasource);
    }

    /**
     * 保存数据源（新建或更新）。
     *
     * @param datasource 数据源
     * @return 保存后的数据源
     */
    @Operation(summary = "保存数据源")
    @PostMapping("/datasources")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Meta2dDatasource> saveDatasource(@RequestBody Meta2dDatasource datasource) {
        try {
            return ReturnResult.ok(datasourceService.save(datasource));
        } catch (IllegalArgumentException e) {
            return ReturnResult.illegal(e.getMessage());
        }
    }

    /**
     * 删除数据源。
     *
     * @param datasourceId 数据源 ID
     * @return 是否删除成功
     */
    @Operation(summary = "删除数据源")
    @DeleteMapping("/datasources/{datasourceId}")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Boolean> removeDatasource(
            @Parameter(description = "数据源 ID") @PathVariable String datasourceId) {
        try {
            return ReturnResult.ok(datasourceService.remove(datasourceId));
        } catch (IllegalArgumentException e) {
            return ReturnResult.illegal(e.getMessage());
        }
    }

    /* ==================== 数据面 ==================== */

    /**
     * 读取数据源的最新遥测。
     *
     * @param datasourceId 数据源 ID
     * @return 遥测点列表
     */
    @Operation(summary = "读取最新遥测")
    @GetMapping("/datasources/{datasourceId}/telemetry")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<Meta2dTelemetryPoint>> telemetry(
            @Parameter(description = "数据源 ID") @PathVariable String datasourceId) {
        try {
            return ReturnResult.ok(datasourceService.telemetry(datasourceId));
        } catch (Meta2dDatasourceException e) {
            log.debug("[meta2d] 读取遥测失败 datasource={}：{}", datasourceId, e.getMessage());
            return ReturnResult.error(e.getMessage());
        } catch (IllegalArgumentException e) {
            return ReturnResult.illegal(e.getMessage());
        }
    }

    /**
     * 下发控制命令。
     *
     * @param datasourceId 数据源 ID
     * @param method       RPC 方法名
     * @param params       参数（JSON 对象）
     * @return 下发结果
     */
    @Operation(summary = "下发控制命令")
    @PostMapping("/datasources/{datasourceId}/rpc")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Meta2dRpcResult> rpc(
            @Parameter(description = "数据源 ID") @PathVariable String datasourceId,
            @RequestParam String method,
            @RequestBody(required = false) Object params) {
        try {
            return ReturnResult.ok(datasourceService.rpc(datasourceId, method, params));
        } catch (Meta2dDatasourceException e) {
            log.debug("[meta2d] 下发 RPC 失败 datasource={} method={}：{}", datasourceId, method, e.getMessage());
            return ReturnResult.error(e.getMessage());
        } catch (IllegalArgumentException e) {
            return ReturnResult.illegal(e.getMessage());
        }
    }
}
