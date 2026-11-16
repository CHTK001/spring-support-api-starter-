package com.chua.starter.system.pojo.policy;

import java.util.List;
import java.util.Map;

/**
 * 爬虫 / 自动化客户端 UA 特征预设
 *
 * <p>替代原先 {@code Map.of("groups", ..., "flat", ...)}，字段名与前端
 * {@code HeaderPresets} 一致。{@code groups} 的键是预设分组名（随
 * {@code HeaderRulePresets} 内容变化），因此该层仍保留 {@code Map}。</p>
 *
 * @param groups 分组名 → 该组的特征列表
 * @param flat   展平后的全量特征列表
 *
 * @since 4.0.0
 * @author CH
 */
public record HeaderPresetsVO(
        Map<String, List<String>> groups,
        List<String> flat
) {
}
