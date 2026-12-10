package com.chua.starter.monitor.support.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestCapabilityVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestReportVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestRunRequest;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestSettingsVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestTargetVO;

import java.util.List;

/**
 * 网络测速业务。
 *
 * <p>目标职责：</p>
 * <ul>
 *   <li>初始化时读取内网测速目标（逗号分隔配置）与互联网测速目标开关；</li>
 *   <li>互联网目标未配置地址时从 spiritLHLS/speedtest.net-CN-ID 拉取 CSV 并按模块
 *       写入缓存（CacheValue 可查看），拉取失败退回缓存与配置；</li>
 *   <li>测速执行经 {@code SpeedTestProvider}（NativeServices 查找）分发 native 实现，
 *       输出支持按 IP 明细与总计两种模式。</li>
 * </ul>
 *
 * @author CH
 * @since 4.0.0.51
 */
public interface SpeedTestService {

    /**
     * 当前能力摘要：native 实现是否在位、已配置目标与默认参数。
     *
     * @return 能力摘要
     */
    ReturnResult<SpeedTestCapabilityVO> capability();

    /**
     * 解析后的全部测速目标（内网配置 + 互联网实时解析）。
     *
     * @return 目标列表
     */
    ReturnResult<List<SpeedTestTargetVO>> targets();

    /**
     * 执行一次测速。
     *
     * @param request 测速请求（可为 null，表示全部使用配置默认值）
     * @return 测速报告
     */
    ReturnResult<SpeedTestReportVO> run(SpeedTestRunRequest request);

    /**
     * 读取测速门户配置（设置抽屉数据源）。
     *
     * @return 配置
     */
    ReturnResult<SpeedTestSettingsVO> settings();

    /**
     * 保存测速门户配置（整体校验，任一不合法即整单拒绝）。
     *
     * @param settings 配置
     * @return 保存后的配置（回读真实值）
     */
    ReturnResult<SpeedTestSettingsVO> saveSettings(SpeedTestSettingsVO settings);
}