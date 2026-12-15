package com.chua.starter.server.support.server.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * 服务管理 —— 服务器节点视图（实体 + 运行时状态）。
 *
 * @param id          主键
 * @param name        节点名称
 * @param protocol    协议编码: HTTP / HTTP_代理 / TCP_代理 / SIP
 * @param protocolDesc 协议描述
 * @param engine      传输引擎
 * @param host        监听地址
 * @param port        监听端口
 * @param enabled     是否启用: 1 启用，0 停用
 * @param remark      备注
 * @param config      协议专属配置(JSON Map)
 * @param filters     ServerFilter 插件配置列表
 * @param status      运行状态: RUNNING / STOPPED / ERROR
 * @param error       最近一次启动错误信息
 * @param serverUrl   访问地址（运行中才有值）
 * @param serialState 串口类节点运行态（com/com-proxy）：device/tokenConfigured/agentOnline/serialOpen/clientCount/lastError
 * @param runtimeMetrics 节点级运行指标快照（仅运行中且实现提供指标时非空）：
 *                       averageRps/averageQps（历史同值）/errorRate/successRate/rejectRate/p50Ms/p99Ms/maxMs/
 *                       activeRequests/peakActive/totalRequests/errorCount/activeConnections/peakConnections/
 *                       totalConnections/rejectedConnections/uptimeMillis；未运行或不支持指标的实现为 null
 * @param resolvedSetting 解析后的线程/缓冲回显（只读）：eventLoops/workerThreads/bossThreads/soRcvBuf/soSndBuf/bufferSize 的解析值，
 *                       以及同名键加 {@code Explicit} 后缀的来源标记（config 是否显式配置）；口径与运行时真实消费一致（resolve* 统一解析）
 * @author CH
 * @since 4.0.0.42
 */
@Schema(description = "服务管理-服务器节点视图")
public record ServerNodeView(
        @Schema(description = "主键") Long id,
        @Schema(description = "节点名称") String name,
        @Schema(description = "协议编码: HTTP / HTTP_PROXY / TCP_PROXY / SIP") String protocol,
        @Schema(description = "协议描述") String protocolDesc,
        @Schema(description = "传输引擎") String engine,
        @Schema(description = "监听地址") String host,
        @Schema(description = "监听端口") Integer port,
        @Schema(description = "是否启用: 1 启用，0 停用") Integer enabled,
        @Schema(description = "备注") String remark,
        @Schema(description = "协议专属配置(JSON Map)") Map<String, Object> config,
        @Schema(description = "ServerFilter 插件配置列表") List<ServerFilterDescriptor> filters,
        @Schema(description = "运行状态: RUNNING / STOPPED / ERROR") String status,
        @Schema(description = "最近一次启动错误信息") String error,
        @Schema(description = "访问地址（运行中才有值）", example = "http://127.0.0.1:18080/") String serverUrl,
        @Schema(description = "串口类节点运行态（仅 com/com-proxy 非空）") Map<String, Object> serialState,
        @Schema(description = "节点级运行指标快照（仅运行中且实现提供 ServerMetrics 时非空）") Map<String, Object> runtimeMetrics,
        @Schema(description = "解析后的线程/缓冲回显（只读，含 Explicit 来源标记）") Map<String, Object> resolvedSetting) {

    /**
     * 兼容构造（不带串口运行态）：旧调用点与旧前端按原 15 参签名工作。
     *
     * @param id           主键
     * @param name         节点名称
     * @param protocol     协议编码
     * @param protocolDesc 协议描述
     * @param engine       传输引擎
     * @param host         监听地址
     * @param port         监听端口
     * @param enabled      是否启用
     * @param remark       备注
     * @param config       协议专属配置
     * @param filters      插件列表
     * @param status       运行状态
     * @param error        最近错误
     * @param serverUrl    访问地址
     */
    public ServerNodeView(Long id, String name, String protocol, String protocolDesc, String engine,
                          String host, Integer port, Integer enabled, String remark,
                          Map<String, Object> config, List<ServerFilterDescriptor> filters,
                          String status, String error, String serverUrl) {
        this(id, name, protocol, protocolDesc, engine, host, port, enabled, remark, config, filters,
                status, error, serverUrl, null, null, null);
    }
}
