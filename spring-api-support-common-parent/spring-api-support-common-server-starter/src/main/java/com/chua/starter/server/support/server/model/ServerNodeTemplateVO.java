package com.chua.starter.server.support.server.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务管理 —— 节点模板与导入导出契约。
 *
 * <p>模板是「只回填表单、不落库」的预设请求体；导出包是节点定义的便携 JSON，
 * 敏感值导出时掩码、导入时按停止态打开供人核对，均不直接启服。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Schema(description = "服务管理-模板与导入导出")
public final class ServerNodeTemplateVO {

    private ServerNodeTemplateVO() {
    }

    /**
     * 模板项：预设请求体（name 为空占位，导入/套用时由用户改名）。
     *
     * @param id          模板标识
     * @param name        模板名
     * @param description 说明
     * @param request     预设请求体（enabled 恒 0，套用后默认停止态）
     */
    @Schema(description = "节点模板")
    public record Template(
            @Schema(description = "模板标识") String id,
            @Schema(description = "模板名") String name,
            @Schema(description = "说明") String description,
            @Schema(description = "预设请求体") ServerNodeRequest request) {
    }

    /**
     * 导出包：版本 + 节点请求体列表（敏感值已掩码，导入时需补全）。
     */
    @Data
    @Schema(description = "节点导出包")
    public static class ExportBundle {

        /**
         * 导出格式版本
         */
        @Schema(description = "导出格式版本")
        private int version = 1;

        /**
         * 导出时间（ISO 本地时间）
         */
        @Schema(description = "导出时间")
        private String exportedAt;

        /**
         * 节点请求体列表（不含运行态与主键）
         */
        @Schema(description = "节点请求体列表")
        private List<ServerNodeRequest> nodes = new ArrayList<>();
    }

    /**
     * 导入请求：节点请求体列表；逐条建为停止态，不自动启服。
     */
    @Data
    @Schema(description = "节点导入请求")
    public static class ImportRequest {

        /**
         * 导出包版本（缺省按 1 处理）
         */
        @Schema(description = "导出包版本")
        private Integer version;

        /**
         * 节点请求体列表
         */
        @Schema(description = "节点请求体列表")
        private List<ServerNodeRequest> nodes = new ArrayList<>();

        /**
         * 同名冲突策略：skip 跳过 / rename 自动改名，缺省 skip
         */
        @Schema(description = "同名策略 skip/rename")
        private String onConflict = "skip";
    }

    /**
     * 导入结果（逐条建节点 + 汇总）。
     */
    @Schema(description = "节点导入结果")
    public record ImportResult(
            @Schema(description = "请求条数") int requested,
            @Schema(description = "建成条数") int created,
            @Schema(description = "跳过条数") int skipped,
            @Schema(description = "失败条数") int failed,
            @Schema(description = "逐条结果") List<ImportItem> items,
            @Schema(description = "建成节点视图") List<ServerNodeView> nodes) {

        /**
         * 单条导入结果。
         *
         * @param name    入参名称
         * @param finalName 落库名称（改名后），跳过/失败时为空串
         * @param outcome created/skipped/failed
         * @param message 说明
         */
        @Schema(description = "导入单条结果")
        public record ImportItem(
                @Schema(description = "入参名称") String name,
                @Schema(description = "落库名称") String finalName,
                @Schema(description = "结果 created/skipped/failed") String outcome,
                @Schema(description = "说明") String message) {
        }
    }

    /**
     * 敏感键判定与掩码（与前端 {@code serverNodeForm.isSensitiveConfigKey} 同口径）。
     *
     * @param key 配置键
     * @return 是否敏感
     */
    public static boolean isSensitiveKey(String key) {
        if (key == null) {
            return false;
        }
        String k = key.toLowerCase();
        return k.contains("password") || k.contains("passwd") || k.contains("secret")
                || k.equals("token") || k.endsWith("token") || k.contains("apikey") || k.contains("api_key")
                || k.contains("credential") || k.contains("privatekey") || k.contains("accesskey")
                || k.contains("pwd");
    }

    /**
     * 敏感值掩码：保留前后各 2 位，中间星号；过短全星。与前端同口径。
     *
     * @param value 原值
     * @return 掩码值
     */
    public static String maskSensitive(String value) {
        String v = value == null ? "" : value;
        if (v.length() <= 4) {
            return "****";
        }
        int stars = Math.min(8, v.length() - 4);
        return v.substring(0, 2) + "*".repeat(stars) + v.substring(v.length() - 2);
    }

    /**
     * 导出时掩码敏感配置值（深拷贝请求体，不改原对象）。
     *
     * @param source 源请求体
     * @return 掩码后的新请求体
     */
    public static ServerNodeRequest maskedCopy(ServerNodeRequest source) {
        if (source == null) {
            return null;
        }
        ServerNodeRequest copy = new ServerNodeRequest();
        copy.setName(source.getName());
        copy.setProtocol(source.getProtocol());
        copy.setEngine(source.getEngine());
        copy.setHost(source.getHost());
        copy.setPort(source.getPort());
        copy.setEnabled(source.getEnabled());
        copy.setRemark(source.getRemark());
        Map<String, Object> config = new LinkedHashMap<>();
        if (source.getConfig() != null) {
            source.getConfig().forEach((k, v) -> {
                if (isSensitiveKey(k) && v != null && !String.valueOf(v).isBlank()) {
                    config.put(k, maskSensitive(String.valueOf(v)));
                } else {
                    config.put(k, v);
                }
            });
        }
        copy.setConfig(config);
        List<ServerFilterDescriptor> filters = new ArrayList<>();
        if (source.getFilters() != null) {
            for (ServerFilterDescriptor f : source.getFilters()) {
                Map<String, String> params = new LinkedHashMap<>();
                if (f.params() != null) {
                    f.params().forEach((k, v) -> params.put(k,
                            isSensitiveKey(k) && v != null && !v.isBlank() ? maskSensitive(v) : v));
                }
                filters.add(new ServerFilterDescriptor(f.name(), f.type(), f.order(), f.enabled(), params));
            }
        }
        copy.setFilters(filters);
        return copy;
    }
}
