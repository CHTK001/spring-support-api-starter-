package com.chua.starter.server.support.service;

import com.chua.starter.server.support.model.HostHistoryPointVO;
import com.chua.starter.server.support.model.HostHistoryQuery;
import com.chua.starter.server.support.model.HostMetricsVO;

import java.util.List;

/**
 * 主机画像长期历史服务。
 *
 * <p>「历史」页的数据来源：宿主在既有采集 / 推送链路里调用 {@link #record}，把每次
 * 成功采集的指标快照落到 {@code host_metric_history}；本服务不新建定时任务、不与既有
 * 采集重复，只提供幂等写入与区间查询。保留策略（时间上限 30 天 / 空间上限 2GB，谁先到
 * 谁生效）由 {@link #prune} 实现，由调用方负责触发。</p>
 *
 * @author CH
 * @since 4.0.0.58
 */
public interface HostHistoryService {

    /**
     * 单次查询允许返回的最大帧数（防大区间 raw 查询拖垮前端）。
     */
    int MAX_POINTS = 2000;

    /**
     * 记录一帧主机指标快照（幂等：同一 host + collectTime 只留一条）。
     *
     * <p>幂等语义：命中唯一键冲突时按「覆盖」处理——把已有行更新为本次快照的值，
     * 避免采集侧时钟回拨或补采时留下同刻旧值。{@code metrics} 为 null 时直接返回，
     * 不写空行。</p>
     *
     * @param hostId  主机标识（server_host.id）
     * @param metrics 指标快照（与画像概览 / 台账回写共用同一份 {@link HostMetricsVO}）
     */
    void record(Long hostId, HostMetricsVO metrics);

    /**
     * 查询历史区间内的指标序列。
     *
     * <p>{@code query.step} 支持 {@code raw}（直接查采集点）/ {@code 1m} / {@code 5m} /
     * {@code 1h}（按 {@code collect_time} 分组取均值 + 峰值）。区间留空时按最近 24 小时
     * 兜底。没有数据时返回空列表，不造数。</p>
     *
     * @param hostId 主机标识
     * @param query  查询条件（from / to / step）
     * @return 按时间升序的数据点，最多 {@link #MAX_POINTS} 帧
     */
    List<HostHistoryPointVO> history(Long hostId, HostHistoryQuery query);

    /**
     * 执行保留策略，删除过旧 / 超量的历史记录。
     *
     * <p>两条上限谁先到谁生效：时间上限默认 30 天、空间上限默认 2GB（按行数折算）。
     * 删除按日期从早到晚进行，当天记录始终保留；7 天前的记录可合并为每分钟一帧
     * （同分钟多帧只留均值）。由调用方负责触发，本方法不自起调度。</p>
     */
    void prune();
}
