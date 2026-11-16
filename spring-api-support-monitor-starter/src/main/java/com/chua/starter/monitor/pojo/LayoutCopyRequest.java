package com.chua.starter.monitor.pojo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 组件布局复制请求体，承载复制的源服务器与目标服务器标识。
 * 字段名与原有请求体 Map 键保持一致，JSON 请求体格式不变。
 *
 * @param sourceServerId 源服务器标识，对应原请求体键 sourceServerId
 * @param targetServerId 目标服务器标识，对应原请求体键 targetServerId
 * @since 2026-11-16
 * @author CH
 */
@ApiModel(description = "组件布局复制请求")
@Schema(description = "组件布局复制请求")
public record LayoutCopyRequest(
        @ApiModelProperty("源服务器标识") @Schema(description = "源服务器标识") Integer sourceServerId,
        @ApiModelProperty("目标服务器标识") @Schema(description = "目标服务器标识") Integer targetServerId) {
}
