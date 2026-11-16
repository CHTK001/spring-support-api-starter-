// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.geo.controller;

import com.chua.starter.geo.pojo.WaybackProbeRequest;
import com.chua.starter.geo.pojo.WaybackProbeVO;
import com.chua.starter.geo.pojo.WaybackScanVO;
import com.chua.starter.geo.pojo.WaybackTaskVO;
import com.chua.starter.geo.pojo.WaybackVersionsVO;
import com.chua.starter.geo.service.WaybackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Esri Wayback 历史影像控制器，提供历史版本查询与下载接口。
 *
 * @author CH
 * @since 1.0.0
 */
@RestController
@RequestMapping("/v1/geo/wayback")
@Tag(name = "Esri Wayback历史影像", description = "Esri World Imagery 历史版本浏览")
@RequiredArgsConstructor
@Slf4j
public class WaybackController {

    /**
     * Wayback 服务
    */
    private final WaybackService waybackService;

    /**
     * 获取历史影像版本列表。
     *
     * @return 版本列表及总数
     */
    @GetMapping("/versions")
    @Operation(summary = "获取历史影像版本列表")
    public WaybackVersionsVO getVersions() {
        var versions = waybackService.getVersions();
        return new WaybackVersionsVO(versions, versions.size());
    }

    /**
     * 创建 Wayback 下载任务（Web 版返回模拟 任务id）。
     *
     * @param body 请求参数
     * @return 任务信息
     */
    @PostMapping("/download")
    @Operation(summary = "创建Wayback下载任务")
    public ResponseEntity<WaybackTaskVO> download(@RequestBody Map<String, Object> body) {
        String taskId = "wb_" + System.currentTimeMillis();
        log.info("[Wayback] 下载任务已创建: {}", taskId);
        return ResponseEntity.ok(new WaybackTaskVO(taskId, 0));
    }

    /**
     * 探测 Wayback 最大可用缩放级别（Web 版返回默认值 18）。
     *
     * @param body 请求参数（版本id, lat, lng）
     * @return 最大缩放级别
     */
    @PostMapping("/probe")
    @Operation(summary = "探测最大缩放级别")
    public ResponseEntity<WaybackProbeVO> probe(@RequestBody WaybackProbeRequest body) {
        return ResponseEntity.ok(new WaybackProbeVO(18));
    }

    /**
     * 扫描 Wayback 元数据（Web 版返回空结果）。
     *
     * @param body 扫描请求参数
     * @return 扫描结果
     */
    @PostMapping("/scan")
    @Operation(summary = "扫描Wayback元数据")
    public ResponseEntity<WaybackScanVO> scan(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(new WaybackScanVO("scan_" + System.currentTimeMillis(), "completed", 0));
    }
}