package com.chua.starter.monitor.support.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestCapabilityVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestReportVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestRunRequest;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestSettingsVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestTargetVO;
import com.chua.starter.monitor.support.service.SpeedTestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 网络测速 REST 接口。
 *
 * <p>能力边界：未装配 {@code utils-support-native-iperf} 时 capability.supported=false，
 * run 返回明确错误，不返回假数据。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Tag(name = "网络测速", description = "内网/互联网目标测速")
@RestController
@RequestMapping("/ms/monitor/speedtest")
@RequiredArgsConstructor
@Slf4j
public class SpeedTestController {

    /**
     * 测速业务。
     */
    private final SpeedTestService speedTestService;

    /**
     * 当前测速能力摘要（含已配置目标与默认参数）。
     *
     * @return 能力摘要
     */
    @Operation(summary = "测速能力摘要")
    @GetMapping("/capability")
    public ReturnResult<SpeedTestCapabilityVO> capability() {
        return speedTestService.capability();
    }

    /**
     * 解析后的全部测速目标（内网配置 + 互联网实时解析）。
     *
     * @return 目标列表
     */
    @Operation(summary = "测速目标列表")
    @GetMapping("/targets")
    public ReturnResult<List<SpeedTestTargetVO>> targets() {
        return speedTestService.targets();
    }

    /**
     * 执行一次测速。
     *
     * @param request 测速请求（可为空表示使用配置默认值）
     * @return 测速报告
     */
    @Operation(summary = "执行测速")
    @PostMapping("/run")
    public ReturnResult<SpeedTestReportVO> run(@RequestBody(required = false) SpeedTestRunRequest request) {
        return speedTestService.run(request);
    }

    /**
     * 读取测速门户配置。
     *
     * @return 配置
     */
    @Operation(summary = "读取测速配置")
    @GetMapping("/settings")
    public ReturnResult<SpeedTestSettingsVO> settings() {
        return speedTestService.settings();
    }

    /**
     * 保存测速门户配置。
     *
     * @param settings 配置
     * @return 保存后的配置
     */
    @Operation(summary = "保存测速配置")
    @PostMapping("/settings")
    public ReturnResult<SpeedTestSettingsVO> saveSettings(@RequestBody SpeedTestSettingsVO settings) {
        return speedTestService.saveSettings(settings);
    }
}