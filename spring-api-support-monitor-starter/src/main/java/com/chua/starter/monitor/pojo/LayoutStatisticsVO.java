package com.chua.starter.monitor.pojo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 服务器组件布局统计视图对象，描述指定服务器下组件布局的总数、启用数与禁用数。
 * 字段顺序与原有 Map 组装顺序一致，序列化后的 JSON 键名保持不变。
 *
 * @param total    组件布局总数，对应原 Map 键 total
 * @param enabled  已启用的组件布局数，对应原 Map 键 enabled
 * @param disabled 已禁用的组件布局数，对应原 Map 键 disabled
 * @since 2026-11-16
 * @author CH
 */
@ApiModel(description = "服务器组件布局统计")
@Schema(description = "服务器组件布局统计")
public record LayoutStatisticsVO(
        @ApiModelProperty("组件布局总数") @Schema(description = "组件布局总数") long total,
        @ApiModelProperty("已启用的组件布局数") @Schema(description = "已启用的组件布局数") long enabled,
        @ApiModelProperty("已禁用的组件布局数") @Schema(description = "已禁用的组件布局数") long disabled) {
}
