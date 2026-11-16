package com.chua.starter.geo.controller;

import com.chua.starter.geo.pojo.OperationMessageVO;
import com.chua.starter.geo.pojo.UpdateInfoVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 应用更新控制器，提供版本检查与安装接口。
 * Web 版仅返回当前版本号，不提供自动更新功能。
 *
 * @author CH
 * @since 1.0.0
 */
@RestController
@RequestMapping("/v1/geo/update")
@Tag(name = "应用更新", description = "版本检查与更新安装")
@Slf4j
public class UpdateController {

    private static final String CURRENT_VERSION = "4.0.0"; // 当前版本

    /**
     * 获取最新版本信息（Web 版返回当前版本作为无更新）。
     *
     * @param prerelease 是否包含预发布版本
     * @return 版本信息
     * @param "false" "false"
     */
    @GetMapping("/info")
    @Operation(summary = "获取更新信息")
    public ResponseEntity<UpdateInfoVO> getInfo(@RequestParam(defaultValue = "false") boolean prerelease) {
        return ResponseEntity.ok(new UpdateInfoVO(
                CURRENT_VERSION,
                CURRENT_VERSION,
                false,
                "",
                ""));
    }

    /**
     * 下载安装更新（Web 版不支持）。
     *
     * @param body 请求参数（url, 版本）
     * @return 操作结果
     */
    @PostMapping("/install")
    @Operation(summary = "下载安装更新")
    public ResponseEntity<OperationMessageVO> install(@RequestBody Map<String, Object> body) {
        log.info("[Update] 安装更新请求（Web版不支持）: {}", body);
        return ResponseEntity.ok(new OperationMessageVO("Update install not supported in web mode"));
    }
}
