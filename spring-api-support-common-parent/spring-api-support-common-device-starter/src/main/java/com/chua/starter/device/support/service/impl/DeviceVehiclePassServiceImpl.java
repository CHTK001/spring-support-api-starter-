package com.chua.starter.device.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.starter.device.support.entity.DeviceBarrierGate;
import com.chua.starter.device.support.entity.DeviceVehiclePass;
import com.chua.starter.device.support.mapper.DeviceBarrierGateMapper;
import com.chua.starter.device.support.mapper.DeviceVehiclePassMapper;
import com.chua.starter.device.support.model.VehiclePassPullResult;
import com.chua.starter.device.support.model.VehiclePassStats;
import com.chua.starter.device.support.model.VehiclePassStatsQuery;
import com.chua.starter.device.support.service.DeviceVehiclePassService;
import com.chua.starter.device.support.timeseries.DeviceSeriesRecorder;
import com.chua.starter.device.spi.DeviceSession;
import com.chua.starter.device.spi.model.TimeRange;
import com.chua.starter.device.spi.model.VehiclePassRecord;
import com.chua.starter.mybatis.entity.PageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 车辆过车记录服务实现。
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceVehiclePassServiceImpl implements DeviceVehiclePassService {

    /**
     * 过车记录映射器
     */
    private final DeviceVehiclePassMapper passMapper;

    /**
     * 车闸映射器（按设备过滤过车记录时用来取车闸 ID）
     */
    private final DeviceBarrierGateMapper gateMapper;

    /**
     * 时序写入器（过车记录同时进时序存储）
     */
    private final DeviceSeriesRecorder seriesRecorder;

    @Override
    public DeviceVehiclePass record(DeviceVehiclePass pass) {
        if (pass == null) {
            throw new IllegalArgumentException("过车记录不能为空");
        }
        if (pass.getDeviceVehiclePassTime() == null) {
            pass.setDeviceVehiclePassTime(LocalDateTime.now());
        }
        if (pass.getCreateTime() == null) {
            pass.setCreateTime(LocalDateTime.now());
        }
        passMapper.insert(pass);
        seriesRecorder.recordVehiclePass(pass.getDeviceVehiclePassDeviceId(), pass.getDeviceVehiclePassGateId(),
                pass.getDeviceVehiclePassPlateNo(), pass.getDeviceVehiclePassDirection(),
                pass.getDeviceVehiclePassVehicleType(), pass.getDeviceVehiclePassPhotoUrl(),
                pass.getDeviceVehiclePassTime());
        log.info("过车记录: gate={}, plate={}, direction={}", pass.getDeviceVehiclePassGateId(),
                pass.getDeviceVehiclePassPlateNo(), pass.getDeviceVehiclePassDirection());
        return pass;
    }

    @Override
    public List<DeviceVehiclePass> listPasses(String deviceId, String gateId, String direction, String plateNo,
                                              LocalDateTime start, LocalDateTime end) {
        return passMapper.selectList(buildQuery(deviceId, gateId, direction, plateNo, start, end));
    }

    @Override
    public PageResult<DeviceVehiclePass> pagePasses(int page, int size, String deviceId, String gateId, String direction,
                                                    String plateNo, LocalDateTime start, LocalDateTime end) {
        Page<DeviceVehiclePass> query = new Page<>(Math.max(page, 1), Math.max(size, 1));
        return PageResult.copy(passMapper.selectPage(query,
                buildQuery(deviceId, gateId, direction, plateNo, start, end)));
    }

    @Override
    public VehiclePassStats stats(VehiclePassStatsQuery query) {
        if (query == null) {
            return VehiclePassStats.empty();
        }
        LambdaQueryWrapper<DeviceVehiclePass> base = buildStatsQuery(query);
        // 每次统计从查询条件源头重建，避免共享 wrapper 被 count() 追加条件污染且无 order 语义
        long total = count(query, null);
        long inCount = count(query, "in");
        long outCount = count(query, "out");
        long gateCount = countDistinctGates(query);
        return new VehiclePassStats(total, inCount, outCount, gateCount);
    }

    private long count(VehiclePassStatsQuery query, String direction) {
        LambdaQueryWrapper<DeviceVehiclePass> wrapper = buildStatsQuery(query);
        if (direction != null) {
            wrapper.eq(DeviceVehiclePass::getDeviceVehiclePassDirection, direction);
        }
        Long n = passMapper.selectCount(wrapper);
        return n == null ? 0 : n;
    }

    private long countDistinctGates(VehiclePassStatsQuery query) {
        LambdaQueryWrapper<DeviceVehiclePass> wrapper = buildStatsQuery(query);
        // 只投影车闸列；distinct 在内存做，避免 load 全部实体（条件仍在库侧过滤）。
        wrapper.select(DeviceVehiclePass::getDeviceVehiclePassGateId);
        return passMapper.selectList(wrapper).stream()
                .map(DeviceVehiclePass::getDeviceVehiclePassGateId)
                .filter(gateId -> gateId != null && !gateId.isBlank())
                .distinct()
                .count();
    }

    /** 统计专用查询：与分页共用筛选语义，但去掉 orderByDesc，避免 count 携带无意义排序。 */
    private LambdaQueryWrapper<DeviceVehiclePass> buildStatsQuery(VehiclePassStatsQuery query) {
        LambdaQueryWrapper<DeviceVehiclePass> wrapper = buildQuery(query.deviceId(), query.gateId(), query.direction(),
                query.plateNo(), query.start(), query.end());
        wrapper.getExpression().getOrderBy().clear();
        return wrapper;
    }

    @Override
    public VehiclePassPullResult pull(DeviceSession session, TimeRange range, long afterId) {
        if (session == null) {
            throw new IllegalArgumentException("设备会话不能为空");
        }
        long cursor = Math.max(afterId, 0L);
        List<VehiclePassRecord> records = session.queryVehiclePasses(range, cursor);
        int created = 0;
        for (VehiclePassRecord record : records) {
            cursor = Math.max(cursor, passIdOf(record));
            if (record.time() != null
                    && (record.time().isBefore(range.start()) || record.time().isAfter(range.end()))) {
                continue;
            }
            LambdaQueryWrapper<DeviceVehiclePass> exists = new LambdaQueryWrapper<>();
            exists.eq(DeviceVehiclePass::getDeviceVehiclePassGateId, record.gateId())
                    .eq(DeviceVehiclePass::getDeviceVehiclePassPlateNo, record.plateNo());
            if (record.time() == null) {
                exists.isNull(DeviceVehiclePass::getDeviceVehiclePassTime);
            } else {
                exists.eq(DeviceVehiclePass::getDeviceVehiclePassTime, record.time());
            }
            Long count = passMapper.selectCount(exists);
            if (count != null && count > 0) {
                continue;
            }
            DeviceVehiclePass entity = new DeviceVehiclePass();
            entity.setDeviceVehiclePassDeviceId(session.getDeviceId());
            entity.setDeviceVehiclePassGateId(record.gateId());
            entity.setDeviceVehiclePassPlateNo(record.plateNo());
            entity.setDeviceVehiclePassDirection(record.direction());
            entity.setDeviceVehiclePassTime(record.time());
            entity.setDeviceVehiclePassPhotoUrl(record.photoUrl());
            entity.setDeviceVehiclePassVehicleType(record.vehicleType());
            record(entity);
            created++;
        }
        log.info("拉取过车记录: session={}, after={}, received={}, created={}, cursor={}", session.getDeviceId(),
                afterId, records.size(), created, cursor);
        return new VehiclePassPullResult(created, cursor);
    }

    /**
     * 读取记录中的数值型游标；无法解析时返回 0。
     *
     * @param record 过车记录
     * @return 数值游标
     */
    private static long passIdOf(VehiclePassRecord record) {
        if (record.passId() == null || record.passId().isBlank()) {
            return 0L;
        }
        try {
            return Long.parseLong(record.passId().trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    /**
     * 组装查询条件。
     *
     * @param deviceId  设备标识（可空；传时按设备下所有车闸过滤）
     * @param gateId    车闸标识
     * @param direction 方向
     * @param plateNo   车牌号（可空；非空时模糊匹配）
     * @param start     起始时间
     * @param end       结束时间
     * @return 查询条件
     */
    private LambdaQueryWrapper<DeviceVehiclePass> buildQuery(String deviceId, String gateId, String direction,
                                                            String plateNo, LocalDateTime start, LocalDateTime end) {
        LambdaQueryWrapper<DeviceVehiclePass> wrapper = new LambdaQueryWrapper<>();
        if (deviceId != null && !deviceId.isBlank()) {
            List<DeviceBarrierGate> gates = gateMapper.selectList(new LambdaQueryWrapper<DeviceBarrierGate>()
                    .eq(DeviceBarrierGate::getDeviceBarrierGateDeviceId, deviceId));
            List<String> gateIds = gates.stream()
                    .map(DeviceBarrierGate::getDeviceBarrierGateId)
                    .toList();
            if (gateIds.isEmpty()) {
                wrapper.eq(DeviceVehiclePass::getDeviceVehiclePassGateId, "__none__");
            } else {
                wrapper.in(DeviceVehiclePass::getDeviceVehiclePassGateId, gateIds);
            }
        }
        if (gateId != null && !gateId.isBlank()) {
            wrapper.eq(DeviceVehiclePass::getDeviceVehiclePassGateId, gateId);
        }
        if (direction != null && !direction.isBlank()) {
            wrapper.eq(DeviceVehiclePass::getDeviceVehiclePassDirection, direction);
        }
        if (plateNo != null && !plateNo.isBlank()) {
            wrapper.like(DeviceVehiclePass::getDeviceVehiclePassPlateNo, plateNo.trim());
        }
        if (start != null) {
            wrapper.ge(DeviceVehiclePass::getDeviceVehiclePassTime, start);
        }
        if (end != null) {
            wrapper.le(DeviceVehiclePass::getDeviceVehiclePassTime, end);
        }
        wrapper.orderByDesc(DeviceVehiclePass::getDeviceVehiclePassTime);
        return wrapper;
    }
}
