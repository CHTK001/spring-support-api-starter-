package com.chua.starter.monitor.pojo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 服务器主机下拉简表视图对象，仅保留关联服务器主机下拉所需的展示字段。
 * 字段顺序与原有 Map 组装顺序一致，序列化后的 JSON 键名保持不变。
 *
 * @param id                服务器主机标识，对应原 Map 键 id
 * @param serverHostName    服务器主机名称，对应原 Map 键 serverHostName
 * @param serverHostAddress 服务器主机地址，对应原 Map 键 serverHostAddress
 * @param serverHostPort    服务器主机端口，对应原 Map 键 serverHostPort
 * @param serverHostOsType  服务器主机操作系统类型，对应原 Map 键 serverHostOsType
 * @since 2026-11-16
 * @author CH
 */
@ApiModel(description = "服务器主机下拉简表")
@Schema(description = "服务器主机下拉简表")
public record HostVO(
        @ApiModelProperty("服务器主机标识") @Schema(description = "服务器主机标识") Long id,
        @ApiModelProperty("服务器主机名称") @Schema(description = "服务器主机名称") String serverHostName,
        @ApiModelProperty("服务器主机地址") @Schema(description = "服务器主机地址") String serverHostAddress,
        @ApiModelProperty("服务器主机端口") @Schema(description = "服务器主机端口") Integer serverHostPort,
        @ApiModelProperty("服务器主机操作系统类型") @Schema(description = "服务器主机操作系统类型") String serverHostOsType) {
}
