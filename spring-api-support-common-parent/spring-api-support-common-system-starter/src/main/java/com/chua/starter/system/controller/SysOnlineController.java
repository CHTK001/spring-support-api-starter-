package com.chua.starter.system.controller;
import com.chua.starter.common.support.annotations.SysLog;

import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.oauth.client.support.constants.AuthConstant;
import com.chua.starter.oauth.client.support.enums.LogoutType;
import com.chua.starter.oauth.client.support.execute.AuthClientExecute;
import com.chua.starter.oauth.client.support.protocol.Protocol;
import com.chua.starter.system.pojo.online.OnlineListVO;
import com.chua.starter.system.pojo.online.OnlineLoginHistoryVO;
import com.chua.starter.system.service.SysOnlineService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import java.util.List;

/**
 * 在线用户管理接口
 *
 * @since 2024/12/15
 * @author CH
 */
@Tag(name = "在线用户管理接口")
@RestController
@RequestMapping("/v2/online")
@RequiredArgsConstructor
public class SysOnlineController {

    /**
     * sysonline服务
    */
    private final SysOnlineService sysOnlineService;

    /**
     * 获取在线用户列表
     *
     * @param username 用户名（可选）
     * @param ip IP地址（可选）
     * @param roleCode 角色编码（可选）
     * @param deptId 部门ID（可选）
     * @return 在线用户列表
     */
    @Operation(summary = "获取在线用户列表")
    @GetMapping("/list")
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<OnlineListVO> getOnlineUsers(
            @Parameter(description = "用户名") @RequestParam(required = false) String username,
            @Parameter(description = "IP地址") @RequestParam(required = false) String ip,
            @Parameter(description = "角色编码") @RequestParam(required = false) String roleCode,
            @Parameter(description = "部门ID") @RequestParam(required = false) Integer deptId) {
        return ReturnResult.ok(sysOnlineService.getOnlineUsers(username, ip, roleCode, deptId));
    }

    /**
     * 获取在线用户数量
     *
     * @return 在线用户数量
     */
    @Operation(summary = "获取在线用户数量")
    @GetMapping("/count")
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Integer> getOnlineCount() {
        return ReturnResult.ok(sysOnlineService.getOnlineCount());
    }

    /**
     * 获取用户最近 N 天登录时间轴与全部登录 IP
     *
     * @param username 用户名
     * @param days     统计窗口天数（默认 30，最大 90）
     * @return 登录时间轴
     */
    @Operation(summary = "获取用户登录时间轴")
    @GetMapping("/login-history")
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<OnlineLoginHistoryVO> getLoginHistory(
            @Parameter(description = "用户名") @RequestParam String username,
            @Parameter(description = "统计窗口天数") @RequestParam(required = false, defaultValue = "30") Integer days) {
        if (null == username || username.trim().isEmpty()) {
            return ReturnResult.error("用户名不能为空");
        }
        return ReturnResult.ok(sysOnlineService.getLoginHistory(username.trim(), days));
    }

    /**
     * 获取用户在线状态
     *
     * @param userId 用户标识
     * @return 在线状态
     */
    @Operation(summary = "获取用户在线状态")
    @GetMapping("/status/{userId}")
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Protocol.OnlineStatus> getOnlineStatus(
            @Parameter(description = "用户ID") @PathVariable String userId) {
        return ReturnResult.ok(AuthClientExecute.getInstance().getOnlineStatus(userId));
    }

    /**
     * 强制下线指定用户
     *
     * @param userId 用户标识
     * @return 操作结果
     */
    @Operation(summary = "强制下线用户")
    @DeleteMapping("/kick/{userId}")
    @SysLog(module = "强制下线")
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> kickUser(
            @Parameter(description = "用户ID") @PathVariable String userId) {
        return sysOnlineService.kickUser(userId);
    }

    /**
     * 批量强制下线用户
     *
     * @param userIds 用户标识列表
     * @return 操作结果
     */
    @Operation(summary = "批量强制下线用户")
    @DeleteMapping("/kick/batch")
    @SysLog(module = "强制下线")
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Integer> kickUsers(@RequestBody List<String> userIds) {
        return sysOnlineService.kickUsers(userIds);
    }
}
