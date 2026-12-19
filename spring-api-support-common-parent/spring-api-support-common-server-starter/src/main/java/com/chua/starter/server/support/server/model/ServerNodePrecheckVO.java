package com.chua.starter.server.support.server.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 服务管理 —— 节点预检结果（dry-run，不落库、不启停）。
 *
 * <p>预检只回答「这份请求现在保存会不会撞名、撞端口、缺必填」，
 * 不构造 Server 实例、不 bind 端口、不写库；端口可绑定性用临时 socket 探活，
 * 探活期间短暂占用端口，失败只回结论不抛异常。</p>
 *
 * @param ok          是否可保存（无 ERROR 级问题）
 * @param issues      问题清单（ERROR 阻断保存，WARNING 仅提示）
 * @param resolvedHost 归一化后的监听地址（空填 0.0.0.0）
 * @param resolvedPort 归一化后的监听端口（请求为空时按协议默认端口）
 * @author CH
 * @since 4.0.0.42
 */
@Schema(description = "服务管理-节点预检结果")
public record ServerNodePrecheckVO(
        @Schema(description = "是否可保存（无 ERROR 级问题）") boolean ok,
        @Schema(description = "问题清单") List<Issue> issues,
        @Schema(description = "归一化监听地址") String resolvedHost,
        @Schema(description = "归一化监听端口") Integer resolvedPort) {

    /**
     * 单条预检问题。
     *
     * @param level   级别：ERROR 阻断保存 / WARNING 仅提示
     * @param field   出问题字段键（与前端表单 field 对齐：name/host/port/backendHost/backendPort 等）
     * @param message 可展示文案
     * @param conflictNodeId 撞名/撞端口的已有节点 ID（无则为 null）
     * @param conflictNodeName 撞名/撞端口的已有节点名称（无则为空串）
     */
    @Schema(description = "预检问题")
    public record Issue(
            @Schema(description = "级别 ERROR/WARNING") String level,
            @Schema(description = "字段键") String field,
            @Schema(description = "问题文案") String message,
            @Schema(description = "冲突节点 ID") Long conflictNodeId,
            @Schema(description = "冲突节点名称") String conflictNodeName) {
    }
}
