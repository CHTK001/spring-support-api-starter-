package com.chua.starter.server.support.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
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

import java.util.List;
import java.util.Map;

/**
 * 服务管理 —— 协议服务器节点管理服务。
 *
 * <p>基于 common-starter {@code Server} 接口实现 HTTP / HTTP_PROXY / TCP_PROXY / SIP
 * 四类服务器的创建、删除、更新、查询与启停，支持挂载 服务端过滤器 插件。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
public interface ServerManageService {

    /**
     * 查询全部节点（含运行状态）。
     *
     * @return 节点视图列表
     */
    ReturnResult<List<ServerNodeView>> list();

    /**
     * 分页查询节点（含运行状态）。
     *
     * <p>过滤与排序口径见 {@code ServerNodePager}：关键字命中名称 / 协议 / 监听
     * / 后端 / 报错，协议与状态精确匹配，状态排序把异常排最前。</p>
     *
     * @param keyword  关键字，空则不过滤
     * @param protocol 协议编码，空则不过滤
     * @param status   运行状态（RUNNING / STOPPED / ERROR），空则不过滤
     * @param sort     排序口径：name / port / status
     * @param page     页码，从 1 开始
     * @param size     每页条数，服务端封顶 500
     * @return 分页结果
     */
    ReturnResult<Page<ServerNodeView>> page(String keyword, String protocol, String status,
                                            String sort, Integer page, Integer size);

    /**
     * 节点统计摘要与名称表。
     *
     * <p>分页后前端只拿到当前页，左栏计数与新建表单的重名校验需要全量规模，
     * 因此单独给出这份轻量摘要，避免为了两个数字再拉一遍全量视图。</p>
     *
     * @return 统计摘要
     */
    ReturnResult<ServerNodeSummary> summary();

    /**
     * 查询单个节点（含运行状态）。
     *
     * @param id 节点 标识
     * @return 节点视图
     */
    ReturnResult<ServerNodeView> detail(Long id);

    /**
     * 签发串口 Client 短时票据（仅 com/com-proxy 节点，登录态管理端调用）。
     *
     * <p>返回 {@code ticket/expiresAt/wsPath}：票据 120s 有效，签名密钥不外传，
     * 前端拼 {@code ws://host:port/client?nodeId=&ticket=} 连接，过期由前端自动重签。</p>
     *
     * @param id 节点 标识
     * @return 票据视图
     */
    ReturnResult<Map<String, Object>> comTicket(Long id);

    /**
     * 创建节点（启用=1 时立即拉起）。
     *
     * @param request 请求体
     * @return 节点视图
     */
    ReturnResult<ServerNodeView> create(ServerNodeRequest request);

    /**
     * 节点预检（dry-run）：只校验不落库、不启服；端口冲突含库内已登记监听与
     * 本机实际占用探活（临时 socket bind 探活，失败回 WARNING 不阻断）。
     *
     * @param excludeId 排除的节点 ID（编辑场景传当前 id，新建传 null）
     * @param request   待检请求体
     * @return 预检结果（恒返结论对象，校验类问题以 issues 回传不抛错）
     */
    ReturnResult<ServerNodePrecheckVO> precheck(Long excludeId, ServerNodeRequest request);

    /**
     * 批量启动（逐条执行，单条失败不中断其余；已运行幂等跳过计成功）。
     *
     * @param ids 节点 ID 列表
     * @return 逐条结果汇总
     */
    ReturnResult<ServerNodeBatchResultVO> batchStart(List<Long> ids);

    /**
     * 批量停止（逐条执行，定义保留）。
     *
     * @param ids 节点 ID 列表
     * @return 逐条结果汇总
     */
    ReturnResult<ServerNodeBatchResultVO> batchStop(List<Long> ids);

    /**
     * 批量删除（逐条先停后删并清操作日志，单条失败不中断其余）。
     *
     * @param ids 节点 ID 列表
     * @return 逐条结果汇总
     */
    ReturnResult<ServerNodeBatchResultVO> batchDelete(List<Long> ids);

    /**
     * 节点模板列表（预设请求体，只回填表单不落库；套用后默认停止态）。
     *
     * @return 模板清单
     */
    ReturnResult<List<ServerNodeTemplateVO.Template>> templates();

    /**
     * 导出选中节点为便携包（敏感配置掩码，不含运行态与主键）。
     *
     * @param ids 节点 ID 列表
     * @return 导出包
     */
    ReturnResult<ServerNodeTemplateVO.ExportBundle> exportNodes(List<Long> ids);

    /**
     * 导入节点（逐条建为停止态，不自动启服；同名按策略跳过或改名）。
     *
     * @param request 导入请求
     * @return 逐条结果汇总与建成视图
     */
    ReturnResult<ServerNodeTemplateVO.ImportResult> importNodes(ServerNodeTemplateVO.ImportRequest request);

    /**
     * 更新节点（全量替换；若运行中先停止，启用=1 时按新配置重新拉起）。
     *
     * @param id      节点 标识
     * @param request 请求体
     * @return 节点视图
     */
    ReturnResult<ServerNodeView> update(Long id, ServerNodeRequest request);

    /**
     * 删除节点（先停止运行实例）。
     *
     * @param id 节点 标识
     * @return 空数据
     */
    ReturnResult<Void> delete(Long id);

    /**
     * 启动节点。
     *
     * @param id 节点 标识
     * @return 节点视图
     */
    ReturnResult<ServerNodeView> start(Long id);

    /**
     * 停止节点（定义保留）。
     *
     * @param id 节点 标识
     * @return 节点视图
     */
    ReturnResult<ServerNodeView> stop(Long id);

    /**
     * 热更新节点（配置与过滤器链）。
     *
     * <p>语义：</p>
     * <ul>
     *   <li>监听地址/端口/引擎未变 → 不重启，仅按新 filters 重建过滤器链</li>
     *   <li>监听地址/端口/引擎变更 → 先停后起，按新配置重启</li>
     *   <li>节点未运行且 {@code enabled=1} 时，若监听参数变更或节点处于错误态 →
     *       按新配置拉起（与 create/update 对齐，报错节点改正后可自愈）</li>
     *   <li>节点未运行且无需拉起 → 仅持久化定义，等待下次启动生效</li>
     * </ul>
     *
     * @param id      节点 标识
     * @param request 请求体
     * @return 热更新结果
     */
    ReturnResult<ServerHotUpdateResult> hotUpdate(Long id, ServerNodeRequest request);

    /**
     * 热切换单个过滤器的启用状态（不重启服务器）。
     *
     * @param id      节点 标识
     * @param index   过滤器下标（与 filters 数组一致）
     * @param enabled 是否启用
     * @return 节点视图
     */
    ReturnResult<ServerNodeView> hotToggleFilter(Long id, Integer index, Boolean enabled);

    /**
     * 热更新单个过滤器的参数（不重启服务器、不重建实例）。
     *
     * @param id     节点 标识
     * @param index  过滤器下标（与 filters 数组一致）
     * @param params 新的参数键值（与现有参数合并）
     * @return 节点视图
     */
    ReturnResult<ServerNodeView> hotUpdateFilterParams(Long id, Integer index, Map<String, Object> params);

    /**
     * 支持的协议类型元数据。
     *
     * @return 协议描述列表
     */
    ReturnResult<List<ServerProtocolMetaVO>> protocols();

    /**
     * 支持的 服务端过滤器 插件类型元数据。
     *
     * @return 插件描述列表
     */
    ReturnResult<List<ServerFilterTypeMetaVO>> filterTypes();

    /**
     * 反向代理类节点视图（HTTP_PROXY / TCP_PROXY / socks 等）。
     *
     * <p>代理服务需要独立的运维视图：它不提供页面，而是转发流量，
     * 因此单独列出便于排查上游后端与负载情况。</p>
     *
     * @return 代理节点视图列表
     */
    ReturnResult<List<ServerNodeView>> proxies();

    /**
     * 查询 FRP 节点的规则全表（服务端统管口径）。
     *
     * <p>返回该 FRP 节点在线客户端、暴露规则（提供方）与映射规则（访问方），
     * 供服务管理页 FRP 专属面板展示。仅运行中的 FRP 节点可查。</p>
     *
     * @param id FRP 节点标识
     * @return 规则管理视图
     */
    ReturnResult<FrpRuleManageVO> frpRules(Long id);

    /**
     * 下推一条新 FRP 规则给客户端（管理端在专属 UI 新增）。
     *
     * @param id      FRP 节点标识
     * @param request 规则请求（clientId / type / targetHost / targetPort / localPort）
     * @return 空数据
     */
    ReturnResult<Void> frpPushRule(Long id, FrpRuleManageVO.FrpRuleRequest request);

    /**
     * 撤销一条 FRP 规则（管理端在专属 UI 删除）。
     *
     * <p>服务端移除规则登记并下推 EXPOSE_DEL / MAP_DEL 给所属客户端，
     * 客户端据此停止本地监听并移除重连重放记录。</p>
     *
     * @param id     FRP 节点标识
     * @param type   规则类型：expose=暴露规则 / map=映射规则
     * @param ruleId 规则标识
     * @return 空数据
     */
    ReturnResult<Void> frpRevokeRule(Long id, String type, String ruleId);
}
