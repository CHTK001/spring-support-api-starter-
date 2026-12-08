package com.chua.starter.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.chua.starter.datasearch.pojo.holiday.HolidayVO;
import com.chua.starter.datasearch.service.HolidayDataService;
import com.chua.starter.entity.service.SysHoliday;
import com.chua.starter.service.SysHolidayService;
import com.chua.starter.service.mapper.SysHolidayMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 节假日服务实现。
 *
 * <p>节假日原始数据由 datasearch 的 {@link HolidayDataService}（底层 {@code HolidayProvider} SPI，
 * 在线年度 JSON + 内置兜底）提供，本实现只负责把它落到本地 {@code sys_holiday} 表：
 * 按「年份 + 日期」对齐，新增缺失日期、更新名称与放假标记、清理数据源已不再返回的旧日期。
 * 数据源未装配或取数失败时同步直接失败，不回退到假数据。</p>
 *
 * <p>表上只有主键、没有「年份 + 日期」唯一约束，因此同步方法加实例锁并只按完整结果整体对齐，
 * 避免并发触发时插入重复行。</p>
 *
 * @author CH
 * @since 2025/9/11 16:45
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysHolidayServiceImpl extends ServiceImpl<SysHolidayMapper, SysHoliday> implements SysHolidayService {

    /**
     * 节假日数据源（datasearch 的公共数据服务，宿主未装配时为 null）
     */
    private final ObjectProvider<HolidayDataService> holidayDataServiceProvider;

    /**
     * 同步当前的节假日数据到本地库。
     *
     * <p>同步是幂等的：同一份数据重复同步不会产生重复行；数据源不可用、返回空或整批日期
     * 都无法解析时返回 {@code false}，由控制层给出失败提示。</p>
     *
     * @return true=已写入或更新至少一条；false=数据源不可用或没有可用数据
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public synchronized Boolean sync() {
        HolidayDataService dataService = holidayDataServiceProvider.getIfAvailable();
        if (dataService == null) {
            log.warn("[holiday] 同步失败：未装配 datasearch 的 HolidayDataService");
            return false;
        }
        int year = LocalDate.now().getYear();
        List<HolidayVO> rows;
        try {
            rows = dataService.list(year);
        } catch (Exception e) {
            log.warn("[holiday] 同步失败：数据源取数异常, year={}, msg={}", year, e.getMessage());
            return false;
        }
        if (rows == null || rows.isEmpty()) {
            log.warn("[holiday] 同步跳过：数据源未返回 {} 年数据", year);
            return false;
        }
        List<SysHoliday> changed = mergeYear(year, rows);
        if (changed.isEmpty()) {
            log.warn("[holiday] 同步失败：{} 年数据源返回 {} 条，但没有任何合法日期", year, rows.size());
            return false;
        }
        saveOrUpdateBatch(changed);
        log.info("[holiday] 同步完成: year={}, providerRows={}, written={}", year, rows.size(), changed.size());
        return true;
    }

    /**
     * 获取指定年份的本地节假日。
     *
     * @param year 年份，为空取当前年
     * @return 该年份的节假日列表
     */
    @Override
    public List<SysHoliday> getHolidays(Integer year) {
        int newYear = year == null ? LocalDate.now().getYear() : year;
        return this.list(Wrappers.<SysHoliday>lambdaQuery().eq(SysHoliday::getSysHolidayYear, newYear));
    }

    /**
     * 把数据源结果合并进本地库：同日更新、缺日新增，最后清理数据源已不再返回的旧日期。
     *
     * @param year 年份
     * @param rows 数据源结果
     * @return 待写入的实体（新增与更新）
     */
    private List<SysHoliday> mergeYear(int year, List<HolidayVO> rows) {
        Map<LocalDate, SysHoliday> existing = new LinkedHashMap<>();
        for (SysHoliday holiday : getHolidays(year)) {
            if (holiday.getSysHolidayDate() != null) {
                existing.putIfAbsent(holiday.getSysHolidayDate(), holiday);
            }
        }
        Map<LocalDate, SysHoliday> merged = new LinkedHashMap<>();
        for (HolidayVO row : rows) {
            LocalDate date = parseDate(row.sysHolidayDate());
            if (date == null) {
                log.warn("[holiday] 跳过非法日期: year={}, raw={}", year, row.sysHolidayDate());
                continue;
            }
            SysHoliday entity = existing.get(date);
            if (entity == null) {
                entity = new SysHoliday();
                entity.setSysHolidayYear(year);
                entity.setSysHolidayDate(date);
            }
            entity.setSysHolidayName(text(row.sysHolidayName()));
            entity.setSysHolidayIsHoliday(row.sysHolidayIsHoliday());
            merged.put(date, entity);
        }
        if (merged.isEmpty()) {
            return List.of();
        }
        removeStale(year, merged.keySet());
        return new ArrayList<>(merged.values());
    }

    /**
     * 删除本地库中该年份已不在数据源结果里的旧行。
     *
     * @param year 年份
     * @param keep 数据源本次返回的日期
     */
    private void removeStale(int year, Set<LocalDate> keep) {
        boolean removed = remove(Wrappers.<SysHoliday>lambdaQuery()
                .eq(SysHoliday::getSysHolidayYear, year)
                .notIn(SysHoliday::getSysHolidayDate, keep));
        if (removed) {
            log.info("[holiday] 已清理 {} 年数据源不再返回的旧日期", year);
        }
    }

    /**
     * 日期归一：只接受 {@code yyyy-MM-dd}，其余形态视为非法并丢弃，不猜日期。
     *
     * @param raw 原始日期串
     * @return 解析结果，非法时为 null
     */
    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * 名称兜底：数据源偶发给空名，前端见到空名会整行丢弃。
     *
     * @param name 原始名称
     * @return 非空名称
     */
    private String text(String name) {
        return name == null || name.isBlank() ? "节假日" : name.trim();
    }
}
