package com.chua.starter.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.starter.common.support.message.StationUserDirectory;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 系统用户对通用站内消息接收人查询契约的适配器。
 */
@Component
@RequiredArgsConstructor
public class SystemStationUserDirectory implements StationUserDirectory {

    private final SysUserService userService;

    @Override
    public Integer findUserIdByUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        SysUser user = userService.getOne(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getSysUserId)
                .eq(SysUser::getSysUserUsername, username), false);
        return user == null ? null : user.getSysUserId();
    }
}
