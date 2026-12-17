package com.chua.starter.server.support.log;

import com.chua.common.support.network.ProtocolType;
import com.chua.common.support.network.server.filter.ServerFilter;
import com.chua.common.support.network.server.filter.ServerFilterChain;
import com.chua.common.support.network.server.request.ServerRequest;
import com.chua.common.support.network.server.response.ServerResponse;

/**
 * 节点实时日志采集过滤器：把一个请求的「方法 + 路径 + 状态码 + 耗时」写入
 * {@link NodeLogBuffer}，供服务管理页的「实时日志」页签增量拉取。
 *
 * <p>由 {@code ServerNodeRegistry} 在启动节点时作为内置过滤器挂到链首
 * （order = {@code Integer.MIN_VALUE + 5}），因此无论后续过滤器是否拦截
 * （403/429/短路），都能看到这条请求与它最终的状态。</p>
 *
 * <p>日志是旁路观测：本过滤器自身异常绝不影响业务请求（写入包在 catch 里）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class NodeLogTapFilter implements ServerFilter {

    private final long nodeId;

    /**
     * 创建采集过滤器。
     *
     * @param nodeId 所属节点标识
     */
    public NodeLogTapFilter(long nodeId) {
        this.nodeId = nodeId;
    }

    @Override
    public int getOrder() {
        return Integer.MIN_VALUE + 5;
    }

    /**
     * 支持协议
     *
     * <p>空数组表示所有协议；非 HTTP 协议没有方法与路径，退化为「连接/帧」描述。</p>
     */
    @Override
    public ProtocolType[] supportProtocols() {
        return new ProtocolType[0];
    }

    @Override
    public void doFilter(ServerRequest request, ServerResponse response, ServerFilterChain chain) throws Exception {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            record(request, response, (System.nanoTime() - start) / 1_000_000L);
        }
    }

    /**
     * 记录一行日志；任何异常都吞掉，避免观测影响业务。
     *
     * @param request  请求
     * @param response 响应
     * @param costMs   耗时（毫秒）
     */
    private void record(ServerRequest request, ServerResponse response, long costMs) {
        try {
            int status = response.getStatus();
            String level = status >= 500 ? "ERROR" : status >= 400 ? "WARN" : "INFO";
            String method = request.getMethod() == null ? "-" : request.getMethod().name();
            String path = request.getPath() == null ? "/" : request.getPath();
            String ip = extractIp(request.getRemoteAddress());
            NodeLogBuffer.append(nodeId, level,
                    method + " " + path + " " + status + " " + costMs + "ms" + (ip.isEmpty() ? "" : " from " + ip));
        } catch (RuntimeException ignored) {
            // 观测失败不影响请求
        }
    }

    /**
     * 从 remoteAddress 取 IP（去掉端口）。
     *
     * @param remoteAddress 远端地址
     * @return IP；空值返回空串
     */
    private static String extractIp(String remoteAddress) {
        if (remoteAddress == null) {
            return "";
        }
        int colon = remoteAddress.lastIndexOf(':');
        return colon > 0 ? remoteAddress.substring(0, colon) : remoteAddress;
    }
}
