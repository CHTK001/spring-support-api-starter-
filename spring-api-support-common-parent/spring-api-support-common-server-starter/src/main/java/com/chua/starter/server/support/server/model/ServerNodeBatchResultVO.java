package com.chua.starter.server.support.server.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务管理 —— 批量启停/删除结果（逐条执行 + 汇总，不做原子事务）。
 *
 * <p>批量语义与单条一致：启停幂等、删除先停后删；某条失败不中断其余条目，
 * 失败原因逐条回传。前端据 overstated 汇总提示，不把部分成功伪装成全成功。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Schema(description = "服务管理-批量操作结果")
public record ServerNodeBatchResultVO(
        @Schema(description = "请求条数") int requested,
        @Schema(description = "成功条数") int succeeded,
        @Schema(description = "失败条数") int failed,
        @Schema(description = "逐条结果") List<Item> items) {

    /**
     * 单条批量结果。
     *
     * @param id      节点 ID
     * @param name    节点名称（查不到时为空串）
     * @param ok      是否成功
     * @param message 成功文案或失败原因
     */
    @Schema(description = "批量单条结果")
    public record Item(
            @Schema(description = "节点 ID") Long id,
            @Schema(description = "节点名称") String name,
            @Schema(description = "是否成功") boolean ok,
            @Schema(description = "结果文案") String message) {
    }

    /**
     * 批量请求体：节点 ID 列表（去重后逐条执行，上限由服务层钳制）。
     */
    @Data
    @Schema(description = "服务管理-批量请求")
    public static class BatchRequest {

        /**
         * 节点 ID 列表
         */
        @Schema(description = "节点 ID 列表")
        private List<Long> ids = new ArrayList<>();
    }
}
