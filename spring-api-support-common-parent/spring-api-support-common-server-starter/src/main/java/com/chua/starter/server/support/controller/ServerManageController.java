package com.chua.starter.server.support.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.SysLog;
import com.chua.starter.server.support.log.NodeLogBuffer;
import com.chua.starter.server.support.server.ServerEventStreamRegistry;
import com.chua.starter.server.support.server.model.FrpRuleManageVO;
import com.chua.starter.server.support.server.model.ServerFilterTypeMetaVO;
import com.chua.starter.server.support.server.model.ServerHotUpdateResult;
import com.chua.starter.server.support.server.model.ServerNodeBatchResultVO;
import com.chua.starter.server.support.server.model.ServerNodePrecheckVO;
import com.chua.starter.server.support.server.model.ServerNodeRequest;
import com.chua.starter.server.support.server.model.ServerNodeSummary;
import com.chua.starter.server.support.server.model.ServerNodeTemplateVO;
import com.chua.starter.server.support.server.model.ServerNodeView;
import com.chua.starter.server.support.server.model.ServerProtocolMetaVO;
import com.chua.starter.server.support.service.ServerManageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * 服务管理 —— 协议服务器节点管理端点。
 *
 * <p>基于 common-starter {@code Server} 接口提供 HTTP / HTTP_PROXY / TCP_PROXY / SIP
 * 四类服务器的全生命周期管理：创建、删除、更新、查询、启停，以及 服务端过滤器
 * 插件挂载（例如 HTTP 服务器挂 文件-storage 变文件服务器）。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
@Tag(name = "监控-服务管理", description = "协议服务器节点的创建/删除/更新/查询与启停")
@RestController
@RequestMapping("/ms/monitor/server")
@RequiredArgsConstructor
public class ServerManageController {

    /**
     * 服务管理
    */
    private final ServerManageService serverManageService;

    /**
     * 全局状态变更 SSE 注册表
     */
    private final ServerEventStreamRegistry serverEventStreamRegistry;

    /**
     * 查询全部节点。
     *
     * @return 节点视图列表
     */
    @Operation(summary = "查询全部服务器节点", description = "返回定义与运行状态(RUNNING/STOPPED/ERROR)")
    @GetMapping
    public ReturnResult<List<ServerNodeView>> list() {
        return serverManageService.list();
    }

    /**
     * 分页查询节点。
     *
     * @param keyword  关键字（名称 / 协议 / 监听 / 后端 / 报错），空则不过滤
     * @param protocol 协议编码，空则不过滤
     * @param status   运行状态，空则不过滤
     * @param sort     排序口径：name / port / status
     * @param page     页码，从 1 开始
     * @param size     每页条数，服务端封顶 500
     * @return 分页结果
     */
    @Operation(summary = "分页查询服务器节点",
            description = "过滤与排序在运行态装配后完成（status 是运行时状态，不是库列）")
    @GetMapping("/page")
    public ReturnResult<Page<ServerNodeView>> page(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String protocol,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return serverManageService.page(keyword, protocol, status, sort, page, size);
    }

    /**
     * 节点统计摘要与名称表。
     *
     * @return 统计摘要
     */
    @Operation(summary = "服务器节点统计摘要", description = "左栏计数与新建表单重名校验用")
    @GetMapping("/summary")
    public ReturnResult<ServerNodeSummary> summary() {
        return serverManageService.summary();
    }

    /**
     * 全局状态变更流（POST SSE）。
     *
     * <p>服务管理页只建立这一条长连接：服务端在节点定义 / 运行态变化时推
     * {@code changed} 帧，前端收到后静默重取，替代原先每 10 秒的短轮询。
     * 用 POST 而非 GET，与全局 {@code /sse/connect} 的 POST SSE 约定一致。</p>
     *
     * <p>响应是 {@link SseEmitter}（{@code ResponseBodyEmitter} 子类），
     * 全局的 {@code ApiUniformResponseBodyAdvice} 与响应加密 advice 都会
     * 对它放行，不会被包成 {@code {code,data,msg}} 信封。</p>
     *
     * @return SSE 连接
     */
    @Operation(summary = "服务全局状态变更流（POST SSE，替代短轮询）",
            description = "建连即回 ready；节点定义或运行态变化时推 changed；断线由前端自动重连")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream() {
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(serverEventStreamRegistry.subscribe());
    }

    /**
     * 查询单个节点。
     *
     * @param id 节点 标识
     * @return 节点视图
     */
    @Operation(summary = "查询服务器节点详情")
    @GetMapping("/{id}")
    public ReturnResult<ServerNodeView> detail(@PathVariable Long id) {
        return serverManageService.detail(id);
    }

    /**
     * 读取节点实时日志（增量拉取）。
     *
     * <p>日志由节点运行时链首的 {@code NodeLogTapFilter} 写入进程内环形缓冲
     * （单节点 800 行）。前端首帧传 {@code since=0} 取最近窗口，之后用上一帧的
     * {@code lastSeq} 继续增量拉，不重复取全量。</p>
     *
     * @param id    节点 标识
     * @param since 只返回序号大于该值的行（首帧 0）
     * @param limit 本次最多返回行数（默认 200，上限即缓冲上限）
     * @return 日志行 + 最新序号
     */
    @Operation(summary = "读取节点实时日志", description = "增量：since 传上一帧 lastSeq；单节点保留最近 800 行")
    @GetMapping("/{id}/logs")
    public ReturnResult<Map<String, Object>> nodeLogs(@PathVariable Long id,
                                                      @RequestParam(defaultValue = "0") long since,
                                                      @RequestParam(defaultValue = "200") int limit) {
        return ReturnResult.ok(Map.of(
                "nodeId", id,
                "lines", NodeLogBuffer.read(id, since, limit),
                "lastSeq", NodeLogBuffer.lastSeq(id)));
    }

    /**
     * 清空节点实时日志。
     *
     * <p>只清缓冲，序号继续递增（前端游标不回退）；节点仍在运行时新日志照常追加。</p>
     *
     * @param id 节点 标识
     * @return 清空结果与当前序号
     */
    @Operation(summary = "清空节点实时日志")
    @DeleteMapping("/{id}/logs")
    public ReturnResult<Map<String, Object>> clearNodeLogs(@PathVariable Long id) {
        NodeLogBuffer.clear(id);
        return ReturnResult.ok(Map.of("cleared", true, "nodeId", id, "lastSeq", NodeLogBuffer.lastSeq(id)));
    }

    /**
     * 签发串口 Client 短时票据（仅 com/com-proxy 节点）。
     *
     * @param id 节点 标识
     * @return 票据视图（ticket/expiresAt/wsPath）
     */
    @Operation(summary = "签发串口 Client 票据", description = "120s 有效；前端拼 wsPath 连接，过期自动重签")
    @PostMapping("/{id}/com-ticket")
    public ReturnResult<Map<String, Object>> comTicket(@PathVariable Long id) {
        return serverManageService.comTicket(id);
    }

    /**
     * 创建节点。
     *
     * @param request 请求体
     * @return 节点视图
     */
    @Operation(summary = "创建服务器节点", description = "enabled=1 时创建后立即拉起；代理类型需 config.backendHost/backendPort")
    @SysLog(name = "创建服务器节点")
    @PostMapping
    public ReturnResult<ServerNodeView> create(@RequestBody ServerNodeRequest request) {
        return serverManageService.create(request);
    }

    /**
     * 节点预检（dry-run）。
     *
     * @param excludeId 编辑时排除的节点 ID（query excludeId），新建不传
     * @param request   待检请求体
     * @return 预检结果（问题以 issues 回传，不落库不启服）
     */
    @Operation(summary = "节点预检（dry-run）", description = "名称/协议/地址/端口/后端与过滤器校验 + 端口探活；不落库、不启服")
    @PostMapping("/precheck")
    public ReturnResult<ServerNodePrecheckVO> precheck(@RequestParam(required = false) Long excludeId,
                                                       @RequestBody ServerNodeRequest request) {
        return serverManageService.precheck(excludeId, request);
    }

    /**
     * 批量启动。
     *
     * @param request 批量请求（ids）
     * @return 逐条结果汇总
     */
    @Operation(summary = "批量启动服务器节点", description = "逐条执行，已运行幂等跳过计成功，单条失败不中断其余")
    @SysLog(name = "批量启动服务器节点")
    @PostMapping("/batch/start")
    public ReturnResult<ServerNodeBatchResultVO> batchStart(@RequestBody ServerNodeBatchResultVO.BatchRequest request) {
        return serverManageService.batchStart(request == null ? null : request.getIds());
    }

    /**
     * 批量停止。
     *
     * @param request 批量请求（ids）
     * @return 逐条结果汇总
     */
    @Operation(summary = "批量停止服务器节点", description = "逐条执行，仅停止运行实例，定义保留")
    @SysLog(name = "批量停止服务器节点")
    @PostMapping("/batch/stop")
    public ReturnResult<ServerNodeBatchResultVO> batchStop(@RequestBody ServerNodeBatchResultVO.BatchRequest request) {
        return serverManageService.batchStop(request == null ? null : request.getIds());
    }

    /**
     * 批量删除。
     *
     * @param request 批量请求（ids）
     * @return 逐条结果汇总
     */
    @Operation(summary = "批量删除服务器节点", description = "逐条先停止再删除定义并清操作日志，单条失败不中断其余")
    @SysLog(name = "批量删除服务器节点")
    @PostMapping("/batch/delete")
    public ReturnResult<ServerNodeBatchResultVO> batchDelete(@RequestBody ServerNodeBatchResultVO.BatchRequest request) {
        return serverManageService.batchDelete(request == null ? null : request.getIds());
    }

    /**
     * 节点模板列表。
     *
     * @return 模板清单（预设请求体，套用后默认停止态）
     */
    @Operation(summary = "查询节点模板", description = "预设请求体清单，只回填表单不落库")
    @GetMapping("/templates")
    public ReturnResult<List<ServerNodeTemplateVO.Template>> templates() {
        return serverManageService.templates();
    }

    /**
     * 导出选中节点。
     *
     * @param request 批量请求（ids）
     * @return 导出包（敏感配置掩码，不含运行态与主键）
     */
    @Operation(summary = "导出服务器节点", description = "敏感配置掩码，不含运行态与主键")
    @PostMapping("/export")
    public ReturnResult<ServerNodeTemplateVO.ExportBundle> exportNodes(@RequestBody ServerNodeBatchResultVO.BatchRequest request) {
        return serverManageService.exportNodes(request == null ? null : request.getIds());
    }

    /**
     * 导入节点。
     *
     * @param request 导入请求（nodes + 同名策略 skip/rename）
     * @return 逐条结果汇总与建成视图；建成恒停止态，不自动启服
     */
    @Operation(summary = "导入服务器节点", description = "逐条建为停止态；同名按策略跳过或改名")
    @SysLog(name = "导入服务器节点")
    @PostMapping("/import")
    public ReturnResult<ServerNodeTemplateVO.ImportResult> importNodes(@RequestBody ServerNodeTemplateVO.ImportRequest request) {
        return serverManageService.importNodes(request);
    }

    /**
     * 更新节点。
     *
     * @param id      节点 标识
     * @param request 请求体
     * @return 节点视图
     */
    @Operation(summary = "更新服务器节点", description = "全量替换；运行中的节点先停止，enabled=1 时按新配置重新拉起")
    @SysLog(name = "更新服务器节点")
    @PutMapping("/{id}")
    public ReturnResult<ServerNodeView> update(@PathVariable Long id, @RequestBody ServerNodeRequest request) {
        return serverManageService.update(id, request);
    }

    /**
     * 热更新节点（配置 + 过滤器链）。
     *
     * @param id      节点 标识
     * @param request 请求体
     * @return 热更新结果
     */
    @Operation(summary = "热更新服务器节点",
            description = "监听参数未变则仅重建过滤器链(不重启)；监听参数变更则按新配置重启；未运行则仅保存定义")
    @SysLog(name = "热更新服务器节点")
    @PostMapping("/{id}/hot-update")
    public ReturnResult<ServerHotUpdateResult> hotUpdate(@PathVariable Long id,
                                                         @RequestBody ServerNodeRequest request) {
        return serverManageService.hotUpdate(id, request);
    }

    /**
     * 热切换单个过滤器启用状态。
     *
     * @param id      节点 标识
     * @param index   过滤器下标
     * @param enabled 是否启用
     * @return 节点视图
     */
    @Operation(summary = "热切换过滤器启用状态", description = "不重启服务器，直接启用/停用托管链路上的第 index 个过滤器")
    @SysLog(name = "热切换过滤器启用状态", content = "节点 #{#arg0} 过滤器 #{#arg1} 启用=#{#arg2}")
    @PostMapping("/{id}/filters/{index}/toggle")
    public ReturnResult<ServerNodeView> hotToggleFilter(@PathVariable Long id,
                                                        @PathVariable Integer index,
                                                        @RequestParam(defaultValue = "true") Boolean enabled) {
        return serverManageService.hotToggleFilter(id, index, enabled);
    }

    /**
     * 热更新单个过滤器参数。
     *
     * @param id     节点 标识
     * @param index  过滤器下标
     * @param params 新的参数键值
     * @return 节点视图
     */
    @Operation(summary = "热更新过滤器参数", description = "不重启服务器、不重建实例，直接对第 index 个过滤器调用 updateConfig")
    @SysLog(name = "热更新过滤器参数", content = "节点 #{#arg0} 过滤器 #{#arg1} 参数=#{#arg2.toString()}")
    @PostMapping("/{id}/filters/{index}/params")
    public ReturnResult<ServerNodeView> hotUpdateFilterParams(@PathVariable Long id,
                                                              @PathVariable Integer index,
                                                              @RequestBody Map<String, Object> params) {
        return serverManageService.hotUpdateFilterParams(id, index, params);
    }

    /**
     * 删除节点。
     *
     * @param id 节点 标识
     * @return 空数据
     */
    @Operation(summary = "删除服务器节点", description = "先停止运行实例再删除定义")
    @SysLog(name = "删除服务器节点")
    @DeleteMapping("/{id}")
    public ReturnResult<Void> delete(@PathVariable Long id) {
        return serverManageService.delete(id);
    }

    /**
     * 启动节点。
     *
     * @param id 节点 标识
     * @return 节点视图
     */
    @Operation(summary = "启动服务器节点")
    @SysLog(name = "启动服务器节点")
    @PostMapping("/{id}/start")
    public ReturnResult<ServerNodeView> start(@PathVariable Long id) {
        return serverManageService.start(id);
    }

    /**
     * 停止节点。
     *
     * @param id 节点 标识
     * @return 节点视图
     */
    @Operation(summary = "停止服务器节点", description = "仅停止运行实例，定义保留")
    @SysLog(name = "停止服务器节点")
    @PostMapping("/{id}/stop")
    public ReturnResult<ServerNodeView> stop(@PathVariable Long id) {
        return serverManageService.stop(id);
    }

    /**
     * 支持的协议类型。
     *
     * @return 协议元数据
     */
    @Operation(summary = "查询支持的协议类型", description = "http / http-proxy / tcp-proxy / sip 元数据")
    @GetMapping("/protocols")
    public ReturnResult<List<ServerProtocolMetaVO>> protocols() {
        return serverManageService.protocols();
    }

    /**
     * 支持的 服务端过滤器 插件类型。
     *
     * @return 插件元数据
     */
    @Operation(summary = "查询支持的 ServerFilter 插件类型", description = "file-storage 预设与 FQCN 通用插件说明")
    @GetMapping("/filters")
    public ReturnResult<List<ServerFilterTypeMetaVO>> filterTypes() {
        return serverManageService.filterTypes();
    }

    /**
     * 反向代理类节点。
     *
     * @return 代理节点视图列表
     */
    @Operation(summary = "查询反向代理节点", description = "HTTP_PROXY / TCP_PROXY / socks 等代理类服务器节点")
    @GetMapping("/proxies")
    public ReturnResult<List<ServerNodeView>> proxies() {
        return serverManageService.proxies();
    }

    /**
     * 查询 FRP 节点的规则全表。
     *
     * @param id FRP 节点标识
     * @return 规则管理视图
     */
    @Operation(summary = "查询 FRP 节点规则", description = "在线客户端 + 暴露规则(提供方) + 映射规则(访问方)，仅运行中的 FRP 节点可查")
    @GetMapping("/{id}/frp/rules")
    public ReturnResult<FrpRuleManageVO> frpRules(@PathVariable Long id) {
        return serverManageService.frpRules(id);
    }

    /**
     * 下推一条新 FRP 规则给客户端。
     *
     * @param id      FRP 节点标识
     * @param request 规则请求
     * @return 空数据
     */
    @Operation(summary = "下推 FRP 规则", description = "管理端新增规则后下推给指定客户端，客户端登记并起停本地监听")
    @SysLog(name = "下推 FRP 规则", content = "节点 #{#arg0} 客户端 #{#arg1.clientId} 类型 #{#arg1.type} "
            + "#{#arg1.targetHost}:#{#arg1.targetPort} -> 本地 #{#arg1.localPort}")
    @PostMapping("/{id}/frp/rules")
    public ReturnResult<Void> frpPushRule(@PathVariable Long id,
                                          @RequestBody FrpRuleManageVO.FrpRuleRequest request) {
        return serverManageService.frpPushRule(id, request);
    }

    /**
     * 撤销一条 FRP 规则。
     *
     * @param id     FRP 节点标识
     * @param type   规则类型：expose=暴露规则 / map=映射规则
     * @param ruleId 规则标识
     * @return 空数据
     */
    @Operation(summary = "撤销 FRP 规则", description = "服务端移除登记并下推 EXPOSE_DEL / MAP_DEL 给所属客户端")
    @SysLog(name = "撤销 FRP 规则", content = "节点 #{#arg0} 类型 #{#arg1} 规则 #{#arg2}")
    @DeleteMapping("/{id}/frp/rules/{type}/{ruleId}")
    public ReturnResult<Void> frpRevokeRule(@PathVariable Long id,
                                            @PathVariable String type,
                                            @PathVariable String ruleId) {
        return serverManageService.frpRevokeRule(id, type, ruleId);
    }
}
