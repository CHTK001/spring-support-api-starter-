package com.chua.starter.system.pojo.policy;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 消息头拦截规则行
 *
 * <p>替代 {@code SysPolicyController#headerList} 原先逐行拼装的
 * {@code Map<String, Object>}。组件顺序沿用原 {@code put} 顺序：
 * sysPolicyConfigId / headerName / status / remark / updateTime / parsed，
 * 随后是仅在 {@code config} 可解析时才写入的 matchType / patterns / action /
 * blockStatus / message。</p>
 *
 * <p>为保持「无法解析时后 5 个键不出现」的原有 JSON 形状，类上标注
 * {@link JsonInclude.Include#NON_NULL}：可空组件为 null 时不参与序列化。
 * 因此与改造前唯一的差异是：{@code remark}、{@code updateTime}、
 * {@code sysPolicyConfigId} 恰好为 null 时会「字段缺失」而不是「显式 null」，
 * 前端 {@code HeaderRuleRow} 中这三项本就声明为可选，不受影响。</p>
 *
 * @param sysPolicyConfigId 策略配置主键
 * @param headerName        消息头名，主要是 User-Agent
 * @param status            启用状态，1 启用 / 0 停用
 * @param remark            备注
 * @param updateTime        更新时间
 * @param parsed            配置能否被解析；false 说明 config 内容损坏
 * @param matchType         匹配方式，仅当 parsed 为 true 时出现
 * @param patterns          匹配特征列表，仅当 parsed 为 true 时出现
 * @param action            处置动作，当前只有 BLOCK，仅当 parsed 为 true 时出现
 * @param blockStatus       拒绝时返回的 HTTP 状态码，仅当 parsed 为 true 时出现
 * @param message           拒绝时返回给客户端的提示，仅当 parsed 为 true 时出现
 *
 * @since 4.0.0
 * @author CH
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record HeaderRuleRowVO(
        Long sysPolicyConfigId,
        String headerName,
        Integer status,
        String remark,
        LocalDateTime updateTime,
        boolean parsed,
        String matchType,
        List<String> patterns,
        String action,
        Integer blockStatus,
        String message
) {
}
