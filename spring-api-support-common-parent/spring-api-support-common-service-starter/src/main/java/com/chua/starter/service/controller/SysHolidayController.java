package com.chua.starter.service.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.annotations.ApiPlatform;
import com.chua.starter.service.SysHolidayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.chua.starter.oauth.client.support.constants.AuthConstant.ADMIN;
import static com.chua.starter.oauth.client.support.constants.AuthConstant.SUPER_ADMIN;

/**
 * 节假日同步管理接口，公共列表查询由 datasearch 模块提供。
 *
 * <p>本控制器只保留管理动作（同步落库），不占用公共数据接口的前缀：公共查询是
 * {@code /v2/holiday/get}（datasearch），管理动作在 {@code /v2/holiday-manage/**}。</p>
 *
 * @since 2024/8/7
 * @author CH
 */
@Tag(name = "节假日管理接口")
@RestController
@RequestMapping("/v2/holiday-manage")
@RequiredArgsConstructor
public class SysHolidayController {

    /**
     * sysholiday服务
    */
    private final SysHolidayService sysHolidayService;

    /**
     * 同步当前的节假日数据
     * <p>
     * 该接口用于从第三方服务同步最新的节假日信息到本地数据库。
     * 需要管理员或超级管理员权限才能调用。
     * </p>
     *
     * @return {@link 返回结果}<0> 同步结果，true表示成功，false表示失败
     */
    @Operation(summary = "同步当前的节假日")
    @GetMapping("/sync")
    @ApiPlatform("system")
    @Permission(role = {ADMIN, SUPER_ADMIN})
    public ReturnResult<Boolean> sync() {
        try {
            return ReturnResult.of(sysHolidayService.sync());
        } catch (Exception e) {
            return ReturnResult.illegal("节假日同步失败：" + e.getMessage());
        }
    }

}
