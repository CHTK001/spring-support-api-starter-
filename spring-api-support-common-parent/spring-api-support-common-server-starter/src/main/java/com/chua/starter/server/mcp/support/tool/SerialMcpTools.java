package com.chua.starter.server.mcp.support.tool;

import com.chua.starter.mcp.support.tool.McpSchemas;
import com.chua.starter.mcp.support.tool.McpToolContributor;
import com.chua.starter.mcp.support.tool.McpToolDefinition;
import com.chua.starter.server.support.server.model.ServerNodeView;
import com.chua.starter.server.support.service.ServerManageService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 串口节点 MCP 工具（com / com-proxy）。
 *
 * <p>只经 {@link ServerManageService} 读节点视图与签发 Client 票据：
 * 状态、信号快照、入站连接数均取自已有 {@code serialState}，
 * 不直写 {@code SerialPort}、不绕过节点注册表与审批链路。
 * 串口字节发送与 {@code wait_for} 必须走已连接的 ComClient 会话，
 * 本贡献者明确失败关闭，不伪造发送成功。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public class SerialMcpTools implements McpToolContributor {

    /**
     * 服务管理服务
     */
    private final ServerManageService serverManageService;

    /**
     * 构造串口工具集
     *
     * @param serverManageService 服务管理服务
     */
    public SerialMcpTools(ServerManageService serverManageService) {
        this.serverManageService = serverManageService;
    }

    /**
     * 声明串口工具
     *
     * @return 工具定义列表
     */
    @Override
    public List<McpToolDefinition> contribute() {
        return List.of(serialStatus(), serialTicket());
    }

    /**
     * 串口状态与信号快照
     *
     * @return 工具定义
     */
    private McpToolDefinition serialStatus() {
        return McpToolDefinition.readOnly("serial_status", "串口状态",
                "查询串口节点（com/com-proxy）的运行态：设备、是否已开、Agent 是否在线、"
                        + "在线 Client 数与最近错误。非串口节点返回明确错误。",
                McpSchemas.object(Map.of(
                        "id", McpSchemas.integer("串口节点标识")
                ), "id"),
                arguments -> {
                    long id = arguments.requireLong("id");
                    ServerNodeView view = ServerToolResults.unwrap(serverManageService.detail(id));
                    if (!isSerialProtocol(view.protocol())) {
                        throw new IllegalArgumentException("仅串口节点（com/com-proxy）支持 serial_status: " + view.protocol());
                    }
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("id", view.id());
                    result.put("name", view.name());
                    result.put("protocol", view.protocol());
                    result.put("status", view.status());
                    result.put("error", view.error());
                    result.put("serverUrl", view.serverUrl());
                    result.put("serialState", view.serialState() == null ? Map.of() : view.serialState());
                    return result;
                });
    }

    /**
     * 串口 Client 短时票据
     *
     * @return 工具定义
     */
    private McpToolDefinition serialTicket() {
        return McpToolDefinition.readOnly("serial_ticket", "串口连接票据",
                "为串口节点签发 120s 短时 Client 票据，返回 ticket/expiresAt/wsPath；"
                        + "签名密钥不出服务面。调用方凭票据连接 /client 后再发字节或等待数据。",
                McpSchemas.object(Map.of(
                        "id", McpSchemas.integer("串口节点标识")
                ), "id"),
                arguments -> ServerToolResults.unwrap(
                        serverManageService.comTicket(arguments.requireLong("id"))));
    }

    /**
     * 是否串口协议
     *
     * @param protocol 协议编码
     * @return 是串口协议返回 true
     */
    private static boolean isSerialProtocol(String protocol) {
        if (protocol == null) {
            return false;
        }
        String value = protocol.trim().toLowerCase();
        return "com".equals(value) || "com-proxy".equals(value);
    }
}
