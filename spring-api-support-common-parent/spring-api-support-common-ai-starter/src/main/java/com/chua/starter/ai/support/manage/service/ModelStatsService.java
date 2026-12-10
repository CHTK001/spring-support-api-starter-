package com.chua.starter.ai.support.manage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.starter.ai.support.manage.mapper.SysAiModelMetricsMapper;
import com.chua.starter.ai.support.manage.store.SysAiModelMetrics;
import com.chua.starter.ai.support.manage.store.SysAiModelPrice;
import com.chua.starter.ai.support.mapper.SysAiUsageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 模型统计聚合服务：把指标库、价格库与本地用量汇总成「图表直接可画」的数据。
 *
 * <p>覆盖 Artificial Analysis 排行榜式的常见图表：智能、成本、价格、能力指数、
 * 性能（速度/延迟）、上下文窗口、token 使用量，以及「同族不同版本」对比。
 * 全部取自真实库，不做插值或 mock；缺数据的点不出现（不当 0 用）。</p>
 *
 * <p>一次请求返回一个 bundle（各图一个数组），前端按需渲染，
 * 避免每张图各发一次全表扫描。</p>
 *
 * @author CH
 * @since 4.0.0.61
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ModelStatsService {

    /**
     * 指标库 Mapper
     */
    private final SysAiModelMetricsMapper metricsMapper;

    /**
     * 模型价格服务（价格拆分后价格权威来源）
     */
    private final SysAiModelPriceService modelPriceService;

    /**
     * 用量 Mapper（token 使用量）
     */
    private final SysAiUsageMapper usageMapper;

    /**
     * 每张图默认返回的模型条数
     */
    private static final int TOP_N = 20;

    /**
     * 构建模型统计 bundle。
     *
     * @param limit 每张榜单图返回条数（&le;0 用默认 {@value #TOP_N}）
     * @return 图表数据（各键对应一个数组 + summary）
     */
    public Map<String, Object> stats(int limit) {
        int top = limit <= 0 ? TOP_N : Math.min(limit, 200);
        List<SysAiModelMetrics> rows = metricsMapper.selectList(null);
        Map<String, SysAiModelPrice> priceIndex = modelPriceService.findAllAsMap();

        List<ModelPoint> points = new ArrayList<>(rows.size());
        for (SysAiModelMetrics r : rows) {
            if (r == null) {
                continue;
            }
            String name = firstNonBlank(r.getModelName(), r.getModelKey());
            if (name == null) {
                continue;
            }
            SysAiModelPrice price = r.getModelKey() == null ? null : priceIndex.get(r.getModelKey());
            BigDecimal input = price != null && price.getPriceInput() != null
                    ? price.getPriceInput() : r.getPriceInputPerMusd();
            BigDecimal output = price != null && price.getPriceOutput() != null
                    ? price.getPriceOutput() : r.getPriceOutputPerMusd();
            points.add(new ModelPoint(name, r, blended(input, output)));
        }

        Map<String, Object> result = new LinkedHashMap<>(16);
        result.put("summary", summary(points));
        result.put("intelligence", intelligenceChart(points, top));
        result.put("price", priceScatter(points, top));
        result.put("cost", costChart(points, top));
        result.put("speed", speedChart(points, top));
        result.put("latency", latencyChart(points, top));
        result.put("context", contextChart(points, top));
        result.put("capability", capabilityChart(points));
        result.put("usage", usageChart());
        result.put("versions", versionChart(points, top));
        return result;
    }

    /**
     * 概览统计。
     *
     * @param points 全部模型点
     * @return 计数
     */
    private Map<String, Object> summary(List<ModelPoint> points) {
        int withIntel = 0;
        int withPrice = 0;
        int withSpeed = 0;
        for (ModelPoint p : points) {
            if (p.metrics.getIntelligenceIndex() != null) {
                withIntel++;
            }
            if (p.price != null) {
                withPrice++;
            }
            if (p.metrics.getOutputSpeedTps() != null) {
                withSpeed++;
            }
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("total", points.size());
        map.put("withIntelligence", withIntel);
        map.put("withPrice", withPrice);
        map.put("withSpeed", withSpeed);
        return map;
    }

    /**
     * 智能指数排行（越高越好）。
     *
     * @param points 模型点
     * @param top    条数
     * @return [{model, value, band}]
     */
    private List<Map<String, Object>> intelligenceChart(List<ModelPoint> points, int top) {
        List<ModelPoint> ranked = new ArrayList<>();
        for (ModelPoint p : points) {
            if (p.metrics.getIntelligenceIndex() != null) {
                ranked.add(p);
            }
        }
        ranked.sort(Comparator.comparing((ModelPoint p) -> p.metrics.getIntelligenceIndex()).reversed());
        return simpleRank(ranked, top, p -> p.metrics.getIntelligenceIndex(), "intelligence");
    }

    /**
     * 智能 × 价格散点（每个点 = 一个模型，找「高智能低价」象限）。
     *
     * @param points 模型点
     * @param top    条数（按智能降序取前 N 个有价模型）
     * @return [{model, intelligence, price}]
     */
    private List<Map<String, Object>> priceScatter(List<ModelPoint> points, int top) {
        List<ModelPoint> matched = new ArrayList<>();
        for (ModelPoint p : points) {
            if (p.metrics.getIntelligenceIndex() != null && p.price != null
                    && p.price.compareTo(BigDecimal.ZERO) > 0) {
                matched.add(p);
            }
        }
        matched.sort(Comparator.comparing((ModelPoint p) -> p.metrics.getIntelligenceIndex()).reversed());
        List<Map<String, Object>> out = new ArrayList<>(Math.min(top, matched.size()));
        for (ModelPoint p : matched) {
            if (out.size() >= top) {
                break;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("model", p.model);
            item.put("intelligence", p.metrics.getIntelligenceIndex());
            item.put("price", p.price);
            item.put("valueScore", p.metrics.getIntelligenceIndex()
                    .divide(p.price, 2, RoundingMode.HALF_UP));
            out.add(item);
        }
        return out;
    }

    /**
     * 单任务成本排行（越低越好）。
     *
     * @param points 模型点
     * @param top    条数
     * @return [{model, costPerTask}]
     */
    private List<Map<String, Object>> costChart(List<ModelPoint> points, int top) {
        List<ModelPoint> ranked = new ArrayList<>();
        for (ModelPoint p : points) {
            if (p.metrics.getCostPerTask() != null) {
                ranked.add(p);
            }
        }
        ranked.sort(Comparator.comparing((ModelPoint p) -> p.metrics.getCostPerTask()));
        return simpleRank(ranked, top, p -> p.metrics.getCostPerTask(), "cost");
    }

    /**
     * 输出速度排行（越高越好）。
     *
     * @param points 模型点
     * @param top    条数
     * @return [{model, speed}]
     */
    private List<Map<String, Object>> speedChart(List<ModelPoint> points, int top) {
        List<ModelPoint> ranked = new ArrayList<>();
        for (ModelPoint p : points) {
            BigDecimal speed = p.metrics.getOutputSpeedTps() != null
                    ? p.metrics.getOutputSpeedTps() : p.metrics.getAvgOutputSpeedTps();
            if (speed != null) {
                p.speedValue = speed;
                ranked.add(p);
            }
        }
        ranked.sort(Comparator.comparing((ModelPoint p) -> p.speedValue).reversed());
        return simpleRank(ranked, top, p -> p.speedValue, "speed");
    }

    /**
     * 首 token 延迟排行（越低越好）。
     *
     * @param points 模型点
     * @param top    条数
     * @return [{model, latency}]
     */
    private List<Map<String, Object>> latencyChart(List<ModelPoint> points, int top) {
        List<ModelPoint> ranked = new ArrayList<>();
        for (ModelPoint p : points) {
            if (p.metrics.getLatencyFirstTokenSeconds() != null) {
                ranked.add(p);
            }
        }
        ranked.sort(Comparator.comparing((ModelPoint p) -> p.metrics.getLatencyFirstTokenSeconds()));
        return simpleRank(ranked, top, p -> p.metrics.getLatencyFirstTokenSeconds(), "latency");
    }

    /**
     * 上下文窗口排行（越大越好）。
     *
     * @param points 模型点
     * @param top    条数
     * @return [{model, contextWindow}]
     */
    private List<Map<String, Object>> contextChart(List<ModelPoint> points, int top) {
        List<ModelPoint> ranked = new ArrayList<>();
        for (ModelPoint p : points) {
            if (p.metrics.getContextWindowTokens() != null) {
                ranked.add(p);
            }
        }
        ranked.sort(Comparator.comparing((ModelPoint p) -> p.metrics.getContextWindowTokens()).reversed());
        List<Map<String, Object>> out = new ArrayList<>(Math.min(top, ranked.size()));
        for (ModelPoint p : ranked) {
            if (out.size() >= top) {
                break;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("model", p.model);
            item.put("contextWindow", p.metrics.getContextWindowTokens());
            out.add(item);
        }
        return out;
    }

    /**
     * 能力指数：各基准维度的全库均值（用于能力指数对比雷达/柱）。
     *
     * @param points 模型点
     * @return [{dimension, label, average, count}]
     */
    private List<Map<String, Object>> capabilityChart(List<ModelPoint> points) {
        String[][] dims = {
                {"gpqa_score", "GPQA"},
                {"aime25_score", "AIME25"},
                {"livecodebench_score", "LiveCodeBench"},
                {"scicode_score", "SciCode"},
                {"ifbench_score", "IFBench"},
                {"critpt_score", "CritPT"},
                {"mmmu_pro_score", "MMMU-Pro"},
                {"tau2_score", "Tau2-Bench"},
                {"lcr_score", "LCR"},
                {"terminalbench_hard_score", "Terminal-Bench Hard"},
                {"automation_bench_score", "AutomationBench"},
                {"gdpval_normalized_score", "GDPval"},
                {"briefcase_score", "Briefcase"},
                {"harvey_lab_score", "Harvey Lab"},
        };
        List<Map<String, Object>> out = new ArrayList<>(dims.length);
        for (String[] dim : dims) {
            BigDecimal sum = BigDecimal.ZERO;
            int count = 0;
            for (ModelPoint p : points) {
                BigDecimal v = capabilityValue(p.metrics, dim[0]);
                if (v != null) {
                    sum = sum.add(v);
                    count++;
                }
            }
            if (count == 0) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("dimension", dim[0]);
            item.put("label", dim[1]);
            item.put("average", sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP));
            item.put("count", count);
            out.add(item);
        }
        return out;
    }

    /**
     * token 使用量：按模型聚合本地用量（令牌 / 调用次数 / 费用）。
     *
     * @return [{model, tokens, calls, cost}]（按令牌降序）
     */
    private List<Map<String, Object>> usageChart() {
        List<SysAiUsageMapper.UsageSummaryRow> rows;
        try {
            rows = usageMapper.selectUsageSummary(null, null, null, null, true);
        } catch (Exception e) {
            log.warn("[ModelStats] 用量聚合失败: {}", e.getMessage());
            return List.of();
        }
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        // 同一模型可能被多提供商/分组拆分，按模型合并
        Map<String, long[]> tokens = new TreeMap<>();
        Map<String, Long> calls = new TreeMap<>();
        Map<String, Double> cost = new TreeMap<>();
        for (SysAiUsageMapper.UsageSummaryRow row : rows) {
            if (row == null || row.model() == null || row.model().isBlank()) {
                continue;
            }
            String model = row.model();
            long t = row.totalTokens() == null ? 0 : row.totalTokens();
            tokens.computeIfAbsent(model, k -> new long[1])[0] += t;
            calls.merge(model, row.totalCalls() == null ? 0L : row.totalCalls(), Long::sum);
            cost.merge(model, row.totalCost() == null ? 0d : row.totalCost(), Double::sum);
        }
        List<Map<String, Object>> out = new ArrayList<>(tokens.size());
        for (Map.Entry<String, long[]> entry : tokens.entrySet()) {
            String model = entry.getKey();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("model", model);
            item.put("tokens", entry.getValue()[0]);
            item.put("calls", calls.getOrDefault(model, 0L));
            item.put("cost", cost.getOrDefault(model, 0d));
            out.add(item);
        }
        out.sort(Comparator.comparingLong((Map<String, Object> m) -> (Long) m.get("tokens")).reversed());
        return out.size() > TOP_N * 2 ? new ArrayList<>(out.subList(0, TOP_N * 2)) : out;
    }

    /**
     * 同族不同版本对比：按「模型家族」分组，家族内 &ge;2 个版本才输出。
     *
     * <p>家族 = 模型名去掉尾部版本号后的前缀（字母部分），如
     * {@code claude-opus-5-5} / {@code claude-opus-4-1} 归到 {@code claude}。
     * 这是启发式，只用于「同族对比」这类探索性图表，不参与计费与排名。</p>
     *
     * @param points 模型点
     * @param top    每个家族最多列出的版本数
     * @return [{family, versions:[{model, intelligence, price}]}]
     */
    private List<Map<String, Object>> versionChart(List<ModelPoint> points, int top) {
        Map<String, List<ModelPoint>> families = new LinkedHashMap<>();
        for (ModelPoint p : points) {
            String family = familyOf(p.model);
            if (family.isEmpty()) {
                continue;
            }
            families.computeIfAbsent(family, k -> new ArrayList<>()).add(p);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, List<ModelPoint>> entry : families.entrySet()) {
            List<ModelPoint> members = entry.getValue();
            if (members.size() < 2) {
                continue;
            }
            members.sort(Comparator.comparing((ModelPoint p) -> p.metrics.getIntelligenceIndex(),
                    Comparator.nullsLast(Comparator.reverseOrder())));
            List<Map<String, Object>> versions = new ArrayList<>(Math.min(top, members.size()));
            for (ModelPoint p : members) {
                if (versions.size() >= top) {
                    break;
                }
                Map<String, Object> v = new LinkedHashMap<>();
                v.put("model", p.model);
                v.put("intelligence", p.metrics.getIntelligenceIndex());
                v.put("price", p.price);
                v.put("contextWindow", p.metrics.getContextWindowTokens());
                versions.add(v);
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("family", entry.getKey());
            item.put("versions", versions);
            out.add(item);
        }
        return out;
    }

    /**
     * 榜单通用输出：只取前 N，值键为给定键名。
     *
     * @param ranked 已排序的模型点
     * @param top    条数
     * @param value  取值函数
     * @param key    值字段名
     * @return 榜单
     */
    private List<Map<String, Object>> simpleRank(List<ModelPoint> ranked, int top,
                                                 java.util.function.Function<ModelPoint, BigDecimal> value,
                                                 String key) {
        List<Map<String, Object>> out = new ArrayList<>(Math.min(top, ranked.size()));
        for (ModelPoint p : ranked) {
            if (out.size() >= top) {
                break;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("model", p.model);
            item.put(key, value.apply(p));
            out.add(item);
        }
        return out;
    }

    /**
     * 取指标行的某个能力字段值。
     *
     * @param r   指标行
     * @param key 字段键
     * @return 值；无返回 null
     */
    private static BigDecimal capabilityValue(SysAiModelMetrics r, String key) {
        return switch (key) {
            case "intelligence_index" -> r.getIntelligenceIndex();
            case "gpqa_score" -> r.getGpqaScore();
            case "aime25_score" -> r.getAime25Score();
            case "livecodebench_score" -> r.getLivecodebenchScore();
            case "scicode_score" -> r.getScicodeScore();
            case "ifbench_score" -> r.getIfbenchScore();
            case "critpt_score" -> r.getCritptScore();
            case "mmmu_pro_score" -> r.getMmmuProScore();
            case "tau2_score" -> r.getTau2Score();
            case "lcr_score" -> r.getLcrScore();
            case "terminalbench_hard_score" -> r.getTerminalbenchHardScore();
            case "automation_bench_score" -> r.getAutomationBenchScore();
            case "gdpval_normalized_score" -> r.getGdpvalNormalizedScore();
            case "briefcase_score" -> r.getBriefcaseScore();
            case "harvey_lab_score" -> r.getHarveyLabScore();
            case "elo" -> r.getElo();
            default -> null;
        };
    }

    /**
     * 混合单价：输入/输出均价；两者皆缺少回 null。
     *
     * @param input  输入价
     * @param output 输出价
     * @return 混合价或 null
     */
    private static BigDecimal blended(BigDecimal input, BigDecimal output) {
        if (input != null && output != null) {
            return input.add(output).divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
        }
        return input != null ? input : output;
    }

    /**
     * 模型家族：取名称前导字母段（到第一个数字为止），小写。
     *
     * @param name 模型名
     * @return 家族键；无字母前缀返回空串
     */
    private static String familyOf(String name) {
        if (name == null) {
            return "";
        }
        String lower = name.toLowerCase(Locale.ROOT);
        StringBuilder builder = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char ch = lower.charAt(i);
            if (ch >= '0' && ch <= '9') {
                break;
            }
            if (ch >= 'a' && ch <= 'z') {
                builder.append(ch);
            }
        }
        return builder.toString();
    }

    /**
     * 取第一个非空文本。
     *
     * @param a 候选一
     * @param b 候选二
     * @return 非空者
     */
    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : (b != null && !b.isBlank() ? b : null);
    }

    /**
     * 统计点：一个模型及其指标行、混合价。
     *
     * @param model   模型名
     * @param metrics 指标行
     * @param price   混合价（USD/百万 token，可空）
     */
    private static final class ModelPoint {
        private final String model;
        private final SysAiModelMetrics metrics;
        private final BigDecimal price;
        private BigDecimal speedValue;

        private ModelPoint(String model, SysAiModelMetrics metrics, BigDecimal price) {
            this.model = model;
            this.metrics = metrics;
            this.price = price;
        }
    }
}
