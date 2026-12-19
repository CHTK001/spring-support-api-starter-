package com.chua.starter.server.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.chua.starter.server.support.entity.HostMetricHistory;
import com.chua.starter.server.support.mapper.HostMetricHistoryMapper;
import com.chua.starter.server.support.model.HostHistoryPointVO;
import com.chua.starter.server.support.model.HostHistoryQuery;
import com.chua.starter.server.support.model.HostMetricsVO;
import com.chua.starter.server.support.service.HostHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 主机画像长期历史服务实现。
 *
 * <p>写入走「唯一键兜底的 upsert」：{@code host_metric_history} 的 {@code uk_host_time}
 * 唯一键保证同一 host + collect_time 只留一条，插入冲突时改为更新既有行，采集侧时钟回拨
 * 或补采不会产生重复帧。查询按 {@code collect_time} 分组聚合（raw 直接查），保留策略
 * {@link #prune} 时间 / 空间双上限谁先到谁生效。</p>
 *
 * @author CH
 * @since 4.0.0.58
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HostHistoryServiceImpl implements HostHistoryService {

    /**
     * 默认保留天数（时间上限）
     */
    static final int RETENTION_DAYS = 30;

    /**
     * 默认空间上限（按行数折算：估算每行约 200 字节，2GB ≈ 1000 万行）
     */
    static final long MAX_ROWS = 10_000_000L;

    /**
     * 单次批量删除的上限（避免一条 DELETE 锁全表）
     */
    private static final int PRUNE_BATCH = 5000;

    /**
     * 单次合并的旧数据批大小（避免一次读入全部历史）
     */
    private static final int MERGE_BATCH = 20000;

    /**
     * 默认查询区间（from/to 留空时）：最近 24 小时
     */
    private static final Duration DEFAULT_WINDOW = Duration.ofHours(24);

    /**
     * 查询区间的硬上限：30 天（与保留策略一致）
     */
    private static final Duration MAX_WINDOW = Duration.ofDays(RETENTION_DAYS);

    /**
     * 7 天前的记录合并为每分钟一帧
     */
    private static final int MERGE_DAYS = 7;

    /**
     * 时间参数解析格式（依次尝试）
     */
    private static final DateTimeFormatter[] TIME_FORMATS = {
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
    };

    /**
     * 历史数据 映射器
     */
    private final HostMetricHistoryMapper historyMapper;

    /**
     * 单帧 upsert：唯一键 {@code (host_id, collect_time)} 冲突时更新既有行。
     *
     * @param hostId  主机标识
     * @param metrics 指标快照
     */
    @Override
    public void record(Long hostId, HostMetricsVO metrics) {
        if (hostId == null || metrics == null) {
            return;
        }
        LocalDateTime collectTime = parseTime(metrics.getCollectTime(), LocalDateTime.now());
        // DATETIME 无纳秒精度：先截到秒，保证内存值与库内值一致，幂等判存才匹配得上
        collectTime = collectTime.withNano(0);

        HostMetricHistory row = new HostMetricHistory();
        row.setHostId(hostId);
        row.setCollectTime(collectTime);
        row.setCpuPercent(metrics.getCpuPercent());
        row.setMemPercent(metrics.getMemoryPercent());
        row.setMemUsedMb(metrics.getMemoryUsedMb());
        row.setDiskPercent(metrics.getDiskPercent());
        row.setDiskReadKbs(metrics.getDiskReadKbs());
        row.setDiskWriteKbs(metrics.getDiskWriteKbs());
        row.setNetRxKb(metrics.getNetworkRxKb());
        row.setNetTxKb(metrics.getNetworkTxKb());
        row.setProcessCount(metrics.getProcessCount());
        row.setThreadCount(metrics.getThreadCount());
        row.setGpuPercent(metrics.getGpuPercent());
        row.setCpuFreqMhz(metrics.getCpuFreqMhz());
        row.setCpuTempC(metrics.getCpuTempC());
        row.setCpuPowerW(metrics.getCpuPowerW());
        row.setGpuTempC(metrics.getGpuTempC());
        row.setGpuPowerW(metrics.getGpuPowerW());
        row.setCreatedAt(LocalDateTime.now());

        HostMetricHistory existing = findOne(hostId, collectTime);
        if (existing != null) {
            row.setId(existing.getId());
            historyMapper.updateById(row);
            return;
        }
        try {
            historyMapper.insert(row);
        } catch (DuplicateKeyException e) {
            // 并发同刻写入：另一条已落库，改为更新它（幂等写入的收敛分支）
            HostMetricHistory winner = findOne(hostId, collectTime);
            if (winner != null) {
                row.setId(winner.getId());
                historyMapper.updateById(row);
            }
        }
    }

    /**
     * 区间查询：raw 直接取采集点，其余粒度按分组均值 + 峰值聚合。
     *
     * @param hostId 主机标识
     * @param query  查询条件
     * @return 时间升序数据点，空区间返回空列表
     */
    @Override
    public List<HostHistoryPointVO> history(Long hostId, HostHistoryQuery query) {
        if (hostId == null) {
            return List.of();
        }
        HostHistoryQuery q = query == null ? new HostHistoryQuery(null, null, null) : query;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = parseTime(q.from(), now.minus(DEFAULT_WINDOW));
        LocalDateTime to = parseTime(q.to(), now);
        if (from.isAfter(to)) {
            // 区间倒置不做隐式交换，按业务结论「该区间没有历史记录」返回空列表
            return List.of();
        }
        // 区间硬上限：超过 30 天只保留最近 30 天
        if (Duration.between(from, to).compareTo(MAX_WINDOW) > 0) {
            from = to.minus(MAX_WINDOW);
        }
        String step = HostHistoryQuery.normalizeStep(q.step());

        List<HostMetricHistory> rows = historyMapper.selectList(new LambdaQueryWrapper<HostMetricHistory>()
                .eq(HostMetricHistory::getHostId, hostId)
                .ge(HostMetricHistory::getCollectTime, from)
                .le(HostMetricHistory::getCollectTime, to)
                // 倒序取最近 N 条再翻回升序：超限时丢弃最旧数据，而不是最新数据
                .orderByDesc(HostMetricHistory::getCollectTime)
                .last("LIMIT " + (MAX_POINTS + 1)));
        if (rows.isEmpty()) {
            return List.of();
        }
        java.util.Collections.reverse(rows);
        if (rows.size() > MAX_POINTS) {
            rows = new ArrayList<>(rows.subList(rows.size() - MAX_POINTS, rows.size()));
        }
        if (HostHistoryQuery.STEP_RAW.equals(step)) {
            List<HostHistoryPointVO> points = new ArrayList<>(Math.min(rows.size(), MAX_POINTS));
            for (HostMetricHistory row : rows) {
                points.add(toPoint(row, null, null, null));
                if (points.size() >= MAX_POINTS) {
                    break;
                }
            }
            return points;
        }
        return aggregate(rows, step);
    }

    /**
     * 保留策略：时间上限 30 天 / 空间上限（行数折算）2GB，谁先到谁生效。
     *
     * <p>按日期从早到晚删，当天记录始终保留；7 天前的记录合并为每分钟一帧。
     * 删除分批进行，避免单条大事务。幂等，可由调用方按需触发。</p>
     */
    @Override
    public void prune() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        // ① 时间上限：删除 30 天前的整日数据（保留当天）
        LocalDateTime timeCutoff = today.minusDays(RETENTION_DAYS).atStartOfDay();
        int deleted;
        do {
            deleted = historyMapper.delete(new LambdaQueryWrapper<HostMetricHistory>()
                    .lt(HostMetricHistory::getCollectTime, timeCutoff)
                    .last("LIMIT " + PRUNE_BATCH));
        } while (deleted >= PRUNE_BATCH);

        // ② 空间上限：行数折算，超量时从最旧的一天整日删起
        Long total = historyMapper.selectCount(null);
        if (total != null && total > MAX_ROWS) {
            long overflow = total - MAX_ROWS;
            LocalDate oldest = oldestDate();
            while (overflow > 0 && oldest != null && oldest.isBefore(today)) {
                LocalDateTime dayStart = oldest.atStartOfDay();
                LocalDateTime dayEnd = oldest.plusDays(1).atStartOfDay();
                int limit = (int) Math.min(PRUNE_BATCH, Math.max(overflow, 1));
                int removed = historyMapper.delete(new LambdaQueryWrapper<HostMetricHistory>()
                        .ge(HostMetricHistory::getCollectTime, dayStart)
                        .lt(HostMetricHistory::getCollectTime, dayEnd)
                        .last("LIMIT " + limit));
                overflow -= removed;
                if (removed == 0) {
                    break;
                }
                oldest = oldestDate();
            }
        }

        // ③ 7 天前的数据合并为每分钟一帧（同分钟多帧只留均值行）
        mergeOldMinutes(now.minusDays(MERGE_DAYS));
    }

    /**
     * 合并旧数据：7 天前同一分钟内多帧压缩为一帧（保留最早一条的落库位置，写均值）。
     *
     * @param boundary 合并边界（该时间之前的数据参与合并）
     */
    private void mergeOldMinutes(LocalDateTime boundary) {
        List<HostMetricHistory> old = historyMapper.selectList(new LambdaQueryWrapper<HostMetricHistory>()
                .lt(HostMetricHistory::getCollectTime, boundary)
                .orderByAsc(HostMetricHistory::getCollectTime)
                // 单次只合并一批，避免一次把全部旧数据读进内存；未合并的部分下次 prune 继续
                .last("LIMIT " + MERGE_BATCH));
        if (old.size() < 2) {
            return;
        }
        List<Long> toDelete = new ArrayList<>();
        int start = 0;
        while (start < old.size()) {
            HostMetricHistory first = old.get(start);
            LocalDateTime minute = floorMinute(first.getCollectTime());
            int end = start + 1;
            while (end < old.size() && floorMinute(old.get(end).getCollectTime()).equals(minute)) {
                end++;
            }
            if (end - start > 1) {
                HostMetricHistory merged = average(old.subList(start, end));
                merged.setHostId(first.getHostId());
                merged.setCollectTime(first.getCollectTime());
                merged.setId(first.getId());
                historyMapper.updateById(merged);
                for (int i = start + 1; i < end; i++) {
                    toDelete.add(old.get(i).getId());
                }
            }
            start = end;
        }
        if (!toDelete.isEmpty()) {
            historyMapper.deleteByIds(toDelete);
        }
        log.debug("主机画像历史合并完成：压缩 {} 帧", toDelete.size());
    }

    /**
     * 一组同分钟帧取均值（保持 null 语义：全 null 的列合并后仍是 null）。
     *
     * @param rows 同一分钟的采集帧
     * @return 均值帧（未设置 id / hostId / collectTime）
     */
    private HostMetricHistory average(List<HostMetricHistory> rows) {
        HostMetricHistory avg = new HostMetricHistory();
        avg.setCpuPercent(avgOf(rows, HostMetricHistory::getCpuPercent));
        avg.setMemPercent(avgOf(rows, HostMetricHistory::getMemPercent));
        avg.setMemUsedMb(avgOfLong(rows, HostMetricHistory::getMemUsedMb));
        avg.setDiskPercent(avgOf(rows, HostMetricHistory::getDiskPercent));
        avg.setDiskReadKbs(avgOf(rows, HostMetricHistory::getDiskReadKbs));
        avg.setDiskWriteKbs(avgOf(rows, HostMetricHistory::getDiskWriteKbs));
        avg.setNetRxKb(avgOf(rows, HostMetricHistory::getNetRxKb));
        avg.setNetTxKb(avgOf(rows, HostMetricHistory::getNetTxKb));
        avg.setProcessCount(avgOfInt(rows, HostMetricHistory::getProcessCount));
        avg.setThreadCount(avgOfInt(rows, HostMetricHistory::getThreadCount));
        avg.setGpuPercent(avgOf(rows, HostMetricHistory::getGpuPercent));
        avg.setCpuFreqMhz(avgOf(rows, HostMetricHistory::getCpuFreqMhz));
        avg.setCpuTempC(avgOf(rows, HostMetricHistory::getCpuTempC));
        avg.setCpuPowerW(avgOf(rows, HostMetricHistory::getCpuPowerW));
        avg.setGpuTempC(avgOf(rows, HostMetricHistory::getGpuTempC));
        avg.setGpuPowerW(avgOf(rows, HostMetricHistory::getGpuPowerW));
        avg.setCreatedAt(rows.get(0).getCreatedAt());
        return avg;
    }

    /**
     * 按粒度聚合：每组取均值 + CPU/内存/磁盘峰值。
     *
     * @param rows 升序采集帧
     * @param step 1m / 5m / 1h
     * @return 聚合帧（时间升序）
     */
    private List<HostHistoryPointVO> aggregate(List<HostMetricHistory> rows, String step) {
        Duration bucket = switch (step) {
            case HostHistoryQuery.STEP_1M -> Duration.ofMinutes(1);
            case HostHistoryQuery.STEP_5M -> Duration.ofMinutes(5);
            case HostHistoryQuery.STEP_1H -> Duration.ofHours(1);
            default -> throw new IllegalArgumentException("不支持的聚合粒度: " + step);
        };
        List<HostHistoryPointVO> points = new ArrayList<>();
        int start = 0;
        while (start < rows.size() && points.size() < MAX_POINTS) {
            LocalDateTime bucketStart = floor(rows.get(start).getCollectTime(), bucket);
            int end = start + 1;
            while (end < rows.size() && floor(rows.get(end).getCollectTime(), bucket).equals(bucketStart)) {
                end++;
            }
            List<HostMetricHistory> group = rows.subList(start, end);
            HostMetricHistory avg = average(group);
            // 聚合帧的时间就是桶起点：average() 有意不复制 collectTime（它只做数值均值），
            // 漏设会让 toPoint() 的 getCollectTime().toString() 抛 NPE（实测 step=1m 500）。
            avg.setCollectTime(bucketStart);
            points.add(toPoint(avg,
                    maxOf(group, HostMetricHistory::getCpuPercent),
                    maxOf(group, HostMetricHistory::getMemPercent),
                    maxOf(group, HostMetricHistory::getDiskPercent)));
            start = end;
        }
        return points;
    }

    /**
     * 按桶宽下取整（1m / 5m / 1h 均为「整分」边界，用纪元秒计算避免跨时区偏差）。
     *
     * @param time   采集时间
     * @param bucket 桶宽
     * @return 该时刻所在桶的起点
     */
    private LocalDateTime floor(LocalDateTime time, Duration bucket) {
        ZoneId zone = ZoneId.systemDefault();
        long seconds = bucket.toSeconds();
        long epoch = time.atZone(zone).toEpochSecond();
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(epoch / seconds * seconds), zone);
    }

    /**
     * 下取整到分钟。
     */
    private LocalDateTime floorMinute(LocalDateTime time) {
        return time.withSecond(0).withNano(0);
    }

    /**
     * 实体 → 视图数据点。
     *
     * @param row     采集帧（或均值帧）
     * @param cpuMax  CPU 峰值（raw 帧为 null）
     * @param memMax  内存峰值（raw 帧为 null）
     * @param diskMax 磁盘峰值（raw 帧为 null）
     * @return 视图数据点
     */
    private HostHistoryPointVO toPoint(HostMetricHistory row, Double cpuMax, Double memMax, Double diskMax) {
        return new HostHistoryPointVO(
                row.getCollectTime().toString(),
                row.getCpuPercent(),
                row.getMemPercent(),
                row.getMemUsedMb(),
                row.getDiskPercent(),
                row.getDiskReadKbs(),
                row.getDiskWriteKbs(),
                row.getNetRxKb(),
                row.getNetTxKb(),
                row.getProcessCount(),
                row.getThreadCount(),
                row.getGpuPercent(),
                row.getCpuFreqMhz(),
                row.getCpuTempC(),
                row.getCpuPowerW(),
                row.getGpuTempC(),
                row.getGpuPowerW(),
                cpuMax,
                memMax,
                diskMax);
    }

    /**
     * 解析时间参数：ISO / 空格分隔 / 纯日期 / 毫秒时间戳；非法值回落默认值。
     *
     * @param text     原始文本
     * @param fallback 解析失败时的回落时间
     * @return 解析结果
     */
    private LocalDateTime parseTime(String text, LocalDateTime fallback) {
        if (text == null || text.isBlank()) {
            return fallback;
        }
        String trimmed = text.trim();
        for (DateTimeFormatter fmt : TIME_FORMATS) {
            try {
                return LocalDateTime.parse(trimmed, fmt);
            } catch (Exception ignored) {
                // 尝试下一种格式
            }
        }
        try {
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(trimmed)), ZoneId.systemDefault());
        } catch (Exception ignored) {
            // 毫秒时间戳也非法 → 回落默认值
        }
        return fallback;
    }

    /**
     * 按 host + 采集时间取一条（幂等写入的判存）。
     */
    private HostMetricHistory findOne(Long hostId, LocalDateTime collectTime) {
        return historyMapper.selectOne(new LambdaQueryWrapper<HostMetricHistory>()
                .eq(HostMetricHistory::getHostId, hostId)
                .eq(HostMetricHistory::getCollectTime, collectTime)
                .last("LIMIT 1"));
    }

    /**
     * 库里最早的采集日期（无数据时返回 null）。
     */
    private LocalDate oldestDate() {
        List<HostMetricHistory> oldest = historyMapper.selectList(new LambdaQueryWrapper<HostMetricHistory>()
                .orderByAsc(HostMetricHistory::getCollectTime)
                .last("LIMIT 1"));
        return oldest.isEmpty() ? null : oldest.get(0).getCollectTime().toLocalDate();
    }

    /**
     * 数值列均值（全 null 列保持 null）。
     */
    private Double avgOf(List<HostMetricHistory> rows, Function<HostMetricHistory, Double> getter) {
        double sum = 0;
        int n = 0;
        for (HostMetricHistory row : rows) {
            Double v = getter.apply(row);
            if (v != null) {
                sum += v;
                n++;
            }
        }
        return n == 0 ? null : round2(sum / n);
    }

    /**
     * 数值列峰值（全 null 列保持 null）。
     */
    private Double maxOf(List<HostMetricHistory> rows, Function<HostMetricHistory, Double> getter) {
        Double max = null;
        for (HostMetricHistory row : rows) {
            Double v = getter.apply(row);
            if (v != null && (max == null || v > max)) {
                max = v;
            }
        }
        return max == null ? null : round2(max);
    }

    /**
     * Long 列均值（全 null 列保持 null）。
     */
    private Long avgOfLong(List<HostMetricHistory> rows, Function<HostMetricHistory, Long> getter) {
        long sum = 0;
        int n = 0;
        for (HostMetricHistory row : rows) {
            Long v = getter.apply(row);
            if (v != null) {
                sum += v;
                n++;
            }
        }
        return n == 0 ? null : Math.round((double) sum / n);
    }

    /**
     * Integer 列均值（全 null 列保持 null；进程/线程数由通道给负数表示取不到时也计入缺失）。
     */
    private Integer avgOfInt(List<HostMetricHistory> rows, Function<HostMetricHistory, Integer> getter) {
        long sum = 0;
        int n = 0;
        for (HostMetricHistory row : rows) {
            Integer v = getter.apply(row);
            if (v != null && v >= 0) {
                sum += v;
                n++;
            }
        }
        return n == 0 ? null : (int) Math.round((double) sum / n);
    }

    /**
     * 保留两位小数。
     */
    private Double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
