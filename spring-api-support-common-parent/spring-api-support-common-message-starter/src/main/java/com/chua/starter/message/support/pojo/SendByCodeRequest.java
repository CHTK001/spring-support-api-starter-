package com.chua.starter.message.support.pojo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * 按模板编码发送（短信验证码等单条发送）入参。
 *
 * <p>控制器 {@code sendByCode} 入口：以模板编码定位模板，{@code target} 为单条接收人，
 * {@code roleKeys} 为按角色解析的接收人，{@code targets} 为显式指定的接收人列表，
 * 与手填 {@code target} 合并后统一发送。</p>
 *
 * @param templateCode 模板编码
 * @param target       单条接收人
 * @param roleKeys     角色编码列表（按角色解析接收人）
 * @param targets      显式接收人列表
 * @param params       模板参数
 * @author CH
 * @since 4.0.0.52
 */
public record SendByCodeRequest(
        @Schema(description = "模板编码")
        String templateCode,
        @Schema(description = "接收人")
        String target,
        @Schema(description = "角色编码列表")
        List<String> roleKeys,
        @Schema(description = "接收人列表")
        List<String> targets,
        @Schema(description = "模板参数")
        Map<String, Object> params) {
}
